package com.huaweirehab.ui.home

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.session.CloudStatus
import com.huaweirehab.session.OverallStats
import com.huaweirehab.session.SessionSummary
import com.huaweirehab.ui.HAND_EXERCISE_NAME
import com.huaweirehab.ui.SessionConfig
import com.huaweirehab.ui.components.AppCard
import com.huaweirehab.ui.components.ColumnChart
import com.huaweirehab.ui.components.Pill
import com.huaweirehab.ui.components.ProgressRing
import com.huaweirehab.ui.components.SectionHeader
import com.huaweirehab.ui.components.StatTile
import com.huaweirehab.ui.components.formatClock
import com.huaweirehab.ui.components.formatLongDate
import com.huaweirehab.ui.components.formatSessionDate
import com.huaweirehab.ui.components.greetingFor
import com.huaweirehab.ui.components.scoreLabel
import com.huaweirehab.ui.components.startOfDay
import com.huaweirehab.ui.components.weekdayInitial
import com.huaweirehab.ui.theme.NumberStyle
import com.huaweirehab.ui.theme.RehabTheme

@Composable
fun HomeScreen(
    history: List<SessionSummary>,
    config: SessionConfig,
    onStart: () -> Unit,
    onConfigure: () -> Unit,
    onSeeProgress: () -> Unit,
    cloud: CloudStatus,
    onSyncNow: () -> Unit,
    onPatientName: (String) -> Unit,
) {
    val now = remember { System.currentTimeMillis() }
    val stats = remember(history) { OverallStats.from(history, now) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Saludo
        Column {
            Text(
                formatLongDate(now),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(greetingFor(now), style = MaterialTheme.typography.headlineLarge)
            Text(
                if (history.isEmpty()) "Comencemos tu primera sesión de rehabilitación."
                else "Llevas ${stats.sessions} ${if (stats.sessions == 1) "sesión" else "sesiones"}. ¡Sigue así!",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            HeroCard(
                config = config,
                onStart = onStart,
                onConfigure = onConfigure,
                modifier = Modifier.weight(1.4f).fillMaxHeight(),
            )
            WeeklyActivityCard(
                history = history,
                now = now,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatTile(
                icon = Icons.Rounded.Repeat,
                label = "Repeticiones",
                value = stats.totalReps.toString(),
                note = "en total",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                icon = Icons.Rounded.Timer,
                label = "Tiempo activo",
                value = stats.totalMinutes.toString(),
                unit = "min",
                note = "${stats.sessions} sesiones",
                accent = MaterialTheme.colorScheme.secondary,
                accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                icon = Icons.Rounded.LocalFireDepartment,
                label = "Racha",
                value = stats.streakDays.toString(),
                unit = if (stats.streakDays == 1) "día" else "días",
                note = if (stats.streakDays > 0) "¡no la pierdas!" else "entrena hoy",
                accent = RehabTheme.colors.warning,
                accentContainer = RehabTheme.colors.warningContainer,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                icon = Icons.Rounded.EmojiEvents,
                label = "Mejor puntuación",
                value = stats.bestScore?.toString() ?: "—",
                unit = if (stats.bestScore != null) "/100" else null,
                note = if (stats.bestScore != null) "récord personal" else "aún sin sesiones",
                accent = MaterialTheme.colorScheme.tertiary,
                accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.weight(1f),
            )
        }

        LastSessionCard(history.firstOrNull(), onSeeProgress = onSeeProgress)

        CloudCard(cloud = cloud, onSyncNow = onSyncNow, onPatientName = onPatientName)
    }
}

// Estado de la sincronización con Huawei Cloud (panel del fisioterapeuta).
@Composable
private fun CloudCard(
    cloud: CloudStatus,
    onSyncNow: () -> Unit,
    onPatientName: (String) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }

    val (icon, tint, message) = when {
        !cloud.configured -> Triple(
            Icons.Rounded.CloudOff,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Sin configurar: falta la dirección del servidor en local.properties.",
        )
        cloud.syncing -> Triple(Icons.Rounded.CloudSync, MaterialTheme.colorScheme.primary, "Sincronizando…")
        cloud.lastError != null -> Triple(
            Icons.Rounded.CloudOff,
            RehabTheme.colors.warning,
            "No se pudo conectar (${cloud.lastError}). ${pendingText(cloud.pending)} se enviarán al reconectar.",
        )
        cloud.pending > 0 -> Triple(Icons.Rounded.CloudUpload, RehabTheme.colors.warning, "${pendingText(cloud.pending)} por enviar.")
        else -> Triple(
            Icons.Rounded.CloudDone,
            RehabTheme.colors.success,
            "Todo sincronizado" + (cloud.lastSyncAtMs?.let { " · ${formatSessionDate(it)}" } ?: "") + ".",
        )
    }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Huawei Cloud · Panel del fisioterapeuta", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Paciente: ${cloud.patientName}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { editing = true }) {
                Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nombre")
            }
            if (cloud.configured) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onSyncNow, enabled = !cloud.syncing) {
                    Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sincronizar")
                }
            }
        }
    }

    if (editing) {
        var name by remember { mutableStateOf(cloud.patientName) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Nombre del paciente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Así aparecerá en el panel del fisioterapeuta en Huawei Cloud.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        singleLine = true,
                        label = { Text("Nombre") },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onPatientName(name); editing = false },
                    enabled = name.isNotBlank(),
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancelar") } },
        )
    }
}

private fun pendingText(n: Int) = if (n == 1) "1 sesión" else "$n sesiones"

@Composable
private fun HeroCard(
    config: SessionConfig,
    onStart: () -> Unit,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(RehabTheme.colors.brandGradient)
            .padding(28.dp),
    ) {
        // Ícono decorativo grande de fondo.
        Icon(
            Icons.Rounded.PanTool,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.CenterEnd).size(180.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Pill(
                "Ejercicio recomendado",
                container = Color.White.copy(alpha = 0.18f),
                content = Color.White,
            )
            Text(
                HAND_EXERCISE_NAME,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Text(
                "Con el pulgar toca el índice, el medio, el anular y el meñique, en orden. " +
                    "${config.targetReps} repeticiones · nivel ${if (config.level == HandLevel.FACIL) "fácil" else "difícil"}.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth(0.75f),
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFFB5121B),
                    ),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Comenzar ahora")
                }
                OutlinedButton(
                    onClick = onConfigure,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                ) {
                    Icon(Icons.Rounded.Tune, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Configurar")
                }
            }
        }
    }
}

@Composable
private fun WeeklyActivityCard(
    history: List<SessionSummary>,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val days = remember(history, now) {
        val today = startOfDay(now)
        (6 downTo 0).map { back ->
            val dayStart = today - back * 86_400_000L
            val reps = history
                .filter { it.startedAtEpochMs in dayStart until dayStart + 86_400_000L }
                .sumOf { it.reps }
            Triple(dayStart, weekdayInitial(dayStart), reps.toFloat())
        }
    }
    AppCard(modifier = modifier) {
        SectionHeader("Actividad semanal", subtitle = "Repeticiones por día")
        Spacer(Modifier.height(12.dp))
        ColumnChart(
            values = days.map { it.third },
            labels = days.map { it.second },
            highlightIndex = null,
            tooltipTitle = { i -> formatSessionDate(days[i].first).substringBefore(",") },
            valueFormatter = { "${it.toInt()} reps" },
            minYMax = 10f,
            modifier = Modifier.fillMaxWidth().height(170.dp),
        )
    }
}

@Composable
private fun LastSessionCard(last: SessionSummary?, onSeeProgress: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            "Última sesión",
            trailing = {
                TextButton(onClick = onSeeProgress) {
                    Text("Ver progreso")
                    Icon(Icons.Rounded.ChevronRight, null)
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        if (last == null) {
            Text(
                "Aún no has realizado ninguna sesión. Cuando termines un ejercicio verás aquí tu resumen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@AppCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = last.score / 100f,
                strokeWidth = 7.dp,
                modifier = Modifier.size(72.dp),
            ) {
                Text(last.score.toString(), style = NumberStyle.copy(fontSize = 22.sp))
            }
            Spacer(Modifier.width(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(scoreLabel(last.score), style = MaterialTheme.typography.titleLarge)
                Text(
                    "${last.exercise} · ${formatSessionDate(last.startedAtEpochMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MiniMetric("Repeticiones", "${last.reps}/${last.targetReps}")
            MiniMetric("Duración", formatClock(last.durationMs))
            MiniMetric("Nivel", if (last.level == HandLevel.FACIL) "Fácil" else "Difícil")
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    Column(modifier = Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.End) {
        Text(value, style = NumberStyle.copy(fontSize = 20.sp), fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

