package app.workshopmanager.ui.author

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import app.workshopmanager.ui.detail.DetailMemory
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.Author
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

@Composable
internal fun AuthorAvatar(author: Author?, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        Alignment.Center,
    ) {
        Icon(Icons.Rounded.Person, null, Modifier.size(size * 0.6f))
        author?.avatarUrl?.let { AsyncImage(it, null, Modifier.size(size), contentScale = ContentScale.Crop) }
    }
}

/** The author on an item's page; opens everything they have published. */
@Composable
internal fun AuthorRow(store: AppStore, memory: DetailMemory, authorId: Long, appId: Int, onClick: () -> Unit) {
    val online = store.session.state.collectAsStateWithLifecycle().value.online
    val settings = store.settings.collectAsStateWithLifecycle().value
    // The row works without either of these, so failures are only logged.
    suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: TimeoutCancellationException) {
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        store.session.log.add("读取作者信息失败：${e.message}")
        null
    }
    LaunchedEffect(authorId, online) {
        if (online && memory.author == null) memory.author = attempt { store.api.author(authorId) }
    }
    LaunchedEffect(authorId, appId, online) {
        if (online && memory.authorCount == null) {
            val blocked = settings.blockedTags[appId].orEmpty()
            memory.authorCount = attempt { store.api.authorCount(authorId, appId, settings.hideMature, blocked) }
        }
    }
    val author = memory.author
    val count = memory.authorCount

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            AuthorAvatar(author, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    author?.name ?: t("作者"),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    count?.let { t("本游戏 {0} 个作品", it) } ?: t("查看全部作品"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }
}
