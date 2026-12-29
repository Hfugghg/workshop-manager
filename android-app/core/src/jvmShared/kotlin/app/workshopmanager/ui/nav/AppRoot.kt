@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.workshopmanager.ui.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.BackHandler
import app.workshopmanager.ui.detail.ImageSet
import app.workshopmanager.ui.detail.ImageViewer
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.ui.author.AuthorScreen
import app.workshopmanager.ui.browse.BrowseScreen
import app.workshopmanager.ui.components.LocalAnimatedScope
import app.workshopmanager.ui.components.LocalSharedScope
import app.workshopmanager.ui.components.LocalWideLayout
import app.workshopmanager.ui.detail.DetailScreen
import app.workshopmanager.ui.discover.DiscoverScreen
import app.workshopmanager.ui.downloads.DownloadsScreen
import app.workshopmanager.ui.library.GamesScreen
import app.workshopmanager.ui.login.CodeDialog
import app.workshopmanager.ui.login.LoginScreen
import app.workshopmanager.ui.me.LogsScreen
import app.workshopmanager.ui.me.MeScreen
import app.workshopmanager.ui.me.SteamSettingsScreen
import app.workshopmanager.ui.notice.NoticeScreen
import app.workshopmanager.ui.settings.SettingsScreen
import app.workshopmanager.ui.subscriptions.SubscriptionsScreen
import app.workshopmanager.ui.update.UpdateDialog
import app.workshopmanager.workshop.WorkshopItem
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/** Tabs, the overlay back stack and app-wide dialogs. */
@Composable
fun AppRoot(store: AppStore, desktop: DesktopPages? = null) {
    var tab by rememberSaveable { mutableStateOf(Tab.Discover) }
    var requestedDownloadGame by rememberSaveable { mutableStateOf<Int?>(null) }
    val stack = remember { mutableStateListOf<Overlay>() }
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val link by store.pendingLink.collectAsStateWithLifecycle()
    val openDownloads by store.openDownloads.collectAsStateWithLifecycle()
    LaunchedEffect(openDownloads) {
        if (openDownloads) {
            if (desktop != null) {
                stack.filterIsInstance<Overlay.Author>().forEach { it.controller.close() }
                stack.clear()
            }
            tab = Tab.Downloads
            store.openDownloads.value = false
        }
    }
    val guard by store.session.guard.collectAsStateWithLifecycle()
    val codeRequest by guard.request.collectAsStateWithLifecycle()
    val update by store.updates.update.collectAsStateWithLifecycle()
    val updateDownload by store.updates.download.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    val haze = remember { HazeState() }
    val barScroll = remember { BarScroll() }
    // A new page starts with the bar in view.
    LaunchedEffect(tab) { barScroll.shown = true }
    // A screen's selection actions take the place of the tab bar.
    var selecting by remember { mutableStateOf(false) }
    val saved = rememberSaveableStateHolder()
    // Drawn over the page rather than pushed on the stack, so the page keeps its state.
    var images by remember { mutableStateOf<ImageSet?>(null) }
    val downloaded = tasks.filter { it.status == DownloadStatus.Done }.map { it.itemId }.toSet()
    val pending = tasks.count { it.active }

    fun push(overlay: Overlay) {
        if (stack.lastOrNull()?.key != overlay.key) stack.add(overlay)
    }
    fun pop() {
        (stack.removeLastOrNull() as? Overlay.Author)?.controller?.close()
    }
    // Going to an author who is already further down the stack returns there instead of stacking a copy.
    fun openAuthor(authorId: Long, appId: Int) {
        val index = stack.indexOfLast { it is Overlay.Author && it.controller.authorId == authorId }
        if (index < 0) push(Overlay.Author(store.authorPage(authorId, appId))) else while (stack.lastIndex > index) pop()
    }
    val quickDownload = { item: WorkshopItem ->
        val added = store.downloads.enqueue(item, item.appId.takeIf { it > 0 } ?: store.settings.value.appId)
        store.message(if (added) t("已加入下载队列") else t("已在下载队列中"))
    }
    // A session that was taken over still has its token, so there is nothing to ask for.
    val login = {
        if (store.session.state.value.replaced) {
            store.session.login(store.settings.value.proxy)
        } else {
            push(Overlay.Login)
        }
    }
    val open = { item: WorkshopItem -> push(Overlay.Detail(item)) }
    val browse = { item: WorkshopItem -> push(Overlay.Browse(item)) }

    BackHandler(stack.isNotEmpty() || tab != Tab.Discover) {
        if (stack.isNotEmpty()) pop() else tab = Tab.Discover
    }
    LaunchedEffect(Unit) {
        if (store.session.accounts.value.isEmpty() && !store.session.state.value.active) push(Overlay.Login)
    }
    LaunchedEffect(Unit) {
        store.messages.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(link) {
        val id = link ?: return@LaunchedEffect
        images = null
        push(Overlay.Detail(WorkshopItem(id, 0, t("工坊物品 {0}", id), "")))
        store.pendingLink.value = null
    }

    @Composable
    fun TabContent(current: Tab) {
        when (current) {
            Tab.Discover -> DiscoverScreen(
                store, downloaded, open,
                onQuickDownload = quickDownload,
                onPickGame = { tab = Tab.Games },
            )
            Tab.Games -> GamesScreen(store, onOpenDownloads = { appId ->
                requestedDownloadGame = appId
                tab = Tab.Downloads
            }) {
                store.selectGame(it)
                tab = Tab.Discover
            }
            Tab.Subscriptions -> if (desktop != null && LocalWideLayout.current) {
                desktop.Subscriptions(
                    store, open, browse,
                    onPickGame = { tab = Tab.Games },
                    onLogin = login,
                )
            } else {
                SubscriptionsScreen(
                    store, open,
                    onPickGame = { tab = Tab.Games },
                    onLogin = login,
                    onSelecting = { selecting = it },
                )
            }
            Tab.Downloads -> DownloadsScreen(
                store, open, browse,
                requestedGameId = requestedDownloadGame,
                onRequestedGameHandled = { requestedDownloadGame = null },
            )
            Tab.Me -> MeScreen(
                store,
                onSettings = { push(Overlay.Settings) },
                onSteamSettings = { push(Overlay.SteamSettings) },
                onLogs = { push(Overlay.Logs) },
                onLogin = login,
                onNotice = { push(Overlay.Notice) },
                onAddAccount = { push(Overlay.AddAccount) },
                wideDesktop = desktop != null && LocalWideLayout.current,
            )
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints {
            val desktopSidebar = desktop != null && maxWidth >= 760.dp
            Row(Modifier.fillMaxSize()) {
                if (desktopSidebar) {
                    desktop.Sidebar(store, tab, pending, { selected ->
                        while (stack.isNotEmpty()) pop()
                        tab = selected
                    }) { push(Overlay.Settings) }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    val wide = maxWidth >= 840.dp
                    SharedTransitionLayout {
                        AnimatedContent(
                            targetState = stack.lastOrNull(),
                            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                            contentKey = { it?.key ?: "tabs" },
                            label = "screen",
                        ) { overlay ->
                            CompositionLocalProvider(
                                LocalWideLayout provides wide,
                                LocalSharedScope provides this@SharedTransitionLayout,
                                LocalAnimatedScope provides this@AnimatedContent,
                            ) {
                                saved.SaveableStateProvider(overlay?.key ?: "tabs") {
                                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                                        when (overlay) {
                                            null -> Row {
                                                if (wide && desktop == null) {
                                                    SideRail(tab, pending) { tab = it }
                                                }
                                                Box(Modifier.weight(1f).fillMaxHeight().nestedScroll(barScroll)) {
                                                    val bar = !wide && !desktopSidebar && !selecting
                                                    AnimatedContent(
                                                        tab,
                                                        Modifier.fillMaxSize().hazeSource(haze)
                                                            .background(MaterialTheme.colorScheme.background),
                                                        transitionSpec = {
                                                            fadeIn(tween(220)) togetherWith fadeOut(tween(120))
                                                        },
                                                        label = "tab",
                                                    ) { current ->
                                                        saved.SaveableStateProvider(current.name) {
                                                            val width = when {
                                                                desktop != null && wide && current == Tab.Subscriptions -> Dp.Infinity
                                                                desktop != null && current == Tab.Downloads -> 1280.dp
                                                                else -> current.maxWidth
                                                            }
                                                            CompositionLocalProvider(
                                                                LocalBarPadding provides if (bar) barHeight() else 0.dp,
                                                            ) {
                                                                Box(Modifier.centered(width)) { TabContent(current) }
                                                            }
                                                        }
                                                    }
                                                    androidx.compose.animation.AnimatedVisibility(
                                                        bar && barScroll.shown,
                                                        Modifier.align(Alignment.BottomCenter),
                                                        enter = slideInVertically { it },
                                                        exit = slideOutVertically { it },
                                                    ) {
                                                        BottomBar(haze, tab, pending, { tab = it })
                                                    }
                                                }
                                            }
                                            is Overlay.Browse -> BrowseScreen(store, overlay.item, ::pop)
                                            // Constrains its own content, so that the background fills the window.
                                            Overlay.Login -> LoginScreen(store, ::pop)
                                            Overlay.AddAccount -> LoginScreen(store, ::pop, addingAccount = true)
                                            else -> Box(
                                                Modifier.centered(
                                                    when {
                                                        wide && overlay is Overlay.Author -> 1600.dp
                                                        wide && overlay is Overlay.Detail -> 1200.dp
                                                        else -> 760.dp
                                                    },
                                                ),
                                            ) {
                                                when (overlay) {
                                                    is Overlay.Detail ->
                                                        DetailScreen(store, overlay.memory, ::pop, browse, ::openAuthor) {
                                                            images = it
                                                        }
                                                    is Overlay.Author -> AuthorScreen(
                                                        store, overlay.controller, downloaded, ::pop, open, quickDownload,
                                                    )
                                                    Overlay.Settings -> SettingsScreen(store, ::pop)
                                                    Overlay.SteamSettings -> SteamSettingsScreen(::pop)
                                                    Overlay.Logs -> LogsScreen(store, ::pop)
                                                    Overlay.Notice -> NoticeScreen(::pop)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        images?.let { ImageViewer(it) { images = null } }
        Box(Modifier.fillMaxSize()) {
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = if (desktop != null) 24.dp else 92.dp),
            ) { Snackbar(it) }
        }
    }
    codeRequest?.let { CodeDialog(it, guard::answer) }
    update?.let { found ->
        UpdateDialog(
            update = found,
            currentVersion = store.appVersion,
            download = updateDownload,
            onDismiss = store.updates::dismiss,
            onDownload = {
                if (found.assetUrl != null) {
                    store.updates.startDownload()
                } else {
                    // No verified package for in-app installation: open the release page.
                    runCatching { uriHandler.openUri(found.downloadUrl) }
                        .onFailure { store.message(t("无法打开下载链接：{0}", it.message ?: it.javaClass.simpleName)) }
                }
            },
            onCancelDownload = store.updates::cancelDownload,
            onRetry = store.updates::retryDownload,
            onInstall = store.updates::installReady,
        )
    }
}

/** Keeps a screen from stretching across the whole of a wide window. */
private fun Modifier.centered(maxWidth: Dp) =
    fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = maxWidth).fillMaxWidth()

private val Tab.maxWidth: Dp
    get() = when (this) {
        Tab.Discover -> 1600.dp
        Tab.Games -> 1600.dp
        else -> 880.dp
    }
