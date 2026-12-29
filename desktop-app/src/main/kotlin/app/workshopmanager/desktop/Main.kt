package app.workshopmanager.desktop

import androidx.compose.foundation.isSystemInDarkTheme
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
import app.workshopmanager.i18n.t
import app.workshopmanager.log.CrashLog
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
    val lock = runCatching {
        RandomAccessFile(File(platform.dataDir, "instance.lock"), "rw").channel.tryLock()
    }.getOrElse {
        JOptionPane.showMessageDialog(null, t("无法创建单实例锁文件：{0}", it.message ?: it.javaClass.simpleName))
        exitProcess(1)
    }
    if (lock == null) {
        JOptionPane.showMessageDialog(null, t("Workshop Manager 已经在运行。"))
        exitProcess(0)
    }

    val store = AppStore(platform)
    // A crash otherwise leaves no trace: the process just disappears.
    CrashLog.install(platform.dataDir, "desktop", recent = { store.session.log.lines.value })
    CrashLog.latest(platform.dataDir)?.let { store.session.log.add(t("上次崩溃日志：{0}", it.name)) }
    SingletonImageLoader.setSafe { context ->
        newImageLoader(context, listOf(GifDecoderFactory())) { store.session.httpClient }
    }
    // A Workshop link may be passed on the command line.
    args.firstNotNullOfOrNull(WorkshopLinks::parseItemId)?.let { store.pendingLink.value = it }

    application {
        val window = rememberWindowState(size = DpSize(1280.dp, 840.dp))
        val ui = remember { DesktopPlatformUi(platform.paths, window) }
        val shell = remember {
            DesktopShell { file ->
                // explorer.exe/xdg-open can fail (missing, locked, sandboxed); never crash on a click.
                runCatching { reveal(file) }
                    .onFailure { store.message(t("无法在文件夹中显示：{0}", it.message ?: it.javaClass.simpleName)) }
            }
        }
        Window(
            onCloseRequest = ::exitApplication,
            title = "Workshop Manager",
            icon = AppIcon,
            state = window,
            onKeyEvent = { it.type == KeyEventType.KeyUp && it.key == Key.Escape && ui.back() },
        ) {
            this.window.minimumSize = Dimension(420, 600)
            ui.frame = this.window
            val settings by store.settings.collectAsStateWithLifecycle()
            val dark = settings.themeMode.isDark(isSystemInDarkTheme())
            ThemedTitleBar(this.window, dark)
            CompositionLocalProvider(LocalPlatformUi provides ui) {
                AppTheme(dynamicColor = false, dark = dark) {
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
