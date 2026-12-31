package com.iamsandeshk.calculator.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iamsandeshk.calculator.CalculatorViewModel
import com.iamsandeshk.calculator.data.OneHanded
import com.iamsandeshk.calculator.data.ThemeMode
import com.iamsandeshk.calculator.engine.Grouping

@Composable
fun SettingsScreen(vm: CalculatorViewModel, onBack: () -> Unit) {
    val s = vm.settings
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).widthIn(max = 640.dp).align(Alignment.CenterHorizontally).padding(bottom = 32.dp)) {
            Options("Theme", ThemeMode.entries, s.theme, { it.title }) { vm.update(s.copy(theme = it)) }
            Heading("Keys")
            Toggle("Vibrate on press", null, s.haptics) { vm.update(s.copy(haptics = it)) }
            Toggle("Sound on press", null, s.sound) { vm.update(s.copy(sound = it)) }
            Toggle("Falling snow", "Stops when battery saver is on or animations are off.", s.snow) { vm.update(s.copy(snow = it)) }
            Options("One-handed keypad", OneHanded.entries, s.oneHanded, { it.title }) { vm.update(s.copy(oneHanded = it)) }
            Options("Number style", Grouping.entries, s.grouping, {
                when (it) { Grouping.INDIAN -> "12,34,567.89"; Grouping.WESTERN -> "1,234,567.89"; Grouping.NONE -> "1234567.89" }
            }) { vm.update(s.copy(grouping = it)) }
            Options("Currency symbol", listOf("₹", "$", "€", "£", ""), s.currency, { it.ifEmpty { "None" } }) { vm.update(s.copy(currency = it)) }
            Heading("How percent works")
            Note("200 + 10% is 220, because 10% is taken from 200.\n200 × 10% is 20.\n10% on its own is 0.1.")
            Heading("Privacy")
            Note("The app works offline and has no internet permission. Your tape and history stay on this phone.")
        }
    }
}

@Composable
private fun Heading(text: String) = Text(
    text, Modifier.padding(24.dp, 26.dp, 24.dp, 6.dp).semantics { heading() }, MaterialTheme.colorScheme.primary,
    fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall,
)

@Composable
private fun Note(text: String) =
    Text(text, Modifier.padding(horizontal = 24.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Toggle(title: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(24.dp, 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        detail?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
    }
    Switch(on, null)
}

@Composable
private fun <T> Options(title: String, options: List<T>, current: T, name: (T) -> String, onPick: (T) -> Unit) {
    Heading(title)
    Column(Modifier.selectableGroup()) {
        for (o in options) Row(
            Modifier.fillMaxWidth().selectable(o == current, role = Role.RadioButton) { onPick(o) }.heightIn(min = 48.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name(o), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            RadioButton(o == current, null)
        }
    }
}
