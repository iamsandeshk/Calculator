package com.iamsandeshk.calculator.ui

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.iamsandeshk.calculator.CalculatorViewModel
import com.iamsandeshk.calculator.data.HistoryEntry

/** Matches every word against the label, sum and answer, ignoring separators in numbers. */
fun searchHistory(all: List<HistoryEntry>, query: String): List<HistoryEntry> {
    val words = query.lowercase().replace(",", "").split(" ").filter { it.isNotBlank() }
    if (words.isEmpty()) return all
    return all.filter { e ->
        val text = "${e.label} ${e.expression} ${e.result}".lowercase().replace(",", "")
        words.all { it in text }
    }
}

@Composable
fun HistoryScreen(vm: CalculatorViewModel, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var labelling by rememberSaveable { mutableStateOf<Long?>(null) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().imePadding()) {
        val q = query
        if (q != null) SearchBar(q, "Search history", { query = it }, { query = null })
        else TopBar("History", onBack) {
            if (vm.history.isNotEmpty()) {
                IconKey(Icons.search, "Search history", { query = "" })
                IconKey(Icons.trash, "Clear history", { clearing = true })
            }
        }
        val found = remember(vm.history, q) { searchHistory(vm.history, q.orEmpty()) }
        val dim = MaterialTheme.colorScheme.onSurfaceVariant
        if (found.isEmpty()) Text(
            if (vm.history.isEmpty()) "Your calculations appear here after you press =." else "Nothing matches “$q”.",
            Modifier.padding(24.dp), dim, style = MaterialTheme.typography.bodyLarge,
        )
        // Working the headings out first keeps the list itself simple.
        val days = remember(found) {
            found.groupBy { DateUtils.getRelativeTimeSpanString(it.time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString() }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            days.forEach { (day, entries) ->
                item(key = "day$day") {
                    Text(day, Modifier.padding(24.dp, 18.dp, 24.dp, 4.dp).semantics { heading() }, dim, style = MaterialTheme.typography.titleSmall)
                }
                items(entries, key = { it.id }) { e ->
                    var open by remember { mutableStateOf(false) }
                    Box {
                        Column(
                            Modifier.fillMaxWidth().clickable(onClickLabel = "Open options", role = Role.Button) { open = true }.padding(24.dp, 10.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            if (e.label.isNotEmpty()) Text(e.label, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                            Text(groupDigits(e.expression, vm.settings.grouping).text, color = dim, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyLarge)
                            Text("= ${e.result}", textAlign = TextAlign.End, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.titleLarge)
                        }
                        DropdownMenu(open, { open = false }) {
                            @Composable fun item(text: String, action: () -> Unit) = DropdownMenuItem({ Text(text) }, { open = false; action() })
                            item("Use calculation") { vm.useHistory(e); onBack() }
                            item("Use result") { vm.insertNumber(e.exact.toBigDecimal()); onBack() }
                            item(if (e.label.isEmpty()) "Add label" else "Change label") { labelling = e.id }
                            item("Copy result") { context.copyText(e.result.replace(",", "").replace('−', '-')) }
                            item("Share") { context.shareText("${e.expression} = ${e.result}") }
                            item("Delete") { vm.removeHistory(e.id) }
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 24.dp))
                }
            }
        }
    }
    labelling?.let { id -> LabelDialog(vm.history.firstOrNull { it.id == id }?.label.orEmpty(), { vm.labelHistory(id, it) }) { labelling = null } }
    if (clearing) ConfirmDialog("Clear history?", "This deletes ${vm.history.size} saved calculations and can't be undone.", "Delete", vm::clearHistory) { clearing = false }
}
