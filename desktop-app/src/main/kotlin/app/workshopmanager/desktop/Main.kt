package app.workshopmanager.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import app.workshopmanager.ui.ThemeColors

private enum class Destination(val title: String, val marker: String) {
    Discover("发现", "⌕"),
    Games("游戏库", "▦"),
    Subscriptions("订阅", "▣"),
    Downloads("下载", "↓"),
    Me("我的", "●"),
}

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Workshop Manager",
    ) {
        var destination by remember { mutableStateOf(Destination.Discover) }
        val light = System.getProperty("workshopmanager.theme") == "light"
        MaterialTheme(
            colorScheme = if (light) lightColors else darkColors,
            typography = appTypography,
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Destination.entries.forEach { item ->
                            NavigationRailItem(
                                selected = item == destination,
                                onClick = { destination = item },
                                icon = { Text(item.marker, style = MaterialTheme.typography.titleLarge) },
                                label = { Text(item.title) },
                                alwaysShowLabel = false,
                            )
                        }
                    }

                    private val darkColors = darkColorScheme(
                        primary = Color(ThemeColors.darkPrimary),
                        onPrimary = Color(ThemeColors.darkOnPrimary),
                        primaryContainer = Color(ThemeColors.darkPrimaryContainer),
                        onPrimaryContainer = Color(ThemeColors.darkOnPrimaryContainer),
                        secondary = Color(ThemeColors.darkSecondary),
                        onSecondary = Color(ThemeColors.darkOnSecondary),
                        secondaryContainer = Color(ThemeColors.darkSecondaryContainer),
                        onSecondaryContainer = Color(ThemeColors.darkOnSecondaryContainer),
                        tertiary = Color(ThemeColors.darkTertiary),
                        background = Color(ThemeColors.darkBackground),
                        onBackground = Color(ThemeColors.darkOnBackground),
                        surface = Color(ThemeColors.darkSurface),
                        onSurface = Color(ThemeColors.darkOnSurface),
                        surfaceVariant = Color(ThemeColors.darkSurfaceVariant),
                        onSurfaceVariant = Color(ThemeColors.darkOnSurfaceVariant),
                        surfaceContainerLowest = Color(ThemeColors.darkSurfaceContainerLowest),
                        surfaceContainerLow = Color(ThemeColors.darkSurfaceContainerLow),
                        surfaceContainer = Color(ThemeColors.darkSurfaceContainer),
                        surfaceContainerHigh = Color(ThemeColors.darkSurfaceContainerHigh),
                        surfaceContainerHighest = Color(ThemeColors.darkSurfaceContainerHighest),
                        outline = Color(ThemeColors.darkOutline),
                        outlineVariant = Color(ThemeColors.darkOutlineVariant),
                    )

                    private val lightColors = lightColorScheme(
                        primary = Color(ThemeColors.lightPrimary),
                        primaryContainer = Color(ThemeColors.lightPrimaryContainer),
                        secondary = Color(ThemeColors.lightSecondary),
                        secondaryContainer = Color(ThemeColors.lightSecondaryContainer),
                        tertiary = Color(ThemeColors.lightTertiary),
                        background = Color(ThemeColors.lightBackground),
                        surface = Color(ThemeColors.lightSurface),
                    )

                    private val appTypography = Typography().let {
                        it.copy(
                            displaySmall = it.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
                            headlineLarge = it.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
                            headlineMedium = it.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
                            titleLarge = it.titleLarge.copy(fontWeight = FontWeight.Bold),
                            titleMedium = it.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(destination.title, style = MaterialTheme.typography.headlineMedium)
                        Surface(
                            Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.extraLarge,
                        ) {
                            Row(
                                Modifier.padding(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Workshop Manager",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    "桌面端界面框架已建立，Steam 功能正在迁移接入。",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
