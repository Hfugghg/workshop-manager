package app.workshopmanager.ui.nav

import androidx.compose.runtime.Composable
import app.workshopmanager.data.AppStore
import app.workshopmanager.workshop.WorkshopItem

/** Pages a desktop window lays out its own way; everything else is shared with the phone. */
interface DesktopPages {
    @Composable
    fun Sidebar(store: AppStore, selected: Tab, pending: Int, onSelect: (Tab) -> Unit, onSettings: () -> Unit)

    @Composable
    fun Subscriptions(
        store: AppStore,
        onOpen: (WorkshopItem) -> Unit,
        onBrowse: (WorkshopItem) -> Unit,
        onPickGame: () -> Unit,
        onLogin: () -> Unit,
    )
}
