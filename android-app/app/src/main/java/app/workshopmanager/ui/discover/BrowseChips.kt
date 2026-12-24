package app.workshopmanager.ui.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import app.workshopmanager.workshop.WorkshopApi

private val PERIODS = listOf(7 to "近一周", 30 to "近一个月", 365 to "近一年")
private const val MAX_DAYS = 365

@Composable
private fun MenuChip(
    label: String,
    selected: Boolean,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { open = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
            shape = CircleShape,
        )
        DropdownMenu(open, { open = false }) { menu { open = false } }
    }
}

/** Everything, or only what the account and the people around it saved or made. */
@Composable
internal fun SourceChip(source: WorkshopApi.Source, onSelect: (WorkshopApi.Source) -> Unit) {
    MenuChip(source.label, source != WorkshopApi.Source.Everyone) { close ->
        WorkshopApi.Source.entries.forEach { option ->
            DropdownMenuItem({ Text(option.label) }, { close(); onSelect(option) })
        }
    }
}

/** Time window of the trending sort, including a custom number of days. */
@Composable
internal fun PeriodChip(days: Int, onSelect: (Int) -> Unit) {
    var custom by rememberSaveable { mutableStateOf(false) }
    MenuChip(PERIODS.firstOrNull { it.first == days }?.second ?: "近 $days 天", false) { close ->
        PERIODS.forEach { (value, label) ->
            DropdownMenuItem({ Text(label) }, { close(); onSelect(value) })
        }
        DropdownMenuItem({ Text("自定义天数…") }, { close(); custom = true })
    }
    if (custom) {
        var text by rememberSaveable { mutableStateOf(days.toString()) }
        val value = text.toIntOrNull()?.takeIf { it in 1..MAX_DAYS }
        AlertDialog(
            onDismissRequest = { custom = false },
            title = { Text("最热门（近几天）") },
            text = {
                OutlinedTextField(
                    text,
                    { input -> text = input.filter(Char::isDigit).take(3) },
                    label = { Text("天数（1–$MAX_DAYS）") },
                    isError = value == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton({ custom = false; value?.let(onSelect) }, enabled = value != null) { Text("确定") }
            },
            dismissButton = { TextButton({ custom = false }) { Text("取消") } },
        )
    }
}
