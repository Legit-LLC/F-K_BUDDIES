package com.fkbuddies.app

import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

@Composable
fun Incubator(state: JSONObject, version: Int, save: () -> Unit) {
    val inc = state.getJSONArray("inc")
    Text("SLOTS IN USE: ${inc.length()} of $INCUBATOR_SLOTS")
    if (inc.length() == 0) Text("Incubator empty. Fill a tube in the LAB.")
    inc.objects().forEach { t ->
        key(t.getString("id")) {
            IncubatorSlot(state, t, version, save)
            HorizontalDivider()
        }
    }
}

/** Day 1: settling bands. Day 2: pulsing silhouette. Day 3: cracks and condensation. */
@Composable
private fun StageTube(pattern: Int, drops: Int, day: Int) {
    val t by rememberInfiniteTransition(label = "").animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "")
    Box {
        OozeTube(pattern, drops, .8f)
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val wave = sin(t * 2 * PI.toFloat())
            when (day) {
                0 -> {
                    repeat(3) { i -> drawRect(Color.Black.copy(alpha = .15f + i * .12f), Offset(0f, h * (.4f + i * .18f) + wave * 6), Size(w, h * .07f)) }
                    repeat(4) { i -> drawCircle(Color.White.copy(alpha = .5f), 7f, Offset(w * (.25f + i * .17f), h * (.95f - ((t + i * .25f) % 1f) * .7f))) }
                }
                1 -> {
                    val pulse = 1f + .08f * wave
                    val body = Offset(w / 2, h * .65f)
                    drawCircle(Color.White.copy(alpha = .2f + .15f * abs(wave)), w * .42f * pulse, body)
                    drawCircle(Color.Black.copy(alpha = .75f), w * .25f * pulse, body)
                    drawCircle(Color.Black.copy(alpha = .75f), w * .15f * pulse, body + Offset(w * .08f, -w * .28f))
                }
                else -> {
                    val cracks = listOf(.2f to .25f, .4f to .33f, .33f to .45f, .55f to .5f)
                    cracks.zipWithNext().forEach { (a, b) ->
                        drawLine(Color.White, Offset(w * a.first, h * a.second), Offset(w * b.first, h * b.second), 3f)
                        drawLine(Color.White, Offset(w * (1 - a.first), h * (a.second + .25f)), Offset(w * (1 - b.first), h * (b.second + .25f)), 2f)
                    }
                    repeat(12) { i ->
                        val slide = (t * (1 + i % 2) + i * .618f) % 1f
                        drawCircle(Color.White.copy(alpha = .6f), 3f + i % 3 * 2, Offset(w * (.08f + (i * .377f) % .84f), h * (.1f + .85f * slide)))
                    }
                }
            }
        }
    }
}

/** Day 1 reveals the most extreme stat, day 2 the next, day 3 the third. */
private fun clue(v: List<Float>, day: Int): String {
    val i = v.indices.sortedByDescending { abs(v[it] - 128) }[day]
    val (high, low) = listOf(
        "High thermal anomaly" to "Vital signs suspiciously still",
        "Containment scale is straining" to "Telemetry detects very little specimen",
        "Telemetry detects bilateral asymmetry" to "Structure is stubbornly simple",
        "Glow reads outside the normal spectrum" to "Pigment is draining away",
        "Something is tapping back on the glass" to "Specimen appears to be napping",
        "Parts detected floating unattached" to "Disappointingly ordinary tissue"
    )[i]
    return if (v[i] >= 128) high else low
}

@Composable
private fun IncubatorSlot(state: JSONObject, t: JSONObject, version: Int, save: () -> Unit) {
    val view = LocalView.current
    var cracks by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    LaunchedEffect(scanning) {
        if (scanning) {
            repeat(6) { beep(ToneGenerator.TONE_PROP_BEEP); delay(220) }
            scanning = false
        }
    }
    val done = t.optLong("done")
    val left = (HATCH_MS - done).coerceAtLeast(0) / 1000
    val day = (done / 86_400_000L).toInt().coerceAtMost(2)
    var v = baseVectors(t.getInt("pattern"))
    t.getJSONArray("drops").objects().forEach { d -> v = v.zip(delta(d.getString("words"), t.getString("id"))) { a, b -> a + b } }
    Text("TUBE #${t.getInt("n")} • " + listOf("Day 1: Settling", "Day 2: Gestating", "Day 3: Critical")[day])
    val shake = if (cracks > 0) (if (cracks % 2 == 0) -10 else 10) * cracks else if (day == 2 && left % 4 == 0L) 6 else 0
    Box(Modifier.offset(x = shake.dp)) { StageTube(t.getInt("pattern"), t.getJSONArray("drops").length(), day) }
    if (left > 0) {
        Text("%02d:%02d:%02d".format(left / 3600, left / 60 % 60, left % 60), style = MaterialTheme.typography.displaySmall)
        val seen = t.optInt("seen", -1)
        val log = t.optJSONArray("log") ?: JSONArray()
        Button({
            t.put("seen", day).put("log", log.put("Day ${day + 1}: ${clue(v, day)}"))
            scanning = true
            save()
        }, enabled = seen != day && !scanning) { Text("CHECK VITALS") }
        if (scanning) LinearProgressIndicator() else List(log.length()) { log.getString(it) }.forEach { Text(it) }
        if (BuildConfig.DEBUG) TextButton({ t.put("done", done + 86_400_000L); save() }) { Text("DEBUG: +24h") }
    } else {
        Button({
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if (cracks < 2) {
                cracks++
                beep(ToneGenerator.TONE_PROP_ACK)
            } else {
                beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD)
                val recipe = t.getJSONArray("drops").objects().joinToString("\n") { it.getString("by") + ": " + it.getString("words") }
                state.getJSONArray("cards").put(JSONObject().put("n", t.getInt("n")).put("v", JSONArray(v.map { it.toDouble() })).put("recipe", recipe).put("date", today()))
                val inc = state.getJSONArray("inc")
                val i = inc.objects().indexOfFirst { it === t }
                if (i >= 0) inc.remove(i)
                save()
            }
        }) { Text(if (cracks == 0) "CRACK OPEN" else "CRACK AGAIN (${3 - cracks})") }
    }
}
