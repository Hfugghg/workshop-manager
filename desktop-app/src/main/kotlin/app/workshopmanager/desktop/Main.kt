package app.workshopmanager.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.desktop.DesktopShell
import app.workshopmanager.ui.nav.AppRoot
import app.workshopmanager.ui.newImageLoader
import app.workshopmanager.ui.notice.NoticeGate
import app.workshopmanager.ui.theme.AppTheme
import app.workshopmanager.workshop.WorkshopLinks
import coil3.SingletonImageLoader
import java.awt.Dimension
import java.io.File
import java.io.RandomAccessFile
import javax.swing.JOptionPane
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    // Java ignores the system's proxy settings unless asked; must be set before any networking.
    System.setProperty("java.net.useSystemProxies", "true")
    val platform = DesktopPlatform()
    // Two instances would overwrite each other's download queue. Held until the process exits.
    val lock = RandomAccessFile(File(platform.dataDir, "instance.lock"), "rw").channel.tryLock()
    if (lock == null) {
        JOptionPane.showMessageDialog(null, "Workshop Manager 已经在运行。")
        exitProcess(0)
    }

    val store = AppStore(platform)
    SingletonImageLoader.setSafe { context ->
        newImageLoader(context, listOf(GifDecoderFactory())) { store.session.httpClient }
    }
    // A Workshop link may be passed on the command line.
    args.firstNotNullOfOrNull(WorkshopLinks::parseItemId)?.let { store.pendingLink.value = it }

    application {
        val window = rememberWindowState(size = DpSize(1280.dp, 840.dp))
        val ui = remember { DesktopPlatformUi(platform.paths, window) }
        val shell = remember { DesktopShell { reveal(it) } }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Workshop Manager",
            icon = AppIcon,
            state = window,
            onKeyEvent = { it.type == KeyEventType.KeyUp && it.key == Key.Escape && ui.back() },
        ) {
            this.window.minimumSize = Dimension(420, 600)
            ui.frame = this.window
            ThemedTitleBar(this.window)
            val settings by store.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalPlatformUi provides ui) {
                AppTheme(dynamicColor = false) {
                    if (settings.noticeAccepted) {
                        AppRoot(store, shell)
                    } else {
                        NoticeGate(
                            onAccept = { store.updateSettings { it.copy(noticeAccepted = true) } },
                            onDecline = ::exitApplication,
                        )
                    }
                }
            }
        }
    }
}
