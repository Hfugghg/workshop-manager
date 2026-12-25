package app.workshopmanager.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.workshopmanager.ui.ThemeColors

private val Dark = darkColorScheme(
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

private val Light = lightColorScheme(
    primary = Color(ThemeColors.lightPrimary),
    primaryContainer = Color(ThemeColors.lightPrimaryContainer),
    secondary = Color(ThemeColors.lightSecondary),
    secondaryContainer = Color(ThemeColors.lightSecondaryContainer),
    tertiary = Color(ThemeColors.lightTertiary),
    background = Color(ThemeColors.lightBackground),
    surface = Color(ThemeColors.lightSurface),
)

val AccentBrush = Brush.linearGradient(
    listOf(Color(ThemeColors.accentPurple), Color(ThemeColors.accentBlue), Color(ThemeColors.accentGreen))
)

private val Type = Typography().let {
    it.copy(
        displaySmall = it.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
        headlineLarge = it.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
        headlineMedium = it.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        titleLarge = it.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = it.titleMedium.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun AppTheme(dynamicColor: Boolean, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = colors, typography = Type, content = content)
}
