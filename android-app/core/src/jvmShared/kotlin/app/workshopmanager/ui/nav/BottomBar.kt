package app.workshopmanager.ui.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.workshopmanager.ui.components.bounceClick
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

/** Floating frosted-glass tab bar; only the selected tab shows its label. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun BottomBar(haze: HazeState, selected: Tab, pending: Int, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .shadow(24.dp, CircleShape)
            .clip(CircleShape)
            .hazeEffect(haze, HazeMaterials.thin(MaterialTheme.colorScheme.surfaceContainerHigh))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Tab.entries.forEach { tab ->
            val active = tab == selected
            val background by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                label = "tabBackground",
            )
            val content = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                Modifier
                    .height(52.dp)
                    .bounceClick {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(tab)
                    }
                    .clip(CircleShape)
                    .background(background)
                    .animateContentSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgedBox(badge = { if (tab == Tab.Downloads && pending > 0) Badge { Text("$pending") } }) {
                    Icon(tab.icon, tab.label, Modifier.size(24.dp), tint = content)
                }
                if (active) {
                    Spacer(Modifier.width(8.dp))
                    Text(tab.label, style = MaterialTheme.typography.labelLarge, color = content)
                }
            }
        }
    }
}
