package com.fkbuddies.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale

private val extra = mapOf(
    "censor" to "dick dicks penis balls ball testicle testicles boob boobs butt ass cock",
    "poop" to "shit crap dung",
    "dog" to "dog dogs puppy mutt",
    "devil" to "evil devil demon demons hell satan",
    "ghost" to "ghost ghosts spirit spirits soul haunted"
).mapValues { it.value.split(" ") }

private val byEmoji = mapOf("🥛" to "milk", "🔥" to "flame", "⚡" to "bolt", "💩" to "poop", "☠️" to "skull", "🗡️" to "blade", "🍕" to "pizza", "🛸" to "saucer", "🐛" to "bug")

private fun DrawScope.shape(color: Color, vararg p: Int) {
    val path = Path().apply {
        moveTo(p[0].toFloat(), p[1].toFloat())
        for (i in 2 until p.size step 2) lineTo(p[i].toFloat(), p[i + 1].toFloat())
        close()
    }
    drawPath(path, color)
    drawPath(path, Color.Black, style = Stroke(3f))
}

private fun DrawScope.blob(color: Color, x: Int, y: Int, r: Int) {
    val c = Offset(x.toFloat(), y.toFloat())
    drawCircle(color, r.toFloat(), c)
    drawCircle(Color.Black, r.toFloat(), c, style = Stroke(3f))
}

private fun DrawScope.eyes(y: Int) {
    for (x in listOf(40, 60)) {
        blob(Color.White, x, y, 8)
        blob(Color.Black, x + 2, y + 1, 3)
    }
}

/** A crude marker drawing of what the word means. Unknown words get their own blob. */
@Composable
fun Sketch(word: String, modifier: Modifier) {
    val w = word.trim('!', '.', ',', '?')
    val kind = extra.entries.firstOrNull { w in it.value }?.key ?: byEmoji[doodle(w)] ?: "blob"
    Canvas(modifier) {
        scale(size.width / 100f, pivot = Offset.Zero) {
            drawRect(Color(0xFFFFF8E1), size = Size(100f, 100f))
            val brown = Color(0xFF8D5524)
            when (kind) {
                "censor" -> { eyes(28); blob(Color.Black, 50, 46, 6); drawRect(Color.Black, Offset(8f, 60f), Size(84f, 24f)) }
                "poop" -> { blob(brown, 50, 74, 22); blob(brown, 50, 52, 16); shape(brown, 38, 42, 58, 16, 62, 42); eyes(56) }
                "dog" -> { shape(brown, 18, 20, 38, 30, 24, 60); shape(brown, 82, 20, 62, 30, 76, 60); blob(Color(0xFFD9A066), 50, 55, 30); eyes(48); blob(Color.Black, 50, 66, 7); blob(Color.Red, 50, 82, 6) }
                "devil" -> { shape(Color.Red, 22, 12, 42, 34, 24, 42); shape(Color.Red, 78, 12, 58, 34, 76, 42); blob(Color.Red, 50, 58, 30); eyes(50); shape(Color.White, 34, 68, 44, 80, 50, 70, 58, 80, 66, 68) }
                "ghost" -> { blob(Color.White, 50, 40, 26); shape(Color.White, 24, 42, 76, 42, 82, 90, 66, 78, 50, 92, 34, 78, 18, 90); eyes(40); blob(Color.Black, 50, 60, 7) }
                "milk" -> { shape(Color.White, 30, 35, 50, 15, 70, 35, 70, 88, 30, 88); eyes(52); blob(Color.White, 78, 78, 5); blob(Color.White, 84, 90, 7) }
                "flame" -> { shape(Color(0xFFFF6D00), 50, 8, 66, 38, 80, 30, 76, 78, 50, 92, 24, 78, 22, 42, 38, 52); eyes(62) }
                "bolt" -> shape(Color.Yellow, 58, 6, 24, 54, 46, 54, 34, 94, 78, 40, 54, 40, 72, 6)
                "skull" -> { blob(Color.White, 50, 44, 30); shape(Color.White, 34, 66, 66, 66, 62, 90, 38, 90); blob(Color.Black, 38, 46, 9); blob(Color.Black, 62, 46, 9) }
                "blade" -> { shape(Color.LightGray, 50, 6, 62, 62, 38, 62); shape(brown, 26, 62, 74, 62, 74, 70, 56, 70, 56, 94, 44, 94, 44, 70, 26, 70) }
                "pizza" -> { shape(Color(0xFFFFC107), 10, 24, 90, 24, 50, 94); blob(Color.Red, 36, 38, 7); blob(Color.Red, 62, 42, 8); blob(Color.Red, 50, 64, 6) }
                "saucer" -> { blob(Color.Cyan, 50, 44, 20); shape(Color.Gray, 6, 58, 30, 46, 70, 46, 94, 58, 70, 72, 30, 72); eyes(38) }
                "bug" -> { for (x in listOf(22, 38, 54)) blob(Color(0xFF7CB342), x, 70, 14); blob(Color(0xFF7CB342), 62, 50, 22); eyes(42) }
                else -> {
                    val h = sha(w)
                    val color = Color.hsv(h[0] * 1.4f, .7f, .95f)
                    repeat(5) { blob(color, 30 + h[it + 1] % 40, 40 + h[it + 6] % 35, 12 + h[it + 11] % 10) }
                    eyes(45)
                }
            }
        }
    }
}
