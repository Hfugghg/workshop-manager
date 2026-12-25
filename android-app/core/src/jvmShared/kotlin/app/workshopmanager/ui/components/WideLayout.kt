package app.workshopmanager.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/** Whether the window is wide enough for desktop proportions; narrow windows keep the phone layout. */
val LocalWideLayout = staticCompositionLocalOf { false }
