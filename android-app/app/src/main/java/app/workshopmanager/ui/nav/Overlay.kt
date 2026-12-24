package app.workshopmanager.ui.nav

import app.workshopmanager.workshop.WorkshopItem

/** A screen stacked on top of the tabs. */
sealed interface Overlay {
    val key: String

    data class Detail(val item: WorkshopItem) : Overlay {
        override val key get() = "detail-${item.id}"
    }

    data class Browse(val item: WorkshopItem) : Overlay {
        override val key get() = "browse-${item.id}"
    }

    data object Settings : Overlay {
        override val key = "settings"
    }

    data object SteamSettings : Overlay {
        override val key = "steam-settings"
    }

    data object Logs : Overlay {
        override val key = "logs"
    }

    data object Notice : Overlay {
        override val key = "notice"
    }

    data object Login : Overlay {
        override val key = "login"
    }
}
