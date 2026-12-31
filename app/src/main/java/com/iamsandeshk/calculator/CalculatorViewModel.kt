package com.iamsandeshk.calculator

import android.app.Application
import android.util.Log
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iamsandeshk.calculator.data.HistoryEntry
import com.iamsandeshk.calculator.data.Saved
import com.iamsandeshk.calculator.data.Settings
import com.iamsandeshk.calculator.data.Store
import com.iamsandeshk.calculator.engine.NumberFormatter
import com.iamsandeshk.calculator.tape.LineResult
import com.iamsandeshk.calculator.tape.Tape
import com.iamsandeshk.calculator.tape.TapeEngine
import com.iamsandeshk.calculator.tools.ToolContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate

class CalculatorViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val initial = store.load()

    private data class Step(val tape: Tape, val text: String, val cursor: Int, val editing: Int?)

    var tape by mutableStateOf(initial.tape); private set
    var input by mutableStateOf(TextFieldValue(initial.input, TextRange(initial.cursor.coerceIn(0, initial.input.length)))); private set
    var editing by mutableStateOf(initial.editing?.takeIf { id -> initial.tape.lines.any { it.id == id } }); private set
    var scientific by mutableStateOf(initial.scientific); private set
    var settings by mutableStateOf(initial.settings); private set
    var history by mutableStateOf(initial.history); private set
    var toolInputs by mutableStateOf(initial.tools); private set
    var today: LocalDate by mutableStateOf(LocalDate.now()); private set

    /** Why "=" didn't work. Cleared by the next change. */
    var error by mutableStateOf<String?>(null); private set

    private val undoSteps = mutableStateListOf<Step>()
    private val redoSteps = mutableStateListOf<Step>()
    val canUndo get() = undoSteps.isNotEmpty()
    val canRedo get() = redoSteps.isNotEmpty()

    private val engine by derivedStateOf { TapeEngine(settings.degrees, today) }
    val results: Map<Int, LineResult> by derivedStateOf { engine.evaluate(tape) }

    /** The live result: null while there is nothing useful to show. */
    val live: LineResult? by derivedStateOf {
        if (input.text.isBlank()) null else engine.preview(input.text, tape, results, editing)
    }

    val toolContext by derivedStateOf { ToolContext(today, settings.degrees, settings.grouping, settings.currency) }

    fun format(value: BigDecimal) = NumberFormatter.format(value, settings.grouping)

    // ---- editing ----

    private fun step() = Step(tape, input.text, input.selection.end, editing)

    private fun change(block: () -> Unit) {
        val before = step()
        block()
        error = null
        val after = step()
        if (before.tape != after.tape || before.text != after.text || before.editing != after.editing) {
            undoSteps += before
            if (undoSteps.size > 200) undoSteps.removeAt(0)
            redoSteps.clear()
        }
        save()
    }

    private fun restore(s: Step) {
        tape = s.tape
        input = TextFieldValue(s.text, TextRange(s.cursor))
        editing = s.editing
        error = null
        save()
    }

    fun undo() {
        if (undoSteps.isEmpty()) return
        redoSteps += step()
        restore(undoSteps.removeAt(undoSteps.lastIndex))
    }

    fun redo() {
        if (redoSteps.isEmpty()) return
        undoSteps += step()
        restore(redoSteps.removeAt(redoSteps.lastIndex))
    }

    /** From the text field: typing with a keyboard, pasting, or moving the cursor. */
    fun onInput(value: TextFieldValue) {
        val clean = value.text.replace('\n', ' ')
        if (clean == input.text) input = value.copy(text = clean) else change { input = value.copy(text = clean) }
    }

    fun type(key: String) = change {
        val text = input.text
        val start = input.selection.min
        val end = input.selection.max
        var insert = when (key) {
            in functions -> "$key("
            "√" -> "√("
            else -> key
        }
        // An operator on an empty line continues from the last result.
        if (text.isEmpty() && key in continuing) {
            tape.lines.lastOrNull()?.takeIf { editing == null && results[it.id] is LineResult.Ok }?.let { insert = "L${it.id}$insert" }
        }
        // A second operator replaces the first, except a minus sign after × ÷ ^.
        var from = start
        if (key in "+×÷" && start == end) {
            while (from > 0 && text[from - 1] in "+−×÷") from--
            if (from == 0 && start > 0) from = start
        }
        input = TextFieldValue(text.substring(0, from) + insert + text.substring(end), TextRange(from + insert.length))
    }

    fun backspace() = change {
        val text = input.text
        val start = input.selection.min
        val end = input.selection.max
        when {
            start != end -> input = TextFieldValue(text.removeRange(start, end), TextRange(start))
            start > 0 -> {
                // Functions and line references are removed as one piece.
                val piece = Regex("([a-z]+\\(|√\\(|L\\d+)$").find(text.substring(0, start))?.value
                    ?.takeIf { it.dropLast(1) in functions || it == "√(" || it.startsWith("L") }
                val from = start - (piece?.length ?: Character.charCount(text.codePointBefore(start)))
                input = TextFieldValue(text.removeRange(from, start), TextRange(from))
            }
        }
    }

    fun clear() = change {
        input = TextFieldValue("")
        editing = null
    }

    fun equals() {
        val text = input.text.trim()
        if (text.isEmpty()) return
        when (val r = engine.preview(text, tape, results, editing)) {
            is LineResult.Error -> error = r.message
            is LineResult.Ok -> {
                val label = tape.lines.firstOrNull { it.id == editing }?.label.orEmpty()
                remember(TapeEngine.resolve(text, results), r, label)
                change {
                    val id = editing
                    tape = if (id == null) tape.add(text) else tape.edit(id, text)
                    editing = null
                    input = TextFieldValue("")
                }
            }
        }
    }

    // ---- tape ----

    fun edit(id: Int) = change {
        val line = tape.lines.firstOrNull { it.id == id } ?: return@change
        editing = id
        input = TextFieldValue(line.text, TextRange(line.text.length))
    }

    fun insertReference(id: Int) = insert("L$id")
    fun remove(id: Int) = change {
        tape = tape.remove(id)
        if (editing == id) { editing = null; input = TextFieldValue("") }
    }
    fun label(id: Int, text: String) = change { tape = tape.label(id, text) }
    fun clearTape() = change {
        tape = Tape()
        if (editing != null) { editing = null; input = TextFieldValue("") }
    }

    private fun insert(text: String) = change {
        val old = input.text
        val s = input.selection
        input = TextFieldValue(old.substring(0, s.min) + text + old.substring(s.max), TextRange(s.min + text.length))
    }

    /** Puts a number at the cursor, or on its own when nothing has been typed. */
    fun insertNumber(value: BigDecimal) =
        insert(NumberFormatter.exact(value).let { if (value.signum() < 0) "($it)" else it })

    fun addToTape(value: BigDecimal, label: String) = change { tape = tape.add(NumberFormatter.exact(value), label) }

    fun resultText(id: Int): String = when (val r = results[id]) {
        is LineResult.Ok -> format(r.answer.value)
        is LineResult.Error -> r.message
        null -> ""
    }

    /** Copied numbers have no separators, so other apps can read them. */
    fun plainResult(id: Int): String? =
        (results[id] as? LineResult.Ok)?.let { NumberFormatter.format(it.answer.value, com.iamsandeshk.calculator.engine.Grouping.NONE).replace('−', '-') }

    fun tapeAsText(): String = tape.lines.joinToString("\n") {
        (if (it.label.isEmpty()) "" else "${it.label}: ") + "${TapeEngine.resolve(it.text, results)} = ${resultText(it.id)}"
    }

    // ---- history ----

    private fun remember(expression: String, r: LineResult.Ok, label: String) {
        val id = (history.maxOfOrNull { it.id } ?: 0) + 1
        val entry = HistoryEntry(id, System.currentTimeMillis(), expression, format(r.answer.value), NumberFormatter.exact(r.answer.value), label)
        history = (listOf(entry) + history).take(1000)
    }

    fun labelHistory(id: Long, label: String) { history = history.map { if (it.id == id) it.copy(label = label.trim()) else it }; save() }
    fun removeHistory(id: Long) { history = history.filter { it.id != id }; save() }
    fun clearHistory() { history = emptyList(); save() }
    fun useHistory(e: HistoryEntry) = insert(e.expression)

    // ---- settings and tools ----

    fun update(new: Settings) { settings = new; save() }
    fun showKeypad(scientific: Boolean) { if (this.scientific != scientific) { this.scientific = scientific; save() } }
    fun toolInput(id: String, key: String, value: String) {
        toolInputs = toolInputs + (id to (toolInputs[id].orEmpty() + (key to value)))
        save()
    }
    fun resetTool(id: String) { toolInputs = toolInputs - id; save() }

    fun refreshDate() { today = LocalDate.now() }

    // ---- saving ----

    private var saving: Job? = null
    private fun snapshot() = Saved(tape, input.text, input.selection.end, editing, scientific, history, settings, toolInputs)

    private fun save() {
        saving?.cancel()
        saving = viewModelScope.launch {
            delay(400)
            val s = snapshot()
            launch(Dispatchers.IO) { write(s) }
        }
    }

    /** Called when the app leaves the screen, since the process may be stopped soon after. */
    fun saveNow() {
        saving?.cancel()
        write(snapshot())
    }

    private fun write(s: Saved) = try {
        store.save(s)
    } catch (e: IOException) {
        Log.w("Calculator", "Could not save", e)
        Unit
    }

    companion object {
        val functions = setOf(
            "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "asinh", "acosh", "atanh", "ln", "log",
        )
        private val continuing = setOf("+", "−", "×", "÷", "^", "%", "!")
    }
}
