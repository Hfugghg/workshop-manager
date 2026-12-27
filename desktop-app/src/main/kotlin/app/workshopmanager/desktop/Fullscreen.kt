package app.workshopmanager.desktop

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import java.awt.Window

private const val WS_MAXIMIZE = 0x01000000
private const val SWP_NOSIZE = 0x0001
private const val SWP_NOMOVE = 0x0002
private const val SWP_NOZORDER = 0x0004
private const val SWP_FRAMECHANGED = 0x0020
private const val SWP_NOOWNERZORDER = 0x0200

/**
 * Covers the screen with a borderless [window] and returns how to undo it. Compose's own fullscreen
 * placement leaves the frame miscalculated afterwards, and cannot be left at all from a maximized window.
 */
internal fun coverScreen(window: Window): () -> Unit {
    val user32 = User32.INSTANCE
    val handle = HWND(Native.getWindowPointer(window))
    val style = user32.GetWindowLong(handle, WinUser.GWL_STYLE)
    val placement = WinUser.WINDOWPLACEMENT()
    user32.GetWindowPlacement(handle, placement)
    val monitor = WinUser.MONITORINFO()
    user32.GetMonitorInfo(user32.MonitorFromWindow(handle, WinUser.MONITOR_DEFAULTTONEAREST), monitor)

    // A window left maximized would not be resized back when the saved placement is restored.
    if (placement.showCmd == WinUser.SW_SHOWMAXIMIZED) user32.ShowWindow(handle, WinUser.SW_RESTORE)
    user32.SetWindowLong(handle, WinUser.GWL_STYLE, style and WinUser.WS_OVERLAPPEDWINDOW.inv())
    val screen = monitor.rcMonitor
    user32.SetWindowPos(
        handle, null, screen.left, screen.top, screen.right - screen.left, screen.bottom - screen.top,
        SWP_NOOWNERZORDER or SWP_FRAMECHANGED,
    )
    return {
        user32.SetWindowLong(handle, WinUser.GWL_STYLE, style and WS_MAXIMIZE.inv())
        user32.SetWindowPlacement(handle, placement)
        user32.SetWindowPos(
            handle, null, 0, 0, 0, 0,
            SWP_NOMOVE or SWP_NOSIZE or SWP_NOZORDER or SWP_NOOWNERZORDER or SWP_FRAMECHANGED,
        )
    }
}
