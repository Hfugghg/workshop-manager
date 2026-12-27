package app.workshopmanager.ui.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.workshopmanager.workshop.Author
import app.workshopmanager.workshop.WorkshopItem

/** What a detail page has read, kept for as long as it stays on the stack. */
class DetailMemory(initial: WorkshopItem) {
    var item by mutableStateOf(initial)
    var detailsRead = false
    var subscribed by mutableStateOf<Boolean?>(null)
    var author by mutableStateOf<Author?>(null)
    var authorCount by mutableStateOf<Int?>(null)
}
