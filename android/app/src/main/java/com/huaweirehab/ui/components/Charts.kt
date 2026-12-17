package com.huaweirehab.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.huaweirehab.exercise.hand.Finger
import com.huaweirehab.exercise.hand.TouchSample
import com.huaweirehab.exercise.hand.RepRecord
import com.huaweirehab.exercise.range.AngleSample
import com.huaweirehab.exercise.range.RangeRep
import com.huaweirehab.ui.theme.RehabTheme
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

// Estilo común: líneas de 2 dp, grilla tenue, textos en tinta secundaria (nunca
// del color de la serie), tooltip al tocar/arrastrar sobre el gráfico.

private data class ChartInk(
    val series: Color,
    val accent: Color,
    val grid: Color,
    val axisText: Color,
    val tooltipBg: Color,
    val tooltipText: Color,
    val surface: Color,
    val contactZone: Color,
    val success: Color,
)

@Composable
private fun chartInk() = ChartInk(
    series = MaterialTheme.colorScheme.primary,
    accent = MaterialTheme.colorScheme.onSurfaceVariant,
    grid = RehabTheme.colors.chartGrid,
    axisText = MaterialTheme.colorScheme.onSurfaceVariant,
    tooltipBg = MaterialTheme.colorScheme.inverseSurface,
    tooltipText = MaterialTheme.colorScheme.inverseOnSurface,
    surface = MaterialTheme.colorScheme.surface,
    contactZone = RehabTheme.colors.success.copy(alpha = 0.10f),
    success = RehabTheme.colors.success,
)

private fun Modifier.inspectable(onX: (Float?) -> Unit): Modifier =
    this
        .pointerInput(Unit) { detectTapGestures(onTap = { onX(it.x) }) }
        // Solo arrastre horizontal: el vertical sigue desplazando la pantalla.
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { onX(it.x) },
                onHorizontalDrag = { change, _ -> onX(change.position.x) },
            )
        }

// Paso "bonito" para las marcas de un eje (1, 2, 5 × 10^n).
private fun niceStep(range: Float, targetTicks: Int): Float {
    if (range <= 0f) return 1f
    val raw = range / targetTicks
    val mag = 10f.pow(floor(log10(raw)))
    val norm = raw / mag
    val nice = when {
        norm <= 1f -> 1f
        norm <= 2f -> 2f
        norm <= 5f -> 5f
        else -> 10f
    }
    return nice * mag
}

private fun formatTick(v: Float): String =
    if (v == floor(v)) v.toInt().toString() else formatDecimal(v, 1)

private class Plot(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
}

private fun DrawScope.drawYGrid(
    plot: Plot, yMax: Float, step: Float, ink: ChartInk, measurer: TextMeasurer, style: TextStyle,
    suffix: String = "",
) {
    var v = 0f
    while (v <= yMax + 1e-3f) {
        val y = plot.bottom - v / yMax * plot.height
        drawLine(ink.grid, Offset(plot.left, y), Offset(plot.right, y), strokeWidth = 1.dp.toPx())
        val layout = measurer.measure(formatTick(v) + suffix, style)
        drawText(layout, topLeft = Offset(plot.left - layout.size.width - 8.dp.toPx(), y - layout.size.height / 2f))
        v += step
    }
}

private fun DrawScope.drawTooltip(
    anchor: Offset, lines: List<String>, ink: ChartInk, measurer: TextMeasurer, plot: Plot,
) {
    val style = TextStyle(color = ink.tooltipText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val layouts = lines.map { measurer.measure(it, style) }
    val pad = 8.dp.toPx()
    val w = layouts.maxOf { it.size.width } + pad * 2
    val h = layouts.sumOf { it.size.height } + pad * 2
    var x = anchor.x + 12.dp.toPx()
    if (x + w > plot.right) x = anchor.x - 12.dp.toPx() - w
    val y = (anchor.y - h - 8.dp.toPx()).coerceAtLeast(plot.top)
    drawRoundRect(ink.tooltipBg, Offset(x, y), Size(w, h), CornerRadius(8.dp.toPx()))
    var ty = y + pad
    layouts.forEach {
        drawText(it, topLeft = Offset(x + pad, ty))
        ty += it.size.height
    }
}

// ---------------------------------------------------------------------------
// 1) Línea de tiempo de la secuencia: un carril por dedo (índice -> meñique).
//    Cada barra es un toque del pulgar a ese dedo: verde si fue en orden,
//    ámbar si fue fuera de orden. Franjas grises = la cámara no vio la mano.
//    Las líneas verticales numeradas marcan cada repetición completada.
// ---------------------------------------------------------------------------
@Composable
fun FingerTimelineChart(
    samples: List<TouchSample>,
    reps: List<RepRecord>,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val ink = chartInk()
    val warning = RehabTheme.colors.warning
    val noHand = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val measurer = rememberTextMeasurer()
    var inspectX by remember { mutableStateOf<Float?>(null) }
    val axisStyle = TextStyle(color = ink.axisText, fontSize = 11.sp)
    val laneStyle = TextStyle(color = ink.axisText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val tMax = (maxOf(durationMs, samples.lastOrNull()?.tMs ?: 0L).coerceAtLeast(1L)) / 1000f
    val lanes = Finger.entries

    Canvas(modifier = modifier.inspectable { inspectX = it }) {
        val plot = Plot(left = 64.dp.toPx(), top = 18.dp.toPx(), right = size.width - 8.dp.toPx(), bottom = size.height - 24.dp.toPx())
        val laneH = plot.height / lanes.size
        fun xOf(tSec: Float) = plot.left + (tSec / tMax).coerceIn(0f, 1f) * plot.width

        // Carriles + etiquetas.
        lanes.forEachIndexed { i, f ->
            val top = plot.top + laneH * i
            drawLine(ink.grid, Offset(plot.left, top + laneH), Offset(plot.right, top + laneH), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(f.label, laneStyle)
            drawText(layout, topLeft = Offset(plot.left - layout.size.width - 10.dp.toPx(), top + (laneH - layout.size.height) / 2f))
        }
        drawLine(ink.grid, Offset(plot.left, plot.top), Offset(plot.right, plot.top), strokeWidth = 1.dp.toPx())

        // Eje X en segundos.
        val xStep = niceStep(tMax, 6)
        var t = 0f
        while (t <= tMax + 1e-3f) {
            val layout = measurer.measure("${formatTick(t)} s", axisStyle)
            drawText(layout, topLeft = Offset((xOf(t) - layout.size.width / 2f).coerceIn(plot.left - 8.dp.toPx(), size.width - layout.size.width), plot.bottom + 6.dp.toPx()))
            t += xStep
        }

        // Tramos: mano no visible (todo el alto) y toques (en su carril).
        var i = 0
        while (i < samples.size) {
            val s = samples[i]
            var j = i
            while (j + 1 < samples.size &&
                samples[j + 1].handVisible == s.handVisible &&
                samples[j + 1].touching == s.touching &&
                samples[j + 1].inOrder == s.inOrder
            ) j++
            val x0 = xOf(s.tMs / 1000f)
            val endMs = samples.getOrNull(j + 1)?.tMs ?: (samples[j].tMs + 100)
            val x1 = maxOf(xOf(endMs / 1000f), x0 + 3.dp.toPx())
            when {
                !s.handVisible -> drawRect(noHand, Offset(x0, plot.top), Size(x1 - x0, plot.height))
                s.touching != null -> {
                    val lane = s.touching.ordinal
                    val pad = laneH * 0.22f
                    drawRoundRect(
                        if (s.inOrder) ink.success else warning,
                        Offset(x0, plot.top + laneH * lane + pad),
                        Size(x1 - x0, laneH - pad * 2),
                        CornerRadius(4.dp.toPx()),
                    )
                }
            }
            i = j + 1
        }

        // Repeticiones completadas.
        val labelEvery = ceil(reps.size / 20f).toInt().coerceAtLeast(1)
        reps.forEach { rep ->
            val x = xOf(rep.completedAtMs / 1000f)
            drawLine(
                ink.accent, Offset(x, plot.top), Offset(x, plot.bottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
            if ((rep.number - 1) % labelEvery == 0) {
                val layout = measurer.measure(rep.number.toString(), axisStyle.copy(fontWeight = FontWeight.SemiBold))
                drawText(layout, topLeft = Offset(x - layout.size.width / 2f, plot.top - layout.size.height - 2.dp.toPx()))
            }
        }

        // Inspección.
        inspectX?.let { px ->
            if (samples.isEmpty()) return@let
            val x = px.coerceIn(plot.left, plot.right)
            val tSec = (x - plot.left) / plot.width * tMax
            val nearest = samples.minBy { kotlin.math.abs(it.tMs / 1000f - tSec) }
            val nx = xOf(nearest.tMs / 1000f)
            drawLine(ink.accent, Offset(nx, plot.top), Offset(nx, plot.bottom), strokeWidth = 1.5.dp.toPx())
            val state = when {
                !nearest.handVisible -> "Mano no visible"
                nearest.touching == null -> "Sin toque"
                nearest.inOrder -> "Tocando: ${nearest.touching.label}"
                else -> "Tocando: ${nearest.touching.label} (fuera de orden)"
            }
            val done = reps.count { it.completedAtMs <= nearest.tMs }
            drawTooltip(
                Offset(nx, plot.top + laneH),
                listOf("${formatDecimal(nearest.tMs / 1000f)} s", state, "Repeticiones: $done"),
                ink, measurer, plot,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 2) Barras genéricas (una sola serie) con línea de referencia opcional.
//    Se usa para "tiempo por repetición", actividad semanal y puntuaciones.
// ---------------------------------------------------------------------------
@Composable
fun ColumnChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    valueFormatter: (Float) -> String = { formatTick(it) },
    tooltipTitle: (Int) -> String = { labels.getOrElse(it) { "" } },
    axisSuffix: String = "",
    reference: Float? = null,
    referenceLabel: String? = null,
    highlightIndex: Int? = null,
    minYMax: Float = 1f,
    fixedYMax: Float? = null,
) {
    val ink = chartInk()
    val muted = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val measurer = rememberTextMeasurer()
    var inspectX by remember { mutableStateOf<Float?>(null) }
    val axisStyle = TextStyle(color = ink.axisText, fontSize = 11.sp)

    val yMax = remember(values, reference, minYMax, fixedYMax) {
        if (fixedYMax != null) return@remember fixedYMax
        val raw = maxOf(values.maxOrNull() ?: 0f, reference ?: 0f, minYMax) * 1.1f
        val step = niceStep(raw, 4)
        ceil(raw / step) * step
    }

    Canvas(modifier = modifier.inspectable { inspectX = it }) {
        if (values.isEmpty()) return@Canvas
        val plotTop = if (referenceLabel != null) 26.dp.toPx() else 8.dp.toPx()
        val plot = Plot(left = 40.dp.toPx(), top = plotTop, right = size.width - 4.dp.toPx(), bottom = size.height - 24.dp.toPx())
        drawYGrid(plot, yMax, niceStep(yMax, 4), ink, measurer, axisStyle, axisSuffix)

        val slot = plot.width / values.size
        val barW = (slot * 0.62f).coerceAtMost(36.dp.toPx())
        val gap = 2.dp.toPx()
        val labelEvery = ceil(values.size / 12f).toInt().coerceAtLeast(1)
        val selected = inspectX?.let { ((it - plot.left) / slot).toInt().coerceIn(0, values.size - 1) }

        values.forEachIndexed { i, v ->
            val cx = plot.left + slot * i + slot / 2
            val h = (v / yMax * plot.height).coerceAtLeast(if (v > 0) 2.dp.toPx() else 0f)
            val top = plot.bottom - h
            val color = when {
                selected != null -> if (i == selected) ink.series else muted
                highlightIndex != null -> if (i == highlightIndex) ink.series else muted
                else -> ink.series
            }
            if (h > 0f) {
                val r = minOf(4.dp.toPx(), barW / 2, h)
                // Esquinas redondeadas solo arriba (una sola figura, sin capas
                // superpuestas que oscurezcan la base con colores translúcidos).
                val left = cx - barW / 2 + gap / 2
                val bar = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = left, top = top, right = left + barW - gap, bottom = plot.bottom,
                            topLeftCornerRadius = CornerRadius(r), topRightCornerRadius = CornerRadius(r),
                            bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(bar, color)
            }
            if (i % labelEvery == 0) {
                val layout = measurer.measure(labels.getOrElse(i) { "" }, axisStyle)
                drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, plot.bottom + 6.dp.toPx()))
            }
        }

        reference?.let { ref ->
            val y = plot.bottom - ref / yMax * plot.height
            drawLine(
                ink.accent, Offset(plot.left, y), Offset(plot.right, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
            if (referenceLabel != null) {
                // Mini-leyenda arriba a la derecha (fuera del área de barras,
                // para no tapar ninguna): "- - - media 2,2 s".
                val layout = measurer.measure(referenceLabel, axisStyle.copy(fontWeight = FontWeight.Medium))
                val textX = plot.right - layout.size.width
                val ly = layout.size.height / 2f
                drawLine(
                    ink.accent, Offset(textX - 26.dp.toPx(), ly), Offset(textX - 6.dp.toPx(), ly),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
                drawText(layout, topLeft = Offset(textX, 0f))
            }
        }

        selected?.let { i ->
            val cx = plot.left + slot * i + slot / 2
            val top = plot.bottom - values[i] / yMax * plot.height
            drawTooltip(Offset(cx, top), listOf(tooltipTitle(i), valueFormatter(values[i])), ink, measurer, plot)
        }
    }
}


// ---------------------------------------------------------------------------
// 3) Ángulo en el tiempo (ejercicios por rango de movimiento: codo, muñeca).
//    Línea = ángulo medido; franja verde = zona objetivo; línea punteada
//    inferior = límite del reposo. Franjas grises = la cámara no vio la mano
//    o el brazo. Las líneas verticales numeradas marcan cada repetición.
// ---------------------------------------------------------------------------
@Composable
fun AngleTimelineChart(
    samples: List<AngleSample>,
    reps: List<RangeRep>,
    durationMs: Long,
    restMax: Float,
    targetMin: Float,
    modifier: Modifier = Modifier,
) {
    val ink = chartInk()
    val notSeen = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val measurer = rememberTextMeasurer()
    var inspectX by remember { mutableStateOf<Float?>(null) }
    val axisStyle = TextStyle(color = ink.axisText, fontSize = 11.sp)
    val tMax = (maxOf(durationMs, samples.lastOrNull()?.tMs ?: 0L).coerceAtLeast(1L)) / 1000f
    val yMax = remember(samples, targetMin) {
        val raw = maxOf(samples.maxOfOrNull { it.angle ?: 0f } ?: 0f, targetMin) * 1.12f
        val step = niceStep(raw, 4)
        ceil(raw / step) * step
    }

    Canvas(modifier = modifier.inspectable { inspectX = it }) {
        val plot = Plot(left = 44.dp.toPx(), top = 18.dp.toPx(), right = size.width - 8.dp.toPx(), bottom = size.height - 24.dp.toPx())
        fun xOf(tSec: Float) = plot.left + (tSec / tMax).coerceIn(0f, 1f) * plot.width
        fun yOf(v: Float) = plot.bottom - (v / yMax).coerceIn(0f, 1f) * plot.height

        // Zona objetivo.
        drawRect(ink.contactZone, Offset(plot.left, plot.top), Size(plot.width, yOf(targetMin) - plot.top))
        drawYGrid(plot, yMax, niceStep(yMax, 4), ink, measurer, axisStyle, "°")
        drawLine(
            ink.success, Offset(plot.left, yOf(targetMin)), Offset(plot.right, yOf(targetMin)),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
        )
        drawLine(
            ink.accent, Offset(plot.left, yOf(restMax)), Offset(plot.right, yOf(restMax)),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )

        // Eje X en segundos.
        val xStep = niceStep(tMax, 6)
        var t = 0f
        while (t <= tMax + 1e-3f) {
            val layout = measurer.measure("${formatTick(t)} s", axisStyle)
            drawText(layout, topLeft = Offset((xOf(t) - layout.size.width / 2f).coerceIn(plot.left - 8.dp.toPx(), size.width - layout.size.width), plot.bottom + 6.dp.toPx()))
            t += xStep
        }

        // Tramos sin detección + línea del ángulo (cortada donde no se vio).
        var path: Path? = null
        samples.forEachIndexed { i, s ->
            val x = xOf(s.tMs / 1000f)
            if (s.angle == null) {
                val next = samples.getOrNull(i + 1)?.tMs ?: (s.tMs + 100)
                drawRect(notSeen, Offset(x, plot.top), Size(maxOf(xOf(next / 1000f) - x, 1f), plot.height))
                path?.let { drawPath(it, ink.series, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                path = null
            } else {
                val y = yOf(s.angle)
                path = (path ?: Path().apply { moveTo(x, y) }).apply { lineTo(x, y) }
            }
        }
        path?.let { drawPath(it, ink.series, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }

        // Repeticiones.
        val labelEvery = ceil(reps.size / 20f).toInt().coerceAtLeast(1)
        reps.forEach { rep ->
            val x = xOf(rep.completedAtMs / 1000f)
            drawLine(
                ink.accent, Offset(x, plot.top), Offset(x, plot.bottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
            if ((rep.number - 1) % labelEvery == 0) {
                val layout = measurer.measure(rep.number.toString(), axisStyle.copy(fontWeight = FontWeight.SemiBold))
                drawText(layout, topLeft = Offset(x - layout.size.width / 2f, plot.top - layout.size.height - 2.dp.toPx()))
            }
        }

        inspectX?.let { px ->
            if (samples.isEmpty()) return@let
            val x = px.coerceIn(plot.left, plot.right)
            val tSec = (x - plot.left) / plot.width * tMax
            val nearest = samples.minBy { kotlin.math.abs(it.tMs / 1000f - tSec) }
            val nx = xOf(nearest.tMs / 1000f)
            drawLine(ink.accent, Offset(nx, plot.top), Offset(nx, plot.bottom), strokeWidth = 1.5.dp.toPx())
            val angle = nearest.angle
            if (angle != null) drawCircle(ink.series, 4.dp.toPx(), Offset(nx, yOf(angle)))
            val done = reps.count { it.completedAtMs <= nearest.tMs }
            drawTooltip(
                Offset(nx, if (angle != null) yOf(angle) else plot.top + plot.height / 2),
                listOf(
                    "${formatDecimal(nearest.tMs / 1000f)} s",
                    if (angle == null) "No visible" else "Ángulo: ${angle.toInt()}°",
                    "Repeticiones: $done",
                ),
                ink, measurer, plot,
            )
        }
    }
}
