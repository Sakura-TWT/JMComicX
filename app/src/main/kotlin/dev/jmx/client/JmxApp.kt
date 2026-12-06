package dev.jmx.client

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.jmx.client.core.result.JmxResult
import dev.jmx.client.core.result.toUserMessage
import dev.jmx.client.effect.BlurredBar
import dev.jmx.client.effect.FloatingNavBarStyle
import dev.jmx.client.effect.TopBarBlurStyle
import dev.jmx.client.effect.rememberBarBackdrop
import dev.jmx.client.effect.BlurredFloatingNavigationBar
import dev.jmx.client.effect.Os4GlassNavigationBar
import dev.jmx.client.effect.glass.JmxGlassSearchOverlay
import dev.jmx.client.effect.liquid.IosLiquidGlassNavigationBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Contacts
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.glass.Contacts
import top.yukonga.miuix.kmp.icon.glass.HomeOutline
import top.yukonga.miuix.kmp.icon.glass.NotesOutline
import top.yukonga.miuix.kmp.icon.glass.Search
import dev.jmx.client.effect.glass.JmxGlassTopBar
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.icon.extended.MoreCircle
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun JmxApp(
    themeMode: AppThemeMode,
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val tabs = remember {
        listOf(
            JmxTab("首页", MiuixIcons.Home, MiuixIcons.Glass.HomeOutline),
            JmxTab("书架", MiuixIcons.Notes, MiuixIcons.Glass.NotesOutline),
            JmxTab("我的", MiuixIcons.Contacts, MiuixIcons.Glass.Contacts),
        )
    }
    val mainPagerState = rememberJmxMainPagerState(tabs.size)
    val liquidNavigationItems = remember(tabs) {
        tabs.map { NavigationItem(it.label, it.icon) }
    }
    val os4NavigationItems = remember(tabs) {
        tabs.map { GlassNavigationItem(icon = it.glassIcon, label = it.label, contentDescription = it.label) }
    }
    val routeStack = remember { navBackStackOf(JmxRoute.MAIN) }

    val context = LocalContext.current
    val applicationContext = context.applicationContext
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val homeRepository = remember(applicationContext) { HomeRepository(applicationContext) }
    val discoveryRepository = remember(homeRepository) { DiscoveryRepository(homeRepository) }
    val updateManager = remember(applicationContext) { AppUpdateManager(applicationContext) }
    val updateState by updateManager.state.collectAsState()
    val accountRepository = remember(homeRepository, applicationContext) {
        AccountRepository(applicationContext, homeRepository.core)
    }
    val detailRepository = remember(homeRepository, accountRepository) {
        AlbumDetailRepository(homeRepository.core, accountRepository)
    }
    val readerRepository = remember(homeRepository, applicationContext) {
        ComicReaderRepository(applicationContext, homeRepository.core)
    }
    val accountDataRepository = remember(homeRepository, accountRepository) {
        AccountDataRepository(homeRepository.core, homeRepository, accountRepository)
    }
    val settingsRepository = remember(homeRepository, applicationContext) {
        AppSettingsRepository(applicationContext, homeRepository.core, homeRepository)
    }
    var topBarBlurStyle by remember(settingsRepository) {
        mutableStateOf(settingsRepository.topBarBlurStyle())
    }
    var liquidGlassNavBar by remember(settingsRepository) {
        mutableStateOf(settingsRepository.liquidGlassNavBarEnabled())
    }
    var floatingNavBarStyle by remember(settingsRepository) {
        mutableStateOf(settingsRepository.floatingNavBarStyle())
    }
    var favoriteSortOrder by remember(settingsRepository) {
        mutableStateOf(settingsRepository.favoriteSortOrder())
    }
    var favoriteSortDirection by remember(settingsRepository) {
        mutableStateOf(settingsRepository.favoriteSortDirection())
    }
    val bookshelfRepository = remember(applicationContext) {
        BookshelfRepository(applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()
    val albumUpdateCenter = remember(
        applicationContext,
        homeRepository,
        bookshelfRepository,
        accountDataRepository,
    ) {
        AlbumUpdateCenter(
            context = applicationContext,
            core = homeRepository.core,
            bookshelfRepository = bookshelfRepository,
            accountDataRepository = accountDataRepository,
            scope = coroutineScope,
        )
    }
    val albumUpdateRecords by albumUpdateCenter.records.collectAsState()

    // 收藏成员单独订阅：角标只数收藏里的更新，得在收藏集合变化时重算。
    val albumFavoriteIds by albumUpdateCenter.favoriteAlbumIds.collectAsState()
    val scanningAlbumUpdates by albumUpdateCenter.scanning.collectAsState()
    val albumUpdateSummary = remember(albumUpdateRecords, scanningAlbumUpdates) {
        val pending = albumUpdateRecords.values.count(AlbumUpdateRecord::hasUpdate)
        when {
            scanningAlbumUpdates -> "正在检查书架与收藏中的漫画"
            albumUpdateRecords.isEmpty() -> "还没有检查过"
            pending > 0 -> "$pending 部漫画有更新"
            else -> "已跟踪 ${albumUpdateRecords.size} 部漫画，暂无更新"
        }
    }

    val offlineManager = remember(applicationContext) { OfflineDownloadManager.get(applicationContext) }
    val offlineAlbums by offlineManager.albums.collectAsState()
    val offlineReady by offlineManager.ready.collectAsState()
    val offlineError by offlineManager.initializationError.collectAsState()
    val offlineProgress = remember(applicationContext) { OfflineReadingProgressStore(applicationContext) }
    var offlineBusy by remember { mutableStateOf(false) }
    var exportIds by remember { mutableStateOf<Set<String>?>(null) }
    var detailOfflineManifest by remember { mutableStateOf<ReaderOfflineManifest?>(null) }

    fun enqueueDownload(request: Triple<HomeAlbum, dev.jmx.client.core.api.AlbumDetail, Set<String>>) {
        coroutineScope.launch {
            try {
                offlineManager.enqueue(request.first, request.second, request.third)
                Toast.makeText(context, "已加入离线下载", Toast.LENGTH_SHORT).show()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Toast.makeText(context, failure.message ?: "无法启动下载", Toast.LENGTH_LONG).show()
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, "通知未开启，可在离线下载页查看进度", Toast.LENGTH_LONG).show()
    }
    fun requestDownload(album: HomeAlbum, detail: dev.jmx.client.core.api.AlbumDetail, ids: Set<String>) {
        enqueueDownload(Triple(album, detail, ids.toSet()))
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun downloadOperation(block: suspend () -> Unit) {
        if (offlineBusy) return
        offlineBusy = true
        coroutineScope.launch {
            try { block() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { Toast.makeText(context, failure.message ?: "下载操作失败", Toast.LENGTH_LONG).show() }
            finally { offlineBusy = false }
        }
    }
    LaunchedEffect(offlineManager) {
        try { offlineManager.recoverPendingDownloads() }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { Toast.makeText(context, "下载任务恢复失败，可在离线下载页重试", Toast.LENGTH_LONG).show() }
    }
    var accountProfile by remember(accountRepository) { mutableStateOf(accountRepository.restore()) }
    LaunchedEffect(albumUpdateCenter, accountProfile?.id, accountProfile?.username) { albumUpdateCenter.loadSnapshot() }
    var accountSessionRevision by rememberSaveable { mutableIntStateOf(0) }
    val favoriteSelection = remember(accountSessionRevision, accountProfile?.id) { FavoriteCollectionSelection() }
    val historyRemoval = remember(accountSessionRevision, accountProfile?.id) { HistoryRemovalController() }
    var showLogin by rememberSaveable { mutableStateOf(false) }
    var loginSubmitting by remember { mutableStateOf(false) }
    var loginFailure by remember { mutableStateOf<LoginUiFailure?>(null) }
    var pendingProtectedPage by remember { mutableStateOf<JmxRoute?>(null) }
    var autoCheckIn by rememberSaveable { mutableStateOf(settingsRepository.autoCheckInEnabled()) }
    var accountSessionRestored by remember { mutableStateOf(false) }
    var foregroundRevision by remember { mutableIntStateOf(0) }
    var homeState by remember { mutableStateOf<HomeUiState>(HomeUiState.Loading) }
    var homeRequestId by rememberSaveable { mutableIntStateOf(0) }
    var isHomeRefreshing by remember { mutableStateOf(false) }
    // 首页分类的分页状态提到这里：顶栏标签行与首页内容区共用同一个 PagerState，
    // 标签指示器直接跟随分页进度，不再靠两份状态互相回写（那会滞后到分页停稳之后）。
    val homePagerState = rememberPagerState {
        (homeState as? HomeUiState.Content)?.categories?.size ?: 0
    }
    var pendingLoadMoreCategoryId by remember { mutableStateOf<String?>(null) }
    var detailRequest by remember { mutableStateOf<AlbumDetailTransitionRequest?>(null) }
    var readerRequest by remember { mutableStateOf<ReaderLaunchRequest?>(null) }
    var bookshelfRevision by remember { mutableIntStateOf(0) }
    // 从分组序列页点了某个分组：书架重建后由它把分页落到那一格，消费完立刻清空。
    var pendingBookshelfGroupId by remember { mutableStateOf<String?>(null) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    // 搜索输入框状态提到这里：覆盖层展开/关闭不丢内容；详情页点标签/作者跳转搜索时
    // 也是直接往这里预填关键词。结果网格状态同步外置，覆盖层要靠它驱动顶部的渐进模糊。
    val searchQueryState = rememberTextFieldState()
    val searchGridState = rememberLazyGridState()
    val activeTab = mainPagerState.selectedPage.coerceIn(0, tabs.lastIndex)

    fun requestLogin() {
        loginFailure = null
        showLogin = true
    }

    fun navigateAccount(page: JmxRoute) {
        if (routeStack.lastOrNull() == page) return
        routeStack.add(page)
    }

    fun navigateAccountBack() {
        if (routeStack.size > 1) {
            routeStack.removeAt(routeStack.lastIndex)
        } else if (activeTab == ACCOUNT_TAB_INDEX) {
            mainPagerState.animateToPage(0)
        }
    }

    fun openProtectedAccountPage(page: JmxRoute) {
        when {
            accountProfile != null -> navigateAccount(page)
            // 会话还在后台恢复：本地有凭据就说明用户并没有退出登录，此时弹登录框只是打断他。
            // 记下目标页，恢复完成后由下面的 LaunchedEffect 接着跳过去。
            !accountSessionRestored && accountRepository.hasStoredCredentials() -> {
                pendingProtectedPage = page
            }
            else -> {
                pendingProtectedPage = page
                requestLogin()
            }
        }
    }

    BackHandler(enabled = routeStack.size == 1 && activeTab == ACCOUNT_TAB_INDEX) {
        navigateAccountBack()
    }

    LaunchedEffect(mainPagerState.pagerState.currentPage) {
        mainPagerState.syncPage()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) foregroundRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(accountRepository) {
        try {
            accountRepository.restoreSession()?.let { accountProfile = it }
        } finally {
            accountSessionRestored = true
        }
        // 恢复期间用户点过收藏/历史：现在才知道该直接放行还是确实需要手动登录。
        val pending = pendingProtectedPage ?: return@LaunchedEffect
        if (accountProfile != null) {
            pendingProtectedPage = null
            navigateAccount(pending)
        } else if (!showLogin) {
            requestLogin()
        }
    }

    LaunchedEffect(
        accountProfile?.id,
        autoCheckIn,
        accountSessionRestored,
        foregroundRevision,
        accountDataRepository,
        settingsRepository,
    ) {
        val profile = accountProfile
        if (profile == null || !autoCheckIn || !accountSessionRestored) return@LaunchedEffect
        val checkInAccountId = "${profile.id}:${profile.username}"
        if (settingsRepository.autoCheckInCompletedToday(checkInAccountId)) return@LaunchedEffect
        when (accountDataRepository.autoCheckIn(profile)) {
            AutoCheckInResult.COMPLETED, AutoCheckInResult.ALREADY_SIGNED -> {
                if (accountProfile?.id == profile.id && accountProfile?.username == profile.username) {
                    settingsRepository.markAutoCheckInCompleted(checkInAccountId)
                }
            }
            AutoCheckInResult.NO_ACTIVE_EVENT, AutoCheckInResult.FAILED -> Unit
        }
    }

    /**
     * 后台更新扫描。
     *
     * 冷启动与每次回到前台各探一次，真正出不出网由 [AlbumUpdateCenter.isStale] 决定
     * （一轮扫描是"每部漫画一次 /album"，不能随手就打）。
     * 登录之后才把收藏纳进来：未登录时收藏接口拿不到东西。
     */
    LaunchedEffect(
        accountProfile?.id,
        accountSessionRestored,
        foregroundRevision,
        bookshelfRevision,
        albumUpdateCenter,
    ) {
        albumUpdateCenter.scan(
            includeFavorites = accountProfile != null && accountSessionRestored,
            force = false,
        )
    }

    LaunchedEffect(homeRepository, homeRequestId) {
        val previousState = homeState
        val wasRefreshing = isHomeRefreshing
        val previousCategoryId = (previousState as? HomeUiState.Content)
            ?.categories
            ?.getOrNull(homePagerState.currentPage)
            ?.id
        val updatedState = homeRepository.load(preloadCategoryId = previousCategoryId)
        homeState = when {
            wasRefreshing && updatedState is HomeUiState.Error && previousState is HomeUiState.Content -> previousState
            else -> updatedState
        }
        if (updatedState is HomeUiState.Content) {
            val restoredPage = previousCategoryId
                ?.let { id -> updatedState.categories.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                ?: 0
            if (homePagerState.currentPage != restoredPage) {
                homePagerState.scrollToPage(restoredPage)
            }
        }
        isHomeRefreshing = false
    }

    LaunchedEffect(updateManager) {
        updateManager.checkForUpdates(manual = false, fromStartup = true)
    }

    LaunchedEffect(homeRepository, pendingLoadMoreCategoryId) {
        val categoryId = pendingLoadMoreCategoryId ?: return@LaunchedEffect
        val content = homeState as? HomeUiState.Content
        val category = content?.categories?.firstOrNull { it.id == categoryId }
        if (category == null) {
            pendingLoadMoreCategoryId = null
            return@LaunchedEffect
        }
        val updatedCategory = homeRepository.loadMore(category)
        val latestContent = homeState as? HomeUiState.Content
        pendingLoadMoreCategoryId = null
        if (latestContent != null) {
            homeState = latestContent.copy(
                categories = latestContent.categories.map { current ->
                    if (current.id == categoryId) updatedCategory else current
                },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        NavDisplay(
            backStack = routeStack,
            modifier = Modifier.fillMaxSize(),
            onBack = ::navigateAccountBack,
            transition = NavTransitions.MiuixDefault,
        ) {
                entry<JmxRoute> { route ->
                    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                    when (route) {
                        JmxRoute.MAIN -> {
                            val navigationBackdrop = rememberBarBackdrop()
                            val showNavigationRail = useNavigationRail()
                            // OS4 玻璃底栏把搜索收进尾部玻璃钮（对齐 VNDB）：顶栏不再放搜索图标。
                            // 宽屏侧边栏形态没有底栏，搜索入口留在首页顶栏。
                            val searchInBottomBar = liquidGlassNavBar &&
                                floatingNavBarStyle == FloatingNavBarStyle.OS4 && !showNavigationRail
                            val railState = rememberNavigationRailState(NavigationRailValue.Collapsed)
                            Row(Modifier.fillMaxSize()) {
                            if (showNavigationRail) {
                                NavigationRail(
                                    state = railState,
                                    expandContentDescription = "展开侧边栏",
                                    collapseContentDescription = "收起侧边栏",
                                ) {
                                    tabs.forEachIndexed { index, tab ->
                                        NavigationRailItem(
                                            selected = mainPagerState.selectedPage == index,
                                            onClick = {
                                                searchExpanded = false
                                                mainPagerState.animateToPage(index)
                                            },
                                            icon = tab.icon,
                                            label = tab.label,
                                        )
                                    }
                                }
                            }
                            Scaffold(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(
                                    if (showNavigationRail) {
                                        Modifier.consumeWindowInsets(navigationRailStartInsets())
                                    } else {
                                        Modifier
                                    },
                                ),
                            containerColor = Color.Transparent,
                            bottomBar = {
                                if (!showNavigationRail) {
                                if (liquidGlassNavBar) {
                                    when (floatingNavBarStyle) {
                                        FloatingNavBarStyle.IOS_LIKE -> {
                                            IosLiquidGlassNavigationBar(
                                                items = liquidNavigationItems,
                                                selectedIndex = mainPagerState.selectedPage,
                                                onItemClick = { index ->
                                                    searchExpanded = false
                                                    mainPagerState.animateToPage(index)
                                                },
                                                backdrop = navigationBackdrop,
                                                isBlurActive = navigationBackdrop != null,
                                            )
                                        }
                                        FloatingNavBarStyle.OS4 -> {
                                            Os4GlassNavigationBar(
                                                items = os4NavigationItems,
                                                selectedIndex = mainPagerState.selectedPage,
                                                backdrop = navigationBackdrop,
                                                onSelect = { index ->
                                                    searchExpanded = false
                                                    mainPagerState.animateToPage(index)
                                                },
                                                trailingAction = {
                                                    GlassIconButton(
                                                        onClick = { searchExpanded = true },
                                                        backdrop = navigationBackdrop,
                                                        size = GlassNavigationBarDefaults.Height,
                                                        shadow = GlassShadows.Float,
                                                    ) {
                                                        Icon(
                                                            imageVector = MiuixIcons.Glass.Search,
                                                            contentDescription = "搜索",
                                                            tint = MiuixTheme.colorScheme.onSurface,
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                        FloatingNavBarStyle.DEFAULT -> {
                                            BlurredFloatingNavigationBar(backdrop = navigationBackdrop) {
                                                tabs.forEachIndexed { index, tab ->
                                                    FloatingNavigationBarItem(
                                                        selected = mainPagerState.selectedPage == index,
                                                        onClick = {
                                                            searchExpanded = false
                                                            mainPagerState.animateToPage(index)
                                                        },
                                                        icon = tab.icon,
                                                        label = tab.label,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    BlurredBar(
                                        backdrop = navigationBackdrop,
                                        style = TopBarBlurStyle.GAUSSIAN,
                                        modifier = Modifier.background(
                                            if (navigationBackdrop != null) {
                                                Color.Transparent
                                            } else {
                                                MiuixTheme.colorScheme.surface
                                            },
                                        ),
                                    ) {
                                        NavigationBar(
                                            color = if (navigationBackdrop != null) {
                                                Color.Transparent
                                            } else {
                                                MiuixTheme.colorScheme.surface
                                            },
                                        ) {
                                            tabs.forEachIndexed { index, tab ->
                                                NavigationBarItem(
                                                    selected = mainPagerState.selectedPage == index,
                                                    onClick = {
                                                        searchExpanded = false
                                                        mainPagerState.animateToPage(index)
                                                    },
                                                    icon = tab.icon,
                                                    label = tab.label,
                                                )
                                            }
                                        }
                                    }
                                }
                                }
                            },
                        ) { outerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (navigationBackdrop != null) {
                                            Modifier.layerBackdrop(navigationBackdrop)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                HorizontalPager(
                                    state = mainPagerState.pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                    userScrollEnabled = false,
                                ) { tab ->
                                when (tab) {
                                    0 -> {
                                        val pageBackdrop = rememberBarBackdrop()
                                        val homeMenuAnchor = rememberGlassPopupAnchor()
                                        var homeMenuShow by remember { mutableStateOf(false) }
                                        val scrollBehavior = MiuixScrollBehavior()
                                        Box(modifier = Modifier.fillMaxSize()) {
                                        Scaffold(
                                        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                                        containerColor = Color.Transparent,
                                        topBar = {
                                            JmxGlassTopBar(
                                                    scrollBehavior = scrollBehavior,
                                                    title = "JMComicX",
                                                    backdrop = pageBackdrop,
                                                    actions = {
                                                        val topActionsEnabled = detailRequest == null && readerRequest == null
                                                        if (!searchInBottomBar) {
                                                            GlassIconButton(
                                                                onClick = { if (topActionsEnabled) searchExpanded = true },
                                                                surfaceAlpha = if (topActionsEnabled) 1f else 0.38f,
                                                            ) {
                                                                Icon(
                                                                    imageVector = MiuixIcons.Basic.Search,
                                                                    contentDescription = "搜索",
                                                                    tint = MiuixTheme.colorScheme.onSurface,
                                                                )
                                                            }
                                                        }
                                                        GlassIconButton(
                                                            onClick = { if (topActionsEnabled) homeMenuShow = !homeMenuShow },
                                                            surfaceAlpha = if (topActionsEnabled) 1f else 0.38f,
                                                            modifier = Modifier.glassPopupAnchor(
                                                                anchor = homeMenuAnchor,
                                                                cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                                                floating = true,
                                                            ),
                                                        ) {
                                                            Icon(
                                                                imageVector = MiuixIcons.MoreCircle,
                                                                contentDescription = "发现",
                                                                tint = MiuixTheme.colorScheme.onSurface,
                                                                modifier = Modifier.size(20.dp).glassPopupAnchorContent(homeMenuAnchor),
                                                            )
                                                        }
                                                    },
                                                    bottomContent = {
                                                        val homeCategoryTitles = (homeState as? HomeUiState.Content)
                                                            ?.categories
                                                            ?.map { it.title }
                                                            ?: emptyList()
                                                        dev.jmx.client.effect.glass.JmxGlassScrollableTabRow(
                                                            tabs = homeCategoryTitles,
                                                            selectedIndex = homePagerState.currentPage,
                                                            onSelect = { index ->
                                                                if (detailRequest == null && readerRequest == null) {
                                                                    coroutineScope.launch { homePagerState.springAnimateToPage(index) }
                                                                }
                                                            },
                                                            backdrop = pageBackdrop,
                                                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                                        )
                                                    },
                                                )
                                        },
                                    ) { pagePadding ->
                                        HomeScreen(
                                            innerPadding = PaddingValues(
                                                top = pagePadding.calculateTopPadding(),
                                                bottom = outerPadding.calculateBottomPadding(),
                                            ),
                                            backdrop = pageBackdrop,
                                            state = homeState,
                                            isRefreshing = isHomeRefreshing,
                                            pagerState = homePagerState,
                                            pagerEnabled = detailRequest == null && readerRequest == null,
                                            liftedAlbumId = detailRequest
                                                ?.takeIf {
                                                    it.origin == AlbumDetailOrigin.HOME && it.sourceBounds != null
                                                }
                                                ?.album
                                                ?.id,
                                            onLoadMore = { categoryId ->
                                                val content = homeState as? HomeUiState.Content
                                                val category = content?.categories?.firstOrNull { it.id == categoryId }
                                                if (
                                                    category != null &&
                                                    !category.isLoadingMore &&
                                                    !category.endReached &&
                                                    !isHomeRefreshing &&
                                                    pendingLoadMoreCategoryId == null
                                                ) {
                                                    homeState = content.copy(
                                                        categories = content.categories.map { current ->
                                                            if (current.id == categoryId) {
                                                                current.copy(isLoadingMore = true, loadMoreError = null)
                                                            } else {
                                                                current
                                                            }
                                                        },
                                                    )
                                                    pendingLoadMoreCategoryId = categoryId
                                                }
                                            },
                                            onAlbumSelected = { album, sourceBounds ->
                                                if (detailRequest == null) {
                                                    detailRequest = AlbumDetailTransitionRequest(
                                                        album = album,
                                                        sourceBounds = sourceBounds,
                                                        origin = AlbumDetailOrigin.HOME,
                                                    )
                                                }
                                            },
                                            onRefresh = {
                                                if (!isHomeRefreshing && homeState is HomeUiState.Content) {
                                                    pendingLoadMoreCategoryId = null
                                                    isHomeRefreshing = true
                                                    homeRequestId++
                                                }
                                            },
                                            onRetry = {
                                                if (homeState !is HomeUiState.Loading) {
                                                    homeState = HomeUiState.Loading
                                                    homeRequestId++
                                                }
                                            },
                                        )
                                        }
                                        // 玻璃下拉弹窗宿主：与顶栏 anchor 按钮同处一个 BoxScope。
                                        GlassIconDropdownMenu(
                                            show = homeMenuShow,
                                            onDismissRequest = { homeMenuShow = false },
                                            anchor = homeMenuAnchor,
                                            anchorContent = { Icon(MiuixIcons.MoreCircle, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                            entries = listOf(DropdownEntry(items = listOf(
                                                DropdownItem(text = "每周必看", summary = "按期刊浏览精选作品", onClick = { navigateAccount(JmxRoute.WEEKLY) }),
                                                DropdownItem(text = "排行榜", summary = "日榜、周榜、月榜与总榜", onClick = { navigateAccount(JmxRoute.RANKING) }),
                                            ))),
                                            backdrop = pageBackdrop,
                                        )
                                        }
                                    }
                                    1 -> BookshelfScreen(
                                        innerPadding = PaddingValues(
                                            bottom = outerPadding.calculateBottomPadding(),
                                        ),
                                        repository = bookshelfRepository,
                                        detailRepository = detailRepository,
                                        accountDataRepository = accountDataRepository,
                                        homeRepository = homeRepository,
                                        authenticated = accountProfile != null,
                                        onRequireLogin = ::requestLogin,
                                        revision = bookshelfRevision,
                                        liftedAlbumId = detailRequest
                                            ?.takeIf {
                                                it.origin == AlbumDetailOrigin.BOOKSHELF && it.sourceBounds != null
                                            }
                                            ?.album
                                            ?.id,
                                        onAlbumSelected = { album, sourceBounds ->
                                            if (detailRequest == null) {
                                                detailRequest = AlbumDetailTransitionRequest(
                                                    album = album,
                                                    sourceBounds = sourceBounds,
                                                    origin = AlbumDetailOrigin.BOOKSHELF,
                                                )
                                            }
                                        },
                                        onOpenGroupOrder = {
                                            navigateAccount(JmxRoute.GROUP_ORDER)
                                        },
                                        pendingGroupId = pendingBookshelfGroupId,
                                        onPendingGroupConsumed = { pendingBookshelfGroupId = null },
                                        updateRecords = albumUpdateRecords,
                                        scanningUpdates = scanningAlbumUpdates,
                                        onConfirmUpdates = albumUpdateCenter::acknowledgeBookshelf,
                                        onRefresh = {
                                            // 下拉刷新走强制扫描：用户明确要求"现在就看"，
                                            // 不能被最小扫描间隔挡住。
                                            val result = albumUpdateCenter.scan(
                                                includeFavorites = accountProfile != null,
                                                force = true,
                                            )
                                            if (result != null && !result.completed) error("更新检查部分完成，请稍后重试")
                                        },
                                    )
                                    else -> {
                                        val pageBackdrop = rememberBarBackdrop()
                                        val accountScrollBehavior = MiuixScrollBehavior()
                                        Scaffold(
                                        modifier = Modifier.fillMaxSize().nestedScroll(accountScrollBehavior.nestedScrollConnection),
                                        containerColor = Color.Transparent,
                                        topBar = {
                                            JmxGlassTopBar(
                                                scrollBehavior = accountScrollBehavior,
                                                title = "我的",
                                                backdrop = pageBackdrop,
                                                actions = {
                                                    GlassIconButton(onClick = { navigateAccount(JmxRoute.SETTINGS) }) {
                                                        Icon(
                                                            imageVector = MiuixIcons.Settings,
                                                            contentDescription = "设置",
                                                            tint = MiuixTheme.colorScheme.onSurface,
                                                        )
                                                    }
                                                },
                                            )
                                        },
                                    ) { pagePadding ->
                                        AccountScreen(
                                            innerPadding = PaddingValues(
                                                top = pagePadding.calculateTopPadding(),
                                                bottom = outerPadding.calculateBottomPadding(),
                                            ),
                                            backdrop = pageBackdrop,
                                            profile = accountProfile,
                                            imageHost = homeRepository.currentImageHost,
                                            onLoginRequested = ::requestLogin,
                                            onLogout = {
                                                accountRepository.logout()
                                                accountProfile = null
                                                loginFailure = null
                                            },
                                            onFavorites = { openProtectedAccountPage(JmxRoute.FAVORITES) },
                                            onHistory = { openProtectedAccountPage(JmxRoute.HISTORY) },
                                            onDaily = { openProtectedAccountPage(JmxRoute.DAILY) },
                                            onAbout = { navigateAccount(JmxRoute.ABOUT) },
                                            onDownloads = { navigateAccount(JmxRoute.DOWNLOADS) },
                                            // 只数收藏里的更新：仅在书架、没被收藏的漫画不该让收藏冒红点。
                                            // release 下 albumUpdateRecords 恒为空，角标自然不显示。
                                            favoriteUpdateCount = albumUpdateRecords
                                                .let { countPendingFavorites(it, albumFavoriteIds) },
                                        )
                                        }
                                    }
                                    }
                                }
                                    }
                                }
                            }
                        }
                        JmxRoute.DOWNLOADS -> OfflineDownloadsScreen(
                            state = OfflineDownloadsUiState(
                                items = offlineAlbums.map { it.toDownloadUiModel() },
                                loading = !offlineReady,
                                error = offlineError,
                                busy = offlineBusy,
                            ),
                            onBack = ::navigateAccountBack,
                            onRetry = { downloadOperation { offlineManager.retryInitialization() } },
                            onAlbumClick = { album, bounds ->
                                if (detailRequest == null) downloadOperation {
                                    val manifest = offlineManager.readerManifest(album.id)
                                    if (manifest != null) {
                                        detailOfflineManifest = manifest
                                        detailRequest = AlbumDetailTransitionRequest(album, bounds, AlbumDetailOrigin.DOWNLOADS)
                                    }
                                }
                            },
                            onDelete = { ids -> downloadOperation { offlineManager.delete(ids) } },
                            onExport = { exportIds = it },
                            onPause = { id -> downloadOperation { offlineManager.pause(setOf(id)) } },
                            onResume = { id -> downloadOperation { offlineManager.resume(setOf(id)) } },
                            onRetryDownload = { id -> downloadOperation { offlineManager.resume(setOf(id)) } },
                            onRetryDownloads = { ids -> downloadOperation { offlineManager.resume(ids) } },
                            liftedAlbumId = detailRequest?.takeIf { it.origin == AlbumDetailOrigin.DOWNLOADS && it.sourceBounds != null }?.album?.id,
                        )
                        JmxRoute.WEEKLY, JmxRoute.RANKING -> DiscoveryScreen(
                            kind = if (route == JmxRoute.WEEKLY) DiscoveryKind.WEEKLY else DiscoveryKind.RANKING,
                            repository = discoveryRepository,
                            onBack = ::navigateAccountBack,
                            onAlbumSelected = { album, bounds ->
                                if (detailRequest == null) detailRequest = AlbumDetailTransitionRequest(album, bounds, AlbumDetailOrigin.DISCOVERY)
                            },
                            liftedAlbumId = detailRequest?.takeIf { it.origin == AlbumDetailOrigin.DISCOVERY && it.sourceBounds != null }?.album?.id,
                        )
                        JmxRoute.ABOUT -> AboutScreen(
                            innerPadding = PaddingValues(),
                            onBack = ::navigateAccountBack,
                            onThirdParty = { navigateAccount(JmxRoute.THIRD_PARTY) },
                        )
                        // 分组序列自带顶栏（下拉菜单 + 完成），套不进下面 else 里那个通用顶栏。
                        JmxRoute.GROUP_ORDER -> BookshelfGroupOrderScreen(
                            innerPadding = PaddingValues(),
                            repository = bookshelfRepository,
                            onBack = {
                                // 顺序可能被改过，回书架时让它重新读一遍分组。
                                bookshelfRevision++
                                navigateAccountBack()
                            },
                            onLocateGroup = { groupId ->
                                pendingBookshelfGroupId = groupId
                                bookshelfRevision++
                                navigateAccountBack()
                            },
                        )
                        else -> {
                            val pageBackdrop = rememberBarBackdrop()
                            Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            topBar = {
                                // Favorites owns its real Scaffold.topBar; this parent is only a popup host.
                                // Its fallback status-bar padding is not inherited by the favorites screen.
                                if (route != JmxRoute.FAVORITES) {
                                BlurredBar(
                                    backdrop = pageBackdrop,
                                    style = topBarBlurStyle,
                                ) {
                                    SmallTopAppBar(
                                        title = if (route == JmxRoute.HISTORY && historyRemoval.selecting) {
                                            "已选择 ${historyRemoval.selectedIds.size} 部"
                                        } else {
                                            route.title
                                        },
                                        color = if (pageBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                                        navigationIcon = {
                                            IconButton(
                                                onClick = {
                                                    if (route == JmxRoute.HISTORY && historyRemoval.selecting) {
                                                        historyRemoval.cancel()
                                                    } else {
                                                        navigateAccountBack()
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = MiuixIcons.Back,
                                                    contentDescription = "返回",
                                                    tint = MiuixTheme.colorScheme.onBackground,
                                                )
                                            }
                                        },
                                        actions = {
                                            if (route == JmxRoute.HISTORY) HistoryRemovalActions(historyRemoval)
                                        },
                                    )
                                }
                                }
                            },
                        ) { innerPadding ->
                            when (route) {
                                JmxRoute.FAVORITES,
                                JmxRoute.HISTORY,
                                -> AccountCollectionScreen(
                                    innerPadding = if (route == JmxRoute.FAVORITES) PaddingValues() else innerPadding,
                                    backdrop = pageBackdrop,
                                    kind = if (route == JmxRoute.FAVORITES) {
                                        AccountCollectionKind.FAVORITES
                                    } else {
                                        AccountCollectionKind.HISTORY
                                    },
                                    repository = accountDataRepository,
                                    selection = favoriteSelection.takeIf { route == JmxRoute.FAVORITES },
                                    historyRemoval = historyRemoval.takeIf { route == JmxRoute.HISTORY },
                                    sessionRevision = accountSessionRevision,
                                    favoriteOrder = favoriteSortOrder,
                                    favoriteDirection = favoriteSortDirection,
                                    updateRecords = albumUpdateRecords,
                                    liftedAlbumId = detailRequest
                                        ?.takeIf {
                                            it.origin == AlbumDetailOrigin.ACCOUNT && it.sourceBounds != null
                                        }
                                        ?.album
                                        ?.id,
                                    onAlbumSelected = { album, sourceBounds ->
                                        if (detailRequest == null) {
                                            detailRequest = AlbumDetailTransitionRequest(
                                                album = album,
                                                sourceBounds = sourceBounds,
                                                origin = AlbumDetailOrigin.ACCOUNT,
                                            )
                                        }
                                    },
                                    onRequireLogin = {
                                        pendingProtectedPage = route
                                        requestLogin()
                                    },
                                    title = route.title.takeIf { route == JmxRoute.FAVORITES },
                                    onBack = ::navigateAccountBack.takeIf { route == JmxRoute.FAVORITES },
                                    onFavoriteOrderSelected = {
                                        favoriteSortOrder = it
                                        settingsRepository.setFavoriteSortOrder(it)
                                    },
                                    onFavoriteDirectionSelected = {
                                        favoriteSortDirection = it
                                        settingsRepository.setFavoriteSortDirection(it)
                                    },
                                )
                                JmxRoute.DAILY -> accountProfile?.let {
                                    DailyCheckScreen(
                                        innerPadding = innerPadding,
                                        profile = it,
                                        repository = accountDataRepository,
                                        onRequireLogin = {
                                            pendingProtectedPage = route
                                            requestLogin()
                                        },
                                    )
                                } ?: AccountScreen(
                                    innerPadding = innerPadding,
                                    profile = null,
                                    imageHost = homeRepository.currentImageHost,
                                    onLoginRequested = ::requestLogin,
                                    onLogout = {},
                                    onFavorites = { openProtectedAccountPage(JmxRoute.FAVORITES) },
                                    onHistory = { openProtectedAccountPage(JmxRoute.HISTORY) },
                                    onDaily = { openProtectedAccountPage(JmxRoute.DAILY) },
                                    onAbout = { navigateAccount(JmxRoute.ABOUT) },
                                            onDownloads = { navigateAccount(JmxRoute.DOWNLOADS) },
                                )
                                JmxRoute.THIRD_PARTY -> ThirdPartyListScreen(innerPadding)
                                JmxRoute.SETTINGS -> SettingsScreen(
                                    innerPadding = innerPadding,
                                    backdrop = pageBackdrop,
                                    repository = settingsRepository,
                                    themeMode = themeMode,
                                    onThemeModeChanged = onThemeModeChanged,
                                    autoCheckIn = autoCheckIn,
                                    onAutoCheckInChanged = {
                                        autoCheckIn = it
                                        settingsRepository.setAutoCheckInEnabled(it)
                                    },
                                    autoCheckUpdates = updateState.autoCheckEnabled,
                                    checkingForUpdates = updateState.checking,
                                    currentVersion = updateManager.localVersionName,
                                    onAutoCheckUpdatesChanged = updateManager::setAutoCheckEnabled,
                                    onCheckForUpdates = {
                                        coroutineScope.launch {
                                            updateManager.checkForUpdates(manual = true)
                                        }
                                    },
                                    onImageHostChanged = { homeRequestId++ },
                                    onContentLanguageChanged = {
                                        // 简繁由服务端渲染后返回，已加载的标题/简介/标签不会自行变化，
                                        // 必须像切换图源那样丢弃当前内容重新请求。
                                        homeRequestId++
                                        bookshelfRevision++
                                        accountSessionRevision++
                                    },
                                    onLiquidGlassNavBarChanged = { liquidGlassNavBar = it },
                                    onFloatingNavBarStyleChanged = { floatingNavBarStyle = it },
                                    comicUpdateSummary = albumUpdateSummary,
                                    scanningComicUpdates = scanningAlbumUpdates,
                                    onScanComicUpdates = {
                                        coroutineScope.launch {
                                            val result = albumUpdateCenter.scan(
                                                includeFavorites = accountProfile != null,
                                                force = true,
                                            )
                                            if (result != null && !result.completed) error("更新检查部分完成，请稍后重试")
                                        }
                                    },
                                    onSimulateComicUpdates = {
                                        albumUpdateCenter.simulateUpdates(
                                            albums = SIMULATED_UPDATE_ALBUMS,
                                            chapters = SIMULATED_UPDATE_CHAPTERS,
                                        )
                                    },
                                    onClearComicUpdates = albumUpdateCenter::clearAllPending,
                                )
                                JmxRoute.MAIN,
                                JmxRoute.WEEKLY,
                                JmxRoute.RANKING,
                                JmxRoute.ABOUT,
                                JmxRoute.GROUP_ORDER,
                                JmxRoute.DOWNLOADS,
                                -> Unit
                            }
                        }
                        }
                    }
                    }
                }
            }

        // HyperOS 4 玻璃搜索浮层（对齐 VNDB）：底栏尾部玻璃钮或顶栏搜索图标展开，
        // 输入即搜。覆盖层自身完成展开/收起动画与返回拦截，输入框状态外置所以详情页
        // 可以预填关键词跳进来。
        JmxGlassSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = {
                searchExpanded = false
                searchQueryState.clearText()
            },
            scrollMaterialThreshold = 12.dp,
            queryState = searchQueryState,
            label = "搜索标题、标签或JM车号",
            scrollOffset = {
                when {
                    searchGridState.layoutInfo.totalItemsCount == 0 -> 0f
                    searchGridState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                    else -> searchGridState.firstVisibleItemScrollOffset.toFloat()
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(5f),
        ) {
            ComicSearchOverlayContent(
                queryState = searchQueryState,
                gridState = searchGridState,
                homeRepository = homeRepository,
                manageSystemBar = detailRequest == null && readerRequest == null,
                liftedAlbumId = detailRequest
                    ?.takeIf {
                        it.origin == AlbumDetailOrigin.SEARCH && it.sourceBounds != null
                    }
                    ?.album
                    ?.id,
                onAlbumSelected = { album, sourceBounds ->
                    if (detailRequest == null) {
                        detailRequest = AlbumDetailTransitionRequest(
                            album = album,
                            sourceBounds = sourceBounds,
                            origin = AlbumDetailOrigin.SEARCH,
                        )
                    }
                },
            )
        }

        // 点开就算"看过"：用户要求不必真的阅读。这里先按已知话数清掉提示，
        // 详情加载完还会用更准的章节数再对一次账（onChaptersLoaded）。
        LaunchedEffect(detailRequest?.album?.id) {
            detailRequest?.album?.id?.let { albumUpdateCenter.markSeen(it) }
        }

        val offlineDetailVersion = offlineAlbums.firstOrNull { it.id == detailRequest?.album?.id }
            ?.let { item -> item.chapters.map { it.id to it.completed } }
        LaunchedEffect(detailRequest?.album?.id, offlineDetailVersion) {
            val request = detailRequest
            if (request?.origin == AlbumDetailOrigin.DOWNLOADS) {
                detailOfflineManifest = offlineManager.readerManifest(request.album.id)
            }
        }

        detailRequest?.let { request ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(6f),
            ) {
                AlbumDetailTransitionHost(
                    request = request,
                    repository = detailRepository,
                    favoriteRepository = accountDataRepository,
                    sessionRevision = accountSessionRevision,
                    offlineAlbum = if (request.origin == AlbumDetailOrigin.DOWNLOADS) offlineAlbums.firstOrNull { it.id == request.album.id } else null,
                    offlineManifest = if (request.origin == AlbumDetailOrigin.DOWNLOADS) detailOfflineManifest else null,
                    onDownload = ::requestDownload,
                    readerActive = readerRequest != null,
                    authenticated = accountProfile != null,
                    onRequireLogin = ::requestLogin,
                    bookshelfRepository = bookshelfRepository,
                    onBookshelfChanged = { bookshelfRevision++ },
                    onFavoriteChanged = { added ->
                        accountSessionRevision++
                        accountProfile?.let { profile ->
                            val current = profile.currentFavoriteCount ?: 0
                            val maximum = profile.maxFavoriteCount ?: Int.MAX_VALUE
                            val updated = profile.copy(
                                currentFavoriteCount = (current + if (added) 1 else -1)
                                    .coerceIn(0, maximum),
                            )
                            accountProfile = updated
                            accountRepository.update(updated)
                        }
                    },
                    onSearchRequested = { query ->
                        // 详情页点标签/作者：预填进输入框再展开浮层，首帧即搜（不等防抖）。
                        searchQueryState.setTextAndPlaceCursorAtEnd(query)
                        while (routeStack.size > 1) routeStack.removeAt(routeStack.lastIndex)
                        searchExpanded = true
                    },
                    onStartReading = { readerRequest = it },
                    onDismiss = { detailRequest = null },
                    onChaptersLoaded = { albumId, chapterCount ->
                        albumUpdateCenter.markSeen(albumId, chapterCount)
                    },
                )
            }
        }

        readerRequest?.let { request ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f),
            ) {
                ComicReaderScreen(
                    request = request,
                    repository = readerRepository,
                    onProgress = { progress ->
                        if (request.source is ReaderResourceSource.Offline) offlineProgress.save(progress)
                        bookshelfRepository.recordProgress(
                            albumId = progress.album.id,
                            chapterId = progress.chapterId,
                            chapterName = progress.chapterName,
                            pageIndex = progress.pageIndex,
                            pageCount = progress.pageCount,
                        )
                    },
                    onBack = {
                        readerRequest = null
                        bookshelfRevision++
                    },
                )
            }
        }

        DownloadExportDialogs(manager = offlineManager, selectedIds = exportIds, onDismiss = { exportIds = null })

        AccountLoginDialog(
            show = showLogin,
            initialUsername = accountRepository.lastUsername(),
            submitting = loginSubmitting,
            failure = loginFailure,
            onDismiss = {
                if (!loginSubmitting) {
                    showLogin = false
                    loginFailure = null
                }
            },
            onSubmit = { username, password ->
                if (!loginSubmitting) {
                    loginSubmitting = true
                    loginFailure = null
                    coroutineScope.launch {
                        try {
                            when (val result = accountRepository.login(username, password)) {
                                is JmxResult.Success -> {
                                    accountProfile = result.value
                                    accountSessionRevision++
                                    showLogin = false
                                    pendingProtectedPage?.let(::navigateAccount)
                                    pendingProtectedPage = null
                                }
                                is JmxResult.Failure -> {
                                    val userMessage = result.error.toUserMessage()
                                    loginFailure = LoginUiFailure(
                                        title = userMessage.title,
                                        message = "${userMessage.userMessage}\n详细信息：${result.error.toUiMessage()}",
                                    )
                                }
                            }
                        } catch (cancellation: kotlinx.coroutines.CancellationException) {
                            throw cancellation
                        } catch (error: Throwable) {
                            // 兜底：登录路径中任何未被 JmxResult 包裹的异常都在此转为可见的登录错误，
                            // 而非让协程未捕获异常直接使 App 闪退。
                            loginFailure = LoginUiFailure(
                                title = "登录失败",
                                message = error.message ?: "发生未知错误，请稍后重试。",
                            )
                        } finally {
                            loginSubmitting = false
                        }
                    }
                }
            },
        )

        AppUpdateDialog(
            info = updateState.availableUpdate,
            launchingDownload = updateState.launchingDownload,
            onLater = updateManager::dismissUpdate,
            onUpdate = {
                val info = updateState.availableUpdate ?: return@AppUpdateDialog
                coroutineScope.launch {
                    val url = updateManager.resolveDownloadUrl(info)
                    runCatching { uriHandler.openUri(url) }
                        .onSuccess { updateManager.dismissUpdate() }
                        .onFailure { updateManager.reportDownloadLaunchFailure() }
                }
            },
        )
        UpdateResultDialog(
            message = updateState.resultMessage,
            onDismiss = updateManager::dismissResultMessage,
        )
    }
}

@Composable
private fun useNavigationRail(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        val width = size.width.toDp()
        val height = size.height.toDp()
        shouldUseNavigationRail(width.value, height.value)
    }
}

/** 侧边栏已经占住窗口起始侧的挖孔和导航条，内容区不要再垫一次。 */
@Composable
private fun navigationRailStartInsets(): WindowInsets =
    WindowInsets.displayCutout.only(WindowInsetsSides.Start)
        .union(WindowInsets.navigationBars.only(WindowInsetsSides.Start))

private data class JmxTab(
    val label: String,
    val icon: ImageVector,
    /** HyperOS 4 玻璃底栏（OS4 样式）使用的玻璃图标。 */
    val glassIcon: ImageVector,
)

private const val ACCOUNT_TAB_INDEX = 2
private val AUTO_CHECK_IN_RETRY_DELAYS_MILLIS = longArrayOf(0L, 15_000L, 45_000L)
