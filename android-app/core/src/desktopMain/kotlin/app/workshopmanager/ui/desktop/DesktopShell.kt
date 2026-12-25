package app.workshopmanager.ui.desktop

import androidx.compose.runtime.Composable
import app.workshopmanager.data.AppStore
import app.workshopmanager.ui.nav.DesktopPages
import app.workshopmanager.ui.nav.Tab
import app.workshopmanager.workshop.WorkshopItem
import java.io.File

/** @param reveal shows a file or folder in the system's file manager. */
class DesktopShell(private val reveal: (File) -> Unit) : DesktopPages {
    @Composable
    override fun Sidebar(
        store: AppStore,
        selected: Tab,
        pending: Int,
        onSelect: (Tab) -> Unit,
        onSettings: () -> Unit,
    ) = DesktopSidebar(store, selected, pending, onSelect, onSettings)

    @Composable
    override fun Subscriptions(
        store: AppStore,
        onOpen: (WorkshopItem) -> Unit,
        onBrowse: (WorkshopItem) -> Unit,
        onPickGame: () -> Unit,
        onLogin: () -> Unit,
    ) = SubscriptionsPage(store, reveal, onOpen, onBrowse, onPickGame, onLogin)
}
