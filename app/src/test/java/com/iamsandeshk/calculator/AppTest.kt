package com.iamsandeshk.calculator

import android.app.Application
import android.appwidget.AppWidgetManager
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.iamsandeshk.calculator.data.OneHanded
import com.iamsandeshk.calculator.data.Store
import com.iamsandeshk.calculator.data.ThemeMode
import com.iamsandeshk.calculator.tools.Tools
import com.iamsandeshk.calculator.widget.CalculatorWidget
import com.iamsandeshk.calculator.widget.WidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Drives the real screens. Pictures are written when run with recordRoborazziDebug. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xhdpi")
class AppTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var vm: CalculatorViewModel

    private fun start(setUp: CalculatorViewModel.() -> Unit = {}) {
        vm = CalculatorViewModel(app).apply(setUp)
        rule.setContent { App(vm) }
        rule.waitForIdle()
    }

    private fun tap(vararg names: String) = names.forEach {
        rule.onNodeWithContentDescription(it, useUnmergedTree = false).performClick()
        rule.waitForIdle()
    }

    private fun picture(name: String) = rule.onRoot().captureRoboImage("build/pictures/$name.png")

    private fun CalculatorViewModel.sample() {
        listOf("1240+360", "L1+18%").forEach { type(it); equals() }
        label(1, "Groceries"); label(2, "With GST")
        type("L2÷4")
    }

    @Test fun typingAndEquals() {
        start()
        tap("1", "2", "plus", "3")
        assertEquals("12+3", vm.input.text)
        rule.onNodeWithText("= 15").assertIsDisplayed()
        tap("equals")
        assertEquals("", vm.input.text)
        tap("multiply", "2", "equals")
        assertEquals("30", vm.resultText(2))
        assertEquals(2, vm.history.size)
        assertEquals("15×2", vm.history[0].expression)
    }

    @Test fun errorsAreShown() {
        start()
        tap("5", "divide", "0", "equals")
        rule.onNodeWithText("Can't divide by zero").assertIsDisplayed()
        assertEquals("5÷0", vm.input.text)
        tap("Backspace", "2", "equals")
        assertEquals("2.5", vm.resultText(1))
    }

    @Test fun swipeShowsScientificKeysAndTurnsDark() {
        start()
        picture("basic-light")
        rule.onNodeWithContentDescription("5").performTouchInput { swipeLeft(startX = 200f, endX = -500f) }
        rule.waitForIdle()
        assertTrue(vm.scientific)
        tap("sine")
        assertEquals("sin(", vm.input.text)
        tap("Show basic keypad", "3", "0", "close bracket")
        rule.onNodeWithText("= 0.5").assertIsDisplayed()
        tap("Angles in degrees. Switch to radians")
        assertFalse(vm.settings.degrees)
    }

    @Test fun editingATapeLineUpdatesTheRest() {
        start { sample() }
        rule.onNode(hasContentDescription("Line 1, Groceries, 1240+360, equals 1,600")).performClick()
        rule.onNodeWithText("Edit").performClick()
        rule.waitForIdle()
        assertEquals("1240+360", vm.input.text)
        tap("Clear")
        vm.edit(1)
        rule.runOnIdle { vm.onInput(TextFieldValue("2000", TextRange(4))) }
        tap("equals")
        rule.onNode(hasContentDescription("Line 2, With GST, L1+18%, equals 2,360")).assertIsDisplayed()
        tap("Undo")
        assertEquals(1, vm.editing)
        tap("Undo", "Undo")
        rule.onNode(hasContentDescription("Line 2, With GST, L1+18%, equals 1,888")).assertIsDisplayed()
    }

    @Test fun cursorEditsInTheMiddleAndUndoes() {
        start()
        rule.runOnIdle { vm.onInput(TextFieldValue("12+34", TextRange(2))) }
        tap("5")
        assertEquals("125+34", vm.input.text)
        assertEquals(3, vm.input.selection.end)
        tap("Undo")
        assertEquals("12+34", vm.input.text)
        tap("Redo")
        assertEquals("125+34", vm.input.text)
        rule.runOnIdle { vm.onInput(TextFieldValue("2+asin(", TextRange(7))) }
        tap("Backspace")
        assertEquals("2+", vm.input.text)
    }

    @Test fun operatorsReplaceEachOtherButMinusCanFollow() {
        start()
        tap("5", "plus", "multiply")
        assertEquals("5×", vm.input.text)
        tap("minus", "2")
        rule.onNodeWithText("= −10").assertIsDisplayed()
    }

    @Test fun stateSurvivesARestart() {
        start { sample(); update(settings.copy(degrees = false)); toolInput("gst", "amount", "99") }
        vm.saveNow()
        val again = CalculatorViewModel(app)
        assertEquals(vm.tape, again.tape)
        assertEquals("L2÷4", again.input.text)
        assertEquals(4, again.input.selection.end)
        assertFalse(again.settings.degrees)
        assertEquals("99", again.toolInputs["gst"]?.get("amount"))
        assertEquals(2, again.history.size)
    }

    @Test fun damagedFileIsSetAside() {
        val f = File(app.filesDir, "bad.json").apply { writeText("{nonsense") }
        assertEquals("", Store(f).load().input)
        assertTrue(File(app.filesDir, "bad.json.damaged").exists())
    }

    @Test fun menuSwipesSearchesAndOpensTools() {
        start()
        tap("All calculators")
        picture("menu-study")
        rule.onNodeWithContentDescription("CGPA").performTouchInput { swipeLeft(startX = 200f, endX = -500f) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("EMI").assertIsDisplayed()
        picture("menu-money")
        rule.onNodeWithText("Maths").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Fractions").assertIsDisplayed()
        tap("Search calculators")
        rule.onNodeWithContentDescription("Search calculators").performTextReplacement("loan")
        rule.waitForIdle()
        tap("EMI")
        rule.onNodeWithContentDescription("Loan amount").performTextReplacement("1000000")
        rule.onNodeWithContentDescription("Interest rate % a year").performTextReplacement("8.5")
        rule.onNodeWithContentDescription("Loan term").performTextReplacement("20")
        rule.waitForIdle()
        rule.onAllNodesWithText("8,678.23", substring = true).assertCountEquals(1)
        picture("tool-emi")
        rule.onNodeWithText("Add to tape").performClick()
        rule.waitForIdle()
        assertEquals("EMI", vm.tape.lines.single().label)
        assertEquals("8678.23", vm.tape.lines.single().text)
    }

    @Test fun historySearchAndUse() {
        start { sample() }
        rule.runOnIdle { vm.labelHistory(1, "Food") }
        tap("History")
        picture("history")
        tap("Search history")
        rule.onNodeWithContentDescription("Search history").performTextReplacement("food")
        rule.waitForIdle()
        rule.onAllNodesWithText("= ", substring = true).assertCountEquals(1)
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("Use result").performClick()
        rule.waitForIdle()
        assertEquals("L2÷41600", vm.input.text)
    }

    private fun assertKeysFit(scientific: Boolean) {
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val names = if (scientific) listOf("sine", "to the power of", "inverse hyperbolic tangent", "natural logarithm", "Euler's number")
        else listOf("open bracket", "divide", "7", "0", "decimal point", "equals")
        for (n in names + listOf("Settings", "Backspace", "Undo")) {
            val b = rule.onNode(hasContentDescription(n) and hasClickAction()).getUnclippedBoundsInRoot()
            assertTrue("$n $b in $root", b.left >= 0.dp && b.top >= 0.dp && b.right <= root.right && b.bottom <= root.bottom)
            assertTrue("$n is ${b.right - b.left} by ${b.bottom - b.top}", b.right - b.left >= 36.dp && b.bottom - b.top >= 30.dp)
        }
        val bar = rule.onNodeWithContentDescription("Backspace").getUnclippedBoundsInRoot()
        val key = rule.onNodeWithContentDescription(names.first()).getUnclippedBoundsInRoot()
        assertTrue("bar and keys overlap: $bar $key", bar.bottom <= key.top + 1.dp || bar.right <= key.left + 1.dp)
    }

    @Test @Config(qualifiers = "w320dp-h480dp-hdpi") fun smallPhone() { start { sample() }; assertKeysFit(false); picture("small") }
    @Test @Config(qualifiers = "w320dp-h480dp-hdpi", fontScale = 2f) fun smallPhoneLargestText() { start { sample() }; assertKeysFit(false); picture("small-large-text") }
    @Test @Config(fontScale = 2f) fun largestText() { start { sample() }; assertKeysFit(false); picture("large-text"); tap("All calculators"); picture("menu-large-text") }
    @Test @Config(qualifiers = "w740dp-h360dp-land-xhdpi") fun landscape() { start { sample() }; assertKeysFit(false); assertKeysFit(true); picture("landscape") }
    @Test @Config(qualifiers = "w568dp-h320dp-land-hdpi") fun smallLandscape() { start { sample() }; assertKeysFit(false); picture("small-landscape") }
    @Test @Config(qualifiers = "w800dp-h1280dp-mdpi") fun tablet() { start { sample() }; assertKeysFit(false); assertKeysFit(true); picture("tablet") }
    @Test fun scientificDark() { start { showKeypad(true); type("sin("); type("30)") }; assertKeysFit(true); picture("scientific-dark") }
    @Test fun scientificLight() { start { showKeypad(true); sample(); update(settings.copy(theme = ThemeMode.LIGHT)) }; picture("scientific-light") }
    @Test fun basicDark() { start { sample(); update(settings.copy(theme = ThemeMode.DARK)) }; picture("basic-dark"); tap("Settings"); picture("settings-dark") }
    @Test fun oneHanded() { start { sample(); update(settings.copy(oneHanded = OneHanded.RIGHT)) }; assertKeysFit(false); picture("one-handed") }

    @Test fun everyToolOpens() {
        start()
        tap("All calculators")
        for (t in Tools.all) {
            rule.onNodeWithText(t.section.title).performClick()
            rule.waitForIdle()
            tap(t.title)
            rule.onAllNodesWithContentDescription("Back").assertCountEquals(1)
            assertTrue(t.title, rule.onAllNodesWithText(t.title).fetchSemanticsNodes().isNotEmpty())
            if (t.id in setOf("cgpa", "units", "natural", "age")) picture("tool-${t.id}")
            tap("Back")
        }
    }

    @Test fun digitsAreGroupedWhileTyping() {
        val w = com.iamsandeshk.calculator.engine.Grouping.WESTERN
        val g = com.iamsandeshk.calculator.ui.groupDigits("1234567.8901+L1000+99", w)
        assertEquals("1,234,567.8901+L1000+99", g.text)
        // Every cursor position survives the trip to the screen and back.
        for (i in 0.."1234567.8901+L1000+99".length) assertEquals(i, g.original[g.shown[i]])
        assertEquals("1,23,456", com.iamsandeshk.calculator.ui.groupDigits("123456", com.iamsandeshk.calculator.engine.Grouping.INDIAN).text)
        assertEquals("days until 14 Aug 2027", com.iamsandeshk.calculator.ui.groupDigits("days until 14 Aug 2027", w).text)
    }

    @Test fun widgetCalculates() {
        fun run(keys: String) = keys.fold(WidgetState()) { s, k -> s.press(k.toString()) }
        assertEquals("15", run("12+3=").answer(vmGrouping))
        assertEquals("30", run("12+3=×2").answer(vmGrouping))
        assertEquals("7", run("12+3=7").answer(vmGrouping))
        assertEquals("12", run("12+").answer(vmGrouping))
        assertEquals("24", run("12+×2").answer(vmGrouping))
        assertEquals("−5", run("−5").answer(vmGrouping))
        assertEquals("−3", run("2−7=+2").answer(vmGrouping))
        assertEquals("Can't divide by zero", run("5÷0=").answer(vmGrouping))
        assertEquals("0", run("5C").answer(vmGrouping))
        assertEquals("0", run("==÷⌫").answer(vmGrouping))
    }
    private val vmGrouping = com.iamsandeshk.calculator.engine.Grouping.WESTERN

    @Test fun widgetButtonsWork() {
        val manager = AppWidgetManager.getInstance(app)
        val id = shadowOf(manager).createWidget(CalculatorWidget::class.java, R.layout.widget)
        for (k in listOf(R.id.k1, R.id.k8, R.id.kmul, R.id.k4, R.id.keq)) {
            shadowOf(manager).getViewFor(id).findViewById<View>(k).performClick()
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        val view = shadowOf(manager).getViewFor(id)
        assertEquals("72", view.findViewById<TextView>(R.id.answer).text.toString())
        assertEquals("18×4", view.findViewById<TextView>(R.id.expression).text.toString())
        rule.runOnUiThread {
            val fresh = CalculatorWidget.views(rule.activity, WidgetState("18×4", true, "72")).apply(rule.activity, FrameLayout(rule.activity))
            rule.activity.setContentView(FrameLayout(rule.activity).apply { addView(fresh, FrameLayout.LayoutParams(620, 620)) })
        }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        rule.activity.findViewById<View>(android.R.id.content).captureRoboImage("build/pictures/widget.png")
        assertTrue(CalculatorWidget.keys.size == 18)
    }

    @Test fun noInternetPermission() {
        val p = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        assertTrue(p.requestedPermissions.orEmpty().none { "INTERNET" in it || "NETWORK" in it })
    }
}
