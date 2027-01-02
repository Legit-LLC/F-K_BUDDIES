package com.fkbuddies.app

import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

@Composable
fun Incubator(state: JSONObject, version: Int, save: () -> Unit) {
    var hatched by remember { mutableStateOf<JSONObject?>(null) }
    val inc = state.getJSONArray("inc")
    Text("SLOTS IN USE: ${inc.length()} of $INCUBATOR_SLOTS")
    if (inc.length() == 0) Text("Incubator empty. Fill a tube in the LAB.")
    inc.objects().forEach { t ->
        key(t.getString("id")) {
            IncubatorSlot(state, t, version, save) { hatched = it }
            HorizontalDivider()
        }
    }
    hatched?.let { card -> HatchReveal(card) { hatched = null } }
}

/** Glass shatters, the screen flashes the rarity color, then the card slams in. */
@Composable
private fun HatchReveal(card: JSONObject, close: () -> Unit) {
    val view = LocalView.current
    val v = card.vectors()
    val tier = rarity(v)
    val color = tierColors[tiers.indexOf(tier)]
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(3000, easing = LinearEasing)) }
    LaunchedEffect(Unit) {
        delay(1900)
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD)
    }
    val p = anim.value
    val slam = ((p - .4f) / .25f).coerceIn(0f, 1f)
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            if (slam > 0f) Card(
                modifier = Modifier.padding(24.dp).graphicsLayer {
                    val scale = 2.5f - 1.5f * slam
                    scaleX = scale
                    scaleY = scale
                    rotationZ = -25f * (1 - slam)
                    alpha = slam
                },
                border = BorderStroke(4.dp, color)
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(speciesName(v, card.getInt("n")), style = MaterialTheme.typography.headlineMedium)
                    Text(tier.uppercase(), color = color)
                    Creature(v)
                    Button(close) { Text("KEEP SPECIMEN") }
                }
            }
            // Drawn on top; a Canvas does not block taps on the button.
            Canvas(Modifier.fillMaxSize()) {
                val burst = p / .4f
                if (burst < 1f) repeat(40) { i ->
                    val angle = i * 2.4f
                    val d = burst * size.height * (.25f + (i % 5) * .1f)
                    val at = center + Offset(cos(angle) * d, sin(angle) * d)
                    val s = 20f + i % 4 * 14
                    val shard = Path().apply {
                        moveTo(at.x, at.y - s)
                        lineTo(at.x + s * .6f, at.y + s * .5f)
                        lineTo(at.x - s * .4f, at.y + s * .2f)
                        close()
                    }
                    drawPath(shard, Color.White.copy(alpha = 1f - burst))
                }
                if (p > .25f && p < .6f) drawRect(color.copy(alpha = 1f - abs(p - .4f) / .2f))
                val fall = (p - .6f) / .4f
                if (fall > 0f && fall < 1f) repeat(60) { i ->
                    val x = size.width * ((i * .618f) % 1f)
                    val y = size.height * (fall * (1f + (i % 4) * .3f) - (i % 7) * .05f)
                    drawRect(if (i % 2 == 0) color else Color(0xFF39FF14), Offset(x, y), Size(12f, 20f), alpha = 1f - fall)
                }
            }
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

/** Clashing drops: Anomaly above 240 and two drops pulling one stat hard in opposite directions. */
private fun clash(v: List<Float>, changes: List<List<Float>>) =
    v[5] > 240 && (0..4).any { i -> changes.any { it[i] > 14 } && changes.any { it[i] < -14 } }

@Composable
private fun IncubatorSlot(state: JSONObject, t: JSONObject, version: Int, save: () -> Unit, onHatch: (JSONObject) -> Unit) {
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
    val changes = t.getJSONArray("drops").objects().map { delta(it.getString("words"), t.getString("id")) }
    var v = baseVectors(t.getInt("pattern"))
    changes.forEach { c -> v = v.zip(c) { a, b -> a + b } }
    // A clash warps the stats outward until the creature is a Defect.
    if (clash(v, changes)) while (rarity(v) != "Defect") v = v.map { 128 + (it - 128) * 1.15f }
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
                val card = JSONObject().put("n", t.getInt("n")).put("v", JSONArray(v.map { it.toDouble() })).put("recipe", recipe).put("date", today())
                state.getJSONArray("cards").put(card)
                onHatch(card)
                val inc = state.getJSONArray("inc")
                val i = inc.objects().indexOfFirst { it === t }
                if (i >= 0) inc.remove(i)
                save()
            }
        }) { Text(if (cracks == 0) "CRACK OPEN" else "CRACK AGAIN (${3 - cracks})") }
    }
}
