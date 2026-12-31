package com.iamsandeshk.calculator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamsandeshk.calculator.CalculatorViewModel
import com.iamsandeshk.calculator.engine.Dates
import com.iamsandeshk.calculator.tools.Field
import com.iamsandeshk.calculator.tools.Tool
import com.iamsandeshk.calculator.tools.ToolResult
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ToolScreen(vm: CalculatorViewModel, tool: Tool, onBack: () -> Unit, onTape: () -> Unit) {
    val values = vm.toolInputs[tool.id].orEmpty()
    val fields = tool.fields(values)
    val outcome = remember(values, vm.toolContext) { tool.run(values, vm.toolContext) }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(tool.title, onBack) {
            if (values.isNotEmpty()) TextButton({ vm.resetTool(tool.id) }) { Text("Reset") }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).widthIn(max = 640.dp).align(Alignment.CenterHorizontally),
        ) {
            Answer(vm, tool, outcome, onTape)
            Spacer(Modifier.height(10.dp))
            for (f in fields) FieldView(f, values[f.key] ?: f.default, vm.toolContext.today) { vm.toolInput(tool.id, f.key, it) }
            (outcome as? Tool.Outcome.Done)?.let { Details(it.result) }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Answer(vm: CalculatorViewModel, tool: Tool, outcome: Tool.Outcome, onTape: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().heightIn(min = 132.dp).padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        when (outcome) {
            is Tool.Outcome.Done -> {
                val r = outcome.result
                Text(r.title, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                val size = if (r.value.length > 22) 22.sp else if (r.value.length > 14) 28.sp else 40.sp
                Text(r.value, fontSize = size, lineHeight = size * 1.2f, fontWeight = FontWeight.SemiBold)
                Row(Modifier.padding(top = 2.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    r.number?.let { n -> SmallAction("Add to tape") { vm.addToTape(n, tool.title); onTape() } }
                    SmallAction("Copy") { context.copyText(r.value) }
                    SmallAction("Share") { context.shareText(asText(tool, r)) }
                }
            }
            is Tool.Outcome.Waiting -> Text(outcome.message, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
            is Tool.Outcome.Wrong -> Text(outcome.message, color = scheme.error, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun asText(tool: Tool, r: ToolResult) =
    (listOf("${tool.title}: ${r.title} ${r.value}") + r.rows.map { "${it.first}: ${it.second}" }).joinToString("\n")

@Composable
private fun SmallAction(text: String, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(end = 26.dp), Alignment.Center,
) { Text(text, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge) }

@Composable
private fun Details(r: ToolResult) {
    if (r.rows.isNotEmpty()) Spacer(Modifier.height(22.dp))
    for ((label, value) in r.rows) Ledger {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Text(value, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyLarge)
    }
    r.note?.let { Text(it, Modifier.padding(top = 14.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
}

/** One ruled line of the form. */
@Composable
private fun Ledger(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).drawBehind {
            drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldView(f: Field, value: String, today: LocalDate, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val body = MaterialTheme.typography.bodyLarge
    when (f) {
        is Field.Number -> {
            Ledger {
                Text(f.label, Modifier.weight(1f).padding(end = 12.dp), style = body)
                Entry(value, f.label, "0", KeyboardType.Decimal, Modifier.weight(0.85f), onChange)
                if (f.signed) IconKey(Icons.sign, "Change sign of ${f.label}", {
                    onChange(if (value.startsWith("-") || value.startsWith("−")) value.drop(1) else "-$value")
                })
            }
            if (f.presets.isNotEmpty()) FlowRow(Modifier.padding(top = 4.dp), Arrangement.spacedBy(4.dp)) {
                for (p in f.presets) Pill(p, value == p) { onChange(p) }
            }
        }
        is Field.Choice -> if (f.options.size <= 4 && f.options.sumOf { it.length } <= 34) {
            Text(f.label, Modifier.padding(top = 14.dp), scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            FlowRow(Modifier.padding(bottom = 4.dp), Arrangement.spacedBy(4.dp)) {
                for (o in f.options) Pill(o, value == o) { onChange(o) }
            }
        } else {
            var open by remember { mutableStateOf(false) }
            Box {
                Ledger(Modifier.clickable(role = Role.DropdownList) { open = true }) {
                    Text(f.label, Modifier.weight(1f).padding(end = 12.dp), style = body)
                    Text(value, Modifier.weight(1f), scheme.primary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, style = body)
                }
                DropdownMenu(open, { open = false }) {
                    for (o in f.options) DropdownMenuItem(
                        { Text(o, fontWeight = if (o == value) FontWeight.Bold else FontWeight.Normal) }, { open = false; onChange(o) },
                    )
                }
            }
        }
        is Field.Date -> DateField(f, value, today, onChange)
        is Field.Text -> {
            Text(f.label, Modifier.padding(top = 14.dp, bottom = 4.dp), scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Ledger { Entry(value, f.label, "Type here", KeyboardType.Text, Modifier.weight(1f), onChange, TextAlign.Start) }
            for (e in f.examples) Ledger(Modifier.clickable(onClickLabel = "Try this", role = Role.Button) { onChange(e) }) {
                Text(e, Modifier.weight(1f), scheme.primary, style = body)
            }
        }
        is Field.Table -> TableField(f, value, onChange)
    }
}

@Composable
private fun Entry(
    value: String, label: String, hint: String, type: KeyboardType, modifier: Modifier, onChange: (String) -> Unit, align: TextAlign = TextAlign.End,
) {
    val scheme = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleLarge.copy(color = scheme.onSurface, textAlign = align, fontSize = 20.sp)
    BasicTextField(
        value, { onChange(it.take(400)) }, modifier.semantics { contentDescription = label }.padding(vertical = 6.dp), textStyle = style,
        singleLine = true, cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = if (type == KeyboardType.Text) ImeAction.Done else ImeAction.Next, autoCorrectEnabled = false),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, Modifier.fillMaxWidth(), scheme.onSurfaceVariant.copy(alpha = 0.6f), style = style.copy(color = scheme.onSurfaceVariant.copy(alpha = 0.6f)))
                inner()
            }
        },
    )
}

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val feedback = LocalFeedback.current
    Box(
        Modifier.heightIn(min = 48.dp).semantics { selected = on }.clickable(role = Role.RadioButton) { feedback.press(); onClick() }.drawBehind {
            val pad = 5.dp.toPx()
            drawRoundRect(
                if (on) scheme.primary else scheme.surfaceContainerHighest, Offset(0f, pad),
                androidx.compose.ui.geometry.Size(size.width, size.height - pad * 2), CornerRadius(size.height),
            )
        }.padding(horizontal = 16.dp),
        Alignment.Center,
    ) { Text(text, color = if (on) scheme.onPrimary else scheme.onSurface, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(f: Field.Date, value: String, today: LocalDate, onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val date = Dates.parse(value, today)
    Ledger(Modifier.clickable(onClickLabel = "Choose a date", role = Role.Button) { open = true }) {
        Text(f.label, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge)
        Text(
            if (date == null) "Choose" else if (date == today) "Today" else Dates.show(date),
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
        )
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = 1900..2200,
        )
        DatePickerDialog(
            { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ open = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun TableField(f: Field.Table, value: String, onChange: (String) -> Unit) {
    val rows = f.rows(value)
    val scheme = MaterialTheme.colorScheme
    val wideText = LocalDensity.current.fontScale > 1.3f
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(f.rowName, Modifier.weight(if (wideText) 0.6f else 1f), scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        for (c in f.columns) Text(c, Modifier.weight(1f), scheme.onSurfaceVariant, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(48.dp, 1.dp))
    }
    rows.forEachIndexed { r, cells ->
        Ledger {
            Text("${r + 1}", Modifier.weight(if (wideText) 0.6f else 1f), style = MaterialTheme.typography.bodyLarge)
            cells.forEachIndexed { c, cell ->
                Entry(cell, "${f.rowName} ${r + 1} ${f.columns[c]}", "0", KeyboardType.Decimal, Modifier.weight(1f), { new ->
                    onChange(f.join(rows.mapIndexed { i, row -> if (i == r) row.mapIndexed { j, v -> if (j == c) new else v } else row }))
                })
            }
            IconKey(Icons.close, "Remove ${f.rowName.lowercase()} ${r + 1}", { onChange(f.join(rows.filterIndexed { i, _ -> i != r })) },
                enabled = rows.size > 1, color = { dim })
        }
    }
    SmallAction("Add ${f.rowName.lowercase()}") { onChange(f.join(rows + listOf(List(f.columns.size) { "" }))) }
}
