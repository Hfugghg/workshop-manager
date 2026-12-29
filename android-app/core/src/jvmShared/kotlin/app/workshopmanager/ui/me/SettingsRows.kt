package app.workshopmanager.ui.me

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.roundToInt

@Composable
internal fun LinkRow(icon: ImageVector, title: String, detail: String? = null, onClick: () -> Unit) {
    ListItem(
        supportingContent = detail?.let { { Text(it) } },
        leadingContent = { Icon(icon, null) },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    ) { Text(title) }
}

/** A whole number picked by dragging; [onChange] is called once the thumb is released. */
@Composable
internal fun SliderRow(title: String, detail: String, range: IntRange, value: Int, onChange: (Int) -> Unit) {
    var dragged by remember(value) { mutableFloatStateOf(value.toFloat()) }
    ListItem(
        supportingContent = {
            Column {
                Text(detail)
                Slider(
                    dragged,
                    { dragged = it },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    onValueChangeFinished = { onChange(dragged.roundToInt()) },
                )
            }
        },
        trailingContent = { Text("${dragged.roundToInt()}", style = MaterialTheme.typography.titleMedium) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title) }
}

@Composable
internal fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        supportingContent = { Text(detail) },
        trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title) }
}
