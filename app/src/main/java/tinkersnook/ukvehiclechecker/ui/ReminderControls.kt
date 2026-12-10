package tinkersnook.ukvehiclechecker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import tinkersnook.ukvehiclechecker.domain.OffsetUnit
import tinkersnook.ukvehiclechecker.domain.ReminderSlot
import tinkersnook.ukvehiclechecker.domain.RepeatUnit
import tinkersnook.ukvehiclechecker.domain.maxOffsetFor

fun OffsetUnit.label(count: Int = 2): String = singular(name.lowercase(), count)

fun RepeatUnit.label(count: Int = 2): String = singular(name.lowercase(), count)

private fun singular(plural: String, count: Int) = if (count == 1) plural.dropLast(1) else plural

@Composable
fun NumberField(value: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier.width(80.dp)) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val digits = t.filter { it.isDigit() }.take(3)
            text = digits
            digits.toIntOrNull()?.let { onChange(it.coerceIn(1, max)) }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun <T> UnitPicker(current: String, options: List<Pair<String, T>>, onPick: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { expanded = true }) { Text(current) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (label, value) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; onPick(value) })
            }
        }
    }
}

/** One reminder: tick, number, unit, "before". note is shown underneath, for example the date it resolves to. */
@Composable
fun SlotRow(slot: ReminderSlot, onChange: (ReminderSlot) -> Unit, note: String? = null) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Checkbox(checked = slot.enabled, onCheckedChange = { onChange(slot.copy(enabled = it)) })
            NumberField(slot.value, maxOffsetFor(slot.unit), { onChange(slot.copy(value = it)) })
            UnitPicker(slot.unit.label(slot.value), OffsetUnit.entries.map { it.label(slot.value) to it }) { u ->
                onChange(slot.copy(unit = u, value = slot.value.coerceIn(1, maxOffsetFor(u))))
            }
            Text("before")
        }
        note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 48.dp))
        }
    }
}
