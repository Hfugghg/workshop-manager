package app.workshopmanager

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.workshopmanager.download.DownloadService
import app.workshopmanager.i18n.t
import app.workshopmanager.platform.AndroidPlatformUi
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.nav.AppRoot
import app.workshopmanager.ui.notice.NoticeGate
import app.workshopmanager.ui.theme.AppTheme
import app.workshopmanager.workshop.WorkshopLinks

class MainActivity : ComponentActivity() {
    private val store get() = (application as App).store

    private val notificationRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onStart() {
        super.onStart()
        // Restarts the service for a queue restored after the process was killed.
        store.downloads.startService()
    }

    /** Asks for the notification permission the first time there is something to download. */
    private fun askForNotificationsOnDownload() {
        if (Build.VERSION.SDK_INT < 33) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                store.downloads.tasks.first { tasks -> tasks.any { it.active } }
                if (!askedForNotifications) {
                    askedForNotifications = true
                    notificationRequest.launch(permission)
                }
            }
        }
    }

    private var askedForNotifications = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askForNotificationsOnDownload()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle()
            val dark = settings.themeMode.isDark(isSystemInDarkTheme())
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CompositionLocalProvider(LocalPlatformUi provides remember { AndroidPlatformUi(this) }) {
                AppTheme(settings.dynamicColor, dark) {
                    if (settings.noticeAccepted) {
                        AppRoot(store)
                    } else {
                        NoticeGate(
                            onAccept = { store.updateSettings { it.copy(noticeAccepted = true) } },
                            onDecline = ::finishAndRemoveTask,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        // A tapped download notification opens the queue instead of whatever page was last shown.
        if (intent.getBooleanExtra(DownloadService.EXTRA_OPEN_DOWNLOADS, false)) {
            store.openDownloads.value = true
        }
        val text = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        } ?: return
        val id = WorkshopLinks.parseItemId(text)
        if (id != null) store.pendingLink.value = id else store.message(t("链接里没有工坊物品 ID"))
    }
}
