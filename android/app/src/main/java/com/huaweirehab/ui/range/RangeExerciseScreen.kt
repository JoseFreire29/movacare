package com.huaweirehab.ui.range

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huaweirehab.core.camera.CameraPreviewScreen
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.range.ElbowFlexionExercise
import com.huaweirehab.exercise.range.RangeExercise
import com.huaweirehab.exercise.range.RangeReading
import com.huaweirehab.exercise.range.RangeSessionRecorder
import com.huaweirehab.exercise.range.RangeSessionResult
import com.huaweirehab.exercise.range.RangeThresholds
import com.huaweirehab.exercise.range.WristDeviationExercise
import com.huaweirehab.ui.SessionConfig
import com.huaweirehab.ui.components.ProgressRing
import com.huaweirehab.ui.exercises.ExerciseInfo
import com.huaweirehab.ui.exercises.info
import com.huaweirehab.ui.live.Amber
import com.huaweirehab.ui.live.COUNTDOWN_SECONDS
import com.huaweirehab.ui.live.CameraPermissionGate
import com.huaweirehab.ui.live.CompletedOverlay
import com.huaweirehab.ui.live.CountdownOverlay
import com.huaweirehab.ui.live.Glass
import com.huaweirehab.ui.live.GlassBorder
import com.huaweirehab.ui.live.HintBanner
import com.huaweirehab.ui.live.HudMuted
import com.huaweirehab.ui.live.HudText
import com.huaweirehab.ui.live.LivePhase
import com.huaweirehab.ui.live.LiveTopBar
import com.huaweirehab.ui.live.StatusChip
import com.huaweirehab.ui.live.TARGET_LOST_HINT_MS
import com.huaweirehab.ui.live.Touch
import com.huaweirehab.ui.live.levelText
import com.huaweirehab.ui.theme.NumberStyle
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

fun createRangeExercise(config: SessionConfig): RangeExercise = when (config.exercise) {
    ExerciseType.ELBOW_FLEXION -> ElbowFlexionExercise(config.level, config.armSide)
    ExerciseType.WRIST_DEVIATION -> WristDeviationExercise(config.level)
    ExerciseType.THUMB_OPPOSITION -> error("La oposición del pulgar no es un ejercicio por rango de movimiento")
}

// Ejercicios por rango de movimiento en vivo (codo, muñeca): misma estructura
// que la oposición del pulgar (cuenta regresiva -> activo -> objetivo
// cumplido -> dashboard), con un medidor del ángulo en lugar de la secuencia
// de dedos.
@Composable
fun RangeExerciseScreen(
    config: SessionConfig,
    onClose: () -> Unit,
    onFinished: (RangeSessionResult) -> Unit,
) {
    CameraPermissionGate(onClose = onClose) {
        LiveSession(config, onClose, onFinished)
    }
}

@Composable
private fun LiveSession(
    config: SessionConfig,
    onClose: () -> Unit,
    onFinished: (RangeSessionResult) -> Unit,
) {
    val info = config.exercise.info
    var phase by remember { mutableStateOf(LivePhase.COUNTDOWN) }
    var countdown by remember { mutableIntStateOf(COUNTDOWN_SECONDS) }
    var sessionKey by remember { mutableIntStateOf(0) }

    val exercise = remember(sessionKey) { createRangeExercise(config) }
    val recorder = remember(sessionKey) {
        RangeSessionRecorder(config.exercise, config.level, config.targetReps, exercise.thresholds)
    }

    var reading by remember { mutableStateOf<RangeReading?>(null) }
    var reps by remember(sessionKey) { mutableIntStateOf(0) }
    var partials by remember(sessionKey) { mutableIntStateOf(0) }
    var lastSeenAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var activeSince by remember(sessionKey) { mutableLongStateOf(0L) }
    var lastPartialAt by remember(sessionKey) { mutableLongStateOf(0L) }

    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(sessionKey) {
        phase = LivePhase.COUNTDOWN
        for (i in COUNTDOWN_SECONDS downTo 1) {
            countdown = i
            delay(1_000)
        }
        countdown = 0
        val t = SystemClock.elapsedRealtime()
        recorder.start(t)
        activeSince = t
        phase = LivePhase.ACTIVE
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(200)
        }
    }

    LaunchedEffect(phase) {
        if (phase == LivePhase.COMPLETED) {
            delay(1_600)
            currentOnFinished(recorder.finish(SystemClock.elapsedRealtime()))
        }
    }

    val finishNow = {
        if (phase == LivePhase.COUNTDOWN) onClose()
        else currentOnFinished(recorder.finish(SystemClock.elapsedRealtime()))
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        CameraPreviewScreen(
            modifier = Modifier.fillMaxSize(),
            tracking = config.exercise.tracking,
            bodyHighlight = reading?.highlightJoints.orEmpty(),
            onFrame = { frame ->
                val t = SystemClock.elapsedRealtime()
                if (phase == LivePhase.ACTIVE) {
                    val r = exercise.onFrame(frame)
                    if (r != null) lastSeenAt = t
                    reading = r
                    recorder.onReading(t, r)
                    reps = recorder.repCount
                    if (r != null && r.partialAttempts > partials) {
                        partials = r.partialAttempts
                        lastPartialAt = t
                    }
                    if (reps >= config.targetReps) phase = LivePhase.COMPLETED
                } else if (phase == LivePhase.COUNTDOWN) {
                    if (frame.hands.isNotEmpty() || frame.bodies.isNotEmpty()) lastSeenAt = t
                    reading = null
                }
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))),
        )

        val visible = now - lastSeenAt < TARGET_LOST_HINT_MS
        val elapsed = if (phase == LivePhase.COUNTDOWN || activeSince == 0L) 0L else now - activeSince
        val showPartial = phase == LivePhase.ACTIVE && lastPartialAt > 0 && now - lastPartialAt < 2_500

        Box(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(20.dp)) {
            LiveTopBar(
                title = info.name,
                subtitle = levelText(config.level == HandLevel.FACIL) +
                    if (config.exercise == ExerciseType.ELBOW_FLEXION) " · Brazo: ${config.armSide.label.lowercase()}" else "",
                elapsedMs = elapsed,
                onBack = onClose,
                modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(),
            )

            SidePanel(
                info = info,
                thresholds = exercise.thresholds,
                reps = reps,
                target = config.targetReps,
                reading = reading,
                visible = visible,
                active = phase == LivePhase.ACTIVE,
                onRestart = {
                    sessionKey++
                    reading = null
                },
                onFinish = finishNow,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 64.dp)
                    .width(290.dp),
            )

            AnimatedVisibility(
                visible = phase == LivePhase.ACTIVE && !visible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                HintBanner(icon = Icons.Rounded.Warning, text = info.lostHint, accent = Amber)
            }
            AnimatedVisibility(
                visible = phase == LivePhase.ACTIVE && visible && showPartial,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                HintBanner(
                    icon = Icons.Rounded.Straighten,
                    text = "Ese movimiento se quedó corto: llega hasta la marca verde para que cuente.",
                    accent = Amber,
                )
            }
            AnimatedVisibility(
                visible = phase == LivePhase.ACTIVE && visible && !showPartial && reps == 0 && elapsed < 8_000,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                HintBanner(icon = Icons.Rounded.SwapVert, text = info.summary, accent = Touch)
            }
        }

        if (phase == LivePhase.COUNTDOWN) CountdownOverlay(info.countdownText, countdown)
        AnimatedVisibility(
            visible = phase == LivePhase.COMPLETED,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            CompletedOverlay(config.targetReps)
        }
    }
}

@Composable
private fun SidePanel(
    info: ExerciseInfo,
    thresholds: RangeThresholds,
    reps: Int,
    target: Int,
    reading: RangeReading?,
    visible: Boolean,
    active: Boolean,
    onRestart: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reached = reading?.reachedTarget == true
    val ringColor by animateColorAsState(if (reached) Touch else MaterialTheme.colorScheme.primary, label = "ring")

    val pop = remember { Animatable(1f) }
    LaunchedEffect(reps) {
        if (reps > 0) {
            pop.snapTo(1.25f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Glass)
            // En pantallas bajas (teléfono en horizontal) el panel se desplaza.
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProgressRing(
            progress = reps / target.toFloat(),
            strokeWidth = 12.dp,
            color = ringColor,
            trackColor = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.size(128.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    reps.toString(),
                    style = NumberStyle.copy(fontSize = 44.sp),
                    color = HudText,
                    modifier = Modifier.scale(pop.value),
                )
                Text("de $target", style = MaterialTheme.typography.titleSmall, color = HudMuted)
            }
        }

        AngleGauge(
            angle = if (active && visible) reading?.angle else null,
            thresholds = thresholds,
            reached = reached,
            label = info.angleName,
            detail = reading?.detail,
        )

        val (statusText, statusColor, statusIcon) = when {
            !active -> Triple("Prepárate…", HudMuted, Icons.Rounded.Videocam)
            !visible || reading == null -> Triple("Buscando…", Amber, Icons.Rounded.Warning)
            !reading.armed -> Triple(info.startHint, Amber, Icons.Rounded.Straighten)
            reached -> Triple(info.returnHint, Touch, Icons.Rounded.CheckCircle)
            reading.angle > thresholds.restMax -> Triple(info.moveHint, HudText, Icons.Rounded.SwapVert)
            else -> Triple(info.restHint, HudText, Icons.Rounded.SwapVert)
        }
        StatusChip(statusText, statusColor, statusIcon)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Flag, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Terminar y ver resultados", maxLines = 1)
            }
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HudText),
                border = BorderStroke(1.dp, GlassBorder),
            ) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reiniciar", maxLines = 1)
            }
        }
    }
}

// Medidor semicircular del ángulo: la franja verde es la zona objetivo y la
// marca blanca el límite del reposo. La aguja sigue el movimiento en vivo.
@Composable
private fun AngleGauge(
    angle: Float?,
    thresholds: RangeThresholds,
    reached: Boolean,
    label: String,
    detail: String?,
) {
    val scaleMax = thresholds.idealPeak * 1.15f
    val animated by animateFloatAsState((angle ?: 0f).coerceIn(0f, scaleMax), label = "angle")
    val needle by animateColorAsState(if (reached) Touch else Color.White, label = "needle")
    val track = Color.White.copy(alpha = 0.12f)
    val primary = MaterialTheme.colorScheme.primary

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth(0.9f).aspectRatio(2f)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                val radius = minOf(size.width / 2f, size.height) - stroke
                val center = Offset(size.width / 2f, size.height - stroke / 2f)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2, radius * 2)
                fun sweepOf(v: Float) = (v / scaleMax).coerceIn(0f, 1f) * 180f

                drawArc(track, 180f, 180f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(
                    Touch.copy(alpha = 0.35f), 180f + sweepOf(thresholds.targetMin),
                    180f - sweepOf(thresholds.targetMin), false, topLeft, arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Butt),
                )
                if (angle != null) {
                    drawArc(
                        if (reached) Touch else primary, 180f, sweepOf(animated), false, topLeft, arcSize,
                        style = Stroke(stroke * 0.55f, cap = StrokeCap.Round),
                    )
                }
                // Marca del límite de reposo.
                val restRad = Math.toRadians((180f + sweepOf(thresholds.restMax)).toDouble())
                val inner = radius - stroke
                val outer = radius + stroke
                drawLine(
                    Color.White,
                    Offset(center.x + inner * cos(restRad).toFloat(), center.y + inner * sin(restRad).toFloat()),
                    Offset(center.x + outer * cos(restRad).toFloat(), center.y + outer * sin(restRad).toFloat()),
                    strokeWidth = 2.dp.toPx(),
                )
                if (angle != null) {
                    val rad = Math.toRadians((180f + sweepOf(animated)).toDouble())
                    val tip = Offset(center.x + (radius - stroke) * cos(rad).toFloat(), center.y + (radius - stroke) * sin(rad).toFloat())
                    drawLine(needle, center, tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(needle, 5.dp.toPx(), center)
                }
            }
        }
        Text(
            if (angle == null) "—" else "${animated.toInt()}°",
            style = NumberStyle.copy(fontSize = 30.sp),
            color = HudText,
            fontWeight = FontWeight.Bold,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = HudMuted)
        Text(
            detail ?: "Objetivo: ${thresholds.targetMin.toInt()}° o más",
            style = MaterialTheme.typography.labelSmall,
            color = HudMuted,
        )
    }
}
