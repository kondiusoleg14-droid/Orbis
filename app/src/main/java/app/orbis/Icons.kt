package app.orbis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Свои иконки Orbis, нарисованные кодом: back, forward, home, menu, search, arrow, gear, plus, close, globe, play. */
@Composable
fun OrbisIcon(kind: String, color: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            "back" -> {
                val p = Path().apply { moveTo(w * 0.64f, h * 0.2f); lineTo(w * 0.34f, h * 0.5f); lineTo(w * 0.64f, h * 0.8f) }
                drawPath(p, color, style = st)
            }
            "forward" -> {
                val p = Path().apply { moveTo(w * 0.36f, h * 0.2f); lineTo(w * 0.66f, h * 0.5f); lineTo(w * 0.36f, h * 0.8f) }
                drawPath(p, color, style = st)
            }
            "home" -> {
                val roof = Path().apply { moveTo(w * 0.14f, h * 0.5f); lineTo(w * 0.5f, h * 0.18f); lineTo(w * 0.86f, h * 0.5f) }
                val body = Path().apply {
                    moveTo(w * 0.25f, h * 0.44f); lineTo(w * 0.25f, h * 0.82f); lineTo(w * 0.75f, h * 0.82f); lineTo(w * 0.75f, h * 0.44f)
                }
                val door = Path().apply { moveTo(w * 0.43f, h * 0.82f); lineTo(w * 0.43f, h * 0.6f); lineTo(w * 0.57f, h * 0.6f); lineTo(w * 0.57f, h * 0.82f) }
                drawPath(roof, color, style = st)
                drawPath(body, color, style = st)
                drawPath(door, color, style = st)
            }
            "menu" -> {
                val r = sw * 0.8f
                drawCircle(color, r, Offset(w * 0.5f, h * 0.2f))
                drawCircle(color, r, Offset(w * 0.5f, h * 0.5f))
                drawCircle(color, r, Offset(w * 0.5f, h * 0.8f))
            }
            "search" -> {
                drawCircle(color, w * 0.26f, Offset(w * 0.43f, h * 0.43f), style = st)
                drawLine(color, Offset(w * 0.63f, h * 0.63f), Offset(w * 0.86f, h * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "arrow" -> {
                drawLine(color, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
                val p = Path().apply { moveTo(w * 0.58f, h * 0.22f); lineTo(w * 0.86f, h * 0.5f); lineTo(w * 0.58f, h * 0.78f) }
                drawPath(p, color, style = st)
            }
            "shield", "shield_on" -> {
                val u = w / 24f
                val p = Path().apply {
                    moveTo(12f * u, 3f * u); lineTo(19f * u, 6f * u); lineTo(19f * u, 11f * u)
                    cubicTo(19f * u, 16f * u, 16f * u, 19.5f * u, 12f * u, 21f * u)
                    cubicTo(8f * u, 19.5f * u, 5f * u, 16f * u, 5f * u, 11f * u)
                    lineTo(5f * u, 6f * u); close()
                }
                drawPath(p, color, style = st)
                if (kind == "shield_on") {
                    val ch = Path().apply { moveTo(9f * u, 12f * u); lineTo(11f * u, 14f * u); lineTo(15f * u, 10f * u) }
                    drawPath(ch, color, style = st)
                }
            }
            "plus" -> {
                drawLine(color, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.5f, h * 0.82f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "close" -> {
                drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "gear" -> {
                val c = Offset(w / 2f, h / 2f)
                drawCircle(color, w * 0.14f, c, style = st)
                drawCircle(color, w * 0.28f, c, style = st)
                for (i in 0 until 8) {
                    val a = i * PI / 4
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    drawLine(
                        color,
                        Offset(c.x + dx * w * 0.30f, c.y + dy * w * 0.30f),
                        Offset(c.x + dx * w * 0.42f, c.y + dy * w * 0.42f),
                        strokeWidth = sw * 1.7f,
                    )
                }
            }
            "globe" -> {
                val c = Offset(w / 2f, h / 2f)
                val r = w * 0.38f
                drawCircle(color, r, c, style = st)
                drawOval(color, topLeft = Offset(c.x - r * 0.42f, c.y - r), size = Size(r * 0.84f, r * 2f), style = st)
                drawLine(color, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "play" -> {
                drawRoundRect(
                    color,
                    topLeft = Offset(w * 0.1f, h * 0.24f),
                    size = Size(w * 0.8f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = st,
                )
                val p = Path().apply { moveTo(w * 0.42f, h * 0.38f); lineTo(w * 0.42f, h * 0.62f); lineTo(w * 0.64f, h * 0.5f); close() }
                drawPath(p, color)
            }
        }
    }
}

/** Логотип Orbis: кольцо-планета с наклонной орбитой. */
@Composable
fun OrbisLogo(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val s = size.minDimension
        val c = Offset(size.width / 2f, size.height / 2f)
        val ringR = s * 0.26f
        val sw = s * 0.085f
        val ow = s * 0.92f
        val oh = s * 0.30f
        val topLeft = Offset(c.x - ow / 2f, c.y + s * 0.02f - oh / 2f)
        rotate(-22f, pivot = c) {
            drawArc(color.copy(alpha = 0.45f), 180f, 180f, false, topLeft, Size(ow, oh), style = Stroke(width = sw * 0.8f, cap = StrokeCap.Round))
        }
        drawCircle(color, ringR, c, style = Stroke(width = sw))
        rotate(-22f, pivot = c) {
            drawArc(color, 0f, 180f, false, topLeft, Size(ow, oh), style = Stroke(width = sw * 0.8f, cap = StrokeCap.Round))
        }
    }
}
