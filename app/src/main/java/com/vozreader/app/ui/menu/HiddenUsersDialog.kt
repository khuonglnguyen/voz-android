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

/** Danh sách người dùng đang bị ẩn bài, để bỏ ẩn mà không phải tìm lại bài của họ. */
@Composable
fun HiddenUsersDialog(names: List<String>, onUnhide: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = blurDialogProperties(),
        title = { Text("Người dùng đã ẩn") },
        text = {
            if (names.isEmpty()) {
                Text(
                    "Chưa ẩn ai. Nhấn giữ một bài viết rồi chọn \"Ẩn bài của…\" để ẩn. " +
                        "Thread họ lập cũng không hiện ở bảng tin và box.",
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(names, key = { it }) { name ->
                        Row(Modifier.fillMaxWidth().animateItem(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(shapes = ButtonDefaults.shapes(), onClick = { onUnhide(name) }) { Text("Bỏ ẩn") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Đóng") } },
    )
}
