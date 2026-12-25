package com.vozreader.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.vozreader.app.data.model.ContentBlock
import com.vozreader.app.data.net.VOZ_BASE
import com.vozreader.app.ui.LocalNavigator
import com.vozreader.app.ui.theme.LocalDataSaver
import com.vozreader.app.ui.theme.LocalReadingStyle
import com.vozreader.app.ui.theme.inset

/** Bo góc của ảnh, quote, code... trong bài viết. */
private val BlockShape = RoundedCornerShape(12.dp)

/**
 * Bấm vào "X đã nói:" của một quote: nhận id bài gốc. Màn thread cung cấp để mở bài gốc trong
 * bottom sheet; không có thì mở thẳng bài gốc như một thread.
 */
val LocalQuoteHandler = staticCompositionLocalOf<((String) -> Unit)?> { null }

/**
 * Vẽ nội dung bài viết từ danh sách block.
 * [onImageClick] nhận URL ảnh được bấm (để mở trình xem ảnh của cả trang).
 */
@Composable
fun PostContent(
    blocks: List<ContentBlock>,
    onImageClick: (String) -> Unit,
    textScale: Float = 1f,
    depth: Int = 0,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block -> ContentBlockView(block, onImageClick, textScale, depth) }
    }
}

/** Vẽ một block. Màn thread gọi trực tiếp để mỗi block là một item của LazyColumn. */
@Composable
fun ContentBlockView(
    block: ContentBlock,
    onImageClick: (String) -> Unit,
    textScale: Float = 1f,
    depth: Int = 0,
) {
    when (block) {
        is ContentBlock.Text -> RichText(block, textScale)
        is ContentBlock.Image -> PostImage(block, onImageClick)
        is ContentBlock.Quote -> QuoteBlock(block, onImageClick, textScale, depth)
        is ContentBlock.Spoiler -> SpoilerBlock(block, onImageClick, textScale, depth)
        is ContentBlock.Code -> CodeBlock(block)
        is ContentBlock.Video -> VideoBlock(block)
        is ContentBlock.LinkCard -> LinkCardBlock(block)
    }
}

/** Loại block, dùng làm contentType để LazyColumn tái sử dụng item cùng loại. */
fun ContentBlock.contentType(): String = when (this) {
    is ContentBlock.Text -> "text"
    is ContentBlock.Image -> "image"
    is ContentBlock.Quote -> "quote"
    is ContentBlock.Spoiler -> "spoiler"
    is ContentBlock.Code -> "code"
    is ContentBlock.Video -> "video"
    is ContentBlock.LinkCard -> "link"
}

@Composable
private fun RichText(block: ContentBlock.Text, textScale: Float) {
    val fontSize = 15.sp * textScale
    val inline = remember(block) {
        block.inlineImages.mapValues { (_, url) ->
            InlineTextContent(
                Placeholder(1.6.em, 1.6.em, PlaceholderVerticalAlign.TextCenter),
            ) { alt ->
                AsyncImage(model = url, contentDescription = alt, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    val style = LocalReadingStyle.current
    // Parser không gắn màu cho link; tô ở đây để link theo màu của theme.
    val linkColor = MaterialTheme.colorScheme.primary
    val text = remember(block, linkColor) {
        if (!block.text.hasLinkAnnotations(0, block.text.length)) block.text
        else block.text.mapAnnotations { range ->
            val link = range.item as? LinkAnnotation.Url ?: return@mapAnnotations range
            val styles = TextLinkStyles(SpanStyle(color = linkColor))
            AnnotatedString.Range(LinkAnnotation.Url(link.url, styles), range.start, range.end, range.tag)
        }
    }
    Text(
        text = text,
        inlineContent = inline,
        fontSize = fontSize,
        lineHeight = fontSize * style.lineSpacing,
        fontFamily = style.fontFamily,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun PostImage(block: ContentBlock.Image, onImageClick: (String) -> Unit) {
    val navigator = LocalNavigator.current
    val w = block.width
    val h = block.height
    // Ảnh nhỏ (sticker, meme bé) giữ kích thước gốc, ảnh lớn kéo hết chiều ngang.
    val small = w != null && w < 220
    // Tỉ lệ ảnh: lấy từ HTML, hoặc từ lần tải trước (để cuộn lại không bị nhảy).
    var ratio by remember(block.url) {
        mutableStateOf(
            if (w != null && h != null && w > 0 && h > 0) w.toFloat() / h else ImageRatios[block.url],
        )
    }
    var loaded by remember(block.url) { mutableStateOf(false) }
    var failed by remember(block.url) { mutableStateOf(false) }
    // Tiết kiệm dữ liệu: chỉ lấy ảnh đã có trong cache, chưa có thì chờ người dùng chạm mới tải.
    // Ảnh nhỏ (sticker) vẫn tải luôn vì nhẹ.
    var allowNetwork by rememberSaveable(block.url) { mutableStateOf(false) }
    var needTap by remember(block.url) { mutableStateOf(false) }
    val cacheOnly = LocalDataSaver.current && !small && !allowNetwork
    val context = LocalPlatformContext.current
    val model: Any = remember(block.url, cacheOnly) {
        if (!cacheOnly) block.url
        else ImageRequest.Builder(context).data(block.url).networkCachePolicy(CachePolicy.DISABLED).build()
    }
    if (failed) {
        // Thường chỉ do rớt mạng nên chạm là tải lại; ảnh chết thật thì còn nút mở trình duyệt.
        val tint = MaterialTheme.colorScheme.onSurfaceVariant
        Row(
            Modifier.fillMaxWidth().height(60.dp).clip(BlockShape)
                .background(MaterialTheme.colorScheme.inset)
                // Đã chủ động chạm thì tải luôn, kể cả khi vừa chuyển sang chế độ tiết kiệm dữ liệu.
                .clickable { allowNetwork = true; failed = false }
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Refresh, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Không tải được ảnh – chạm để tải lại",
                fontSize = 13.sp,
                color = tint,
                modifier = Modifier.weight(1f),
            )
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { navigator.openExternal(block.url) }) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Mở trình duyệt", tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        return
    }
    val r = ratio
    val sizeModifier = when {
        small -> Modifier.width(w!!.dp).then(if (h != null) Modifier.height(h.dp) else Modifier)
        r != null -> Modifier.fillMaxWidth().aspectRatio(r.coerceIn(0.4f, 3f))
        else -> Modifier.fillMaxWidth().height(200.dp)
    }
    if (cacheOnly && needTap) {
        Column(
            sizeModifier
                .clip(BlockShape)
                .background(MaterialTheme.colorScheme.inset)
                .clickable { allowNetwork = true; needTap = false },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text("Chạm để tải ảnh", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = if (small) ContentScale.Fit else ContentScale.FillWidth,
        onSuccess = { s ->
            loaded = true
            if (ratio == null) {
                val img = s.result.image
                if (img.width > 0 && img.height > 0) {
                    val newRatio = img.width.toFloat() / img.height
                    ImageRatios[block.url] = newRatio
                    ratio = newRatio
                }
            }
        },
        onError = { if (cacheOnly) needTap = true else failed = true },
        modifier = sizeModifier
            .clip(BlockShape)
            .then(if (loaded) Modifier else Modifier.background(MaterialTheme.colorScheme.inset))
            .clickable {
                if (block.linkUrl != null && !block.linkUrl.contains("/attachments/") &&
                    !block.linkUrl.contains("proxy.php")
                ) navigator.openUrl(block.linkUrl) else onImageClick(block.url)
            },
    )
}

@Composable
private fun QuoteBlock(
    block: ContentBlock.Quote,
    onImageClick: (String) -> Unit,
    textScale: Float,
    depth: Int,
) {
    val navigator = LocalNavigator.current
    val quoteHandler = LocalQuoteHandler.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val long = remember(block) { block.estimatedSize() > 450 }
    val inner = remember(block, depth) {
        if (depth >= 2) block.blocks.filter { it !is ContentBlock.Quote } else block.blocks
    }
    // Đang thu gọn thì chỉ dựng phần đầu đủ lấp khung, không dựng (và tải ảnh) cả quote dài bị che.
    val preview = remember(inner) { inner.takeSize(COLLAPSED_QUOTE_SIZE) }
    val bg = MaterialTheme.colorScheme.inset
    val bar = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BlockShape)
            .drawBehind {
                drawRect(bg)
                drawRect(bar, size = Size(3.dp.toPx(), size.height))
            }
            .padding(start = 13.dp, top = 10.dp, end = 10.dp, bottom = 10.dp),
    ) {
        if (block.author != null) {
            Text(
                "${block.author} đã nói:",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(enabled = block.sourcePostId != null) {
                    val id = block.sourcePostId ?: return@clickable
                    if (quoteHandler != null) quoteHandler(id)
                    else navigator.openThread("$VOZ_BASE/goto/post?id=$id")
                },
            )
            Spacer(Modifier.height(4.dp))
        }
        Box(
            if (!long) Modifier
            else Modifier
                .animateContentSize()
                .then(if (!expanded) Modifier.heightIn(max = 220.dp).clipToBounds() else Modifier),
        ) {
            PostContent(
                blocks = if (long && !expanded) preview else inner,
                onImageClick = onImageClick,
                textScale = textScale * 0.95f,
                depth = depth + 1,
            )
            if (long && !expanded) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, bg))),
                )
            }
        }
        if (long) {
            Text(
                if (expanded) "Thu gọn" else "Xem thêm",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp).clickable { expanded = !expanded },
            )
        }
    }
}

@Composable
private fun SpoilerBlock(
    block: ContentBlock.Spoiler,
    onImageClick: (String) -> Unit,
    textScale: Float,
    depth: Int,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BlockShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, BlockShape),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Visibility, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(block.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) {
            PostContent(
                block.blocks,
                onImageClick,
                textScale,
                depth + 1,
                Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun CodeBlock(block: ContentBlock.Code) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BlockShape)
            .background(MaterialTheme.colorScheme.inset)
            .padding(10.dp),
    ) {
        if (block.title != null) {
            Text(block.title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
        }
        Text(
            block.code,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

@Composable
private fun VideoBlock(block: ContentBlock.Video) {
    val navigator = LocalNavigator.current
    if (block.thumbnailUrl != null && !LocalDataSaver.current) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(BlockShape)
                .background(Color.Black)
                .clickable { navigator.openExternal(block.url) },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = block.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
            PlayBadge(56.dp)
        }
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(BlockShape)
                .background(MaterialTheme.colorScheme.inset)
                .clickable { navigator.openExternal(block.url) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayBadge(36.dp)
            Spacer(Modifier.width(12.dp))
            Text("Xem video" + (block.provider?.let { " ($it)" } ?: ""), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PlayBadge(size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, "Phát", tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

@Composable
private fun LinkCardBlock(block: ContentBlock.LinkCard) {
    val navigator = LocalNavigator.current
    Box(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .clip(BlockShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, BlockShape)
            .clickable { navigator.openUrl(block.url) },
    ) {
        LinkPreviewBox(
            imageUrl = block.imageUrl,
            siteName = block.siteName,
            text = block.snippet,
            title = block.title ?: block.url,
        )
    }
}

/** Dư sức lấp khung quote thu gọn (220dp), kể cả cỡ chữ nhỏ nhất trên máy tính bảng. */
private const val COLLAPSED_QUOTE_SIZE = 2000

/** Các block đầu tiên cho tới khi đủ [limit] (theo [estimatedSize]); đoạn chữ cuối bị cắt bớt nếu quá dài. */
private fun List<ContentBlock>.takeSize(limit: Int): List<ContentBlock> {
    val out = ArrayList<ContentBlock>()
    var left = limit
    for (b in this) {
        if (left <= 0) break
        out += if (b is ContentBlock.Text && b.text.length > left) {
            ContentBlock.Text(b.text.subSequence(0, left), b.inlineImages)
        } else b
        left -= b.estimatedSize()
    }
    return out
}

private fun ContentBlock.estimatedSize(): Int = when (this) {
    is ContentBlock.Text -> text.length
    is ContentBlock.Image -> 300
    is ContentBlock.Quote -> blocks.sumOf { it.estimatedSize() }
    is ContentBlock.Spoiler -> 60
    is ContentBlock.Code -> code.length
    is ContentBlock.Video -> 300
    is ContentBlock.LinkCard -> 200
}
