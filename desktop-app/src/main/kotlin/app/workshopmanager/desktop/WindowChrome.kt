package app.workshopmanager.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import app.workshopmanager.ui.ThemeColors
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.awt.Window

private interface Dwm : StdCallLibrary {
    fun DwmSetWindowAttribute(window: Pointer, attribute: Int, value: IntByReference, size: Int): Int
}

private const val USE_DARK_MODE = 20
private const val BORDER_COLOR = 34
private const val CAPTION_COLOR = 35
private const val TEXT_COLOR = 36

/**
 * Colours the Windows title bar like the app, keeping the system's buttons, snapping and animations.
 * Windows 10 only knows the dark mode switch; other systems are left alone.
 */
@Composable
internal fun ThemedTitleBar(window: Window) {
    val dark = isSystemInDarkTheme()
    LaunchedEffect(dark) {
        if (!System.getProperty("os.name").startsWith("Windows")) return@LaunchedEffect
        val dwm = Native.load("dwmapi", Dwm::class.java)
        val handle = Native.getWindowPointer(window)
        val background = if (dark) ThemeColors.darkBackground else ThemeColors.lightBackground
        val text = if (dark) ThemeColors.darkOnBackground else 0xFF1B1B22.toInt()
        fun set(attribute: Int, value: Int) {
            dwm.DwmSetWindowAttribute(handle, attribute, IntByReference(value), 4)
        }
        set(USE_DARK_MODE, if (dark) 1 else 0)
        set(CAPTION_COLOR, colorRef(background))
        set(BORDER_COLOR, colorRef(background))
        set(TEXT_COLOR, colorRef(text))
    }
}

/** Windows wants 0x00BBGGRR. */
private fun colorRef(argb: Int) = (argb and 0xFF shl 16) or (argb and 0xFF00) or (argb shr 16 and 0xFF)

/** The launcher icon of the Android app, for the title bar and taskbar. */
internal object AppIcon : Painter() {
    override val intrinsicSize = Size(108f, 108f)

    private val wrench = PathParser().parsePathString(
        "M-7,-13.83V0Q-7,3 -4,3H4Q7,3 7,0V-13.83A15.5,15.5 0,0 1,6 14.29V30A6,6 0,0 1,-6 30V14.29" +
            "A15.5,15.5 0,0 1,-7 -13.83ZM3,30a3,3 0,1 0,-6 0a3,3 0,1 0,6 0Z",
    ).toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd }

    override fun DrawScope.onDraw() {
        scale(size.width / 108f, size.height / 108f, Offset.Zero) {
            drawRoundRect(
                Brush.radialGradient(
                    listOf(Color(0xFF1E1850), Color(0xFF07080F)), center = Offset(54f, 39f), radius = 76f,
                ),
                size = Size(108f, 108f),
                cornerRadius = CornerRadius(24f),
            )
            // Android shows only the middle of an adaptive icon, so the drawing is enlarged to match.
            withTransform({ scale(1.3f, 1.3f, Offset(54f, 54f)) }) {
                withTransform({
                    translate(59f, 49f)
                    rotate(45f, Offset.Zero)
                }) {
                    drawPath(
                        wrench,
                        Brush.linearGradient(
                            listOf(Color(0xFFC3B8FF), Color(0xFF5B41D9)), Offset(-12f, -14f), Offset(8f, 34f),
                        ),
                    )
                }
                drawCircle(Color(0xF2EAFBFF), 3.8f, Offset(65f, 40f))
                drawCircle(Color(0xE6EAFBFF), 5.2f, Offset(70.5f, 33.5f))
                drawCircle(Color(0xB3EAFBFF), 3.6f, Offset(76.6f, 32f))
            }
        }
    }
}
