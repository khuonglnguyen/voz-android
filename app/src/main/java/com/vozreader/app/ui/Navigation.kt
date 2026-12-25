package com.vozreader.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vozreader.app.data.net.VozClient
import com.vozreader.app.ui.forum.ForumScreen
import com.vozreader.app.ui.images.ImageViewerScreen
import com.vozreader.app.ui.main.MainScreen
import com.vozreader.app.ui.search.SearchScreen
import com.vozreader.app.ui.thread.ReadAnchor
import com.vozreader.app.ui.thread.ThreadScreen
import com.vozreader.app.ui.verify.VerifyScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tập hợp hành động điều hướng, truyền xuống mọi màn hình qua CompositionLocal. */
class AppNavigator(private val nav: NavHostController, private val context: Context) {

    fun back() { nav.popBackStack() }

    fun openForum(url: String, title: String) =
        nav.navigate("forum?url=${Uri.encode(url)}&title=${Uri.encode(title)}")

    /**
     * [resumeAt]: cuộn tới chỗ đang đọc dở sau khi tải xong (mở từ mục Đã lưu).
     * [resume]: tự tìm chỗ đọc dở đã ghi (mở từ bảng tin, box, tìm kiếm); chưa đọc thì mở từ đầu.
     */
    fun openThread(
        url: String,
        page: Int? = null,
        resumeAt: ReadAnchor? = null,
        resume: Boolean = false,
    ) = nav.navigate(
        "thread?url=${Uri.encode(url)}&page=${page ?: -1}&resume=$resume" +
            (resumeAt?.let { "&anchor=${Uri.encode(it.key)}&offset=${it.offset}" } ?: ""),
    )

    fun openSearch() = nav.navigate("search")

    fun openImages(images: List<String>, start: Int) {
        Gallery.images = images
        Gallery.start = start
        nav.navigate("images")
    }

    fun openVerify(url: String) = nav.navigate("verify?url=${Uri.encode(url)}")

    /** Link voz mở trong app, link ngoài mở trình duyệt. */
    fun openUrl(raw: String) {
        val url = VozClient.absolute(raw)
        if (VozClient.isVozUrl(url)) {
            val path = Uri.parse(url).path.orEmpty()
            when {
                path.startsWith("/t/") || path.startsWith("/goto/") || path.startsWith("/p/") -> {
                    openThread(url); return
                }
                path.startsWith("/f/") || path.startsWith("/s/") -> {
                    openForum(url, ""); return
                }
            }
        }
        openExternal(url)
    }

    fun openExternal(url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
        }
    }

    fun share(title: String, url: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$url")
        }
        context.startActivity(Intent.createChooser(send, "Chia sẻ").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

val LocalNavigator = staticCompositionLocalOf<AppNavigator> { error("No navigator") }

/** Danh sách ảnh cho màn xem ảnh (không nhét được list dài vào route). */
object Gallery {
    var images: List<String> = emptyList()
    var start: Int = 0
}

/** Mỗi lần vượt Cloudflare thành công thì tăng lên, các màn đang lỗi sẽ tự tải lại. */
object VerificationBus {
    private val _passed = MutableStateFlow(0)
    val passed: StateFlow<Int> = _passed.asStateFlow()
    fun notifyPassed() { _passed.value++ }
}

/** Chuyển màn kiểu trượt ngang: màn trên trượt hết chiều rộng, màn dưới trôi theo một phần tư và tối nhẹ. */
private fun <T> navTween() = tween<T>(durationMillis = 300, easing = EmphasizedDecelerate)
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Vuốt back: tuyến tính để màn hình bám đúng ngón tay. */
private fun <T> dragTween() = tween<T>(durationMillis = 300, easing = LinearEasing)

/** Độ rõ của màn nằm dưới lúc bị che, để tách lớp với màn đang trượt. */
private const val UNDER_ALPHA = 0.5f

/** Hướng trượt theo mép bắt đầu vuốt: từ mép trái thì sang phải, từ mép phải thì sang trái. */
private fun dragDirection(edge: Int) = if (edge == BackEventCompat.EDGE_RIGHT) -1 else 1

@Composable
fun VozNavHost(pendingLink: String?, onLinkConsumed: () -> Unit) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val navigator = remember(nav) { AppNavigator(nav, context.applicationContext) }
    val uriHandler = remember(navigator) {
        object : UriHandler {
            override fun openUri(uri: String) = navigator.openUrl(uri)
        }
    }

    LaunchedEffect(pendingLink) {
        if (pendingLink != null) {
            navigator.openUrl(pendingLink)
            onLinkConsumed()
        }
    }

    CompositionLocalProvider(LocalNavigator provides navigator, LocalUriHandler provides uriHandler) {
        // Mặc định Navigation dùng hiệu ứng mờ dần 700ms, cảm giác rất ì.
        // predictivePop* chạy theo ngón tay khi vuốt back; pop* dùng cho nút Back và nút ← trên thanh tiêu đề.
        NavHost(
            navController = nav,
            startDestination = "main",
            enterTransition = { slideInHorizontally(navTween()) { it } },
            exitTransition = {
                slideOutHorizontally(navTween()) { -it / 4 } + fadeOut(navTween(), targetAlpha = UNDER_ALPHA)
            },
            popEnterTransition = {
                slideInHorizontally(navTween()) { -it / 4 } + fadeIn(navTween(), initialAlpha = UNDER_ALPHA)
            },
            popExitTransition = { slideOutHorizontally(navTween()) { it } },
            predictivePopEnterTransition = { edge ->
                slideInHorizontally(dragTween()) { -it / 4 * dragDirection(edge) } +
                    fadeIn(dragTween(), initialAlpha = UNDER_ALPHA)
            },
            predictivePopExitTransition = { edge ->
                slideOutHorizontally(dragTween()) { it * dragDirection(edge) }
            },
        ) {
            composable("main") { MainScreen() }
            composable(
                "forum?url={url}&title={title}",
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                ForumScreen(
                    url = entry.arguments?.getString("url").orEmpty(),
                    initialTitle = entry.arguments?.getString("title").orEmpty(),
                )
            }
            composable(
                "thread?url={url}&page={page}&resume={resume}&anchor={anchor}&offset={offset}",
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType },
                    navArgument("page") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("resume") { type = NavType.BoolType; defaultValue = false },
                    navArgument("anchor") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("offset") { type = NavType.IntType; defaultValue = 0 },
                ),
            ) { entry ->
                val args = entry.arguments
                val page = args?.getInt("page") ?: -1
                ThreadScreen(
                    url = args?.getString("url").orEmpty(),
                    initialPage = page.takeIf { it > 0 },
                    resumeAt = args?.getString("anchor")?.let { ReadAnchor(it, args.getInt("offset")) },
                    resume = args?.getBoolean("resume") ?: false,
                )
            }
            composable("search") { SearchScreen() }
            composable("images") { ImageViewerScreen(Gallery.images, Gallery.start) }
            composable(
                "verify?url={url}",
                arguments = listOf(navArgument("url") { type = NavType.StringType }),
            ) { entry ->
                VerifyScreen(entry.arguments?.getString("url").orEmpty())
            }
        }
    }
}
