package com.fkbuddies.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import kotlin.math.*

/** Every pattern (1-500) gets its own colors, swirl style and viscosity. */
@Composable
fun OozeTube(pattern: Int, drops: Int, fill: Float) {
    val r = java.util.Random(pattern.toLong())
    val hue = r.nextFloat() * 360 + drops * 11
    val sat = .72f + r.nextFloat() * .28f
    val bright = .65f + r.nextFloat() * .35f
    val viscosity = .2f + r.nextFloat() * .8f
    val (x1, x2) = listOf(25f to 335f, 180f to 160f, 120f to 240f, 150f to 210f, 72f to 216f)[pattern % 5]
    val colors = listOf(0f, x1, x2).map { Color.hsv((hue + it) % 360, sat, bright) }
    val mode = pattern % 8
    val t by rememberInfiniteTransition(label = "").animateFloat(0f, 1f, infiniteRepeatable(tween((2000 + viscosity * 5000).toInt(), easing = LinearEasing)), label = "")
    Canvas(Modifier.size(140.dp, 240.dp)) {
        val w = size.width
        val h = size.height
        val top = h * (1 - fill)
        val depth = h - top
        val a = t * 2 * PI.toFloat()
        val corner = CornerRadius(w / 3)
        val glass = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, corner)) }
        fun at(x: Float, y: Float) = Offset(x * w, top + y * depth)
        clipPath(glass) {
            clipRect(top = top) {
                drawRect(if (mode == 4 || mode == 7) Color(0xFF0A0A14) else colors[0])
                when (mode) {
                    0 -> repeat(6) { i -> // layered bands
                        for (s in 0..13) drawCircle(colors[1 + i % 2], depth / 22, at(s / 13f, (i + .5f) / 6 + .03f * sin(a + s * .6f + i)))
                    }
                    1 -> repeat(18) { i -> // double helix
                        val x = .32f * sin(a + i * .55f)
                        drawLine(Color.White.copy(alpha = .25f), at(.5f + x, i / 18f), at(.5f - x, i / 18f), 3f)
                        drawCircle(colors[1], 9f, at(.5f + x, i / 18f))
                        drawCircle(colors[2], 9f, at(.5f - x, i / 18f))
                    }
                    2 -> repeat(6) { i -> // lava lamp
                        drawCircle(colors[1 + i % 2].copy(alpha = .85f), w * (.12f + i % 3 * .05f), at(.2f + (i * .37f) % .6f, .5f + .45f * sin(a + i * 1.7f)))
                    }
                    3 -> repeat(9) { i -> // marbled ink
                        val y = i / 6f - .2f
                        drawLine(colors[1 + i % 2].copy(alpha = .7f), at(0f, y + .08f * sin(a + i)), at(1f, y + .3f + .08f * cos(a + i)), 6f + i % 4 * 5)
                    }
                    4 -> repeat(40) { i -> // glowing specks
                        drawCircle(colors[i % 3].copy(alpha = .3f + .7f * abs(sin(a + i))), 3f + i % 3 * 2, at((i * .618f) % 1f, (i * .377f) % 1f))
                    }
                    5 -> drawRect(Brush.linearGradient(colors + colors[0], Offset(t * w * 2, 0f), Offset(t * w * 2 + w, h), TileMode.Mirror)) // oil slick
                    6 -> repeat(60) { i -> // static fizz
                        val rise = (t * (1 + i % 3) + i * .618f) % 1f
                        drawCircle(Color.White.copy(alpha = .6f), 2f + i % 3, at((i * .377f) % 1f, (1 - rise) * (1 - rise)))
                    }
                    else -> repeat(9) { i -> // void veins
                        val angle = i * 2 * PI.toFloat() / 9
                        val mid = at(.5f + .25f * cos(angle + .3f), .5f + .25f * sin(angle + .3f))
                        val glow = colors[i % 3].copy(alpha = .4f + .6f * abs(sin(a + i)))
                        drawLine(glow, at(.5f, .5f), mid, 5f)
                        drawLine(glow, mid, at(.5f + .55f * cos(angle), .5f + .55f * sin(angle)), 3f)
                    }
                }
                repeat(8) { i ->
                    val rise = (t + i / 8f) % 1f
                    drawCircle(Color.White.copy(alpha = .35f), 4f + i % 4 * 2, at(.15f + (i * .29f) % .7f, 1 - rise))
                }
            }
        }
        drawRoundRect(Color.White, cornerRadius = corner, style = Stroke(6f))
    }
}
