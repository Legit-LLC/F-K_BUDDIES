package com.fkbuddies.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import kotlin.math.*

internal val tiers = listOf("Standard", "Mutated", "Unstable", "Apex", "Defect")
internal val tierColors = listOf(Color.LightGray, Color(0xFF39FF14), Color(0xFFB04CFF), Color(0xFFFFD700), Color(0xFFFF1744))

@Composable
fun Collection(state: JSONObject, version: Int) {
    val context = LocalContext.current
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
                        Text(labReport(v), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Creature(v)
                        Text(listOf("VOL", "MAS", "MUT", "COL", "AGG", "ANO").zip(v) { n, x -> "$n ${x.toInt()}" }.joinToString("  "), style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton({ saveCardImage(context, c) }) { Text("SAVE & SHARE IMAGE") }
                }
            }
        }
    }
}

@Composable
internal fun Creature(raw: List<Float>) {
    Canvas(Modifier.size(200.dp)) { drawCreature(raw) }
}

/** Offline portrait: MAS = size, MUT = eyes, AGG = spikes, COL = hue, ANO = floating bits. */
internal fun DrawScope.drawCreature(raw: List<Float>) {
    val v = raw.map { it.coerceIn(0f, 255f) / 255f }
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
