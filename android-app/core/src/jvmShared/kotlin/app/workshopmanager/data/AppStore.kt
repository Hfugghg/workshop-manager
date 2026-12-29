package app.workshopmanager.data

import app.workshopmanager.content.ContentRepository
import app.workshopmanager.i18n.I18n
import app.workshopmanager.download.DownloadManager
import app.workshopmanager.platform.AppPlatform
import app.workshopmanager.steam.OwnedGame
import app.workshopmanager.steam.SteamSession
import app.workshopmanager.steam.messageText
import app.workshopmanager.update.UpdateChecker
import app.workshopmanager.update.UpdateController
import app.workshopmanager.update.UpdateDownloader
import app.workshopmanager.workshop.GameSearch
import app.workshopmanager.workshop.TagCatalog
import app.workshopmanager.workshop.WorkshopApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Process-wide object graph shared by all screens. */
class AppStore(platform: AppPlatform) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences = SettingsStore(platform.preferences("ui"), platform.defaultDownloadThreads)

    val session = SteamSession(platform)
    val api = WorkshopApi(session)
    val downloads = DownloadManager(platform, session, preferences.settings)
    val content = ContentRepository(
        platform.cacheDir, session, api, downloads,
        threads = { preferences.settings.value.downloadThreads },
        cell = { preferences.settings.value.downloadCell },
    )
    val tagCatalog = TagCatalog(platform.cacheDir, session)
    val discover = FeedController(
        scope,
        online = { session.state.value.online },
        api = api,
        settings = preferences.settings,
        tags = tagCatalog,
        languageTag = { I18n.resolved.tag },
        log = session.log::add,
    )
    val subscriptions = SubscriptionsController(
        scope,
        online = { session.state.value.online },
        fetch = api::subscriptions,
        remove = { appId, itemId -> api.setSubscribed(appId, itemId, false) },
        log = session.log::add,
        clock = { System.nanoTime() / 1_000_000 },
        votes = api::votes,
    )
    val settings = preferences.settings
    val appVersion: String = platform.appVersion
    private val updateDownloader = UpdateDownloader(
        client = { session.httpClient },
        cacheDir = platform.cacheDir,
        userAgent = "WorkshopManager/${platform.appVersion}",
    )
    val updates = UpdateController(
        scope = scope,
        settings = preferences.settings,
        check = UpdateChecker(
            client = { session.httpClient },
            currentVersion = platform.appVersion,
            target = platform.updateTarget,
        )::check,
        ignoredVersion = { preferences.ignoredUpdateVersion },
        ignoreVersion = { preferences.ignoredUpdateVersion = it },
        downloadFile = updateDownloader::download,
        install = platform::installUpdate,
        threads = { preferences.settings.value.downloadThreads },
    )
    val gameSearch = GameSearch(session, api)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    /** Set when a Workshop link is shared into the app. */
    val pendingLink = MutableStateFlow<Long?>(null)

    /** Set when a download notification is tapped; the download page consumes it. */
    val openDownloads = MutableStateFlow(false)

    init {
        I18n.set(settings.value.language)
        val proxy = settings.value.proxy
        session.setProxy(proxy)
        if (session.hasSavedToken()) session.login(proxy)
        updates.start()
        scope.launch {
            session.state.map { it.online }.distinctUntilChanged().collect { online ->
                if (online && !discover.feed.value.loaded) discover.refresh()
            }
        }
        scope.launch {
            session.state.map { it.replaced }.distinctUntilChanged().collect { replaced ->
                if (replaced) message(session.state.value.messageText)
            }
        }
        scope.launch {
            session.state.map { it.account }.distinctUntilChanged().collect { account ->
                discover.reset()
                subscriptions.reset()
            }
        }
    }

    fun changeSteamSession(change: () -> Unit) {
        if (session.state.value.active) downloads.pauseAll()
        change()
    }

    fun authorPage(authorId: Long, appId: Int): AuthorController {
        val current = settings.value
        return AuthorController(
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            authorId,
            appId,
            api,
            current.hideMature,
            blocked = { current.blockedTags[it].orEmpty() },
            log = session.log::add,
        )
    }

    fun message(text: String) {
        _messages.tryEmit(text)
    }

    fun updateSettings(change: (Settings) -> Settings) {
        val old = settings.value
        preferences.update(change)
        val new = settings.value
        if (old.proxy != new.proxy) session.setProxy(new.proxy)
        if (old.language != new.language) {
            I18n.set(new.language)
            discover.languageChanged()
        }
        if (old.hideMature != new.hideMature || old.blockedTags != new.blockedTags) discover.refresh()
    }

    fun selectGame(game: OwnedGame) {
        updateSettings { it.copy(appId = game.appId, appName = game.name) }
        discover.reset()
        discover.refresh()
    }
}
