package app.workshopmanager.ui.author

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.data.AuthorController
import app.workshopmanager.data.AuthorState
import app.workshopmanager.i18n.I18n
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import kotlinx.coroutines.CancellationException

/** The tag filter of the game being shown. */
internal class AuthorFilter(
    val filter: TagFilter,
    val sections: List<TagGroup>,
    val loading: Boolean,
    val apply: (TagFilter) -> Unit,
)

/** The app's current game uses discover's filter, so a choice made on either page shows on both. */
@Composable
internal fun rememberAuthorFilter(store: AppStore, controller: AuthorController, state: AuthorState): AuthorFilter {
    val feed by store.discover.feed.collectAsStateWithLifecycle()
    val current = store.settings.collectAsStateWithLifecycle().value.appId
    val appId = state.appId
    // Sections are fetched per language, so a language switch has to fetch them again.
    val language = I18n.language.value
    val own by produceState<Pair<Int, List<TagGroup>>?>(null, appId, current, language) {
        if (appId != current) {
            value = appId to try {
                store.tagCatalog.load(appId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                store.session.log.add("读取分组标签失败：${e.message}")
                emptyList()
            }
        }
    }
    if (appId == current) {
        return AuthorFilter(feed.filter, feed.sections, feed.sectionsLoading, store.discover::filterBy)
    }
    val sections = own?.takeIf { it.first == appId }?.second
    return AuthorFilter(state.filters[appId] ?: TagFilter(), sections.orEmpty(), sections == null) {
        controller.filterBy(appId, it)
    }
}

/** Opens the same tag sheet as the discover page. */
@Composable
internal fun FilterButton(filter: TagFilter, onOpen: () -> Unit) {
    FilterChip(
        selected = !filter.isEmpty,
        onClick = onOpen,
        label = { Text(if (filter.isEmpty) t("筛选") else t("筛选 {0}", filter.size)) },
        leadingIcon = { Icon(Icons.Rounded.Tune, null) },
        shape = CircleShape,
    )
}
