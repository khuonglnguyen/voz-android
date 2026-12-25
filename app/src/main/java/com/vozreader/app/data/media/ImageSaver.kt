package com.vozreader.app.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.annotation.RequiresApi
import coil3.SingletonImageLoader
import com.vozreader.app.data.net.VozClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.UnknownHostException

/**
 * Lưu ảnh gốc (không nén lại, giữ GIF động) vào Pictures/Voz Reader.
 * Chạy trên scope riêng nên đóng trình xem ảnh giữa chừng vẫn lưu xong.
 */
class ImageSaver(context: Context) {
    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _saving = MutableStateFlow<Set<String>>(emptySet())
    /** URL các ảnh đang lưu dở. */
    val saving: StateFlow<Set<String>> = _saving.asStateFlow()

    fun save(url: String) {
        if (url in _saving.value) return
        _saving.update { it + url }
        scope.launch {
            val message = try {
                withContext(Dispatchers.IO) { saveToGallery(url) }
                "Đã lưu ảnh vào $FOLDER"
            } catch (e: CancellationException) {
                throw e
            } catch (_: UnknownHostException) {
                "Không lưu được ảnh: không có kết nối mạng"
            } catch (e: Exception) {
                "Không lưu được ảnh: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                _saving.update { it - url }
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveToGallery(url: String) {
        val temp = File.createTempFile("save", null, context.cacheDir)
        try {
            if (!copyFromCache(url, temp)) download(url, temp)
            // Đọc loại ảnh từ nội dung: URL proxy của voz không có đuôi file, và trang lỗi HTML sẽ bị loại ở đây.
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.path, options)
            val mime = options.outMimeType ?: throw IOException("nội dung tải về không phải ảnh")
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: mime.substringAfter('/')
            val name = "voz_${System.currentTimeMillis()}.$extension"
            if (Build.VERSION.SDK_INT >= 29) insertToMediaStore(temp, name, mime) else copyToPictures(temp, name, mime)
        } finally {
            temp.delete()
        }
    }

    /** Ảnh đang xem thường đã nằm trong bộ nhớ đệm của Coil, khỏi tải lại. */
    private fun copyFromCache(url: String, target: File): Boolean {
        val snapshot = SingletonImageLoader.get(context).diskCache?.openSnapshot(url) ?: return false
        snapshot.use { it.data.toFile().copyTo(target, overwrite = true) }
        return true
    }

    private fun download(url: String, target: File) {
        VozClient.http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("máy chủ trả về lỗi ${resp.code}")
            resp.body.byteStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        }
    }

    @RequiresApi(29)
    private fun insertToMediaStore(source: File, name: String, mime: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("không tạo được file")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("không ghi được file")
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            // Ghi xong mới cho ứng dụng ảnh nhìn thấy.
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Android 8–9: ghi thẳng ra bộ nhớ ngoài (cần quyền WRITE_EXTERNAL_STORAGE). */
    @Suppress("DEPRECATION")
    private fun copyToPictures(source: File, name: String, mime: String) {
        val dir = File(Environment.getExternalStorageDirectory(), FOLDER)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("không tạo được thư mục")
        val target = File(dir, name)
        try {
            source.copyTo(target)
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(mime), null)
    }

    private companion object {
        const val FOLDER = "Pictures/Voz Reader"
    }
}
