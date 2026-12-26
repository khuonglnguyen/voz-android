package com.vozreader.app.ui.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.ui.components.blurDialogProperties

/** Thêm và bỏ các từ khoá chặn thread theo tiêu đề. */
@Composable
fun BlockedWordsDialog(
    words: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        if (text.isBlank()) return
        onAdd(text)
        text = ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(),
        title = { Text("Từ khoá đã chặn") },
        text = {
            Column {
                Text("Thread có từ này trong tiêu đề sẽ không hiện ở bảng tin và box. Khớp nguyên từ, phân biệt dấu.")
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Thêm từ khoá") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = ::add, enabled = text.isNotBlank()) {
                            Icon(Icons.Filled.Add, "Thêm")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(words, key = { it }) { word ->
                        Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                word,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(shapes = ButtonDefaults.shapes(), onClick = { onRemove(word) }) { Text("Bỏ chặn") }
                        }
                    }
                }
            }
        },
        // Gõ dở mà bấm Xong thì vẫn thêm, khỏi mất chữ vừa gõ.
        confirmButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { add(); onDismiss() }) { Text("Xong") }
        },
    )
}
