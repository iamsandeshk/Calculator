package com.iamsandeshk.calculator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iamsandeshk.calculator.CalculatorViewModel
import com.iamsandeshk.calculator.tape.LineResult
import com.iamsandeshk.calculator.tape.TapeLine
import kotlinx.coroutines.awaitCancellation

/** Text whose colour follows the theme while drawing. */
@Composable
fun LiveText(
    text: String, size: TextUnit, color: Palette.() -> Color, modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal, align: TextAlign = TextAlign.Start, maxLines: Int = 1,
) {
    val palette = LocalPalette.current
    BasicText(
        text, modifier,
        TextStyle(fontFamily = Figtree, fontSize = size, fontWeight = weight, textAlign = align, fontFeatureSettings = "tnum"),
        overflow = TextOverflow.Ellipsis, maxLines = maxLines, color = ColorProducer { palette.color() },
    )
}

@Composable
fun TapeList(vm: CalculatorViewModel, modifier: Modifier = Modifier) {
    val state = rememberLazyListState()
    val count = vm.tape.lines.size
    LaunchedEffect(count) { if (count > 0) state.animateScrollToItem(count - 1) }
    var labelling by rememberSaveable { mutableStateOf<Int?>(null) }
    BoxWithConstraints(modifier) {
        // On the smallest screens with the largest text there is no room for even one whole line.
        if (maxHeight >= 49.dp * LocalDensity.current.fontScale) LazyColumn(Modifier.fillMaxSize(), state, verticalArrangement = Arrangement.Bottom) {
            items(vm.tape.lines, key = { it.id }) { line -> TapeRow(vm, line) { labelling = line.id } }
        }
    }
    labelling?.let { id ->
        LabelDialog(vm.tape.lines.firstOrNull { it.id == id }?.label.orEmpty(), { vm.label(id, it) }) { labelling = null }
    }
}

@Composable
private fun TapeRow(vm: CalculatorViewModel, line: TapeLine, onLabel: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val result = vm.results[line.id]
    val failed = result is LineResult.Error
    val editing = vm.editing == line.id
    val palette = LocalPalette.current
    val context = LocalContext.current
    val shown = vm.resultText(line.id)
    Box {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = "Open options", role = Role.Button) { open = true }
                .clearAndSetSemantics {
                    contentDescription = listOf("Line ${line.id}", line.label, line.text, if (failed) shown else "equals $shown", if (editing) "being edited" else "")
                        .filter { it.isNotEmpty() }.joinToString(", ")
                    onClick("Open options") { open = true; true }
                }
                .drawBehind { if (editing) drawRoundRect(palette.fill, cornerRadius = CornerRadius(12.dp.toPx())) }
                .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiveText("L${line.id}", 13.sp, { dim }, Modifier.widthIn(min = 28.dp))
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                if (line.label.isNotEmpty()) LiveText(line.label, 13.sp, { accent })
                LiveText(remember(line.text, vm.settings.grouping) { groupDigits(line.text, vm.settings.grouping).text }, 17.sp, { dim })
            }
            LiveText(
                shown, if (failed) 14.sp else 19.sp, { if (failed) error else text }, Modifier.weight(0.8f),
                FontWeight.Medium, TextAlign.End, 2,
            )
        }
        DropdownMenu(open, { open = false }) {
            @Composable fun item(text: String, action: () -> Unit) =
                DropdownMenuItem({ Text(text) }, { open = false; action() })
            item("Edit") { vm.edit(line.id) }
            if (!failed) item("Use result") { vm.insertReference(line.id) }
            item(if (line.label.isEmpty()) "Add label" else "Change label", onLabel)
            vm.plainResult(line.id)?.let { plain ->
                item("Copy result") { context.copyText(plain) }
                item("Share") { context.shareText("${line.text} = $shown") }
            }
            item("Delete") { vm.remove(line.id) }
        }
    }
}

/**
 * The line being typed. It is a real text field, so the cursor, selection, paste, hardware keyboards
 * and TalkBack all work; the on-screen keyboard is held back unless [words] is on.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InputLine(vm: CalculatorViewModel, words: Boolean, size: TextUnit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    val palette = LocalPalette.current
    LaunchedEffect(words) { focus.requestFocus() }
    InterceptPlatformTextInput({ request, next -> if (words) next.startInputMethod(request) else awaitCancellation() }) {
        BasicTextField(
            vm.input, vm::onInput,
            modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Calculation" },
            // The theme can be part way through a swipe, so this one colour does recompose.
            textStyle = TextStyle(fontFamily = Figtree, fontSize = size, color = palette.text, textAlign = TextAlign.End, fontFeatureSettings = "tnum"),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions { vm.equals() },
            singleLine = true,
            visualTransformation = remember(vm.settings.grouping) { DigitGrouping(vm.settings.grouping) },
            cursorBrush = SolidColor(palette.accent),
        )
    }
}

@Composable
fun LiveResult(vm: CalculatorViewModel, size: TextUnit, modifier: Modifier = Modifier) {
    val error = vm.error
    val live = vm.live
    val last = vm.tape.lines.lastOrNull()?.takeIf { vm.input.text.isEmpty() }?.let { vm.results[it.id] }
    val shown = live ?: last
    val text = when {
        error != null -> error
        shown is LineResult.Ok -> "= " + vm.format(shown.answer.value) + shown.answer.note?.let { " $it" }.orEmpty()
        shown is LineResult.Error && !shown.incomplete -> shown.message
        else -> ""
    }
    val message = error != null || shown is LineResult.Error
    LiveText(
        text, if (message) size * 0.72f else size,
        { if (error != null) this.error else if (live == null && !message) this.text else dim },
        // Only finished results and errors are announced, not every key press.
        modifier.fillMaxWidth().semantics { if (live == null || error != null) liveRegion = LiveRegionMode.Polite },
        align = TextAlign.End, maxLines = 2,
    )
}
