package com.vozreader.app.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PageResult<T>(val items: List<T>, val page: Int, val totalPages: Int)

data class ListState<T>(
    val items: List<T> = emptyList(),
    val page: Int = 0,
    val totalPages: Int = 1,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: Throwable? = null,
) {
    val canLoadMore: Boolean get() = page < totalPages && error == null
    val isInitialLoading: Boolean get() = items.isEmpty() && (isLoading || isRefreshing)
}

/** Tải danh sách nhiều trang kiểu cuộn vô tận, có chống trùng lặp theo [key]. */
class PagedList<T>(
    private val scope: CoroutineScope,
    private val key: (T) -> Any,
    private val load: suspend (page: Int) -> PageResult<T>,
) {
    private val _state = MutableStateFlow(ListState<T>())
    val state: StateFlow<ListState<T>> = _state.asStateFlow()
    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        // Lần tải thêm vừa bị huỷ (nếu có) không tự tắt isLoading nữa, nên tắt ở đây.
        _state.update { it.copy(isRefreshing = true, isLoading = false, error = null) }
        job = scope.launch {
            fetch(1)
                .onSuccess { r ->
                    _state.value = ListState(r.items.distinctBy(key), r.page, r.totalPages)
                }
                .onFailure { e -> _state.update { it.copy(isRefreshing = false, error = e) } }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.isLoading || s.isRefreshing || !s.canLoadMore) return
        if (s.page == 0) { refresh(); return }
        _state.update { it.copy(isLoading = true, error = null) }
        job = scope.launch {
            fetch(s.page + 1)
                .onSuccess { r ->
                    _state.update { cur ->
                        val seen = cur.items.mapTo(HashSet()) { key(it) }
                        cur.copy(
                            items = cur.items + r.items.filter { seen.add(key(it)) },
                            page = maxOf(cur.page + 1, r.page),
                            totalPages = r.totalPages,
                            isLoading = false,
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(isLoading = false, error = e) } }
        }
    }

    /** Tải một trang; bị huỷ (do làm mới giữa chừng) thì huỷ luôn, không báo thành lỗi. */
    private suspend fun fetch(page: Int): Result<PageResult<T>> = try {
        Result.success(load(page))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Thử lại sau lỗi: lỗi ở trang đầu thì tải lại từ đầu. */
    fun retry() {
        if (_state.value.items.isEmpty()) refresh() else {
            _state.update { it.copy(error = null) }
            loadMore()
        }
    }

    fun ensureLoaded() {
        val s = _state.value
        if (s.page == 0 && !s.isRefreshing && s.error == null) refresh()
    }
}
