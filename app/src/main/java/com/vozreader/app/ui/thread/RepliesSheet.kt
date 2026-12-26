package com.vozreader.app.ui.thread

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.model.Post
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.LocalQuoteHandler
import com.vozreader.app.ui.components.PostContent
import com.vozreader.app.ui.components.SheetBlur
import com.vozreader.app.ui.theme.LocalReadingStyle
import com.vozreader.app.ui.theme.card

/**
 * Các bài trích dẫn [post], gom từ những trang đang hiện ([pages] trang). Trang chưa tải thì chưa biết
 * có ai trả lời không, nên ghi rõ phạm vi cho người đọc.
 */
@Composable
fun RepliesSheet(
    post: Post,
    replies: List<Post>,
    pages: Int,
    textScale: Float,
    onOpenQuote: (String) -> Unit,
    onGoToPost: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val margin = LocalReadingStyle.current.margin
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.card,
    ) {
        SheetBlur(sheetState)
        Column(Modifier.padding(horizontal = margin).padding(bottom = 8.dp)) {
            Text(
                "${replies.size} trả lời cho ${post.authorName}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(post.number, if (pages > 1) "trong $pages trang đang hiện" else "trong trang này")
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CompositionLocalProvider(LocalQuoteHandler provides onOpenQuote) {
            LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 8.dp)) {
                itemsIndexed(replies, key = { _, r -> r.id }) { i, reply ->
                    // Đang xem trả lời của chính bài này thì khỏi lặp lại đoạn trích nó.
                    val blocks = remember(reply, post.id) {
                        reply.blocks
                            .filterNot { it is ContentBlock.Quote && it.sourcePostId == post.id }
                            .ifEmpty { reply.blocks }
                    }
                    val images = remember(blocks) { collectImages(blocks) }
                    Column(Modifier.fillMaxWidth()) {
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SheetAuthor(reply, Modifier.padding(start = margin, end = margin, top = 12.dp, bottom = 8.dp))
                        PostContent(
                            blocks = blocks,
                            onImageClick = { url ->
                                navigator.openImages(images.ifEmpty { listOf(url) }, images.indexOf(url).coerceAtLeast(0))
                            },
                            textScale = textScale,
                            modifier = Modifier.padding(horizontal = margin),
                        )
                        TextButton(
                            shapes = ButtonDefaults.shapes(),
                            onClick = { onGoToPost(reply.id) },
                            modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp),
                        ) { Text("Đi tới bài này") }
                    }
                }
            }
        }
    }
}
