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

private val Dark = darkColorScheme(
    primary = Color(0xFFA594FF),
    onPrimary = Color(0xFF1B1147),
    primaryContainer = Color(0xFF33296B),
    onPrimaryContainer = Color(0xFFE5DEFF),
    secondary = Color(0xFF52E0CF),
    onSecondary = Color(0xFF00201C),
    secondaryContainer = Color(0xFF123F3B),
    onSecondaryContainer = Color(0xFFB5F5EC),
    tertiary = Color(0xFFFF93B4),
    background = Color(0xFF090A0F),
    onBackground = Color(0xFFECEDF5),
    surface = Color(0xFF090A0F),
    onSurface = Color(0xFFECEDF5),
    surfaceVariant = Color(0xFF1C1F2B),
    onSurfaceVariant = Color(0xFFA9ADC0),
    surfaceContainerLowest = Color(0xFF07080C),
    surfaceContainerLow = Color(0xFF0F1118),
    surfaceContainer = Color(0xFF141720),
    surfaceContainerHigh = Color(0xFF1B1F2B),
    surfaceContainerHighest = Color(0xFF242939),
    outline = Color(0xFF4A4F63),
    outlineVariant = Color(0xFF2A2E3D),
)

private val Light = lightColorScheme(
    primary = Color(0xFF5B45D6),
    primaryContainer = Color(0xFFE6E0FF),
    secondary = Color(0xFF00776B),
    secondaryContainer = Color(0xFFBDF2EA),
    tertiary = Color(0xFFB0305F),
    background = Color(0xFFF7F7FC),
    surface = Color(0xFFF7F7FC),
)

val AccentBrush = Brush.linearGradient(listOf(Color(0xFF7C5CFF), Color(0xFF2FB8E6), Color(0xFF38E0B8)))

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
