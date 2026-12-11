package com.example.ridesense.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Options shown to the user, paired with the key value the backend expects. */
val GENDER_OPTIONS = listOf("male" to "Male", "female" to "Female")

/**
 * Dropdown that stores the lowercase key ("male"/"female") in [selectedKey]
 * but displays the capitalized label to the user.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenderDropdownField(
    selectedKey: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val displayValue = GENDER_OPTIONS.firstOrNull { it.first == selectedKey }?.second ?: ""

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = displayValue,
            onValueChange = {},
            readOnly = true,
            label = { Text("Gender") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            GENDER_OPTIONS.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { onSelected(key); expanded = false }
                )
            }
        }
    }
}

private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

/**
 * Read-only text field that opens the plain Android framework date picker
 * dialog on tap (android.app.DatePickerDialog — NOT Material3's DatePicker,
 * deliberately: that needs material3 1.2+, and a version mismatch there is
 * a silent compile-time failure that blocks the *entire* app build, not
 * just this field). [value] and the value passed to [onValueChange] are
 * both plain "yyyy-MM-dd" strings, matching the backend's date_of_birth
 * format.
 *
 * The field is rendered with enabled=false (not readOnly=true) so it never
 * intercepts touch itself — a readOnly field can still swallow the tap
 * before it reaches a click handler depending on hit-test order, which is
 * a common cause of "the picker doesn't open" bugs. Custom colors keep it
 * looking identical to a normal enabled field despite being disabled.
 */
@Composable
fun DateOfBirthField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    fun openPicker() {
        val calendar = Calendar.getInstance()
        value.takeIf { it.isNotBlank() }
            ?.let { runCatching { isoDateFormat.parse(it) }.getOrNull() }
            ?.let { calendar.time = it }

        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val picked = Calendar.getInstance()
                picked.set(year, month, dayOfMonth)
                onValueChange(isoDateFormat.format(picked.time))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { openPicker() }
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            enabled = false,
            label = { Text("Date of birth") },
            trailingIcon = { Icon(Icons.Filled.DateRange, contentDescription = "Pick date") },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {} // avoid a "disabled" accessibility announcement
        )
    }
}
