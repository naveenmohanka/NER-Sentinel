package com.kiit.nersentinel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.kiit.nersentinel.ui.theme.night
import kotlin.math.sin

private fun contour(description: String) = PathParser().parsePathString(description).toPath()

// Hand-drawn ridges in a 400 by 130 view box. The skyline scales independently
// of the wordmark so a larger font can grow above it without obscuring the summit.
private val far = contour("M0 70L20 67 41 54 54 60 68 49 80 52 89 42 103 53 121 57 129 52 161 63 187 53 202 54 233 38 282 52 330 45 366 29 380 39 387 37 400 48V130H0Z")
private val massif = contour("M0 96L54 72 68 75 94 61 102 65 144 39 150 41 165 30 173 37 186 39 192 45 203 42 222 51 232 45 238 45 251 32 261 30 278 10 285 19 291 20 302 33 309 34 321 47 334 41 346 46 354 41 380 56 400 51V130H0Z")
private val shadow = contour("M73 91L144 39 135 55 149 48 165 30 156 51 164 47 154 68 196 52 201 53 214 51 233 45 218 62 251 32 259 33 278 10 269 38 280 29 271 50 264 48 235 73 254 65 286 44 299 42 307 49 334 41 322 63 354 41 346 56 400 56V130H0Z")
private val ice = contour("M100 65L144 39 150 41 165 30 173 37 186 39 192 45 203 42 221 51 203 47 199 51 196 47 187 51 185 45 179 44 182 50 169 42 165 34 151 51 153 44 141 50 144 42 129 55 130 51ZM225 51L251 32 261 30 278 10 285 19 291 20 302 33 309 34 321 47 306 39 305 43 294 32 298 42 287 29 280 25 282 34 277 29 273 44 272 32 263 42 269 27 252 43 254 37 246 38 241 45 237 44ZM320 48L334 41 346 46 354 41 367 49 355 46 350 50 335 45 331 49 334 44Z")
private val stone = contour("M176 73L221 51 212 61 232 54 219 75ZM282 37L290 46 295 48 307 65 293 53 298 62 281 48 261 60ZM141 67L162 49 152 64 169 50 165 62 190 51 174 70Z")
private val middle = contour("M0 55Q21 57 49 65T94 66Q120 65 151 78Q178 87 211 80Q226 73 259 71Q287 66 314 57T362 56L400 45V130H0Z")
private val hills = contour("M0 65Q34 60 79 80T165 92Q199 83 239 84T333 65L400 54V130H0Z")
private val valley = contour("M0 73Q46 81 78 92Q147 108 203 94L298 78Q320 72 344 74L400 57V130H0Z")
private val river = contour("M205 94Q166 98 187 101Q216 104 195 108Q161 112 204 119L225 124H169Q144 115 158 111Q165 108 185 106Q200 104 182 102Q161 98 205 94Z")
private val pine = contour("M0 0L-1.8 6 -1 5.5 -3.5 11 -2 10 -4.8 16 -2.8 15 -6 21 -0.6 20V23H0.6V20L6 21 2.8 15 4.8 16 2 10 3.5 11 1 5.5 1.8 6Z")
private val birds = contour("M75 33Q79 32 82 36Q84 31 89 31M94 23Q97 22 99 25Q101 21 104 21M111 31Q113 31 115 33Q117 30 119 30")
private val crest = contour("M20 1L37 7V18Q37 31 20 40Q3 31 3 18V7Z")
private val peaks = contour("M7 25L17 10 23 19 27 13 34 25H29L27 21 23 27 17 18 12 25Z")

@Composable
fun SentinelCrest() {
    Canvas(Modifier.size(40.dp)) {
        scale(size.width / 40, size.width / 40, Offset.Zero) {
            drawPath(crest, Color(0xFF005C50))
            drawPath(peaks, Color.White)
            drawCircle(Color(0xFFFFBA60), 2.4f, Offset(23.5f, 10f))
        }
    }
}

@Composable
fun Himalaya(modifier: Modifier) {
    val dark = night
    Canvas(modifier.clipToBounds()) {
        fun tone(day: Long, dusk: Long) = Color(if (dark) dusk else day)
        val near = tone(0xFF164B47, 0xFF0A2129)
        scale(size.width / 400f, size.height / 130f, Offset.Zero) {
            val sun = tone(0xFFFFB564, 0xFFFFE6AD)
            drawCircle(sun.copy(.15f), 36f, Offset(223f, 39f))
            drawCircle(sun, 22f, Offset(223f, 39f))
            drawPath(far, tone(0xFFBDD9D8, 0xFF385762))
            drawPath(massif, tone(0xFF8FBABB, 0xFF476978))
            drawPath(shadow, tone(0xFF709DAB, 0xFF294654))
            drawPath(stone, tone(0xFF638C9A, 0xFF203C4B))
            drawPath(ice, tone(0xFFFFF9E9, 0xFFA8CAD2))
            drawPath(birds, tone(0xFF466D73, 0xFF9DB6BB), style = Stroke(1.35f, cap = StrokeCap.Round))
            drawPath(middle, tone(0xFF70A89B, 0xFF324E57))
            drawPath(hills, tone(0xFF468A7F, 0xFF203C47))
            drawPath(valley, tone(0xFF316C64, 0xFF162F3B))
            drawPath(river, tone(0xFFB7E1D9, 0xFF7596A6))
            for (i in 0..100) {
                val x = i * 4f
                val d = kotlin.math.abs(x - 174f)
                val y = 119f - d * .23f + 2.6f * sin(i * .3f)
                val k = (.24f + ((i * 37) % 13) / 18f) * (.3f + d / 190f)
                drawRect(near, Offset(x, y - 4f), androidx.compose.ui.geometry.Size(4.3f, 70f))
                translate(x, y - 20 * k) { scale(k, k, Offset.Zero) { drawPath(pine, near) } }
            }
            for ((x, y, k) in listOf(Triple(10f, 33f, 2.7f), Triple(32f, 52f, 2.3f),
                Triple(371f, 37f, 2.2f), Triple(389f, 18f, 3.3f))) {
                translate(x, y) { scale(k, k, Offset.Zero) { drawPath(pine, near) } }
            }
        }
    }
}
