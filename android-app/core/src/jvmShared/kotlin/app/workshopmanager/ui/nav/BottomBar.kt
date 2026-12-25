package app.workshopmanager.ui.nav

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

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
                        Icon(tab.icon, tab.label)
                    }
                },
                label = { Text(tab.label) },
            )
        }
    }
}

/** How much of the bottom of a tab page lies behind the bar; scrolling content pads by it. */
val LocalBarPadding = compositionLocalOf { 0.dp }

/** The height of a bottom bar, including the system navigation below it. */
@Composable
fun barHeight(): Dp = 80.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Frosted glass over whatever [haze] is the source of. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.frosted(haze: HazeState): Modifier =
    hazeEffect(haze, HazeMaterials.thin(MaterialTheme.colorScheme.surfaceContainer))

/** Full-width frosted-glass tab bar with every tab labelled. */
@Composable
fun BottomBar(haze: HazeState, selected: Tab, pending: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    NavigationBar(modifier.frosted(haze), containerColor = Color.Transparent) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(tab)
                },
                icon = {
                    BadgedBox(badge = { if (tab == Tab.Downloads && pending > 0) Badge { Text("$pending") } }) {
                        Icon(tab.icon, null)
                    }
                },
                label = { Text(tab.label) },
            )
        }
    }
}
