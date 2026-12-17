package com.huaweirehab.ui.results

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterfallChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huaweirehab.exercise.hand.Finger
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.hand.HandSessionResult
import com.huaweirehab.session.SessionSummary
import com.huaweirehab.ui.HAND_EXERCISE_NAME
import com.huaweirehab.ui.components.AppCard
import com.huaweirehab.ui.components.ColumnChart
import com.huaweirehab.ui.components.FingerTimelineChart
import com.huaweirehab.ui.components.LegendItem
import com.huaweirehab.ui.components.IconBadge
import com.huaweirehab.ui.components.Pill
import com.huaweirehab.ui.components.ProgressRing
import com.huaweirehab.ui.components.SectionHeader
import com.huaweirehab.ui.components.StatTile
import com.huaweirehab.ui.components.formatClock
import com.huaweirehab.ui.components.formatDecimal
import com.huaweirehab.ui.components.formatPercent
import com.huaweirehab.ui.components.formatSeconds
import com.huaweirehab.ui.components.formatSessionDate
import com.huaweirehab.ui.components.scoreLabel
import com.huaweirehab.ui.theme.NumberStyle
import com.huaweirehab.ui.theme.RehabTheme

@Composable
fun SessionResultsScreen(
    result: HandSessionResult,
    previous: SessionSummary?,
    onRepeat: () -> Unit,
    onDone: () -> Unit,
) {
    val insights = remember(result, previous) { buildInsights(result, previous) }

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
            subtitle = "$HAND_EXERCISE_NAME · ${formatSessionDate(result.startedAtEpochMs)} · " +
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
                explanation = "Combina objetivo cumplido, orden de los dedos, regularidad del ritmo y visibilidad de la mano.",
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
                        note = "repeticiones por minuto",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatTile(
                        icon = Icons.Rounded.AvTimer,
                        label = "Tiempo por repetición",
                        value = result.avgCycleMs?.let { formatDecimal(it / 1000f) } ?: "—",
                        unit = "s",
                        note = result.fastestCycleMs?.let { "más rápida: ${formatSeconds(it)}" } ?: "promedio",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    StatTile(
                        icon = Icons.Rounded.WaterfallChart,
                        label = "Regularidad",
                        value = result.consistency?.let { (it * 100).toInt().toString() } ?: "—",
                        unit = if (result.consistency != null) "%" else null,
                        note = "constancia del ritmo",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    StatTile(
                        icon = Icons.Rounded.FormatListNumbered,
                        label = "Orden correcto",
                        value = result.orderAccuracy?.let { (it * 100).toInt().toString() } ?: "—",
                        unit = if (result.orderAccuracy != null) "%" else null,
                        note = if (result.wrongTouches == 0) "sin toques fuera de orden"
                        else "${result.wrongTouches} ${if (result.wrongTouches == 1) "toque" else "toques"} fuera de orden",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }

        AppCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeader(
                "Cómo hiciste cada repetición",
                subtitle = "Cada barra es un toque del pulgar a ese dedo. Una repetición correcta baja en escalera: " +
                    "índice → medio → anular → meñique. Las líneas numeradas marcan cada repetición contada. " +
                    "Toca el gráfico para ver el detalle.",
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(RehabTheme.colors.success, "En orden")
                LegendItem(RehabTheme.colors.warning, "Fuera de orden")
                LegendItem(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), "Mano no visible")
            }
            Spacer(Modifier.height(12.dp))
            if (result.samples.none { it.handVisible }) {
                EmptyChart("No se detectó la mano durante la sesión.")
            } else {
                FingerTimelineChart(
                    samples = result.samples,
                    reps = result.reps,
                    durationMs = result.durationMs,
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                SectionHeader("Tiempo de cada repetición", subtitle = "Segundos que tardaste en recorrer los 4 dedos")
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
            AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                SectionHeader("Tiempo promedio por dedo", subtitle = "Cuánto te costó llegar a cada dedo (la barra resaltada es el más lento)")
                Spacer(Modifier.height(16.dp))
                val perFinger = result.avgFingerMs
                if (perFinger.isEmpty()) {
                    EmptyChart("Completa al menos una repetición para verlo.")
                } else {
                    val values = Finger.entries.map { (perFinger[it] ?: 0L) / 1000f }
                    ColumnChart(
                        values = values,
                        labels = Finger.entries.map { it.label },
                        tooltipTitle = { Finger.entries[it].label },
                        valueFormatter = { "${formatDecimal(it)} s de media" },
                        axisSuffix = " s",
                        highlightIndex = values.indices.maxBy { values[it] },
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

@Composable
internal fun ResultsHeader(subtitle: String, onRepeat: () -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDone) { Icon(Icons.Rounded.Close, contentDescription = "Cerrar") }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Resultados de la sesión", style = MaterialTheme.typography.headlineMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onRepeat, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Repetir")
        }
        Spacer(Modifier.width(12.dp))
        Button(onClick = onDone, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            Icon(Icons.Rounded.Done, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Finalizar")
        }
    }
}

@Composable
internal fun ScoreCard(score: Int, previousScore: Int?, explanation: String, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Puntuación", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            ProgressRing(
                progress = score / 100f,
                strokeWidth = 14.dp,
                modifier = Modifier.size(150.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(score.toString(), style = NumberStyle.copy(fontSize = 48.sp))
                    Text("de 100", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(scoreLabel(score), style = MaterialTheme.typography.titleLarge)
            if (previousScore != null) {
                Spacer(Modifier.height(8.dp))
                val diff = score - previousScore
                val (icon, text, color, container) = when {
                    diff > 0 -> Quad(Icons.AutoMirrored.Rounded.TrendingUp, "+$diff vs. sesión anterior", RehabTheme.colors.success, RehabTheme.colors.successContainer)
                    diff < 0 -> Quad(Icons.AutoMirrored.Rounded.TrendingDown, "$diff vs. sesión anterior", RehabTheme.colors.warning, RehabTheme.colors.warningContainer)
                    else -> Quad(Icons.AutoMirrored.Rounded.TrendingFlat, "Igual que la sesión anterior", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                }
                Pill(text, icon = icon, container = container, content = color)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

internal data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
internal fun EmptyChart(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------------------
// Análisis automático en lenguaje sencillo.
// ---------------------------------------------------------------------------

internal enum class InsightKind { GOOD, INFO, WARN }

internal data class Insight(val kind: InsightKind, val icon: ImageVector, val title: String, val body: String)

@Composable
internal fun InsightRow(insight: Insight) {
    val (tint, container) = when (insight.kind) {
        InsightKind.GOOD -> RehabTheme.colors.success to RehabTheme.colors.successContainer
        InsightKind.WARN -> RehabTheme.colors.warning to RehabTheme.colors.warningContainer
        InsightKind.INFO -> MaterialTheme.colorScheme.tertiary to MaterialTheme.colorScheme.tertiaryContainer
    }
    Row(verticalAlignment = Alignment.Top) {
        IconBadge(insight.icon, tint = tint, container = container, size = 36.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(insight.title, style = MaterialTheme.typography.titleSmall)
            Text(insight.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun buildInsights(r: HandSessionResult, previous: SessionSummary?): List<Insight> {
    val out = mutableListOf<Insight>()

    if (r.repCount >= r.targetReps) {
        out += Insight(InsightKind.GOOD, Icons.Rounded.CheckCircle, "Objetivo cumplido",
            "Completaste las ${r.targetReps} repeticiones en ${formatClock(r.durationMs)} min.")
    } else {
        out += Insight(InsightKind.INFO, Icons.Rounded.Repeat, "Objetivo parcial",
            "Hiciste ${r.repCount} de ${r.targetReps} repeticiones (${formatPercent(r.completion)}). ¡La próxima vez puedes completarlo!")
    }

    if (r.reps.size >= 2) {
        val fastest = r.reps.minBy { it.cycleMs }
        val slowest = r.reps.maxBy { it.cycleMs }
        out += Insight(InsightKind.INFO, Icons.Rounded.Speed, "Tu repetición más rápida fue la n.º ${fastest.number}",
            "Tardaste ${formatSeconds(fastest.cycleMs)}; la más lenta fue la n.º ${slowest.number} con ${formatSeconds(slowest.cycleMs)}.")
    }

    if (r.reps.size >= 6) {
        val third = r.reps.size / 3
        val first = r.reps.take(third).map { it.cycleMs }.average()
        val last = r.reps.takeLast(third).map { it.cycleMs }.average()
        val change = (last - first) / first
        out += when {
            change > 0.2 -> Insight(InsightKind.WARN, Icons.AutoMirrored.Rounded.TrendingDown, "El ritmo bajó al final",
                "Tus últimas repeticiones fueron un ${(change * 100).toInt()} % más lentas que las primeras. Es una señal normal de cansancio: descansa entre series.")
            change < -0.15 -> Insight(InsightKind.GOOD, Icons.AutoMirrored.Rounded.TrendingUp, "Fuiste ganando velocidad",
                "Tus últimas repeticiones fueron un ${(-change * 100).toInt()} % más rápidas que las primeras.")
            else -> Insight(InsightKind.GOOD, Icons.AutoMirrored.Rounded.TrendingFlat, "Ritmo estable",
                "Mantuviste una velocidad parecida de principio a fin.")
        }
    }

    if (r.wrongTouches == 0 && r.fingersCompleted > 0) {
        out += Insight(InsightKind.GOOD, Icons.Rounded.FormatListNumbered, "Orden perfecto",
            "Tocaste todos los dedos en el orden correcto, sin saltarte ninguno.")
    } else if (r.wrongTouches > 0) {
        out += Insight(InsightKind.WARN, Icons.Rounded.FormatListNumbered, "Toques fuera de orden",
            "Tocaste ${r.wrongTouches} ${if (r.wrongTouches == 1) "vez" else "veces"} un dedo que no correspondía. " +
                "Recuerda el orden: índice → medio → anular → meñique. Esos toques no suman.")
    }

    val perFinger = r.avgFingerMs
    if (perFinger.size == Finger.entries.size) {
        val slowest = perFinger.maxBy { it.value }
        val fastest = perFinger.minBy { it.value }
        if (slowest.value > fastest.value * 1.25) {
            out += Insight(InsightKind.INFO, Icons.Rounded.TouchApp, "El ${slowest.key.label.lowercase()} es el que más te cuesta",
                "Tardas ${formatSeconds(slowest.value)} en llegar a él, frente a ${formatSeconds(fastest.value)} del " +
                    "${fastest.key.label.lowercase()}. Practicar ese movimiento te ayudará a mejorar.")
        } else {
            out += Insight(InsightKind.GOOD, Icons.Rounded.TouchApp, "Movimiento parejo en los 4 dedos",
                "Llegas a cada dedo en un tiempo similar (entre ${formatSeconds(fastest.value)} y ${formatSeconds(slowest.value)}).")
        }
    }

    if (r.handVisibleRatio < 0.85f && r.durationMs > 0) {
        out += Insight(InsightKind.WARN, Icons.Rounded.Visibility, "La cámara perdió tu mano",
            "No se vio tu mano el ${((1 - r.handVisibleRatio) * 100).toInt()} % del tiempo. Mantenla centrada y con buena luz para un conteo más preciso.")
    }

    if (previous != null && previous.reps > 0 && r.repCount > 0) {
        val prevAvg = previous.avgCycleMs
        val nowAvg = r.avgCycleMs
        val body = buildString {
            append("Sesión anterior: ${previous.reps} repeticiones")
            if (prevAvg != null) append(" a ${formatSeconds(prevAvg)} cada una")
            append(". Hoy: ${r.repCount}")
            if (nowAvg != null) append(" a ${formatSeconds(nowAvg)}")
            append(".")
        }
        out += Insight(InsightKind.INFO, Icons.AutoMirrored.Rounded.CompareArrows, "Comparado con tu sesión anterior", body)
    }

    if (out.size == 1 && r.repCount == 0) {
        out += Insight(InsightKind.INFO, Icons.Rounded.Insights, "Consejo",
            "Toca y suelta cada dedo en orden (índice, medio, anular, meñique): la repetición se cuenta al soltar el meñique.")
    }
    return out
}

