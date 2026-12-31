package com.iamsandeshk.calculator.ui

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Vibration and click sound for a key press. */
class Feedback(private val view: View?, private val haptics: Boolean, private val sound: Boolean) {
    private val audio = view?.context?.getSystemService(AudioManager::class.java)

    fun press() {
        if (haptics) view?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (sound) audio?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.5f)
    }
}

val LocalFeedback = staticCompositionLocalOf { Feedback(null, haptics = false, sound = false) }

/** A raised key: soft shadow, bevelled rim, concave dish and a highlight along the top. */
private fun DrawScope.drawKey(c: KeyColors, darkness: Float, pressed: Float) {
    val radius = CornerRadius(size.minDimension / 2)
    val dp = 1.dp.toPx()
    // Layered outlines make a soft shadow without a blur, which older phones can't draw quickly.
    val lift = 1f - pressed
    for (i in 5 downTo 1) {
        val spread = i * 0.9f * dp * lift
        drawRoundRect(
            Color.Black.copy(alpha = (if (darkness > 0.5f) 0.16f else 0.035f)),
            Offset(-spread * 0.5f, spread + dp * 2f * lift), Size(size.width + spread, size.height + spread * 0.5f), radius * 1.05f,
        )
    }
    drawRoundRect(Brush.verticalGradient(listOf(c.rimTop, c.rimBottom)), cornerRadius = radius)
    drawRoundRect(c.edge, cornerRadius = radius, style = Stroke(dp * 0.8f))
    val inset = size.minDimension * 0.11f
    drawRoundRect(
        Brush.verticalGradient(listOf(c.dishTop, c.dishBottom), inset, size.height - inset),
        Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), CornerRadius(size.minDimension / 2 - inset),
    )
    val shine = size.height * 0.17f
    val side = size.minDimension * 0.2f
    drawOval(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f - 0.4f * darkness), Color.Transparent), size.height * 0.03f, size.height * 0.03f + shine),
        Offset(side, size.height * 0.03f), Size(size.width - side * 2, shine),
    )
}

@Composable
fun Key(
    description: String,
    onClick: () -> Unit,
    colors: Palette.() -> KeyColors,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val feedback by rememberUpdatedState(LocalFeedback.current)
    val palette = LocalPalette.current
    val depth by animateFloatAsState(
        if (pressed) 1f else 0f, if (pressed) tween(50) else spring(dampingRatio = 0.55f, stiffness = 700f), label = "key",
    )
    LaunchedEffect(pressed) { if (pressed) feedback.press() }
    Box(
        modifier
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .graphicsLayer {
                val s = 1f - 0.05f * depth
                scaleX = s
                scaleY = s
                translationY = 2.5.dp.toPx() * depth
            }
            .drawBehind {
                drawKey(palette.colors(), palette.darkness, depth.coerceIn(0f, 1f))
                if (focused) drawRoundRect(palette.accent, cornerRadius = CornerRadius(size.minDimension / 2), style = Stroke(3.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** Key text is sized from the key, which is already large, so it can never be clipped by it. */
@Composable
fun KeyText(text: String, size: Dp, color: Palette.() -> Color, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    BasicText(
        text,
        modifier.clearAndSetSemantics {},
        style = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = with(LocalDensity.current) { size.toSp() }),
        color = ColorProducer { palette.color() },
        maxLines = 1,
        softWrap = false,
    )
}

/** An icon whose colour is read while drawing. */
@Composable
fun LiveIcon(icon: ImageVector, color: Palette.() -> Color, modifier: Modifier = Modifier) {
    val painter = rememberVectorPainter(icon)
    val palette = LocalPalette.current
    Box(modifier.drawBehind { with(painter) { draw(size, colorFilter = ColorFilter.tint(palette.color())) } })
}

/** A 48dp touch target around an icon. With [repeats], holding it keeps going. */
@Composable
fun IconKey(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    repeats: Boolean = false,
    color: Palette.() -> Color = { accent },
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val feedback by rememberUpdatedState(LocalFeedback.current)
    val action by rememberUpdatedState(onClick)
    val palette = LocalPalette.current
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        held = false
        feedback.press()
        if (!repeats) return@LaunchedEffect
        delay(420)
        held = true
        while (true) {
            action()
            delay(65)
        }
    }
    Box(
        modifier
            .size(48.dp)
            .drawBehind {
                if (pressed || focused) drawCircle(palette.fill)
                if (focused) drawCircle(palette.accent, style = Stroke(2.dp.toPx()))
            }
            .clickable(source, null, enabled, role = Role.Button) { if (!held) action(); held = false }
            .semantics { contentDescription = description },
        Alignment.Center,
    ) {
        LiveIcon(icon, { if (enabled) color() else color().copy(alpha = 0.35f) }, Modifier.size(25.dp))
    }
}

@Composable
fun KeyIcon(icon: ImageVector, size: Dp) = LiveIcon(icon, { accent }, Modifier.size(size))
