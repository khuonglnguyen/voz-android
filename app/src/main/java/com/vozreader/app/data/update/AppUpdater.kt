package com.vozreader.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.vozreader.app.BuildConfig
import com.vozreader.app.data.net.VozClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Thông tin bản mới, đọc từ update.json đính kèm bản phát hành mới nhất trên GitHub. */
@Immutable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    /** Chỉ dùng khi người dùng tự bấm kiểm tra. */
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    /** progress trong khoảng 0..1, hoặc -1 khi không biết dung lượng. */
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val info: UpdateInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Tự cập nhật ngoài Play Store: tải update.json từ GitHub Releases, so versionCode,
 * tải APK về cache rồi mở trình cài đặt của hệ thống.
 * APK mới phải được ký cùng khoá với bản đang cài, nếu không Android sẽ từ chối cài.
 */
class AppUpdater(context: Context) {
    private val context = context.applicationContext
    private val prefs = context.getSharedPreferences("updater", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    // Không đi qua cache HTTP của app để khỏi nhét APK vào đó.
    private val http: OkHttpClient by lazy {
        VozClient.http.newBuilder()
            .cache(null)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val updatesDir get() = File(context.cacheDir, "updates")

    /** manual = false: kiểm tra ngầm lúc mở app, lỗi hoặc bản đã bỏ qua thì im lặng. */
    fun check(manual: Boolean) {
        if (job?.isActive == true) return
        job = scope.launch {
            if (manual) _state.value = UpdateState.Checking
            try {
                val info = withContext(Dispatchers.IO) { fetchInfo() }
                _state.value = when {
                    info.versionCode <= BuildConfig.VERSION_CODE ->
                        if (manual) UpdateState.UpToDate else UpdateState.Idle
                    !manual && info.versionCode == prefs.getInt(KEY_SKIPPED, -1) -> UpdateState.Idle
                    else -> UpdateState.Available(info)
                }
                if (info.versionCode <= BuildConfig.VERSION_CODE) clearDownloads()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = if (manual) {
                    UpdateState.Failed("Không kiểm tra được bản cập nhật.\n${e.message ?: e.javaClass.simpleName}")
                } else {
                    UpdateState.Idle
                }
            }
        }
    }

    fun download(info: UpdateInfo) {
        job?.cancel()
        job = scope.launch {
            _state.value = UpdateState.Downloading(info, 0f)
            try {
                val file = withContext(Dispatchers.IO) { downloadApk(info) }
                _state.value = UpdateState.ReadyToInstall(info, file)
                install(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UpdateState.Failed("Tải bản cập nhật thất bại.\n${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /** Mở trình cài đặt; nếu chưa được phép cài từ nguồn này thì mở màn hình cấp quyền trước. */
    fun install(file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Không nhắc lại bản này khi kiểm tra ngầm (tự bấm kiểm tra vẫn thấy). */
    fun skip(info: UpdateInfo) {
        prefs.edit().putInt(KEY_SKIPPED, info.versionCode).apply()
        dismiss()
    }

    /** Đóng hộp thoại; nếu đang tải thì huỷ. */
    fun dismiss() {
        if (_state.value is UpdateState.Downloading) job?.cancel()
        _state.value = UpdateState.Idle
    }

    private fun fetchInfo(): UpdateInfo {
        val request = Request.Builder().url(BuildConfig.UPDATE_URL).build()
        val body = http.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Máy chủ trả về lỗi ${resp.code}")
            resp.body.string()
        }
        val json = JSONObject(body)
        return UpdateInfo(
            versionCode = json.getInt("versionCode"),
            versionName = json.getString("versionName"),
            apkUrl = json.getString("url"),
            notes = json.optString("notes").trim(),
        )
    }

    private suspend fun downloadApk(info: UpdateInfo): File {
        clearDownloads()
        val dir = updatesDir.apply { mkdirs() }
        val part = File(dir, "VozReader-${info.versionName}.apk.part")
        val target = File(dir, "VozReader-${info.versionName}.apk")

        val request = Request.Builder().url(info.apkUrl).build()
        http.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Máy chủ trả về lỗi ${resp.code}")
            val total = resp.body.contentLength()
            var read = 0L
            var lastPercent = -1
            resp.body.byteStream().use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        kotlin.coroutines.coroutineContext.ensureActive()
                        output.write(buffer, 0, n)
                        read += n
                        if (total > 0) {
                            val percent = (read * 100 / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                _state.value = UpdateState.Downloading(info, percent / 100f)
                            }
                        } else if (lastPercent == -1) {
                            lastPercent = 0
                            _state.value = UpdateState.Downloading(info, -1f)
                        }
                    }
                }
            }
            if (total > 0 && read != total) throw IOException("Tải chưa hết file ($read/$total byte)")
        }

        // Kiểm tra sơ bộ đúng là APK của app này trước khi đưa cho trình cài đặt.
        val archive = context.packageManager.getPackageArchiveInfo(part.path, 0)
        if (archive == null || archive.packageName != context.packageName) {
            part.delete()
            throw IOException("File tải về không phải bản cài của Voz Reader")
        }
        if (!part.renameTo(target)) throw IOException("Không lưu được file cài đặt")
        return target
    }

    private fun clearDownloads() {
        updatesDir.listFiles()?.forEach { it.delete() }
    }

    private companion object {
        const val KEY_SKIPPED = "skipped_version_code"
    }
}
