package com.iamsandeshk.calculator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.iamsandeshk.calculator.CalculatorViewModel
import com.iamsandeshk.calculator.data.OneHanded
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalculatorScreen(vm: CalculatorViewModel, pager: PagerState, open: (String) -> Unit) {
    var words by rememberSaveable { mutableStateOf(false) }
    val ime = WindowInsets.isImeVisible
    var imeShown by remember { mutableStateOf(false) }
    // Closing the phone's keyboard brings the calculator keys back.
    LaunchedEffect(ime) {
        if (ime) imeShown = true else if (imeShown) { imeShown = false; words = false }
    }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { vm.showKeypad(it == 1) } }

    val screenHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val onKey: (String) -> Unit = { if (it == "=") vm.equals() else vm.type(it) }
    val display: @Composable (Modifier) -> Unit = { DisplayPane(vm, words, { words = !words }, open, textScale(screenHeight), it) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (vm.settings.snow) Snow(Modifier.fillMaxWidth().height(maxHeight * 0.3f))
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            val w = maxWidth
            val h = maxHeight
            when {
                words -> display(Modifier.fillMaxSize())
                w > h -> Row(Modifier.fillMaxSize()) {
                    val both = w >= 600.dp
                    val left = (w * 0.34f).coerceAtLeast(318.dp)
                    display(Modifier.width(left).fillMaxHeight())
                    Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        if (both) BothKeypads(onKey, Modifier.fillMaxSize()) else SwipeKeypads(pager, onKey, Modifier.fillMaxSize())
                    }
                }
                else -> Column(Modifier.fillMaxSize()) {
                    // What the display can't do without: two bars, the typed line and its result.
                    val text = with(LocalDensity.current) { ((INPUT_SP + RESULT_SP) * 1.35f * textScale(screenHeight)).sp.toDp() }
                    val most = h - 96.dp - text - 14.dp
                    // Leave a tape line in view as long as the keys stay a comfortable size.
                    val room = max(most - 56.dp, min(most, 44.dp * 5 + DOTS))
                    display(Modifier.weight(1f).fillMaxWidth())
                    if (w >= 600.dp) BothKeypads(onKey, Modifier.fillMaxWidth().height(min(room, w / 8 * 5)).padding(horizontal = 16.dp))
                    else {
                        val side = vm.settings.oneHanded
                        val width = if (side == OneHanded.OFF) w else w * 0.8f
                        SwipeKeypads(
                            pager, onKey,
                            Modifier.width(width).height(min(room, (width - 24.dp) / 4 * 5 + DOTS))
                                .align(if (side == OneHanded.LEFT) Alignment.Start else if (side == OneHanded.RIGHT) Alignment.End else Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
    }
}

private const val INPUT_SP = 32f
private const val RESULT_SP = 24f
private val DOTS = 34.dp

private fun textScale(height: Dp) = if (height < 560.dp) 0.82f else 1f

@Composable
private fun DisplayPane(vm: CalculatorViewModel, words: Boolean, onWords: () -> Unit, open: (String) -> Unit, scale: Float, modifier: Modifier) {
    val context = LocalContext.current
    var clearing by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            IconKey(Icons.settings, "Settings", { open("settings") })
            IconKey(Icons.history, "History", { open("history") })
            IconKey(Icons.menu, "All calculators", { open("menu") })
            Spacer(Modifier.weight(1f))
            if (vm.tape.lines.isNotEmpty()) {
                IconKey(Icons.trash, "Clear tape", { clearing = true })
                IconKey(Icons.share, "Share tape", { context.shareText(vm.tapeAsText()) })
            }
        }
        TapeList(vm, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp))
        vm.editing?.let { LiveText("Editing line $it. Press = to save.", 14.sp, { accent }, Modifier.padding(horizontal = 20.dp)) }
        InputLine(vm, words, (INPUT_SP * scale).sp, Modifier.padding(horizontal = 20.dp))
        LiveResult(vm, (RESULT_SP * scale).sp, Modifier.padding(horizontal = 20.dp).heightIn(min = with(LocalDensity.current) { (RESULT_SP * scale * 1.3f).sp.toDp() }))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextKey(
                if (vm.settings.degrees) "DEG" else "RAD",
                if (vm.settings.degrees) "Angles in degrees. Switch to radians" else "Angles in radians. Switch to degrees",
            ) { vm.update(vm.settings.copy(degrees = !vm.settings.degrees)) }
            IconKey(Icons.keyboard, if (words) "Show calculator keys" else "Type words", onWords, color = { if (words) accent else dim })
            Spacer(Modifier.weight(1f))
            IconKey(Icons.undo, "Undo", vm::undo, enabled = vm.canUndo)
            IconKey(Icons.redo, "Redo", vm::redo, enabled = vm.canRedo)
            TextKey("C", "Clear", vm::clear)
            IconKey(Icons.backspace, "Backspace", vm::backspace, repeats = true)
        }
    }
    if (clearing) ConfirmDialog("Clear the tape?", "All ${vm.tape.lines.size} lines will go. Undo brings them back, and your history stays.", "Clear", vm::clearTape) { clearing = false }
}

/** A small text button in the bar above the keys. */
@Composable
private fun TextKey(text: String, description: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val feedback = LocalFeedback.current
    Box(
        Modifier.size(if (text.length > 1) 60.dp else 48.dp, 48.dp)
            .clickable(role = Role.Button) { feedback.press(); onClick() }
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            }
            .drawBehind {
                val high = 30.dp.toPx()
                val inset = 5.dp.toPx()
                drawRoundRect(palette.fill, Offset(inset, (size.height - high) / 2), Size(size.width - inset * 2, high), CornerRadius(high / 2))
            },
        Alignment.Center,
    ) { KeyText(text, 15.dp, { this.text }) }
}

@Composable
private fun BothKeypads(onKey: (String) -> Unit, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(14.dp)) {
    Keypad(true, onKey, Modifier.weight(1f).fillMaxHeight())
    Keypad(false, onKey, Modifier.weight(1f).fillMaxHeight())
}

@Composable
private fun SwipeKeypads(pager: PagerState, onKey: (String) -> Unit, modifier: Modifier) = Column(modifier) {
    HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
        Keypad(page == 1, onKey, Modifier.fillMaxSize().padding(horizontal = 12.dp))
    }
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val other = 1 - pager.currentPage
    val flip = { scope.launch { pager.animateScrollToPage(1 - pager.currentPage) }; Unit }
    Box(
        Modifier.align(Alignment.CenterHorizontally).size(96.dp, DOTS)
            .clickable(role = Role.Button, onClick = flip)
            .clearAndSetSemantics {
                contentDescription = if (other == 1) "Show scientific keypad" else "Show basic keypad"
                role = Role.Button
                onClick { flip(); true }
            }
            .drawBehind {
                val f = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                val dot = 7.dp.toPx()
                val long = 22.dp.toPx()
                val gap = 8.dp.toPx()
                val a = dot + (long - dot) * (1 - f)
                val b = dot + (long - dot) * f
                val x = (size.width - a - b - gap) / 2
                val y = (size.height - dot) / 2
                val off = lerp(palette.line, palette.dim, 0.45f)
                drawRoundRect(lerp(palette.accent, off, f), Offset(x, y), Size(a, dot), CornerRadius(dot))
                drawRoundRect(lerp(off, palette.accent, f), Offset(x + a + gap, y), Size(b, dot), CornerRadius(dot))
            },
    )
}
