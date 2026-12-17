package com.huaweirehab.ui.results

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterfallChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.range.RangeSessionResult
import com.huaweirehab.session.SessionSummary
import com.huaweirehab.ui.components.AngleTimelineChart
import com.huaweirehab.ui.components.AppCard
import com.huaweirehab.ui.components.ColumnChart
import com.huaweirehab.ui.components.LegendItem
import com.huaweirehab.ui.components.SectionHeader
import com.huaweirehab.ui.components.StatTile
import com.huaweirehab.ui.components.formatClock
import com.huaweirehab.ui.components.formatDecimal
import com.huaweirehab.ui.components.formatPercent
import com.huaweirehab.ui.components.formatSeconds
import com.huaweirehab.ui.components.formatSessionDate
import com.huaweirehab.ui.exercises.info
import com.huaweirehab.ui.theme.RehabTheme

// Dashboard de una sesión de codo o muñeca: además de repeticiones y ritmo,
// muestra el rango de movimiento (grados) de cada repetición.
@Composable
fun RangeResultsScreen(
    result: RangeSessionResult,
    previous: SessionSummary?,
    onRepeat: () -> Unit,
    onDone: () -> Unit,
) {
    val info = result.exercise.info
    val insights = remember(result, previous) { buildRangeInsights(result, previous) }
    val th = result.thresholds

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ResultsHeader(
            subtitle = "${info.name} · ${formatSessionDate(result.startedAtEpochMs)} · " +
                "Nivel ${if (result.level == HandLevel.FACIL) "fácil" else "difícil"}",
            onRepeat = onRepeat,
            onDone = onDone,
        )

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScoreCard(
                score = result.score,
                previousScore = previous?.score,
                explanation = "Combina objetivo cumplido, amplitud del movimiento, regularidad del ritmo, " +
                    "movimientos completos y visibilidad en la cámara.",
                modifier = Modifier.weight(0.9f).fillMaxHeight(),
            )
            Column(modifier = Modifier.weight(2.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatTile(
                        icon = Icons.Rounded.Repeat,
                        label = "Repeticiones",
                        value = result.repCount.toString(),
                        unit = "/ ${result.targetReps}",
                        note = "${(result.completion * 100).toInt()} % del objetivo",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    StatTile(
                        icon = Icons.Rounded.Timer,
                        label = "Duración",
                        value = formatClock(result.durationMs),
                        unit = "min",
                        note = "tiempo activo",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    StatTile(
                        icon = Icons.Rounded.Speed,
                        label = "Ritmo",
                        value = formatDecimal(result.repsPerMinute),
                        unit = "rep/min",
                        note = result.avgCycleMs?.let { "${formatSeconds(it)} por repetición" } ?: "repeticiones por minuto",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatTile(
                        icon = Icons.Rounded.Straighten,
                        label = "Rango promedio",
                        value = result.avgPeak?.toInt()?.toString() ?: "—",
                        unit = if (result.avgPeak != null) "°" else null,
                        note = "objetivo: ${th.targetMin.toInt()}° o más",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    StatTile(
                        icon = Icons.Rounded.OpenInFull,
                        label = "Rango máximo",
                        value = result.maxPeak?.toInt()?.toString() ?: "—",
                        unit = if (result.maxPeak != null) "°" else null,
                        note = "tu mejor repetición",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    StatTile(
                        icon = Icons.Rounded.WaterfallChart,
                        label = "Regularidad",
                        value = result.consistency?.let { (it * 100).toInt().toString() } ?: "—",
                        unit = if (result.consistency != null) "%" else null,
                        note = if (result.partialAttempts == 0) "constancia del ritmo"
                        else "${result.partialAttempts} ${if (result.partialAttempts == 1) "movimiento incompleto" else "movimientos incompletos"}",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }

        AppCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(
                "${info.angleName} durante la sesión",
                subtitle = "Cada subida es un movimiento. Para que cuente debe entrar en la franja verde " +
                    "(${th.targetMin.toInt()}° o más) y volver por debajo de la línea punteada " +
                    "(${th.restMax.toInt()}°). Toca el gráfico para ver el detalle.",
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(MaterialTheme.colorScheme.primary, "Ángulo medido")
                LegendItem(RehabTheme.colors.success, "Zona objetivo")
                LegendItem(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), "No visible")
            }
            Spacer(Modifier.height(12.dp))
            if (result.samples.none { it.angle != null }) {
                EmptyChart(
                    if (result.exercise == ExerciseType.ELBOW_FLEXION) "No se detectó el brazo durante la sesión."
                    else "No se detectó la mano durante la sesión.",
                )
            } else {
                AngleTimelineChart(
                    samples = result.samples,
                    reps = result.reps,
                    durationMs = result.durationMs,
                    restMax = th.restMax,
                    targetMin = th.targetMin,
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                SectionHeader("Amplitud de cada repetición", subtitle = "Grados máximos alcanzados (la línea es el objetivo)")
                Spacer(Modifier.height(16.dp))
                if (result.reps.isEmpty()) {
                    EmptyChart("Aún no hay repeticiones para mostrar.")
                } else {
                    val peaks = result.reps.map { it.peak }
                    ColumnChart(
                        values = peaks,
                        labels = result.reps.map { it.number.toString() },
                        tooltipTitle = { i -> "Repetición ${i + 1}" + (result.reps[i].side?.let { " · $it" } ?: "") },
                        valueFormatter = { "${it.toInt()}°" },
                        axisSuffix = "°",
                        reference = th.targetMin,
                        referenceLabel = "objetivo ${th.targetMin.toInt()}°",
                        highlightIndex = peaks.indices.maxBy { peaks[it] },
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                    )
                }
            }
            AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                SectionHeader("Tiempo de cada repetición", subtitle = "Segundos que tardaste en cada movimiento completo")
                Spacer(Modifier.height(16.dp))
                if (result.reps.isEmpty()) {
                    EmptyChart("Aún no hay repeticiones para mostrar.")
                } else {
                    val avg = result.avgCycleMs!! / 1000f
                    ColumnChart(
                        values = result.reps.map { it.cycleMs / 1000f },
                        labels = result.reps.map { it.number.toString() },
                        tooltipTitle = { "Repetición ${it + 1}" },
                        valueFormatter = { "${formatDecimal(it)} s" },
                        axisSuffix = " s",
                        reference = avg,
                        referenceLabel = "media ${formatDecimal(avg)} s",
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                    )
                }
            }
        }

        AppCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader("Análisis de tu sesión")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                insights.forEach { InsightRow(it) }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

private fun buildRangeInsights(r: RangeSessionResult, previous: SessionSummary?): List<Insight> {
    val out = mutableListOf<Insight>()
    val th = r.thresholds
    val elbow = r.exercise == ExerciseType.ELBOW_FLEXION
    val part = if (elbow) "el brazo" else "la mano"

    if (r.repCount >= r.targetReps) {
        out += Insight(InsightKind.GOOD, Icons.Rounded.CheckCircle, "Objetivo cumplido",
            "Completaste las ${r.targetReps} repeticiones en ${formatClock(r.durationMs)} min.")
    } else {
        out += Insight(InsightKind.INFO, Icons.Rounded.Repeat, "Objetivo parcial",
            "Hiciste ${r.repCount} de ${r.targetReps} repeticiones (${formatPercent(r.completion)}). ¡La próxima vez puedes completarlo!")
    }

    val avg = r.avgPeak
    if (avg != null) {
        val quality = r.rangeQuality ?: 0f
        out += if (quality >= 0.9f) {
            Insight(InsightKind.GOOD, Icons.Rounded.Straighten, "Movimiento amplio",
                "Llegaste a ${avg.toInt()}° de media (máximo ${r.maxPeak?.toInt()}°): un rango de movimiento muy completo.")
        } else {
            Insight(InsightKind.INFO, Icons.Rounded.Straighten, "Rango de movimiento: ${avg.toInt()}° de media",
                "El objetivo es ${th.targetMin.toInt()}° y un movimiento completo ronda los ${th.idealPeak.toInt()}°. " +
                    "Intenta llegar un poco más lejos en cada repetición, sin dolor.")
        }
    }

    if (r.partialAttempts > 0) {
        out += Insight(InsightKind.WARN, Icons.Rounded.Straighten, "Movimientos incompletos",
            "${r.partialAttempts} ${if (r.partialAttempts == 1) "movimiento se quedó" else "movimientos se quedaron"} " +
                "a medio camino y no contaron. Lleva $part hasta la franja verde y vuelve al inicio.")
    }

    val sides = r.repsBySide
    if (!elbow && sides.isNotEmpty()) {
        val radial = sides["radial"] ?: 0
        val ulnar = sides["cubital"] ?: 0
        out += Insight(InsightKind.INFO, Icons.Rounded.SwapHoriz, "Hacia qué lado inclinaste la mano",
            when {
                radial > 0 && ulnar > 0 -> "$ulnar hacia el meñique (cubital) y $radial hacia el pulgar (radial)."
                ulnar > 0 -> "Todas hacia el meñique (desviación cubital)."
                else -> "Todas hacia el pulgar (desviación radial)."
            })
    }

    if (r.reps.size >= 6) {
        val third = r.reps.size / 3
        val first = r.reps.take(third).map { it.peak }.average()
        val last = r.reps.takeLast(third).map { it.peak }.average()
        val change = (last - first) / first
        out += when {
            change < -0.15 -> Insight(InsightKind.WARN, Icons.AutoMirrored.Rounded.TrendingDown, "La amplitud bajó al final",
                "Tus últimas repeticiones fueron un ${(-change * 100).toInt()} % más cortas que las primeras. Es una señal normal de cansancio: descansa entre series.")
            change > 0.1 -> Insight(InsightKind.GOOD, Icons.AutoMirrored.Rounded.TrendingUp, "Fuiste ganando amplitud",
                "Tus últimas repeticiones llegaron un ${(change * 100).toInt()} % más lejos que las primeras.")
            else -> Insight(InsightKind.GOOD, Icons.AutoMirrored.Rounded.TrendingFlat, "Amplitud estable",
                "Mantuviste un rango de movimiento parecido de principio a fin.")
        }
    } else if (r.reps.size >= 2) {
        val fastest = r.reps.minBy { it.cycleMs }
        out += Insight(InsightKind.INFO, Icons.Rounded.AvTimer, "Tu repetición más rápida fue la n.º ${fastest.number}",
            "Tardaste ${formatSeconds(fastest.cycleMs)}. Recuerda que en este ejercicio importa más la amplitud que la velocidad.")
    }

    if (r.visibleRatio < 0.85f && r.durationMs > 0) {
        out += Insight(InsightKind.WARN, Icons.Rounded.Visibility, "La cámara perdió $part",
            "No se vio $part el ${((1 - r.visibleRatio) * 100).toInt()} % del tiempo. " +
                if (elbow) "Aléjate un poco y ponte de perfil para que se vean hombro, codo y muñeca."
                else "Mantén la mano centrada, con la palma hacia la cámara y buena luz.")
    }

    if (previous != null && previous.reps > 0 && r.repCount > 0) {
        val body = buildString {
            append("Sesión anterior: ${previous.reps} repeticiones")
            previous.avgRangeDeg?.let { append(" con ${it.toInt()}° de media") }
            append(". Hoy: ${r.repCount}")
            avg?.let { append(" con ${it.toInt()}°") }
            append(".")
        }
        out += Insight(InsightKind.INFO, Icons.AutoMirrored.Rounded.CompareArrows, "Comparado con tu sesión anterior", body)
    }

    if (r.repCount == 0) {
        out += Insight(InsightKind.INFO, Icons.Rounded.Insights, "Consejo", r.exercise.info.summary)
    }
    return out
}
