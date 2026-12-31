package com.vozreader.app.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vozreader.app.VozApp
import com.vozreader.app.data.ai.AiProvider
import com.vozreader.app.data.ai.SummaryLevel
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.blurDialogProperties

/**
 * Chọn bản miễn phí hoặc nhà cung cấp AI, nhập key và model, chọn mức độ tóm tắt.
 * Key của từng bên được giữ riêng nên đổi qua lại không phải nhập lại.
 */
@Composable
fun AiSettingsDialog(onDismiss: () -> Unit, onSaved: () -> Unit = {}) {
    val settings = VozApp.instance.aiSettings
    val navigator = LocalNavigator.current
    // Không dùng rememberSaveable: key đang gõ không nên nằm trong trạng thái do hệ thống giữ.
    var draft by remember { mutableStateOf(settings.value) }
    var showKey by remember { mutableStateOf(false) }
    var pickModel by remember { mutableStateOf(false) }
    val provider = draft.provider
    val keyUrl = provider.keyUrl

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(dismissOnClickOutside = false),
        title = { Text("Tóm tắt bằng AI") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Choices(AiProvider.entries, provider, { it.label }) { draft = draft.copy(provider = it) }
                Text(provider.note, Modifier.padding(top = 4.dp))
                if (keyUrl != null) {
                    OutlinedTextField(
                        value = draft.keys[provider].orEmpty(),
                        onValueChange = { draft = draft.copy(keys = draft.keys + (provider to it)) },
                        label = { Text("API key") },
                        supportingText = { Text("Để trống thì dùng bản miễn phí") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    if (showKey) "Ẩn key" else "Hiện key",
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { navigator.openExternal(keyUrl) }) {
                        Text("Lấy key ${provider.label}")
                    }
                    OutlinedTextField(
                        value = draft.models[provider].orEmpty(),
                        onValueChange = { draft = draft.copy(models = draft.models + (provider to it)) },
                        label = { Text("Model") },
                        placeholder = { Text(provider.defaultModel) },
                        supportingText = { Text("Để trống thì dùng ${provider.defaultModel}") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { pickModel = true }) {
                                Icon(Icons.Filled.ArrowDropDown, "Chọn model")
                            }
                        },
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    "Mức độ tóm tắt",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Choices(SummaryLevel.entries, draft.level, { it.label }) { draft = draft.copy(level = it) }
                Text(draft.level.description, Modifier.padding(top = 4.dp))
                Text(
                    "Khi bạn bấm tóm tắt, nội dung bài viết (không kèm tên người viết) được gửi thẳng tới " +
                        if (keyUrl != null) "${provider.label}. Key chỉ lưu trên máy này." else "một trong các bên kể trên.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    settings.save(draft)
                    onDismiss()
                    onSaved()
                },
            ) { Text("Lưu") }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Huỷ") } },
    )

    if (pickModel) {
        ModelPickerDialog(
            config = draft,
            onPick = {
                draft = draft.copy(models = draft.models + (provider to it))
                pickModel = false
            },
            onDismiss = { pickModel = false },
        )
    }
}

/** Các chip chọn một, tự xuống dòng khi hết chỗ. */
@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}
