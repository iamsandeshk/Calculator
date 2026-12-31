package com.iamsandeshk.calculator.ui

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Flake(r: Random) {
    val x = r.nextFloat()
    val start = r.nextFloat()
    val radius = 1.2f + r.nextFloat() * 3.4f
    val speed = 0.018f + r.nextFloat() * 0.03f
    val phase = r.nextFloat() * 6f
}

/** False when the user has turned animations off, or battery saver is on. */
@Composable
private fun motionAllowed(): Boolean {
    val context = LocalContext.current
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var saving by remember { mutableStateOf(power.isPowerSaveMode) }
    var animations by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    LifecycleResumeEffect(Unit) {
        animations = ValueAnimator.areAnimatorsEnabled()
        saving = power.isPowerSaveMode
        onPauseOrDispose {}
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { saving = power.isPowerSaveMode }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return animations && !saving
}

@Composable
fun Snow(modifier: Modifier = Modifier) {
    if (!motionAllowed()) return
    val flakes = remember { Random(12).let { r -> List(38) { Flake(r) } } }
    var seconds by remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            while (true) withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) seconds += ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
            }
        }
    }
    val palette = LocalPalette.current
    Canvas(modifier) {
        val t = seconds
        val stroke = 0.8.dp.toPx()
        for (f in flakes) {
            val fall = (f.start + t * f.speed) % 1f
            val c = Offset(f.x * size.width + sin(t * 0.5f + f.phase) * 8.dp.toPx(), fall * size.height)
            val color = palette.snow.copy(alpha = 0.34f * (1f - fall))
            repeat(3) { arm ->
                val a = arm * PI.toFloat() / 3 + f.phase + t * 0.15f
                val d = Offset(cos(a), sin(a)) * f.radius.dp.toPx()
                drawLine(color, c - d, c + d, stroke, StrokeCap.Round)
            }
        }
    }
}
