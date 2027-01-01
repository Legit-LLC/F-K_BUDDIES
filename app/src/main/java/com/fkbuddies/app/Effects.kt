package com.fkbuddies.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** The tube plus lean with the phone, tap ripple and drop-in splash. */
@Composable
fun LiveTube(pattern: Int, drops: Int, fill: Float, doodle: String) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var lean by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { lean = (e.values[0] * 1.5f).coerceIn(-12f, 12f) }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sensors.unregisterListener(listener) }
    }
    val angle by animateFloatAsState(lean, spring(dampingRatio = .35f, stiffness = 80f), label = "")
    val ripple = remember { Animatable(1f) }
    var tap by remember { mutableStateOf(Offset.Zero) }
    val fall = remember { Animatable(1f) }
    var seen by remember { mutableIntStateOf(drops) }
    LaunchedEffect(drops) {
        val added = drops > seen
        seen = drops
        if (added) {
            fall.snapTo(0f)
            fall.animateTo(1f, tween(900, easing = FastOutLinearInEasing))
        }
    }
    Box(
        Modifier.size(140.dp, 240.dp)
            .graphicsLayer { rotationZ = angle }
            .pointerInput(Unit) {
                detectTapGestures {
                    tap = it
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    scope.launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(600)) }
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
        OozeTube(pattern, drops, fill)
        Canvas(Modifier.matchParentSize()) {
            val p = ripple.value
            if (p < 1f) repeat(3) {
                drawCircle(Color.White.copy(alpha = 1f - p), p * (30f + it * 30f), tap, style = Stroke(4f))
            }
            val f = fall.value
            if (f > .7f && f < 1f) {
                val s = (f - .7f) / .3f
                val surface = Offset(size.width / 2, size.height * (1 - fill))
                drawCircle(Color.White.copy(alpha = 1f - s), s * size.width * .6f, surface)
            }
        }
        if (fall.value < .75f) Text(doodle, Modifier.offset(y = (fall.value * 240f * (1 - fill)).dp), style = MaterialTheme.typography.headlineMedium)
    }
}
