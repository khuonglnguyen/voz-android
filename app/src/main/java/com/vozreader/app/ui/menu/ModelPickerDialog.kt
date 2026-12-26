package com.vozreader.app.ui.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.vozreader.app.VozApp
import com.vozreader.app.data.ai.AiConfig
import com.vozreader.app.data.ai.isFreeModel
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.blurDialogProperties
import kotlinx.coroutines.CancellationException

/** Nhiều hơn chừng này model thì hiện ô lọc (OpenRouter có vài trăm). */
private const val FILTER_FROM = 10

/** Chọn model trong danh sách lấy từ nhà cung cấp. [config]: đang sửa dở, có thể chưa lưu. */
@Composable
fun ModelPickerDialog(config: AiConfig, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val provider = config.provider
    var models by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(attempt) {
        error = null
        try {
            // Model mặc định luôn đứng đầu, kể cả khi danh sách không có nó.
            models = (listOf(provider.defaultModel) + VozApp.instance.aiClient.models(config)).distinct()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(),
        title = { Text("Model của ${provider.label}") },
        text = {
            val all = models
            val failed = error
            when {
                failed != null -> ErrorView(failed, onRetry = { attempt++ }, compact = true)
                all == null -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
                else -> Column {
                    if (all.size > FILTER_FROM) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Lọc trong ${all.size} model") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        )
                    }
                    val shown = remember(all, query) { all.filter { it.contains(query.trim(), ignoreCase = true) } }
                    val current = config.model.trim().ifEmpty { provider.defaultModel }
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(shown, key = { it }) { id ->
                            ModelRow(
                                id = id,
                                note = when {
                                    id == provider.defaultModel -> "Mặc định"
                                    id.isFreeModel -> "Miễn phí"
                                    else -> null
                                },
                                selected = id == current,
                                onClick = { onPick(id) },
                            )
                        }
                    }
                    if (shown.isEmpty()) Text("Không có model nào khớp")
                }
            }
        },
        confirmButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Đóng") } },
    )
}

@Composable
private fun ModelRow(id: String, note: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(id, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
