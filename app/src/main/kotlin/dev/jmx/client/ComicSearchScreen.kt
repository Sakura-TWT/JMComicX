package dev.jmx.client

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.github.houbb.opencc4j.util.ZhConverterUtil
import dev.jmx.client.core.api.AlbumDetail
import dev.jmx.client.effect.rememberBarBackdrop
import dev.jmx.client.effect.glass.JmxGlassSearchOverlayDefaults
import dev.jmx.client.core.api.SearchQueryComposer
import dev.jmx.client.core.protocol.JmxMagicConstants
import dev.jmx.client.core.runtime.publicRead
import dev.jmx.client.core.result.JmxResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.icon.extended.Sort
import dev.jmx.client.effect.glass.JmxGlassTopBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.menu.WindowIconDropdownMenu
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.window.WindowDialog

private val SEARCH_FILTER_SAVER = listSaver<SearchTagFilter, String>(
    save = { listOf(it.includeTags.size.toString()) + it.includeTags + it.excludeTags },
    restore = { saved ->
        saved.firstOrNull()?.toIntOrNull()?.takeIf { it in 0 until saved.size }?.let { count ->
            SearchTagFilter(saved.drop(1).take(count), saved.drop(count + 1))
        } ?: SearchTagFilter()
    },
)

@Composable
internal fun ComicSearchOverlayContent(
    queryState: TextFieldState,
    gridState: LazyGridState,
    homeRepository: HomeRepository,
    manageSystemBar: Boolean = true,
    liftedAlbumId: String?,
    onAlbumSelected: (HomeAlbum, Rect?) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(homeRepository) { ComicSearchRepository(homeRepository) }
    val historyStore = remember(context) { SearchHistoryStore(context) }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val requestEpoch = remember(repository) { SearchRequestEpoch() }
    DisposableEffect(requestEpoch) { onDispose { requestEpoch.advance() } }
    val submission = remember(requestEpoch) { SearchSubmissionState(requestEpoch) }
    var history by remember(historyStore) { mutableStateOf(historyStore.load()) }
    var deletingHistory by rememberSaveable { mutableStateOf(false) }
    var confirmClearHistory by rememberSaveable { mutableStateOf(false) }
    var searchOrder by rememberSaveable { mutableStateOf(ComicSearchOrder.LATEST) }
    // OS4 玻璃排序菜单：anchor 贯穿控制行按钮与内容层根部的弹窗宿主。
    val sortMenuAnchor = rememberGlassPopupAnchor()
    var sortMenuShow by remember { mutableStateOf(false) }
    var tagFilter by rememberSaveable(stateSaver = SEARCH_FILTER_SAVER) { mutableStateOf(SearchTagFilter()) }
    var showTagFilter by remember { mutableStateOf(false) }
    val tagStore = remember(context) { SearchTagStore(context) }
    var userTags by remember(tagStore) { mutableStateOf(tagStore.load()) }
    val coroutineScope = rememberCoroutineScope()
    val activity = context.findActivity()

    // The activity owns theme/system-bar appearance. Search owns only its input mode.
    // A decor-level scrim cannot participate in Compose transition coordinates and created seams.
    DisposableEffect(activity, manageSystemBar) {
        val window = activity?.window
        if (!manageSystemBar || window == null) return@DisposableEffect onDispose {}
        val previousSoftInputMode = window.attributes.softInputMode
        @Suppress("DEPRECATION") // Required for IME insets on supported older Android releases.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose { window.setSoftInputMode(previousSoftInputMode) }
    }

    val query = queryState.text.toString()
    val trimmedQuery = query.trim()
    // 空白查询且未开标签过滤时展示历史面板；其余情况（有词、或仅标签过滤）都走结果流。
    val historyMode = trimmedQuery.isEmpty() && !tagFilter.enabled

    // 输入即搜（对齐 VNDB 的 GlassSearchOverlay 交互）：查询/排序/过滤变化后防抖提交，
    // 进行中的旧请求由 epoch 机制作废。覆盖层刚展开（含详情页注入的预填查询）立即搜索，不等防抖。
    var firstSearchArmed by remember { mutableStateOf(true) }
    // remember 不跨现场恢复：首轮搜索不重置滚动——首次打开时列表本就在顶部，
    // 恢复现场后的重载则必须保住 rememberLazyGridState 还原出的滚动位置。
    var skipFirstScrollReset by remember { mutableStateOf(true) }
    LaunchedEffect(trimmedQuery, searchOrder, tagFilter, submission) {
        val immediate = firstSearchArmed && (trimmedQuery.isNotEmpty() || tagFilter.enabled)
        firstSearchArmed = false
        if (trimmedQuery.isEmpty() && !tagFilter.enabled) {
            submission.reset()
            return@LaunchedEffect
        }
        if (!immediate) delay(SEARCH_DEBOUNCE_MILLIS)
        if (!skipFirstScrollReset) gridState.requestScrollToItem(0)
        skipFirstScrollReset = false
        submission.begin(trimmedQuery, searchOrder, tagFilter)
    }

    // 输入变化即退出历史编辑态（对齐旧版输入框行为）。
    LaunchedEffect(query) {
        if (deletingHistory) deletingHistory = false
    }

    fun openAlbum(album: HomeAlbum, sourceBounds: Rect?) {
        // 打开结果时才把产生这批结果的关键词计入历史：输入即搜会产生大量中间态查询，
        // 只有用户真正点进去的那次才算一次"搜索"。纯标签过滤（无关键词）不入历史。
        val resultQuery = (submission.state as? ComicSearchUiState.Content)?.query?.trim().orEmpty()
        if (resultQuery.isNotEmpty()) {
            history = historyStore.record(history, resultQuery)
        }
        deletingHistory = false
        onAlbumSelected(album, sourceBounds)
    }

    val pendingRequest = submission.request
    LaunchedEffect(pendingRequest, repository) {
        val request = pendingRequest ?: return@LaunchedEffect
        submission.execute(request, repository::search)?.let { openAlbum(it, null) }
    }

    fun loadMore() {
        val content = submission.state as? ComicSearchUiState.Content ?: return
        if (!requestEpoch.accepts(content.generation) || content.isLoadingMore || content.endReached) return
        if (content.nextPage > MAX_SEARCH_PAGES) {
            submission.state = content.copy(endReached = true, browseLimited = true)
            return
        }
        val task = coroutineScope.launch(start = CoroutineStart.LAZY) {
            val result = repository.search(
                query = content.query,
                page = content.nextPage,
                order = content.order,
                tagFilter = content.tagFilter,
            )
            val latest = submission.state as? ComicSearchUiState.Content
            if (
                !requestEpoch.accepts(content.generation) || latest?.generation != content.generation ||
                latest.query != content.query || latest.nextPage != content.nextPage ||
                latest.order != content.order ||
                latest.tagFilter != content.tagFilter
            ) return@launch
            submission.state = when (result) {
                is ComicSearchResult.Page -> {
                    val mergedPage = mergeSearchAlbums(
                        existing = latest.albums,
                        incoming = result.albums,
                        sourceEndReached = result.endReached,
                    )
                    latest.copy(
                        albums = mergedPage.albums,
                        total = result.total ?: latest.total,
                        nextPage = latest.nextPage + 1,
                        isLoadingMore = false,
                        endReached = mergedPage.endReached || content.nextPage >= MAX_SEARCH_PAGES,
                        browseLimited = mergedPage.limitReached || content.nextPage >= MAX_SEARCH_PAGES,
                        loadMoreError = null,
                    )
                }
                is ComicSearchResult.Error -> latest.copy(
                    isLoadingMore = false,
                    loadMoreError = result.message,
                )
                is ComicSearchResult.Direct -> latest.copy(isLoadingMore = false)
            }
        }
        if (requestEpoch.register(content.generation, task)) {
            submission.state = content.copy(isLoadingMore = true, loadMoreError = null)
            task.invokeOnCompletion { requestEpoch.finished(task) }
            task.start()
        }
    }

    // 历史编辑态下返回先退出编辑；覆盖层自身的返回处理是关闭整个搜索。
    BackHandler(enabled = deletingHistory) { deletingHistory = false }

    val searchContentTop = statusBarPadding + JmxGlassSearchOverlayDefaults.BarHeight +
        JmxGlassSearchOverlayDefaults.VerticalPadding * 2 + 8.dp

    // GlassBottomSheet/玻璃弹窗经 composition local 挂在最近一层 Scaffold 上，
    // 而搜索浮层本身是脱离 Scaffold 的全屏 overlay，必须自备一层透明宿主。
    top.yukonga.miuix.kmp.basic.Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) {
    val sheetBackdrop = rememberBarBackdrop()
    Box(modifier = Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().then(if (sheetBackdrop != null) Modifier.layerBackdrop(sheetBackdrop) else Modifier)) {
        Spacer(Modifier.height(searchContentTop))
        // 控制行：排序 + 标签过滤，对齐 VNDB 搜索浮层结果区上方的筛选行。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!historyMode) {
                GlassIconButton(
                    onClick = { sortMenuShow = !sortMenuShow },
                    modifier = Modifier.glassPopupAnchor(
                        anchor = sortMenuAnchor,
                        cornerRadius = 22.dp,
                        floating = true,
                    ),
                ) {
                    Icon(
                        MiuixIcons.Sort,
                        contentDescription = "结果排序：" + searchOrder.label,
                        modifier = Modifier.size(20.dp).glassPopupAnchorContent(sortMenuAnchor),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }
            }
            if (SEARCH_TAG_FILTER_UI_ENABLED) {
                SearchTagFilterButton(
                    activeCount = tagFilter.activeCount,
                    onClick = { showTagFilter = true },
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (historyMode) {
                SearchHistoryPanel(
                    history = history,
                    filterQuery = query,
                    editing = deletingHistory,
                    onEditingChange = { editing -> deletingHistory = editing },
                    // 点选历史 = 回填输入框，防抖流自动发起搜索。
                    onSelected = { selected -> queryState.setTextAndPlaceCursorAtEnd(selected) },
                    onDelete = { historyQuery ->
                        history = historyStore.remove(history, historyQuery)
                        if (history.isEmpty()) deletingHistory = false
                    },
                    onClearAll = { confirmClearHistory = true },
                )
            } else {
                when (val current = submission.state) {
                    ComicSearchUiState.Idle -> SearchLoading()
                    ComicSearchUiState.Loading -> SearchLoading()
                    is ComicSearchUiState.Empty -> SearchMessage("未找到“${current.query}”相关漫画")
                    is ComicSearchUiState.Error -> SearchError(
                        message = current.message,
                        onRetry = {
                            gridState.requestScrollToItem(0)
                            submission.begin(trimmedQuery, searchOrder, tagFilter)
                        },
                    )
                    is ComicSearchUiState.Content -> key(
                        current.query,
                        current.order,
                        current.tagFilter,
                    ) {
                        SearchResultGrid(
                            content = current,
                            gridState = gridState,
                            liftedAlbumId = liftedAlbumId,
                            onLoadMore = ::loadMore,
                            onAlbumSelected = { album, bounds -> openAlbum(album, bounds) },
                        )
                    }
                }
            }
        }
    }

    WindowDialog(
        show = confirmClearHistory,
        title = "清空搜索历史",
        summary = "清空全部搜索历史？此操作只影响这台设备。",
        onDismissRequest = { confirmClearHistory = false },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(
                text = "保留历史",
                onClick = { confirmClearHistory = false },
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = "全部清空",
                onClick = {
                    history = historyStore.clear()
                    deletingHistory = false
                    confirmClearHistory = false
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(
                    color = MiuixTheme.colorScheme.error,
                    textColor = MiuixTheme.colorScheme.onError,
                ),
            )
        }
    }

    if (SEARCH_TAG_FILTER_UI_ENABLED && showTagFilter) {
        SearchTagFilterDialog(
            backdrop = sheetBackdrop,
            filter = tagFilter,
            builtInTags = DEFAULT_SEARCH_TAGS,
            userTags = userTags,
            onAddUserTag = { tag ->
                tagStore.add(tag)
                userTags = tagStore.load()
            },
            onRemoveUserTag = { tag ->
                tagStore.remove(tag)
                userTags = tagStore.load()
            },
            onApply = { selected ->
                tagFilter = selected
                showTagFilter = false
                deletingHistory = false
                // 重新搜索由防抖流自动感知 tagFilter 变化触发，无需手动提交。
            },
            onDismiss = { showTagFilter = false },
        )
    }
        // 玻璃排序弹窗宿主：与控制行 anchor 按钮同处一个 BoxScope。
        GlassIconDropdownMenu(
            show = sortMenuShow,
            onDismissRequest = { sortMenuShow = false },
            anchor = sortMenuAnchor,
            anchorContent = { Icon(MiuixIcons.Sort, contentDescription = null, modifier = Modifier.size(20.dp)) },
            entries = listOf(DropdownEntry(items = ComicSearchOrder.entries.map { order ->
                DropdownItem(
                    text = order.label,
                    selected = order == searchOrder,
                    onClick = { searchOrder = order },
                )
            })),
            backdrop = null,
            sizing = GlassPopupSizing(),
        )
    }
    }
}

private const val SEARCH_DEBOUNCE_MILLIS = 600L

private const val SEARCH_TAG_FILTER_UI_ENABLED = true

/**
 * 标签过滤入口。
 *
 * 未启用时用与其他顶栏图标一致的中性色，不再显示蓝色，避免"看起来已经开着"的误导；
 * 启用后图标转为主题色，并叠加一个数字角标显示生效的标签数量，状态一眼可见。
 */
@Composable
private fun SearchTagFilterButton(
    activeCount: Int,
    onClick: () -> Unit,
) {
    val active = activeCount > 0
    IconButton(
        onClick = onClick,
        minWidth = 44.dp,
        minHeight = 44.dp,
    ) {
        BadgedBox(
            badge = {
                if (active) {
                    Badge(
                        containerColor = MiuixTheme.colorScheme.primary,
                        contentColor = MiuixTheme.colorScheme.onPrimary,
                    ) {
                        Text(text = activeCount.toString())
                    }
                }
            },
        ) {
            Icon(
                imageVector = MiuixIcons.Filter,
                contentDescription = if (active) "标签过滤已启用，$activeCount 个标签" else "标签过滤",
                modifier = Modifier.size(20.dp),
                tint = if (active) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantActions
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchTagFilterDialog(
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    filter: SearchTagFilter,
    builtInTags: List<String>,
    userTags: List<String>,
    onAddUserTag: (String) -> Unit,
    onRemoveUserTag: (String) -> Unit,
    onApply: (SearchTagFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    // 本地工作副本：点按标签在 无 → 包含(+) → 排除(-) → 无 之间循环，应用时一次性回传。
    var working by remember(filter) { mutableStateOf(filter) }
    var input by remember { mutableStateOf("") }
    val userTagSet = remember(userTags) { userTags.mapNotNull(::normalizeSearchTag).toSet() }
    val tagOptions = remember(builtInTags, userTags) {
        (builtInTags + userTags).mapNotNull(::normalizeSearchTag).distinct()
    }
    val chipShape = RoundedCornerShape(8.dp)

    fun cycle(tag: String) {
        working = when (working.stateOf(tag)) {
            SearchTagState.NONE -> working.toggleInclude(tag)
            SearchTagState.INCLUDE -> working.toggleExclude(tag)
            SearchTagState.EXCLUDE -> working.toggleExclude(tag)
        }
    }

    fun deleteUserTag(tag: String) {
        onRemoveUserTag(tag)
        working = working.copy(
            includeTags = working.includeTags.filter { normalizeSearchTag(it) != tag },
            excludeTags = working.excludeTags.filter { normalizeSearchTag(it) != tag },
        )
    }

    fun addInputTag() {
        val tag = normalizeSearchTag(input) ?: return
        onAddUserTag(tag)
        // 新增即视为“包含”，若已存在则保持既有状态。
        if (working.stateOf(tag) != SearchTagState.INCLUDE) {
            working = working.toggleInclude(tag)
        }
        input = ""
    }

    val includeCount = working.normalizedIncludeTags.size
    val excludeCount = working.normalizedExcludeTags.size

    GlassBottomSheet(
        show = true,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "标签过滤",
        // 搜索浮层不在 Scaffold 内：就近内联渲染，宿主是全屏 Box。
        renderInRootScaffold = false,
        startAction = {
            GlassIconButton(
                onClick = { if (working.enabled) working = SearchTagFilter.EMPTY },
                surfaceAlpha = if (working.enabled) 1f else 0.38f,
            ) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = "清除全部条件",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        },
        endAction = {
            GlassIconButton(onClick = { onApply(working) }) {
                Icon(
                    imageVector = MiuixIcons.Ok,
                    contentDescription = "应用过滤",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        Text(
            text = if (!working.enabled) {
                "点按标签切换：包含 → 排除 → 取消"
            } else {
                buildList {
                    if (includeCount > 0) add("包含 $includeCount")
                    if (excludeCount > 0) add("排除 $excludeCount")
                }.joinToString(" · ")
            },
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        // 已选条件常驻显示：状态不藏在点击循环里，点一下即可直接移除该条件。
        if (working.enabled) {
            Text(
                text = "已选条件（点按移除）",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                working.normalizedIncludeTags.forEach { tag ->
                    SearchTagChip(
                        label = "＋$tag",
                        container = MiuixTheme.colorScheme.primaryContainer,
                        onContainer = MiuixTheme.colorScheme.onPrimaryContainer,
                        shape = chipShape,
                        onClick = { working = working.toggleInclude(tag) },
                    )
                }
                working.normalizedExcludeTags.forEach { tag ->
                    SearchTagChip(
                        label = "－$tag",
                        container = MiuixTheme.colorScheme.errorContainer,
                        onContainer = MiuixTheme.colorScheme.onErrorContainer,
                        shape = chipShape,
                        onClick = { working = working.toggleExclude(tag) },
                    )
                }
            }
        } else {
            Text(
                text = "尚未添加条件。＋ 表示结果必须包含，－ 表示结果必须排除。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                value = input,
                onValueChange = { input = it },
                label = "新增自定义标签",
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = "添加",
                enabled = normalizeSearchTag(input) != null,
                onClick = ::addInputTag,
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "可选标签：点按依次切换 ＋包含 / －排除 / 取消，长按删除自定义标签",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tagOptions.forEach { tag ->
                    val tagState = working.stateOf(tag)
                    SearchTagChip(
                        label = when (tagState) {
                            SearchTagState.INCLUDE -> "＋$tag"
                            SearchTagState.EXCLUDE -> "－$tag"
                            SearchTagState.NONE -> tag
                        },
                        container = when (tagState) {
                            SearchTagState.INCLUDE -> MiuixTheme.colorScheme.primaryContainer
                            SearchTagState.EXCLUDE -> MiuixTheme.colorScheme.errorContainer
                            SearchTagState.NONE -> MiuixTheme.colorScheme.surfaceContainerHigh
                        },
                        onContainer = when (tagState) {
                            SearchTagState.INCLUDE -> MiuixTheme.colorScheme.onPrimaryContainer
                            SearchTagState.EXCLUDE -> MiuixTheme.colorScheme.onErrorContainer
                            SearchTagState.NONE -> MiuixTheme.colorScheme.onSurface
                        },
                        shape = chipShape,
                        onClick = { cycle(tag) },
                        onLongClick = if (tag in userTagSet) {
                            { deleteUserTag(tag) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun SearchTagChip(
    label: String,
    container: Color,
    onContainer: Color,
    shape: Shape,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Surface(shape = shape, color = container) {
        Box(
            modifier = Modifier
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote1,
                color = onContainer,
            )
        }
    }
}


@Composable
private fun SearchResultGrid(
    content: ComicSearchUiState.Content,
    liftedAlbumId: String?,
    onLoadMore: () -> Unit,
    onAlbumSelected: (HomeAlbum, Rect) -> Unit,
    gridState: LazyGridState,
) {
    val footerKey = "search-footer"
    val footerVisible by remember(gridState) {
        derivedStateOf {
            gridState.layoutInfo.visibleItemsInfo.any { item -> item.key == footerKey }
        }
    }
    var loadMoreArmed by remember(content.generation) { mutableStateOf(true) }
    LaunchedEffect(footerVisible) {
        if (!footerVisible) loadMoreArmed = true
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive((108f * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp),
        state = gridState,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(items = content.albums, key = { it.id }) { album ->
            AlbumItem(
                album = album,
                coverLifted = album.id == liftedAlbumId,
                onSelected = onAlbumSelected,
            )
        }
        item(key = "search-footer", span = { GridItemSpan(maxLineSpan) }) {
            LaunchedEffect(
                content.nextPage,
                content.isLoadingMore,
                content.loadMoreError,
                content.endReached,
                footerVisible,
            ) {
                if (
                    footerVisible &&
                    loadMoreArmed &&
                    !content.isLoadingMore &&
                    content.loadMoreError == null &&
                    !content.endReached
                ) {
                    loadMoreArmed = false
                    onLoadMore()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    content.isLoadingMore -> CircularProgressIndicator(size = 24.dp, strokeWidth = 3.dp)
                    content.loadMoreError != null -> TextButton(text = "加载失败，重试", onClick = onLoadMore)
                    content.endReached -> Text(
                        text = if (content.browseLimited) "已达到本次浏览上限 · ${content.albums.size} 部" else "已加载 ${content.albums.size} 部漫画",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    else -> QuietTextAction("加载更多", onLoadMore)
                }
            }
        }
    }
}

@Composable
private fun SearchLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun SearchMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
        TextButton(text = "重试", onClick = onRetry)
    }
}

internal class ComicSearchRepository(
    private val homeRepository: HomeRepository,
) {

    /**
     * 单次服务端搜索。标签的包含/排除通过 [SearchQueryComposer] 拼进 search_query，由服务端
     * 一次性完成过滤，客户端不再逐条拉取详情。服务端自身完成简繁归一化，因此无需简繁变体扩散，
     * 每页只发一个请求。
     */
    suspend fun search(
        query: String,
        page: Int,
        order: ComicSearchOrder = ComicSearchOrder.LATEST,
        tagFilter: SearchTagFilter = SearchTagFilter(),
    ): ComicSearchResult {
        val normalizedQuery = query.trim()
        // 纯车号直达详情（无过滤语义）。
        val directId = normalizedQuery.toJmSearchIdOrNull()
        if (directId != null && !tagFilter.enabled) return loadDirectAlbum(directId)

        val composedQuery = SearchQueryComposer.compose(
            baseQuery = normalizedQuery,
            includeTags = tagFilter.normalizedIncludeTags,
            excludeTags = tagFilter.normalizedExcludeTags,
        )
        if (composedQuery.isBlank()) return ComicSearchResult.Error("请输入搜索关键词或至少一个包含标签。")

        return withContext(Dispatchers.IO) {
            try {
                when (val result = homeRepository.core.publicRead { homeRepository.core.albumApi.searchResolved(
                    query = composedQuery,
                    page = page,
                    order = order.apiValue,
                    mainTag = JmxMagicConstants.MAIN_TAG_ALL,
                ) }) {
                    is JmxResult.Success -> {
                        val searchPage = result.value
                        // 车号直达（服务端重定向）：无过滤时命中，直接进入详情。
                        val redirectId = searchPage.redirectAlbumId?.takeIf { it.isNotBlank() }
                        if (redirectId != null && !tagFilter.enabled && searchPage.content.size == 1) {
                            ComicSearchResult.Direct(
                                searchPage.content.first().toHomeAlbum(homeRepository.currentImageHost),
                            )
                        } else {
                            val albums = searchPage.content
                                .map { it.toHomeAlbum(homeRepository.currentImageHost) }
                                .distinctBy { it.id }
                            ComicSearchResult.Page(
                                albums = albums,
                                total = searchPage.total,
                                endReached = searchPage.content.isEmpty(),
                                tagFilter = tagFilter,
                            )
                        }
                    }
                    is JmxResult.Failure -> ComicSearchResult.Error(result.error.toUiMessage())
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                ComicSearchResult.Error(error.message ?: "搜索出现未知异常。")
            }
        }
    }

    private suspend fun loadDirectAlbum(albumId: String): ComicSearchResult {
        return when (val result = homeRepository.core.publicRead { homeRepository.core.albumApi.detailFull(albumId) }) {
            is JmxResult.Success -> ComicSearchResult.Direct(
                result.value.toHomeAlbum(homeRepository.currentImageHost),
            )
            is JmxResult.Failure -> ComicSearchResult.Error(result.error.toUiMessage())
        }
    }
}

internal enum class ComicSearchOrder(
    val apiValue: String,
    val label: String,
) {
    LATEST(JmxMagicConstants.ORDER_BY_LATEST, "最新"),
    MOST_VIEWED(JmxMagicConstants.ORDER_BY_VIEW, "最多点击"),
    MOST_PICTURES(JmxMagicConstants.ORDER_BY_PICTURE, "最多图片"),
    MOST_LIKED(JmxMagicConstants.ORDER_BY_LIKE, "最多爱心"),
}

internal sealed interface ComicSearchResult {
    data class Direct(val album: HomeAlbum) : ComicSearchResult
    data class Page(
        val albums: List<HomeAlbum>,
        val total: Int?,
        val endReached: Boolean,
        val tagFilter: SearchTagFilter = SearchTagFilter(),
    ) : ComicSearchResult
    data class Error(val message: String) : ComicSearchResult
}

internal data class SearchAlbumMerge(
    val albums: List<HomeAlbum>,
    val endReached: Boolean,
    val limitReached: Boolean = false,
)

internal const val MAX_SEARCH_RESULTS = 2000
private const val MAX_SEARCH_PAGES = 100

internal fun mergeSearchAlbums(
    existing: List<HomeAlbum>,
    incoming: List<HomeAlbum>,
    sourceEndReached: Boolean,
    maxAlbums: Int = MAX_SEARCH_RESULTS,
): SearchAlbumMerge {
    require(maxAlbums > 0)
    val merged = ArrayList<HomeAlbum>(minOf(maxAlbums, existing.size + incoming.size))
    val seen = HashSet<String>()
    existing.forEach { if (merged.size < maxAlbums && seen.add(it.id)) merged.add(it) }
    val previousCount = merged.size
    incoming.forEach { if (merged.size < maxAlbums && seen.add(it.id)) merged.add(it) }
    val limited = merged.size >= maxAlbums
    return SearchAlbumMerge(merged, sourceEndReached || merged.size == previousCount || limited, limited)
}

/** 仅标签过滤（无关键词）时用于展示/历史/空态的摘要文案。 */
internal fun tagFilterSummary(filter: SearchTagFilter): String {
    val parts = buildList {
        filter.normalizedIncludeTags.forEach { add("+$it") }
        filter.normalizedExcludeTags.forEach { add("-$it") }
    }
    return if (parts.isEmpty()) "标签过滤" else parts.joinToString(" ")
}

internal fun String.toJmSearchIdOrNull(): String? {
    return JM_SEARCH_ID_REGEX.matchEntire(trim())?.groupValues?.getOrNull(1)
}

internal fun AlbumDetail.toHomeAlbum(imageHost: String): HomeAlbum {
    return HomeAlbum(
        id = id,
        name = name?.takeIf { it.isNotBlank() } ?: "JM$id",
        author = authors.joinToString(" / ").ifBlank { "未知作者" },
        coverUrl = dev.jmx.client.core.image.ImageUrl.albumCover(imageHost, id),
        imageHost = imageHost,
    )
}

/**
 * 生成简/繁体查询变体。搜索结果页已改为依赖服务端自带的简繁归一化，不再需要变体扩散；
 * 但书架的「按作者搜索全部作品」仍复用这两个工具函数，故保留于此。
 */
internal fun searchQueryVariants(
    query: String,
    toTraditional: (String) -> String,
): List<String> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return emptyList()
    return listOf(normalized, toTraditional(normalized).trim())
        .filter { it.isNotEmpty() }
        .distinct()
}

internal fun toTraditionalChinese(text: String): String =
    runCatching { ZhConverterUtil.toTraditional(text) }.getOrDefault(text)

private val JM_SEARCH_ID_REGEX = Regex("(?i)^(?:JM)?\\s*(\\d+)$")
private const val INITIAL_SEARCH_FOCUS_GUARD_MILLIS = 180L
