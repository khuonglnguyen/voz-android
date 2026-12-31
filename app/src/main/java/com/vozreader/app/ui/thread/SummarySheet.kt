package com.vozreader.app.ui.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.SheetBlur
import com.vozreader.app.ui.theme.LocalReadingStyle
import com.vozreader.app.ui.theme.card

/**
 * Bản tóm tắt thread bằng AI. [free]: đang dùng bản miễn phí, không phải key của người dùng.
 * Đóng sheet trong lúc đang chạy thì vẫn chạy tiếp, mở lại là thấy.
 */
@Composable
fun SummarySheet(
    state: SummaryState,
    free: Boolean,
    textScale: Float,
    onRetry: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val margin = LocalReadingStyle.current.margin
    val sheetState = rememberModalBottomSheetState()
    val copy = rememberCopier()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.card,
    ) {
        SheetBlur(sheetState)
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Text(
                "Tóm tắt bằng AI",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = margin),
            )
            when (state) {
                is SummaryState.Loading -> Column(
                    Modifier.fillMaxWidth().heightIn(min = 180.dp).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    LoadingIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text(state.step, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Bản miễn phí chạy ngay không qua màn cài đặt, nên phải nói ở đây.
                    if (free) {
                        Text(
                            "Đang dùng bản miễn phí, có lúc chậm. Hết lượt ở model này thì tự sang model khác. Nội dung thread " +
                                "(không kèm tên người viết) có thể bị lưu lại để cải thiện AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = margin).padding(top = 8.dp),
                        )
                    }
                }

                is SummaryState.Failed -> ErrorView(state.error, onRetry = onRetry, compact = true) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = onSettings) { Text("Cài đặt AI") }
                }

                is SummaryState.Loaded -> {
                    val text = remember(state.text) { formatSummary(state.text) }
                    val size = 15.sp * textScale
                    Text(
                        "${state.scope()} · ${state.provider} · ${state.model}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = margin).padding(bottom = 12.dp),
                    )
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = margin),
                    ) {
                        SelectionContainer {
                            Text(text, fontSize = size, lineHeight = size * LocalReadingStyle.current.lineSpacing)
                        }
                        Text(
                            "AI có thể hiểu sai hoặc bỏ sót, nên đọc lại bài gốc khi cần chắc chắn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(shapes = ButtonDefaults.shapes(), onClick = onSettings) { Text("Cài đặt AI") }
                        TextButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text("Tóm tắt lại") }
                        TextButton(shapes = ButtonDefaults.shapes(), onClick = { copy(text.text) }) { Text("Sao chép") }
                    }
                }
            }
        }
    }
}

/** Bản tóm tắt dựa trên những bài nào, vì thread dài chỉ gửi trang đầu và các trang cuối. */
private fun SummaryState.Loaded.scope(): String {
    if (totalPages <= 1) return "$postCount bài"
    if (pages.size == totalPages) return "$postCount bài trong $totalPages trang"
    return "$postCount bài ở trang ${pageRanges(pages)} / $totalPages"
}

/** [1, 7, 8, 9] -> "1, 7–9". */
internal fun pageRanges(pages: List<Int>): String {
    val ranges = mutableListOf<IntRange>()
    for (p in pages.sorted()) {
        val last = ranges.lastOrNull()
        if (last != null && p == last.last + 1) ranges[ranges.lastIndex] = last.first..p else ranges += p..p
    }
    return ranges.joinToString(", ") { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" }
}

private val BOLD = Regex("""\*\*(.+?)\*\*""")
private val HEADING = Regex("""^#{1,6}\s+""")
private val BULLET = Regex("""^(\s*)[-*]\s+""")

/** Vẽ phần Markdown mà AI hay dùng: tiêu đề, gạch đầu dòng, chữ đậm. */
internal fun formatSummary(markdown: String): AnnotatedString = buildAnnotatedString {
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    markdown.trim().lines().forEachIndexed { i, line ->
        if (i > 0) append('\n')
        if (HEADING.containsMatchIn(line)) {
            withStyle(bold) { append(line.replace(HEADING, "").replace("**", "").trim()) }
            return@forEachIndexed
        }
        val item = line.replace(BULLET, "$1• ")
        var from = 0
        for (m in BOLD.findAll(item)) {
            append(item, from, m.range.first)
            withStyle(bold) { append(m.groupValues[1]) }
            from = m.range.last + 1
        }
        append(item, from, item.length)
    }
}
