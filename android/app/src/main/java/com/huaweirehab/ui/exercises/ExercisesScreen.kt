package com.huaweirehab.ui.exercises

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.range.ArmSide
import com.huaweirehab.ui.components.AppCard
import com.huaweirehab.ui.components.Pill
import com.huaweirehab.ui.components.SectionHeader
import com.huaweirehab.ui.theme.RehabTheme

private val RepOptions = listOf(5, 10, 15, 20, 30)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExercisesScreen(
    exercise: ExerciseType,
    level: HandLevel,
    targetReps: Int,
    armSide: ArmSide,
    onExercise: (ExerciseType) -> Unit,
    onLevel: (HandLevel) -> Unit,
    onTargetReps: (Int) -> Unit,
    onArmSide: (ArmSide) -> Unit,
    onStart: () -> Unit,
) {
    val info = exercise.info

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column {
            Text("Ejercicios", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Elige el ejercicio, ajusta la dificultad y comienza.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Selector de ejercicio.
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ExerciseType.entries.forEach { type ->
                ExercisePickerCard(
                    info = type.info,
                    selected = type == exercise,
                    onClick = { onExercise(type) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            // Columna izquierda: información del ejercicio.
            AppCard(modifier = Modifier.weight(1.2f), padding = 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(RehabTheme.colors.brandGradient),
                ) {
                    Icon(
                        info.icon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.align(Alignment.Center).size(80.dp),
                    )
                    Row(
                        modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Pill(info.area, container = Color.White.copy(alpha = 0.2f), content = Color.White)
                        Pill(info.focus, container = Color.White.copy(alpha = 0.2f), content = Color.White)
                    }
                }
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column {
                        Text(info.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            info.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(info.duration, icon = Icons.Rounded.Timer)
                        Pill("Cámara frontal", icon = Icons.Rounded.Videocam)
                    }
                    Text("Cómo hacerlo", style = MaterialTheme.typography.titleMedium)
                    info.steps.forEachIndexed { i, step -> Step(i + 1, step) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(RehabTheme.colors.warningContainer)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Lightbulb, null, tint = RehabTheme.colors.warning)
                        Spacer(Modifier.width(10.dp))
                        Text(info.tip, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Columna derecha: configuración.
            AppCard(modifier = Modifier.weight(1f), padding = 24.dp) {
                SectionHeader("Configura tu sesión")
                Spacer(Modifier.height(20.dp))

                Text("Nivel de dificultad", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LevelOption(
                        title = "Fácil",
                        description = info.easyText,
                        selected = level == HandLevel.FACIL,
                        onClick = { onLevel(HandLevel.FACIL) },
                    )
                    LevelOption(
                        title = "Difícil",
                        description = info.hardText,
                        selected = level == HandLevel.DIFICIL,
                        onClick = { onLevel(HandLevel.DIFICIL) },
                    )
                }

                if (exercise == ExerciseType.ELBOW_FLEXION) {
                    Spacer(Modifier.height(24.dp))
                    Text("Brazo a evaluar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArmSide.entries.forEach { side ->
                            FilterChip(
                                selected = side == armSide,
                                onClick = { onArmSide(side) },
                                label = { Text(side.label, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (armSide == ArmSide.AUTO) "Se usa el brazo que la cámara ve mejor (el que está de su lado)."
                        else "Se mide solo el brazo ${armSide.label.lowercase()}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(24.dp))
                Text("Repeticiones objetivo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepOptions.forEach { n ->
                        FilterChip(
                            selected = n == targetReps,
                            onClick = { onTargetReps(n) },
                            label = { Text(n.toString(), fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Comenzar ejercicio", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun ExercisePickerCard(
    info: ExerciseInfo,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier,
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(
                        if (selected) RehabTheme.colors.brandGradient
                        else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primaryContainer),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    info.icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    info.area.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(info.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun LevelOption(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
            } else {
                Box(
                    Modifier
                        .size(22.dp)
                        .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
                )
            }
        }
    }
}
