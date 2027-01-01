package com.fkbuddies.app

import java.security.MessageDigest
import kotlin.math.sqrt

const val SLOTS = 33
const val HATCH_MS = 72 * 3_600_000L

fun sha(s: String): IntArray = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).map { it.toInt() and 255 }.toIntArray()

fun words(raw: String) = raw.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(3).map { it.take(24) }

/** Order: VOL, MAS, MUT, COL, AGG, ANO */
fun baseVectors(pattern: Int) = sha("BASE_OOZE:$pattern").let { h -> List(6) { 96f + h[it] % 65 } }

fun delta(raw: String, tubeId: String): List<Float> {
    val w = words(raw)
    val a = sha("BASE:" + w.getOrElse(0) { "_1" })
    val b = sha("STRUCT:" + w.getOrElse(1) { "_2" })
    val c = sha("CAT:" + w.getOrElse(2) { "_3" })
    val all = sha(w.joinToString(" ") + ":" + tubeId)
    fun s(x: Int, weight: Float) = (x - 128) * weight
    // Balance: scaled so a full tube spreads stats the same for any SLOTS value.
    val scale = .5f * sqrt(3f / SLOTS)
    return listOf(
        s(a[0], .6f) + s(c[0], 1.2f) * .35f,
        s(a[1], .6f) + s(b[1], .8f) * .45f,
        s(b[2], .8f) + s(c[2], 1.2f) * .45f,
        s(a[3], .6f) + s(all[3], .5f),
        s(b[4], .8f) + s(c[4], 1.2f) * .4f,
        s(all[0] xor c[5], 1.1f)
    ).map { it * scale }
}

fun rarity(v: List<Float>): String {
    var score = sqrt(v.sumOf { val d = (it.coerceIn(0f, 255f) - 128.0); d * d })
    if (v.any { it < 0 || it > 255 }) score += 35
    return when {
        score >= 246 -> "Defect"
        score >= 201 -> "Apex"
        score >= 146 -> "Unstable"
        score >= 86 -> "Mutated"
        else -> "Standard"
    }
}

fun speciesName(v: List<Float>, serial: Int): String {
    fun pick(list: String, x: Float) = list.split(" ").let { it[x.toInt().coerceIn(0, 255) % it.size] }
    return pick("Vex Slur Gloop Zyg Krag Blor Mut Scab Nyx Fizz Pulp Chum", v[0]) +
        pick("o a i or al ub ix ul ek oo ax um", v[2]) +
        pick("ling pod maw blob rex fiend mite spawn cyst droid freak oid", v[4]) + "-" + serial.toString().padStart(3, '0')
}

private val doodles = mapOf(
    "🥛" to "milk cow cream cheese udder yogurt butter semen cum jizz nut",
    "🔥" to "hot fire flame lava spicy burn hell sun pepper chili",
    "⚡" to "zap shock bolt spark volt taser lightning battery",
    "💩" to "poop turd fart snot booger puke vomit barf mucus",
    "☠️" to "acid bleach poison venom toxic radioactive nuke meth",
    "🗡️" to "knife blade sword gun spike glass razor chainsaw",
    "🍕" to "pizza taco burger fries beer vodka sugar soda",
    "🛸" to "space alien void ghost demon angel laser star",
    "🐛" to "worm roach spider frog rat bat mold fungus"
).mapValues { it.value.split(" ") }

private val spare = listOf("🧪", "🫧", "🧫", "🦠", "👁️", "🦴", "🧠", "🌀", "🧲", "🪣")

/** Exact match first, then a prefix match for keys of 4+ letters ("flames", "spiders"). */
fun doodle(word: String): String {
    val w = word.trim('!', '.', ',', '?')
    val hit = doodles.entries.firstOrNull { w in it.value }
        ?: doodles.entries.firstOrNull { e -> e.value.any { it.length >= 4 && w.startsWith(it) } }
    return hit?.key ?: spare[sha(w)[0] % spare.size]
}
