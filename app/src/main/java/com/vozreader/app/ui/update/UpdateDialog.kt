package com.vozreader.app.ui.update

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vozreader.app.BuildConfig
import com.vozreader.app.VozApp
import com.vozreader.app.data.update.UpdateState
import com.vozreader.app.ui.components.blurDialogProperties

/** Hộp thoại cập nhật, đặt ở gốc giao diện để hiện trên mọi màn hình. */
@Composable
fun UpdateDialog() {
    val updater = VozApp.instance.updater
    val state by updater.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    when (val s = state) {
        UpdateState.Idle, UpdateState.Checking -> Unit

        UpdateState.UpToDate -> LaunchedEffect(s) {
            Toast.makeText(context, "Bạn đang dùng bản mới nhất (${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
            updater.dismiss()
        }

        is UpdateState.Available -> AlertDialog(
            onDismissRequest = updater::dismiss,
            properties = blurDialogProperties(),
            title = { Text("Có bản mới ${s.info.versionName}") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "Bạn đang dùng bản ${BuildConfig.VERSION_NAME}.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (s.info.notes.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(s.info.notes)
                    }
                }
            },
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { updater.download(s.info) }) { Text("Cập nhật") }
            },
            dismissButton = {
                Row {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { updater.skip(s.info) }) { Text("Bỏ qua bản này") }
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = updater::dismiss) { Text("Để sau") }
                }
            },
        )

        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            properties = blurDialogProperties(dismissOnClickOutside = false),
            title = { Text("Đang tải bản ${s.info.versionName}") },
            text = {
                Column {
                    if (s.progress < 0f) {
                        LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        LinearWavyProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("${(s.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = updater::dismiss) { Text("Huỷ") }
            },
        )

        is UpdateState.ReadyToInstall -> AlertDialog(
            onDismissRequest = updater::dismiss,
            properties = blurDialogProperties(),
            title = { Text("Đã tải xong bản ${s.info.versionName}") },
            text = {
                Text(
                    "Bấm Cài đặt để cập nhật. Nếu Android hỏi, hãy cho phép Voz Reader " +
                        "cài ứng dụng rồi quay lại bấm Cài đặt lần nữa.",
                )
            },
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { updater.install(s.file) }) { Text("Cài đặt") }
            },
            dismissButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = updater::dismiss) { Text("Để sau") }
            },
        )

        is UpdateState.Failed -> AlertDialog(
            onDismissRequest = updater::dismiss,
            properties = blurDialogProperties(),
            title = { Text("Cập nhật") },
            text = { Text(s.message) },
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = updater::dismiss) { Text("Đóng") }
            },
        )
    }
}
