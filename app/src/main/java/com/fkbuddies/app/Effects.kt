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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** The tube plus chat bubble, lean, tap ripple, drop-in drawings, sounds and ingredient chips. */
@Composable
fun LiveTube(pattern: Int, drops: Int, fill: Float, doodle: String) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("vault", 0) }
    // Bubbling stops by itself when the app is not in front.
    LaunchedEffect(Unit) {
        while (true) {
            delay((500L..1600L).random())
            if (view.hasWindowFocus() && prefs.getBoolean("sound", true)) playAmbient(bubble)
        }
    }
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
            fall.animateTo(1f, tween(1600, easing = FastOutLinearInEasing))
        }
    }
    // The Lab saves before redrawing, so the saved tube matches what is on screen.
    val tube = remember(drops, pattern) {
        prefs.getString("s", null)?.let { JSONObject(it).getJSONObject("tube") }
    }
    val list = tube?.getJSONArray("drops")?.let { a -> List(a.length()) { a.getJSONObject(it) } } ?: emptyList()
    var picked by remember(pattern) { mutableIntStateOf(-1) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (drops < SLOTS) Surface(color = Color.White, shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)) {
            Text("Go ahead, slip it in...", Modifier.padding(12.dp, 8.dp), color = Color.Black)
        }
        Row {
            Box(
                Modifier.size(140.dp, 240.dp)
                    .graphicsLayer { rotationZ = angle }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            tap = it
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            if (prefs.getBoolean("sound", true)) play(clink)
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
                if (fall.value < .8f) Row(Modifier.offset(y = (fall.value * 240f * (1 - fill)).dp)) {
                    words(list.lastOrNull()?.getString("words") ?: "").forEach { Sketch(it, Modifier.size(44.dp)) }
                }
            }
            Column(Modifier.height(240.dp).verticalScroll(rememberScrollState())) {
                list.forEachIndexed { i, d ->
                    val first = words(d.getString("words")).firstOrNull() ?: ""
                    TextButton({ picked = if (picked == i) -1 else i }) { Sketch(first, Modifier.size(40.dp)) }
                }
            }
        }
        list.getOrNull(picked)?.let { d ->
            val change = delta(d.getString("words"), tube!!.getString("id"))
            val top = change.indices.maxByOrNull { abs(change[it]) } ?: 0
            val stat = listOf("Volatility", "Mass", "Mutation", "Color", "Aggression", "Anomaly")[top]
            val amount = change[top].roundToInt()
            Row { words(d.getString("words")).forEach { Sketch(it, Modifier.size(96.dp).padding(2.dp)) } }
            Text("Contributed by ${d.getString("by")} • $stat ${if (amount > 0) "+" else ""}$amount")
        }
    }
}
