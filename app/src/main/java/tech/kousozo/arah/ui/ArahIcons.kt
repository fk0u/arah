package tech.kousozo.arah.ui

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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.TravelMode

/**
 * Kumpulan ikon vektor geometris khusus Arah (tanpa emoji, tanpa ketergantungan icon pack default).
 * Semua ikon digambar dengan ujung membulat dan proporsi presisi 24x24.
 */
object ArahIcons {

    @Composable
    fun Search(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val stroke = Stroke(width = s * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(
                color = color,
                radius = s * 0.30f,
                center = Offset(s * 0.44f, s * 0.44f),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(s * 0.67f, s * 0.67f),
                end = Offset(s * 0.86f, s * 0.86f),
                strokeWidth = s * 0.095f,
                cap = StrokeCap.Round,
            )
        }
    }

    @Composable
    fun Close(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val w = s * 0.11f
            drawLine(color, Offset(s * 0.26f, s * 0.26f), Offset(s * 0.74f, s * 0.74f), w, StrokeCap.Round)
            drawLine(color, Offset(s * 0.74f, s * 0.26f), Offset(s * 0.26f, s * 0.74f), w, StrokeCap.Round)
        }
    }

    @Composable
    fun Back(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val path = Path().apply {
                moveTo(s * 0.62f, s * 0.22f)
                lineTo(s * 0.34f, s * 0.50f)
                lineTo(s * 0.62f, s * 0.78f)
            }
            drawPath(path, color, style = Stroke(s * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun Watch(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            // Strap atas & bawah
            drawLine(color, Offset(s * 0.36f, s * 0.10f), Offset(s * 0.64f, s * 0.10f), s * 0.085f, StrokeCap.Round)
            drawLine(color, Offset(s * 0.36f, s * 0.90f), Offset(s * 0.64f, s * 0.90f), s * 0.085f, StrokeCap.Round)
            // Body jam kotak membulat (REDMI Watch silhouette)
            drawRoundRect(
                color = color,
                topLeft = Offset(s * 0.22f, s * 0.22f),
                size = Size(s * 0.56f, s * 0.56f),
                cornerRadius = CornerRadius(s * 0.14f, s * 0.14f),
                style = stroke,
            )
            // Tombol crown samping kanan
            drawLine(color, Offset(s * 0.82f, s * 0.42f), Offset(s * 0.82f, s * 0.58f), s * 0.085f, StrokeCap.Round)
            // Jarum / indikator arah kecil di dalam layar jam
            val arrow = Path().apply {
                moveTo(s * 0.50f, s * 0.36f)
                lineTo(s * 0.60f, s * 0.61f)
                lineTo(s * 0.50f, s * 0.56f)
                lineTo(s * 0.40f, s * 0.61f)
                close()
            }
            drawPath(arrow, color)
        }
    }

    @Composable
    fun Plus(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val w = s * 0.105f
            drawLine(color, Offset(s * 0.22f, s * 0.50f), Offset(s * 0.78f, s * 0.50f), w, StrokeCap.Round)
            drawLine(color, Offset(s * 0.50f, s * 0.22f), Offset(s * 0.50f, s * 0.78f), w, StrokeCap.Round)
        }
    }

    @Composable
    fun Minus(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            drawLine(color, Offset(s * 0.22f, s * 0.50f), Offset(s * 0.78f, s * 0.50f), s * 0.105f, StrokeCap.Round)
        }
    }

    @Composable
    fun Crosshair(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val w = s * 0.09f
            drawCircle(color, radius = s * 0.26f, center = Offset(s * 0.5f, s * 0.5f), style = Stroke(w))
            drawCircle(color, radius = s * 0.09f, center = Offset(s * 0.5f, s * 0.5f))
            drawLine(color, Offset(s * 0.50f, s * 0.10f), Offset(s * 0.50f, s * 0.22f), w, StrokeCap.Round)
            drawLine(color, Offset(s * 0.50f, s * 0.78f), Offset(s * 0.50f, s * 0.90f), w, StrokeCap.Round)
            drawLine(color, Offset(s * 0.10f, s * 0.50f), Offset(s * 0.22f, s * 0.50f), w, StrokeCap.Round)
            drawLine(color, Offset(s * 0.78f, s * 0.50f), Offset(s * 0.90f, s * 0.50f), w, StrokeCap.Round)
        }
    }

    @Composable
    fun Navigate(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val path = Path().apply {
                moveTo(s * 0.50f, s * 0.12f)
                lineTo(s * 0.84f, s * 0.86f)
                lineTo(s * 0.50f, s * 0.69f)
                lineTo(s * 0.16f, s * 0.86f)
                close()
            }
            drawPath(path, color)
        }
    }

    @Composable
    fun RoutePin(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val stroke = Stroke(s * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(color, radius = s * 0.22f, center = Offset(s * 0.50f, s * 0.38f), style = stroke)
            val tail = Path().apply {
                moveTo(s * 0.30f, s * 0.52f)
                lineTo(s * 0.50f, s * 0.86f)
                lineTo(s * 0.70f, s * 0.52f)
            }
            drawPath(tail, color, style = stroke)
        }
    }

    @Composable
    fun StopSquare(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            drawRoundRect(
                color = color,
                topLeft = Offset(s * 0.20f, s * 0.20f),
                size = Size(s * 0.60f, s * 0.60f),
                cornerRadius = CornerRadius(s * 0.16f, s * 0.16f),
            )
        }
    }

    @Composable
    fun Play(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val path = Path().apply {
                moveTo(s * 0.28f, s * 0.18f)
                lineTo(s * 0.82f, s * 0.50f)
                lineTo(s * 0.28f, s * 0.82f)
                close()
            }
            drawPath(path, color)
        }
    }

    @Composable
    fun SkipPrev(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            drawLine(color, Offset(s * 0.24f, s * 0.22f), Offset(s * 0.24f, s * 0.78f), s * 0.11f, StrokeCap.Round)
            val tri = Path().apply {
                moveTo(s * 0.78f, s * 0.22f)
                lineTo(s * 0.34f, s * 0.50f)
                lineTo(s * 0.78f, s * 0.78f)
                close()
            }
            drawPath(tri, color)
        }
    }

    @Composable
    fun SkipNext(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            drawLine(color, Offset(s * 0.76f, s * 0.22f), Offset(s * 0.76f, s * 0.78f), s * 0.11f, StrokeCap.Round)
            val tri = Path().apply {
                moveTo(s * 0.22f, s * 0.22f)
                lineTo(s * 0.66f, s * 0.50f)
                lineTo(s * 0.22f, s * 0.78f)
                close()
            }
            drawPath(tri, color)
        }
    }

    @Composable
    fun PlayPause(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val tri = Path().apply {
                moveTo(s * 0.16f, s * 0.22f)
                lineTo(s * 0.54f, s * 0.50f)
                lineTo(s * 0.16f, s * 0.78f)
                close()
            }
            drawPath(tri, color)
            val w = s * 0.10f
            drawLine(color, Offset(s * 0.66f, s * 0.24f), Offset(s * 0.66f, s * 0.76f), w, StrokeCap.Round)
            drawLine(color, Offset(s * 0.84f, s * 0.24f), Offset(s * 0.84f, s * 0.76f), w, StrokeCap.Round)
        }
    }

    @Composable
    fun MusicNote(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val w = s * 0.095f
            drawCircle(color, s * 0.13f, Offset(s * 0.30f, s * 0.74f))
            drawCircle(color, s * 0.13f, Offset(s * 0.72f, s * 0.66f))
            val stem = Path().apply {
                moveTo(s * 0.40f, s * 0.72f)
                lineTo(s * 0.40f, s * 0.24f)
                lineTo(s * 0.82f, s * 0.16f)
                lineTo(s * 0.82f, s * 0.64f)
            }
            drawPath(stem, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun Check(color: Color, size: Dp = 14.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val path = Path().apply {
                moveTo(s * 0.18f, s * 0.52f)
                lineTo(s * 0.42f, s * 0.76f)
                lineTo(s * 0.84f, s * 0.26f)
            }
            drawPath(path, color, style = Stroke(s * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun Alert(color: Color, size: Dp = 14.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            drawLine(color, Offset(s * 0.50f, s * 0.20f), Offset(s * 0.50f, s * 0.56f), s * 0.13f, StrokeCap.Round)
            drawCircle(color, radius = s * 0.08f, center = Offset(s * 0.50f, s * 0.78f))
        }
    }

    @Composable
    fun Bell(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val stroke = Stroke(s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val body = Path().apply {
                moveTo(s * 0.26f, s * 0.66f)
                lineTo(s * 0.26f, s * 0.46f)
                cubicTo(s * 0.26f, s * 0.24f, s * 0.74f, s * 0.24f, s * 0.74f, s * 0.46f)
                lineTo(s * 0.74f, s * 0.66f)
                lineTo(s * 0.82f, s * 0.74f)
                lineTo(s * 0.18f, s * 0.74f)
                close()
            }
            drawPath(body, color, style = stroke)
            drawLine(color, Offset(s * 0.42f, s * 0.86f), Offset(s * 0.58f, s * 0.86f), s * 0.09f, StrokeCap.Round)
        }
    }

    @Composable
    fun ModeIcon(mode: TravelMode, color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val stroke = Stroke(s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (mode) {
                TravelMode.MOTORCYCLE -> {
                    // Dua roda + rangka motor ringkas
                    drawCircle(color, s * 0.14f, Offset(s * 0.24f, s * 0.72f), style = stroke)
                    drawCircle(color, s * 0.14f, Offset(s * 0.76f, s * 0.72f), style = stroke)
                    val frame = Path().apply {
                        moveTo(s * 0.24f, s * 0.72f)
                        lineTo(s * 0.48f, s * 0.52f)
                        lineTo(s * 0.72f, s * 0.52f)
                        lineTo(s * 0.60f, s * 0.30f)
                        lineTo(s * 0.72f, s * 0.30f)
                    }
                    drawPath(frame, color, style = stroke)
                }
                TravelMode.AUTO -> {
                    // Siluet mobil bersih
                    val body = Path().apply {
                        moveTo(s * 0.16f, s * 0.64f)
                        lineTo(s * 0.22f, s * 0.44f)
                        lineTo(s * 0.32f, s * 0.30f)
                        lineTo(s * 0.68f, s * 0.30f)
                        lineTo(s * 0.78f, s * 0.44f)
                        lineTo(s * 0.84f, s * 0.64f)
                        close()
                    }
                    drawPath(body, color, style = stroke)
                    drawCircle(color, s * 0.08f, Offset(s * 0.28f, s * 0.74f))
                    drawCircle(color, s * 0.08f, Offset(s * 0.72f, s * 0.74f))
                }
                TravelMode.BICYCLE -> {
                    drawCircle(color, s * 0.15f, Offset(s * 0.24f, s * 0.70f), style = stroke)
                    drawCircle(color, s * 0.15f, Offset(s * 0.76f, s * 0.70f), style = stroke)
                    val frame = Path().apply {
                        moveTo(s * 0.24f, s * 0.70f)
                        lineTo(s * 0.46f, s * 0.42f)
                        lineTo(s * 0.76f, s * 0.70f)
                        moveTo(s * 0.46f, s * 0.42f)
                        lineTo(s * 0.64f, s * 0.32f)
                    }
                    drawPath(frame, color, style = stroke)
                }
                TravelMode.PEDESTRIAN -> {
                    drawCircle(color, s * 0.10f, Offset(s * 0.52f, s * 0.22f))
                    val body = Path().apply {
                        moveTo(s * 0.50f, s * 0.36f)
                        lineTo(s * 0.46f, s * 0.60f)
                        lineTo(s * 0.34f, s * 0.84f)
                        moveTo(s * 0.46f, s * 0.60f)
                        lineTo(s * 0.64f, s * 0.84f)
                        moveTo(s * 0.32f, s * 0.48f)
                        lineTo(s * 0.66f, s * 0.46f)
                    }
                    drawPath(body, color, style = stroke)
                }
            }
        }
    }

    @Composable
    fun ManeuverGlyph(kind: ManeuverKind?, color: Color, size: Dp = 28.dp, modifier: Modifier = Modifier) {
        Canvas(modifier.size(size)) {
            val s = this.size.minDimension
            val w = s * 0.11f
            val stroke = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (kind) {
                ManeuverKind.LEFT, ManeuverKind.SHARP_LEFT, ManeuverKind.EXIT_LEFT, ManeuverKind.RAMP_LEFT -> {
                    val p = Path().apply {
                        moveTo(s * 0.64f, s * 0.84f)
                        lineTo(s * 0.64f, s * 0.44f)
                        quadraticTo(s * 0.64f, s * 0.32f, s * 0.52f, s * 0.32f)
                        lineTo(s * 0.24f, s * 0.32f)
                    }
                    drawPath(p, color, style = stroke)
                    drawArrowHead(color, Offset(s * 0.24f, s * 0.32f), dirX = -1f, dirY = 0f, size = s * 0.18f, w = w)
                }
                ManeuverKind.RIGHT, ManeuverKind.SHARP_RIGHT, ManeuverKind.EXIT_RIGHT, ManeuverKind.RAMP_RIGHT -> {
                    val p = Path().apply {
                        moveTo(s * 0.36f, s * 0.84f)
                        lineTo(s * 0.36f, s * 0.44f)
                        quadraticTo(s * 0.36f, s * 0.32f, s * 0.48f, s * 0.32f)
                        lineTo(s * 0.76f, s * 0.32f)
                    }
                    drawPath(p, color, style = stroke)
                    drawArrowHead(color, Offset(s * 0.76f, s * 0.32f), dirX = 1f, dirY = 0f, size = s * 0.18f, w = w)
                }
                ManeuverKind.SLIGHT_LEFT, ManeuverKind.KEEP_LEFT, ManeuverKind.MERGE_LEFT -> {
                    val p = Path().apply {
                        moveTo(s * 0.62f, s * 0.84f)
                        lineTo(s * 0.62f, s * 0.54f)
                        lineTo(s * 0.30f, s * 0.22f)
                    }
                    drawPath(p, color, style = stroke)
                    drawArrowHead(color, Offset(s * 0.30f, s * 0.22f), dirX = -0.7f, dirY = -0.7f, size = s * 0.18f, w = w)
                }
                ManeuverKind.SLIGHT_RIGHT, ManeuverKind.KEEP_RIGHT, ManeuverKind.MERGE_RIGHT -> {
                    val p = Path().apply {
                        moveTo(s * 0.38f, s * 0.84f)
                        lineTo(s * 0.38f, s * 0.54f)
                        lineTo(s * 0.70f, s * 0.22f)
                    }
                    drawPath(p, color, style = stroke)
                    drawArrowHead(color, Offset(s * 0.70f, s * 0.22f), dirX = 0.7f, dirY = -0.7f, size = s * 0.18f, w = w)
                }
                ManeuverKind.UTURN -> {
                    val p = Path().apply {
                        moveTo(s * 0.66f, s * 0.84f)
                        lineTo(s * 0.66f, s * 0.36f)
                        cubicTo(s * 0.66f, s * 0.16f, s * 0.34f, s * 0.16f, s * 0.34f, s * 0.36f)
                        lineTo(s * 0.34f, s * 0.74f)
                    }
                    drawPath(p, color, style = stroke)
                    drawArrowHead(color, Offset(s * 0.34f, s * 0.74f), dirX = 0f, dirY = 1f, size = s * 0.17f, w = w)
                }
                ManeuverKind.ROUNDABOUT_ENTER -> {
                    drawCircle(color, radius = s * 0.22f, center = Offset(s * 0.50f, s * 0.46f), style = stroke)
                    drawLine(color, Offset(s * 0.50f, s * 0.68f), Offset(s * 0.50f, s * 0.86f), w, StrokeCap.Round)
                    drawArrowHead(color, Offset(s * 0.72f, s * 0.46f), dirX = 0f, dirY = -1f, size = s * 0.14f, w = w)
                }
                else -> {
                    drawLine(color, Offset(s * 0.50f, s * 0.84f), Offset(s * 0.50f, s * 0.22f), w, StrokeCap.Round)
                    drawArrowHead(color, Offset(s * 0.50f, s * 0.22f), dirX = 0f, dirY = -1f, size = s * 0.18f, w = w)
                }
            }
        }
    }

    private fun DrawScope.drawArrowHead(
        color: Color,
        tip: Offset,
        dirX: Float,
        dirY: Float,
        size: Float,
        w: Float,
    ) {
        // Vektor tegak lurus untuk kedua sayap panah
        val perpX = -dirY
        val perpY = dirX
        val backX = tip.x - dirX * size
        val backY = tip.y - dirY * size
        val p = Path().apply {
            moveTo(backX + perpX * size * 0.82f, backY + perpY * size * 0.82f)
            lineTo(tip.x, tip.y)
            lineTo(backX - perpX * size * 0.82f, backY - perpY * size * 0.82f)
        }
        drawPath(p, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
