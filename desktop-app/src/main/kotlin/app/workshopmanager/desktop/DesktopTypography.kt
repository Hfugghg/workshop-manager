package app.workshopmanager.desktop

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.PlatformParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

private val windows = System.getProperty("os.name").startsWith("Windows")
private const val TEXT_SCALE = 1.2f

/**
 * Use Windows UI glyphs with full hinting and pixel-aligned positioning.
 */
@OptIn(ExperimentalTextApi::class)
internal fun desktopTypography(base: Typography): Typography {
    if (!windows) return base
    val rendering = PlatformTextStyle(
        null,
        PlatformParagraphStyle(
            FontRasterizationSettings(
                smoothing = FontSmoothing.SubpixelAntiAlias,
                hinting = FontHinting.Full,
                subpixelPositioning = false,
                autoHintingForced = false,
            ),
        ),
    )
    val family = FontFamily("Microsoft YaHei UI")
    // Desktop screens are read from further away than a phone, and the pictures here are larger.
    fun TextStyle.adapted() = copy(
        fontFamily = family,
        // Microsoft YaHei UI has regular and bold UI faces. Use bold for display headings.
        fontWeight = fontWeight?.let { if (it > FontWeight.Bold) FontWeight.Bold else it },
        fontSize = fontSize * TEXT_SCALE,
        lineHeight = lineHeight * TEXT_SCALE,
        platformStyle = rendering,
    )
    return base.copy(
        displayLarge = base.displayLarge.adapted(),
        displayMedium = base.displayMedium.adapted(),
        displaySmall = base.displaySmall.adapted(),
        headlineLarge = base.headlineLarge.adapted(),
        headlineMedium = base.headlineMedium.adapted(),
        headlineSmall = base.headlineSmall.adapted(),
        titleLarge = base.titleLarge.adapted(),
        titleMedium = base.titleMedium.adapted(),
        titleSmall = base.titleSmall.adapted(),
        bodyLarge = base.bodyLarge.adapted(),
        bodyMedium = base.bodyMedium.adapted(),
        bodySmall = base.bodySmall.adapted(),
        labelLarge = base.labelLarge.adapted(),
        labelMedium = base.labelMedium.adapted(),
        labelSmall = base.labelSmall.adapted(),
    )
}
