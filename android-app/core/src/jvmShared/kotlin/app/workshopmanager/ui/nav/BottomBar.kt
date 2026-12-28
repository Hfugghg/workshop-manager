package app.workshopmanager.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import app.workshopmanager.i18n.t

enum class Tab(val label: String, val icon: ImageVector) {
    Discover("发现", Icons.Rounded.Explore),
    Games("游戏库", Icons.Rounded.SportsEsports),
    Subscriptions("订阅", Icons.Rounded.Bookmarks),
    Downloads("下载", Icons.Rounded.Download),
    Me("我的", Icons.Rounded.Person),
}

/** The wide-window counterpart of [BottomBar]. */
@Composable
fun SideRail(selected: Tab, pending: Int, onSelect: (Tab) -> Unit) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Tab.entries.forEach { tab ->
            NavigationRailItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = {
                    BadgedBox(badge = { if (tab == Tab.Downloads && pending > 0) Badge { Text("$pending") } }) {
                        Icon(tab.icon, t(tab.label))
                    }
                },
                label = { Text(t(tab.label)) },
            )
        }
    }
}

/** How much of the bottom of a tab page lies behind the bar; scrolling content pads by it. */
val LocalBarPadding = compositionLocalOf { 0.dp }

private val BarContentHeight = 60.dp

/** The height of a bottom bar, including the system navigation below it. */
@Composable
fun barHeight(): Dp = BarContentHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Frosted glass over whatever [haze] is the source of. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.frosted(haze: HazeState): Modifier =
    hazeEffect(haze, HazeMaterials.thin(MaterialTheme.colorScheme.surfaceContainer))

/** A lower bar than Material's, running under the system navigation. */
@Composable
internal fun CompactBar(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.windowInsetsPadding(WindowInsets.navigationBars).fillMaxWidth().height(BarContentHeight)
            .selectableGroup(),
        content = content,
    )
}

/** An equal share of a [CompactBar]; the icon moves up to make room when the label appears. */
@Composable
internal fun RowScope.BarItem(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
    showLabel: Boolean = selected,
    icon: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val pill by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent)
    val tint = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        selected -> colors.onSecondaryContainer
        else -> colors.onSurfaceVariant
    }
    Column(
        Modifier.weight(1f).fillMaxHeight()
            .selectable(selected, enabled = enabled, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint) {
            Box(Modifier.size(56.dp, 30.dp).clip(CircleShape).background(pill), Alignment.Center) { icon() }
            AnimatedVisibility(showLabel) {
                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

/** Full-width frosted-glass tab bar; only the selected tab shows its label, under a raised icon. */
@Composable
fun BottomBar(haze: HazeState, selected: Tab, pending: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    CompactBar(modifier.frosted(haze)) {
        Tab.entries.forEach { tab ->
            BarItem(
                label = t(tab.label),
                selected = tab == selected,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(tab)
                },
            ) {
                BadgedBox(badge = { if (tab == Tab.Downloads && pending > 0) Badge { Text("$pending") } }) {
                    // The visible label already names the selected tab.
                    Icon(tab.icon, t(tab.label).takeIf { tab != selected })
                }
            }
        }
    }
}

/**
 * Hides the bar while a page is scrolled further down and brings it back on the way up; where
 * scrolling stops, it stays as it is. Only movement the page actually made counts.
 */
internal class BarScroll : NestedScrollConnection {
    var shown by mutableStateOf(true)
    private var travel = 0f

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val y = consumed.y
        if (y != 0f) {
            // Start over on a change of direction, so that a finger's jitter does nothing.
            travel = if (travel * y < 0) y else travel + y
            if (travel < -THRESHOLD) shown = false
            if (travel > THRESHOLD) shown = true
        }
        return Offset.Zero
    }

    private companion object {
        const val THRESHOLD = 24f
    }
}
