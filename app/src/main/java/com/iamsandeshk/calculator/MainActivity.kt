package com.iamsandeshk.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.iamsandeshk.calculator.data.ThemeMode
import com.iamsandeshk.calculator.tools.Tools
import com.iamsandeshk.calculator.ui.CalculatorScreen
import com.iamsandeshk.calculator.ui.CalculatorTheme
import com.iamsandeshk.calculator.ui.Feedback
import com.iamsandeshk.calculator.ui.HistoryScreen
import com.iamsandeshk.calculator.ui.LocalFeedback
import com.iamsandeshk.calculator.ui.LocalPalette
import com.iamsandeshk.calculator.ui.MenuScreen
import com.iamsandeshk.calculator.ui.SettingsScreen
import com.iamsandeshk.calculator.ui.ToolScreen

class MainActivity : ComponentActivity() {
    private val vm: CalculatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            App(vm) { dark ->
                WindowCompat.getInsetsController(window, window.decorView).run {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDate()
    }

    override fun onStop() {
        vm.saveNow()
        super.onStop()
    }
}

@Composable
fun App(vm: CalculatorViewModel, onDark: (Boolean) -> Unit = {}) {
    val pager = rememberPagerState(if (vm.scientific) 1 else 0) { 2 }
    val system by rememberUpdatedState(isSystemInDarkTheme())
    // With the default theme the colours follow the finger from light to dark.
    val darkness = remember(pager) {
        {
            when (vm.settings.theme) {
                ThemeMode.BY_KEYPAD -> (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                ThemeMode.LIGHT -> 0f
                ThemeMode.DARK -> 1f
                ThemeMode.SYSTEM -> if (system) 1f else 0f
            }
        }
    }
    val view = LocalView.current
    val feedback = remember(view, vm.settings.haptics, vm.settings.sound) { Feedback(view, vm.settings.haptics, vm.settings.sound) }
    var route by rememberSaveable { mutableStateOf("") }
    var fromMenu by rememberSaveable { mutableStateOf(false) }

    CalculatorTheme(darkness) {
        val dark by remember(darkness) { derivedStateOf { darkness() > 0.5f } }
        LaunchedEffect(dark) { onDark(dark) }
        val palette = LocalPalette.current
        CompositionLocalProvider(LocalFeedback provides feedback, LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize().drawBehind { drawRect(palette.screen) }) {
                val back = { route = if (route.startsWith("tool/") && fromMenu) "menu" else "" }
                BackHandler(route.isNotEmpty()) { back() }
                AnimatedContent(
                    route,
                    transitionSpec = {
                        val forward = targetState.length > initialState.length
                        (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { if (forward) it / 10 else -it / 10 }) togetherWith fadeOut(tween(90))
                    },
                    label = "screen",
                ) { r ->
                    if (r.isEmpty()) CalculatorScreen(vm, pager) { route = it }
                    else Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        when (r) {
                            "menu" -> MenuScreen(back) { fromMenu = true; route = "tool/$it" }
                            "history" -> HistoryScreen(vm, back)
                            "settings" -> SettingsScreen(vm, back)
                            else -> Tools.byId(r.removePrefix("tool/"))?.let { tool -> ToolScreen(vm, tool, back) { route = "" } }
                        }
                    }
                }
            }
        }
    }
}
