package com.fkbuddies.app

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) { App(this) } } }
    }
}

const val INCUBATOR_SLOTS = 3
private const val DROPS_PER_DAY = 3
private val reagents = listOf("moist", "angry", "toaster", "lava", "goblin", "pickle", "void", "frog", "static", "gravy", "tooth", "neon")
private val tone by lazy { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }
internal fun beep(type: Int) { runCatching { tone.startTone(type, 120) } }

internal fun JSONArray.objects() = List(length()) { getJSONObject(it) }
internal fun JSONObject.vectors() = getJSONArray("v").let { a -> List(6) { a.getDouble(it).toFloat() } }

private fun newTube(n: Int): JSONObject {
    val id = UUID.randomUUID().toString()
    val pattern = sha(id)[0] * 256 + sha(id)[1]
    return JSONObject().put("id", id).put("n", n).put("pattern", pattern % 500 + 1).put("drops", JSONArray())
}

/** Adds time since the last tick. Uses the monotonic clock unless the phone rebooted. */
private fun tick(ctx: Context, t: JSONObject) {
    val boot = Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, 0)
    val up = SystemClock.elapsedRealtime()
    val wall = System.currentTimeMillis()
    if (t.has("boot")) {
        val add = if (t.getInt("boot") == boot) up - t.getLong("up") else wall - t.getLong("wall")
        t.put("done", t.optLong("done") + add.coerceAtLeast(0))
    }
    t.put("boot", boot).put("up", up).put("wall", wall)
}

@Composable
fun App(ctx: Context) {
    val prefs = remember { ctx.getSharedPreferences("vault", 0) }
    val state = remember {
        JSONObject(prefs.getString("s", null) ?: JSONObject().put("tube", newTube(1)).put("inc", JSONArray()).put("cards", JSONArray()).toString())
    }
    var version by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    fun save() { prefs.edit().putString("s", state.toString()).apply(); version++ }
    LaunchedEffect(Unit) {
        while (true) {
            val inc = state.getJSONArray("inc").objects()
            inc.forEach { tick(ctx, it) }
            if (inc.isNotEmpty()) save()
            delay(1000)
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TabRow(tab) {
            listOf("LAB", "INCUBATOR", "COLLECTION").forEachIndexed { i, s -> Tab(tab == i, { tab = i }, text = { Text(s) }) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            when (tab) {
                0 -> Lab(state, version) { save() }
                1 -> Incubator(state, version) { save() }
                else -> Collection(state, version)
            }
        }
    }
}

@Composable
private fun Lab(state: JSONObject, version: Int, save: () -> Unit) {
    val tube = state.getJSONObject("tube")
    val drops = tube.getJSONArray("drops")
    val view = LocalView.current
    var name by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    fun left(by: String) = DROPS_PER_DAY - drops.objects().count { it.optString("day") == today() && it.optString("by").equals(by, true) }
    fun drop(by: String, recipe: String) {
        if (left(by) <= 0 || drops.length() >= SLOTS) return
        drops.put(JSONObject().put("by", by).put("words", recipe).put("day", today()))
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        beep(ToneGenerator.TONE_PROP_BEEP)
        save()
    }
    val last = if (drops.length() == 0) "" else words(drops.getJSONObject(drops.length() - 1).getString("words")).joinToString("") { doodle(it) }
    Text("TUBE #${tube.getInt("n")} • PATTERN ${tube.getInt("pattern")} • ${drops.length()}/$SLOTS")
    LinearProgressIndicator(progress = { drops.length().toFloat() / SLOTS }, modifier = Modifier.fillMaxWidth())
    LiveTube(tube.getInt("pattern"), drops.length(), .15f + .75f * drops.length() / SLOTS, last)
    if (drops.length() < SLOTS) {
        val who = name.trim().ifBlank { "Anon" }
        OutlinedTextField(name, { name = it.take(20) }, label = { Text("Who's dropping?") }, singleLine = true)
        Text("$who: ${left(who).coerceAtLeast(0)} of $DROPS_PER_DAY drops left today")
        OutlinedTextField(text, { text = it.take(74) }, label = { Text("Up to 3 words") }, singleLine = true)
        if (words(text).isNotEmpty()) {
            val h = sha(words(text).joinToString(" ") + ":" + tube.getString("id"))
            val kind = listOf("Colloid", "Chitin", "Flux", "Prion", "Spore", "Vortex")[h[2] % 6]
            Text("Resulting Mutagen: #${(h[0] * 256 + h[1]) % 1000} ($kind)")
        }
        Button({
            drop(who, words(text).joinToString(" "))
            text = ""
        }, enabled = words(text).isNotEmpty() && left(who) > 0) { Text("ADD DROP") }
        TextButton({ drop("Lab", reagents.shuffled().take(3).joinToString(" ")) }, enabled = left("Lab") > 0) { Text("NO FRIEND TODAY? ADD LAB REAGENT") }
    } else {
        val full = state.getJSONArray("inc").length() >= INCUBATOR_SLOTS
        Button({
            state.getJSONArray("inc").put(tube)
            state.put("tube", newTube(tube.getInt("n") + 1))
            save()
        }, enabled = !full) { Text(if (full) "ALL $INCUBATOR_SLOTS SLOTS BUSY" else "PLACE IN INCUBATOR (3 DAYS)") }
    }
    drops.objects().reversed().forEach { d -> Text(words(d.getString("words")).joinToString("") { doodle(it) } + "  " + d.getString("by")) }
}
