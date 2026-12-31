package com.iamsandeshk.calculator.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.iamsandeshk.calculator.R

@OptIn(ExperimentalTextApi::class)
private fun figtree(weight: Int) =
    Font(R.font.figtree, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Figtree = FontFamily(figtree(400), figtree(500), figtree(600), figtree(700))

class KeyColors(
    val rimTop: Color, val rimBottom: Color, val dishTop: Color, val dishBottom: Color, val edge: Color, val text: Color,
)

private fun mix(a: KeyColors, b: KeyColors, f: Float) = when (f) {
    0f -> a
    1f -> b
    else -> KeyColors(
        lerp(a.rimTop, b.rimTop, f), lerp(a.rimBottom, b.rimBottom, f), lerp(a.dishTop, b.dishTop, f),
        lerp(a.dishBottom, b.dishBottom, f), lerp(a.edge, b.edge, f), lerp(a.text, b.text, f),
    )
}

/**
 * Colours for any point between light (0) and dark (1). Reading them inside draw code lets the
 * theme follow a swipe without recomposing the screen.
 */
@Stable
class Palette(private val dark: () -> Float) {
    val darkness get() = dark()
    private fun c(light: Long, night: Long) = lerp(Color(light), Color(night), dark())

    val screen get() = c(0xFFFFFFFF, 0xFF000000)
    val text get() = c(0xFF0D0D0F, 0xFFFFFFFF)
    val dim get() = c(0xFF5D616A, 0xFFA9AFBA)
    val accent get() = c(0xFF1A66D9, 0xFF5BA4FF)
    val line get() = c(0xFFE3E3E7, 0xFF26282D)
    val fill get() = c(0xFFEDEDF0, 0xFF1F2126)
    val error get() = c(0xFFB3261E, 0xFFFF8A80)
    val snow get() = c(0xFF464850, 0xFFFFFFFF)

    val plainKey get() = mix(plainLight, plainDark, dark())
    val functionKey get() = mix(functionLight, functionDark, dark())
    val operatorKey get() = blue
    val equalsKey get() = green

    private companion object {
        fun k(a: Long, b: Long, c: Long, d: Long, e: Long, t: Long) =
            KeyColors(Color(a), Color(b), Color(c), Color(d), Color(e), Color(t))
        val plainLight = k(0xFFFDFDFD, 0xFFD3D3D6, 0xFFDEDEE1, 0xFFF3F3F5, 0xFFC3C3C8, 0xFF0D0D0F)
        val plainDark = k(0xFF3D4047, 0xFF17181B, 0xFF1C1D20, 0xFF2B2D32, 0xFF4A4D55, 0xFFFFFFFF)
        val functionLight = k(0xFFFDFDFD, 0xFFD3D3D6, 0xFFDEDEE1, 0xFFF3F3F5, 0xFFC3C3C8, 0xFF174FB4)
        val functionDark = plainDark
        val blue = k(0xFF5AA4FF, 0xFF1748A8, 0xFF1C58C9, 0xFF3A82E8, 0xFF1748A8, 0xFFFFFFFF)
        val green = k(0xFF6FD486, 0xFF1A6B2E, 0xFF207F38, 0xFF2F984A, 0xFF1A6B2E, 0xFFFFFFFF)
    }
}

val LocalPalette = staticCompositionLocalOf { Palette { 0f } }

@Composable
fun CalculatorTheme(darkness: () -> Float, content: @Composable () -> Unit) {
    val palette = remember(darkness) { Palette(darkness) }
    val night by remember(darkness) { derivedStateOf { darkness() > 0.5f } }
    val scheme = remember(night) {
        val p = Palette { if (night) 1f else 0f }
        if (night) darkColorScheme(
            primary = p.accent, onPrimary = Color.Black, background = p.screen, surface = p.screen, onSurface = p.text,
            onBackground = p.text, onSurfaceVariant = p.dim, surfaceContainer = p.fill, surfaceContainerHigh = p.fill,
            surfaceContainerHighest = p.line, outline = p.dim, outlineVariant = p.line, error = p.error,
            secondaryContainer = p.line, onSecondaryContainer = p.text,
        ) else lightColorScheme(
            primary = p.accent, onPrimary = Color.White, background = p.screen, surface = p.screen, onSurface = p.text,
            onBackground = p.text, onSurfaceVariant = p.dim, surfaceContainer = p.screen, surfaceContainerHigh = p.screen,
            surfaceContainerHighest = p.fill, outline = p.dim, outlineVariant = p.line, error = p.error,
            secondaryContainer = p.fill, onSecondaryContainer = p.text,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(LocalPalette provides palette, content = content)
    }
}

private val type = Typography().run {
    fun TextStyle.f() = copy(fontFamily = Figtree, letterSpacing = 0.sp)
    Typography(
        displayLarge.f(), displayMedium.f(), displaySmall.f(), headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(), bodyLarge.f(), bodyMedium.f(), bodySmall.f(),
        labelLarge.f(), labelMedium.f(), labelSmall.f(),
    )
}
