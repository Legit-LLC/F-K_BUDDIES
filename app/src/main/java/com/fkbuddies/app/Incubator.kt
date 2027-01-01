package com.fkbuddies.app

import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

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

@Composable
private fun IncubatorSlot(state: JSONObject, t: JSONObject, version: Int, save: () -> Unit) {
    val view = LocalView.current
    var cracks by remember { mutableIntStateOf(0) }
    val done = t.optLong("done")
    val left = (HATCH_MS - done).coerceAtLeast(0) / 1000
    val day = (done / 86_400_000L).toInt().coerceAtMost(2)
    var v = baseVectors(t.getInt("pattern"))
    t.getJSONArray("drops").objects().forEach { d -> v = v.zip(delta(d.getString("words"), t.getString("id"))) { a, b -> a + b } }
    Text("TUBE #${t.getInt("n")} • " + listOf("Day 1: Settling", "Day 2: Gestating", "Day 3: Critical")[day])
    val shake = if (cracks > 0) (if (cracks % 2 == 0) -10 else 10) * cracks else if (day == 2 && left % 4 == 0L) 6 else 0
    Box(Modifier.offset(x = shake.dp)) { OozeTube(t.getInt("pattern"), t.getJSONArray("drops").length(), .8f) }
    if (left > 0) {
        Text("%02d:%02d:%02d".format(left / 3600, left / 60 % 60, left % 60), style = MaterialTheme.typography.displaySmall)
        val seen = t.optInt("seen", -1)
        Button({ t.put("seen", day); beep(ToneGenerator.TONE_PROP_BEEP2); save() }, enabled = seen != day) { Text("CHECK VITALS") }
        if (seen == day) {
            val (what, x) = listOf("Instability" to v[0], "Body mass" to v[1], "Aggression" to v[4])[day]
            Text("Telemetry: $what reading is ${if (x > 128) "elevated" else "low"}.")
        }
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
