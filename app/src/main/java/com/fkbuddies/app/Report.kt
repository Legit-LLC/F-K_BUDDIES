package com.fkbuddies.app

// Trait table, in order VOL, MAS, MUT, COL, AGG, ANO: low (0-63), mid (64-191), high (192-255), off the scale.
private val traits = listOf(
    listOf("calm, symmetrical and dormant", "twitchy and pulsing", "erratic, crackling and melting", "glitching and fractured, warping reality"),
    listOf("skeletal, gossamer and tiny", "medium-build with balanced limbs", "hulking, armored and bloated", "a colossal amorphous mass, barely contained"),
    listOf("a single-species pure blob", "a mild hybrid with an odd trait or two", "chimeric, with extra eyes and limbs", "an unrecognizable pile of fused organs and limbs"),
    listOf("muted and bone-colored", "an earthy, toxic green", "high-contrast magenta and cyan", "a blinding oil-slick sheen"),
    listOf("docile, with wide goofy eyes", "a mischievous grin and small claws", "feral jagged teeth and flared spikes", "dripping jaws and unhinged apex instincts"),
    listOf("ordinary organic tissue", "a translucent membrane over a glowing core", "detached parts that levitate", "impossible cosmic-horror geometry")
)

/** Lab report written on the phone from the stats only, never from the typed words. */
fun labReport(v: List<Float>): String {
    val t = v.mapIndexed { i, x -> traits[i][if (x < 0 || x > 255) 3 else if (x < 64) 0 else if (x < 192) 1 else 2] }
    val closer = when (rarity(v)) {
        "Standard" -> "Interns may handle it."
        "Mutated" -> "Gloves recommended."
        "Unstable" -> "Do not tap the glass."
        "Apex" -> "Keep sealed inside reinforced containment."
        else -> "Evacuate the lab."
    }
    return "Specimen is ${t[1]}, and ${t[0]}. It is ${t[2]}, showing ${t[4]}. Coloring is ${t[3]}; scans find ${t[5]}. $closer"
}
