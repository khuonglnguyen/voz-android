package com.vozreader.app.ui.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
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
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.components.Avatar
import com.vozreader.app.ui.components.ErrorView
import com.vozreader.app.ui.components.LocalQuoteHandler
import com.vozreader.app.ui.components.PostContent
import com.vozreader.app.ui.components.SheetBlur
import com.vozreader.app.ui.theme.LocalReadingStyle
import com.vozreader.app.ui.theme.card

/**
 * Bài gốc của một quote, hiện trong bottom sheet để đọc xong vuốt xuống là về đúng chỗ đang đọc.
 * Quote lồng bên trong bấm vào thì thay nội dung sheet bằng bài gốc của quote đó.
 */
@Composable
fun QuoteSheet(
    state: QuoteState,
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
        // Cùng màu với card bài viết để quote, code bên trong nổi lên như trong thread.
        containerColor = MaterialTheme.colorScheme.card,
    ) {
        SheetBlur(sheetState)
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            when (state) {
                is QuoteState.Loading -> Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) { LoadingIndicator() }

                is QuoteState.Failed -> ErrorView(
                    state.error,
                    onRetry = { onOpenQuote(state.postId) },
                    compact = true,
                )

                is QuoteState.Loaded -> {
                    val post = state.post
                    val images = remember(post) { collectImages(post.blocks) }
                    Row(
                        Modifier.padding(horizontal = margin, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(post.authorAvatar, post.authorName, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                post.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(post.number, post.time).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(
                        Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    CompositionLocalProvider(LocalQuoteHandler provides onOpenQuote) {
                        PostContent(
                            blocks = post.blocks,
                            onImageClick = { url ->
                                navigator.openImages(images.ifEmpty { listOf(url) }, images.indexOf(url).coerceAtLeast(0))
                            },
                            textScale = textScale,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = margin),
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Đóng") }
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { onGoToPost(state.postId) }) { Text("Đi tới bài này") }
            }
        }
    }
}
