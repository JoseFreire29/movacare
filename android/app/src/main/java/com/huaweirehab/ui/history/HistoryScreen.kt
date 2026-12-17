package com.huaweirehab.ui.history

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.ui.exercises.info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.session.OverallStats
import com.huaweirehab.session.SessionSummary
import com.huaweirehab.ui.components.AppCard
import com.huaweirehab.ui.components.ColumnChart
import com.huaweirehab.ui.components.IconBadge
import com.huaweirehab.ui.components.Pill
import com.huaweirehab.ui.components.ProgressRing
import com.huaweirehab.ui.components.SectionHeader
import com.huaweirehab.ui.components.formatClock
import com.huaweirehab.ui.components.formatDecimal
import com.huaweirehab.ui.components.formatSeconds
import com.huaweirehab.ui.components.formatSessionDate
import com.huaweirehab.ui.theme.NumberStyle

@Composable
fun HistoryScreen(
    history: List<SessionSummary>,
    onClear: () -> Unit,
    onStart: () -> Unit,
) = HistoryContent(history, onClear, onStart)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryContent(
    allHistory: List<SessionSummary>,
    onClear: () -> Unit,
    onStart: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    // Filtro por ejercicio (null = todos).
    var filter by remember { mutableStateOf<ExerciseType?>(null) }

    if (allHistory.isEmpty()) {
        EmptyHistory(onStart)
        return
    }

    val history = remember(allHistory, filter) {
        if (filter == null) allHistory else allHistory.filter { it.exercise == filter!!.displayName }
    }
    val stats = remember(history) { OverallStats.from(history) }
    // Últimas 15 sesiones, de la más antigua a la más reciente.
    val recent = remember(history) { history.take(15).reversed() }
    // En codo y muñeca se grafica el rango de movimiento; en el resto, el tiempo por repetición.
    val showRange = filter != null && filter != ExerciseType.THUMB_OPPOSITION

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tu progreso", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${stats.sessions} sesiones · ${stats.totalReps} repeticiones · ${stats.totalMinutes} min de ejercicio",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Rounded.DeleteOutline, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Borrar historial")
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf<ExerciseType?>(null) + ExerciseType.entries).forEach { type ->
                    FilterChip(
                        selected = filter == type,
                        onClick = { filter = type },
                        label = { Text(type?.info?.name ?: "Todos") },
                        leadingIcon = type?.let { t -> { Icon(t.info.icon, null, modifier = Modifier.size(18.dp)) } },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }

        if (history.isEmpty()) {
            item {
                Text(
                    "Aún no hay sesiones de este ejercicio.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            return@LazyColumn
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    SectionHeader("Puntuación por sesión", subtitle = "Últimas ${recent.size} sesiones")
                    Spacer(Modifier.height(16.dp))
                    ColumnChart(
                        values = recent.map { it.score.toFloat() },
                        labels = recent.indices.map { (it + 1).toString() },
                        tooltipTitle = { formatSessionDate(recent[it].startedAtEpochMs) },
                        valueFormatter = { "${it.toInt()} / 100" },
                        highlightIndex = recent.lastIndex,
                        fixedYMax = 100f,
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                    )
                }
                AppCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (showRange) {
                        SectionHeader("Rango de movimiento promedio", subtitle = "Más grados = movimiento más amplio")
                        Spacer(Modifier.height(16.dp))
                        ColumnChart(
                            values = recent.map { it.avgRangeDeg ?: 0f },
                            labels = recent.indices.map { (it + 1).toString() },
                            tooltipTitle = { formatSessionDate(recent[it].startedAtEpochMs) },
                            valueFormatter = { "${it.toInt()}°" },
                            axisSuffix = "°",
                            highlightIndex = recent.lastIndex,
                            modifier = Modifier.fillMaxWidth().height(200.dp),
                        )
                        return@AppCard
                    }
                    SectionHeader("Tiempo medio por repetición", subtitle = "Menos segundos = movimiento más ágil")
                    Spacer(Modifier.height(16.dp))
                    ColumnChart(
                        values = recent.map { (it.avgCycleMs ?: 0L) / 1000f },
                        labels = recent.indices.map { (it + 1).toString() },
                        tooltipTitle = { formatSessionDate(recent[it].startedAtEpochMs) },
                        valueFormatter = { "${formatDecimal(it)} s" },
                        axisSuffix = " s",
                        highlightIndex = recent.lastIndex,
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                    )
                }
            }
        }

        item {
            Text(
                "Sesiones",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        items(history, key = { it.startedAtEpochMs }) { session ->
            SessionRow(session)
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, null) },
            title = { Text("¿Borrar el historial?") },
            text = { Text("Se eliminarán las ${allHistory.size} sesiones guardadas en este dispositivo. No se puede deshacer.") },
            confirmButton = {
                Button(onClick = { confirmClear = false; onClear() }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun SessionRow(s: SessionSummary) {
    AppCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(ExerciseType.fromDisplayName(s.exercise)?.info?.icon ?: Icons.Rounded.PanTool, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, size = 44.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(s.exercise, style = MaterialTheme.typography.titleMedium)
                Text(
                    formatSessionDate(s.startedAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Pill(if (s.level == HandLevel.FACIL) "Fácil" else "Difícil")
            Metric("Reps", "${s.reps}/${s.targetReps}")
            Metric("Duración", formatClock(s.durationMs))
            if (s.avgRangeDeg != null) Metric("Rango", "${s.avgRangeDeg.toInt()}°")
            else Metric("Por rep.", formatSeconds(s.avgCycleMs))
            Spacer(Modifier.width(8.dp))
            ProgressRing(progress = s.score / 100f, strokeWidth = 5.dp, modifier = Modifier.size(52.dp)) {
                Text(s.score.toString(), style = NumberStyle.copy(fontSize = 16.sp))
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(modifier = Modifier.width(96.dp), horizontalAlignment = Alignment.End) {
        Text(value, style = NumberStyle.copy(fontSize = 18.sp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyHistory(onStart: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(Icons.Rounded.Insights, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, size = 88.dp)
        Spacer(Modifier.height(20.dp))
        Text("Todavía no hay sesiones", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Cuando completes tu primer ejercicio, aquí verás tu evolución: puntuación, ritmo y repeticiones.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(420.dp),
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onStart) {
            Icon(Icons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(6.dp))
            Text("Ir a ejercicios")
        }
    }
}

