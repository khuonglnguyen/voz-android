package com.vozreader.app.ui.menu

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.ui.components.blurDialogProperties

/**
 * Danh sách người hoặc box đang ẩn / theo dõi, để bỏ ra mà không phải tìm lại trên bảng tin.
 * [names]: khoá -> tên hiện ra. [emptyText]: cách thêm, khi chưa có gì.
 */
@Composable
fun NamesDialog(
    title: String,
    names: List<Pair<String, String>>,
    emptyText: String,
    removeLabel: String,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(),
        title = { Text(title) },
        text = {
            if (names.isEmpty()) {
                Text(emptyText)
            } else {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(names, key = { it.first }) { (id, name) ->
                        Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(shapes = ButtonDefaults.shapes(), onClick = { onRemove(id) }) { Text(removeLabel) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Đóng") } },
    )
}
