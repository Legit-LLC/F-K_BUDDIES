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
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) { App(this) } } }
    }
}

private val tiers = listOf("Standard", "Mutated", "Unstable", "Apex", "Defect")
private val tierColors = listOf(Color.LightGray, Color(0xFF39FF14), Color(0xFFB04CFF), Color(0xFFFFD700), Color(0xFFFF1744))
private val reagents = listOf("moist", "angry", "toaster", "lava", "goblin", "pickle", "void", "frog", "static", "gravy", "tooth", "neon")
private val tone by lazy { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }
private fun beep(type: Int) { runCatching { tone.startTone(type, 120) } }

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
private fun JSONObject.vectors() = getJSONArray("v").let { a -> List(6) { a.getDouble(it).toFloat() } }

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
    fun drop(by: String, recipe: String) {
        if (droppedToday(drops)) return
        drops.put(JSONObject().put("by", by).put("words", recipe).put("day", today()))
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        beep(ToneGenerator.TONE_PROP_BEEP)
        save()
    }
    Text("TUBE #${tube.getInt("n")} • PATTERN ${tube.getInt("pattern")} • ${drops.length()}/$SLOTS")
    LinearProgressIndicator(progress = { drops.length().toFloat() / SLOTS }, modifier = Modifier.fillMaxWidth())
    Tube(tube.getInt("pattern") + drops.length() * 47, .15f + .75f * drops.length() / SLOTS)
    if (drops.length() < SLOTS && droppedToday(drops)) {
        Text("This tube got today's drop. Come back tomorrow.")
    } else if (drops.length() < SLOTS) {
        OutlinedTextField(name, { name = it.take(20) }, label = { Text("Who's dropping?") }, singleLine = true)
        OutlinedTextField(text, { text = it.take(74) }, label = { Text("Up to 3 words") }, singleLine = true)
        if (words(text).isNotEmpty()) {
            val h = sha(words(text).joinToString(" ") + ":" + tube.getString("id"))
            val kind = listOf("Colloid", "Chitin", "Flux", "Prion", "Spore", "Vortex")[h[2] % 6]
            Text("Resulting Mutagen: #${(h[0] * 256 + h[1]) % 1000} ($kind)")
        }
        Button({
            drop(name.ifBlank { "Anon" }, words(text).joinToString(" "))
            name = ""; text = ""
        }, enabled = words(text).isNotEmpty()) { Text("ADD DROP") }
        TextButton({ drop("Lab", reagents.shuffled().take(3).joinToString(" ")) }) { Text("NO FRIEND TODAY? ADD LAB REAGENT") }
    } else {
        val busy = state.getJSONArray("inc").length() > 0
        Button({
            state.getJSONArray("inc").put(tube)
            state.put("tube", newTube(tube.getInt("n") + 1))
            save()
        }, enabled = !busy) { Text(if (busy) "INCUBATOR BUSY" else "PLACE IN INCUBATOR (3 DAYS)") }
    }
    drops.objects().reversed().forEach { d -> Text(words(d.getString("words")).joinToString("") { doodle(it) } + "  " + d.getString("by")) }
}

@Composable
private fun Tube(seed: Int, fill: Float) {
    val phase by rememberInfiniteTransition(label = "").animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "")
    val color = Color.hsv((seed * 137f) % 360, .8f, .95f)
    Canvas(Modifier.size(140.dp, 240.dp)) {
        val top = size.height * (1 - fill)
        val radius = CornerRadius(size.width / 3)
        drawRoundRect(color.copy(alpha = .8f), Offset(0f, top), Size(size.width, size.height - top), radius)
        repeat(12) { i ->
            val rise = (phase + i / 12f) % 1f
            drawCircle(Color.White.copy(alpha = .4f), 4f + i % 4 * 3, Offset(size.width * (.15f + (i * .29f) % .7f), size.height - rise * (size.height - top)))
        }
        drawRoundRect(Color.White, cornerRadius = radius, style = Stroke(6f))
    }
}

@Composable
private fun Incubator(state: JSONObject, version: Int, save: () -> Unit) {
    val view = LocalView.current
    var cracks by remember { mutableIntStateOf(0) }
    val inc = state.getJSONArray("inc")
    if (inc.length() == 0) { Text("Incubator empty. Fill a tube in the LAB."); return }
    val t = inc.getJSONObject(0)
    val done = t.optLong("done")
    val left = (HATCH_MS - done).coerceAtLeast(0) / 1000
    val day = (done / 86_400_000L).toInt().coerceAtMost(2)
    var v = baseVectors(t.getInt("pattern"))
    t.getJSONArray("drops").objects().forEach { d -> v = v.zip(delta(d.getString("words"), t.getString("id"))) { a, b -> a + b } }
    Text(listOf("Day 1: Settling", "Day 2: Gestating", "Day 3: Critical")[day])
    val shake = if (cracks > 0) (if (cracks % 2 == 0) -10 else 10) * cracks else if (day == 2 && left % 4 == 0L) 6 else 0
    Box(Modifier.offset(x = shake.dp)) { Tube(t.getInt("pattern"), .8f) }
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
                cracks = 0
                beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD)
                val recipe = t.getJSONArray("drops").objects().joinToString("\n") { it.getString("by") + ": " + it.getString("words") }
                state.getJSONArray("cards").put(JSONObject().put("n", t.getInt("n")).put("v", JSONArray(v.map { it.toDouble() })).put("recipe", recipe).put("date", today()))
                inc.remove(0)
                save()
            }
        }) { Text(if (cracks == 0) "CRACK OPEN" else "CRACK AGAIN (${3 - cracks})") }
    }
}

@Composable
private fun Collection(state: JSONObject, version: Int) {
    var filter by remember { mutableStateOf("All") }
    var rarest by remember { mutableStateOf(false) }
    var hide by remember { mutableStateOf(false) }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
        (listOf("All") + tiers).forEach { f -> FilterChip(filter == f, { filter = f }, { Text(f) }) }
    }
    Row {
        TextButton({ rarest = !rarest }) { Text(if (rarest) "SORT: RAREST" else "SORT: NEWEST") }
        TextButton({ hide = !hide }) { Text(if (hide) "SHOW WORDS" else "HIDE WORDS") }
    }
    var cards = state.getJSONArray("cards").objects().reversed()
    if (filter != "All") cards = cards.filter { rarity(it.vectors()) == filter }
    if (rarest) cards = cards.sortedByDescending { tiers.indexOf(rarity(it.vectors())) }
    if (cards.isEmpty()) Text("No specimens here yet.")
    cards.forEach { c ->
        key(c.getInt("n")) {
            val v = c.vectors()
            val tier = rarity(v)
            var back by remember { mutableStateOf(false) }
            Card(onClick = { back = !back }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(3.dp, tierColors[tiers.indexOf(tier)])) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(speciesName(v, c.getInt("n")), style = MaterialTheme.typography.titleLarge)
                    Text(tier.uppercase(), color = tierColors[tiers.indexOf(tier)])
                    if (back) {
                        val dna = sha(v.joinToString() + c.getInt("n")).take(6).joinToString("") { "%02X".format(it) }
                        Text("Tube #${c.getInt("n")} • Hatched ${c.optString("date", "unknown")} • DNA $dna")
                        val recipe = c.getString("recipe")
                        Text(if (hide) recipe.lines().joinToString("\n") { it.substringBefore(":") + ": ███" } else recipe)
                    } else {
                        Creature(v)
                        Text(listOf("VOL", "MAS", "MUT", "COL", "AGG", "ANO").zip(v) { n, x -> "$n ${x.toInt()}" }.joinToString("  "), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** Offline portrait: MAS = size, MUT = eyes, AGG = spikes, COL = hue, ANO = floating bits. */
@Composable
private fun Creature(raw: List<Float>) {
    val v = raw.map { it.coerceIn(0f, 255f) / 255f }
    Canvas(Modifier.size(200.dp)) {
        val r = size.width * (.18f + v[1] * .18f)
        val color = Color.hsv(v[3] * 330, .75f, .9f)
        fun ring(a: Double, d: Float) = center + Offset(cos(a).toFloat() * d, sin(a).toFloat() * d)
        val spikes = 5 + (v[0] * 12).toInt()
        repeat(spikes) { drawLine(color, center, ring(it * 2 * PI / spikes, r * (1 + v[4] * .6f)), 8f) }
        drawCircle(color, r)
        val eyes = 1 + (v[2] * 5).toInt()
        repeat(eyes) {
            val p = center + Offset((it - (eyes - 1) / 2f) * r * .32f, -r * .25f + it % 2 * r * .2f)
            drawCircle(Color.White, r * .15f, p)
            drawCircle(Color.Black, r * .07f, p)
        }
        drawArc(Color.Black, 10f, 160f, false, center + Offset(-r / 2, 0f), Size(r, r * .55f), style = Stroke(7f))
        repeat((v[5] * 6).toInt()) { drawCircle(color.copy(alpha = .6f), 9f, ring(it * 1.9, r * 1.5f)) }
    }
}
