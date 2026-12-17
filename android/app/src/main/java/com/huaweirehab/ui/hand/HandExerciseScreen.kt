package com.huaweirehab.ui.hand

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.huaweirehab.core.camera.CameraPreviewScreen
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.hand.HandSessionRecorder
import com.huaweirehab.exercise.hand.HandSessionResult
import com.huaweirehab.exercise.hand.Finger
import com.huaweirehab.exercise.hand.SequentialOppositionExercise
import com.huaweirehab.ui.HAND_EXERCISE_NAME
import com.huaweirehab.ui.SessionConfig
import com.huaweirehab.ui.components.Pill
import com.huaweirehab.ui.components.ProgressRing
import com.huaweirehab.ui.components.formatClock
import com.huaweirehab.ui.theme.NumberStyle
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
import kotlinx.coroutines.delay

@Composable
fun HandExerciseScreen(
    config: SessionConfig,
    onClose: () -> Unit,
    onFinished: (HandSessionResult) -> Unit,
) {
    CameraPermissionGate(onClose = onClose) {
        LiveSession(config, onClose, onFinished)
    }
}

@Composable
private fun LiveSession(
    config: SessionConfig,
    onClose: () -> Unit,
    onFinished: (HandSessionResult) -> Unit,
) {
    var phase by remember { mutableStateOf(LivePhase.COUNTDOWN) }
    var countdown by remember { mutableIntStateOf(COUNTDOWN_SECONDS) }
    var sessionKey by remember { mutableIntStateOf(0) } // cambia al reiniciar

    val exercise = remember(sessionKey) { SequentialOppositionExercise(config.level) }
    val recorder = remember(sessionKey) { HandSessionRecorder(config.level, config.targetReps) }

    var reading by remember { mutableStateOf<SequentialOppositionExercise.Reading?>(null) }
    var reps by remember(sessionKey) { mutableIntStateOf(0) }
    var lastHandAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var activeSince by remember(sessionKey) { mutableLongStateOf(0L) }

    val currentOnFinished by rememberUpdatedState(onFinished)

    // Cuenta regresiva -> activo.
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

    // Reloj de la UI.
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(200)
        }
    }

    // Objetivo cumplido -> breve celebración -> dashboard.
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
            onFrame = { frame ->
                val t = SystemClock.elapsedRealtime()
                val hand = frame.hands.firstOrNull()
                if (hand != null) lastHandAt = t
                if (phase == LivePhase.ACTIVE) {
                    val r = hand?.let(exercise::onHand)
                    reading = r
                    recorder.onReading(t, r)
                    reps = recorder.repCount
                    if (reps >= config.targetReps) phase = LivePhase.COMPLETED
                } else if (phase == LivePhase.COUNTDOWN) {
                    reading = null
                }
            },
        )

        // Degradado superior para que se lea la barra de título.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))),
        )

        val handVisible = now - lastHandAt < TARGET_LOST_HINT_MS
        val elapsed = if (phase == LivePhase.COUNTDOWN || activeSince == 0L) 0L else now - activeSince

        Box(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(20.dp)) {
            LiveTopBar(
                title = HAND_EXERCISE_NAME,
                subtitle = levelText(config.level == HandLevel.FACIL),
                elapsedMs = elapsed,
                onBack = onClose,
                modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(),
            )

            SidePanel(
                reps = reps,
                target = config.targetReps,
                reading = reading,
                threshold = config.level.nivel.toFloat(),
                handVisible = handVisible,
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
                visible = phase == LivePhase.ACTIVE && !handVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                HintBanner(
                    icon = Icons.Rounded.Warning,
                    text = "No vemos tu mano. Colócala frente a la cámara, con los dedos visibles.",
                    accent = Amber,
                )
            }
            AnimatedVisibility(
                visible = phase == LivePhase.ACTIVE && handVisible && reps == 0 && elapsed < 8_000,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                HintBanner(
                    icon = Icons.Rounded.TouchApp,
                    text = "Con el pulgar toca y suelta: índice → medio → anular → meñique.",
                    accent = Touch,
                )
            }
        }

        if (phase == LivePhase.COUNTDOWN) CountdownOverlay("Coloca tu mano frente a la cámara", countdown)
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
    reps: Int,
    target: Int,
    reading: SequentialOppositionExercise.Reading?,
    threshold: Float,
    handVisible: Boolean,
    active: Boolean,
    onRestart: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val touching = reading?.touchingExpected == true
    val ringColor by animateColorAsState(if (touching) Touch else MaterialTheme.colorScheme.primary, label = "ring")
    val expected = reading?.expected ?: Finger.INDEX

    // Pequeño "pop" del número con cada repetición.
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
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProgressRing(
            progress = reps / target.toFloat(),
            strokeWidth = 14.dp,
            color = ringColor,
            trackColor = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.size(150.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    reps.toString(),
                    style = NumberStyle.copy(fontSize = 50.sp),
                    color = HudText,
                    modifier = Modifier.scale(pop.value),
                )
                Text("de $target", style = MaterialTheme.typography.titleMedium, color = HudMuted)
            }
        }

        FingerSequence(
            completed = reading?.completedInRep ?: 0,
            expected = expected,
            touchingExpected = touching,
            active = active,
        )

        val (statusText, statusColor, statusIcon) = when {
            !active -> Triple("Prepárate…", HudMuted, Icons.Rounded.Videocam)
            !handVisible || reading == null -> Triple("Buscando tu mano", Amber, Icons.Rounded.PanTool)
            reading.touchIsWrong -> Triple(
                "Ese es el ${reading.touching?.label?.lowercase()}: toca el ${expected.label.lowercase()}",
                Amber,
                Icons.Rounded.Warning,
            )
            touching -> Triple("¡Bien! Ahora separa", Touch, Icons.Rounded.CheckCircle)
            else -> Triple("Toca el ${expected.label.lowercase()}", HudText, Icons.Rounded.TouchApp)
        }
        StatusChip(statusText, statusColor, statusIcon)

        ProximityMeter(
            fingerLabel = expected.label.lowercase(),
            distance = reading?.expectedDistance,
            threshold = threshold,
            touching = touching,
        )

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
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
            ) {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reiniciar", maxLines = 1)
            }
        }
    }
}

// Los 4 dedos de la secuencia: hechos (verde con check), el que toca ahora
// (resaltado) y los pendientes (apagados).
@Composable
private fun FingerSequence(completed: Int, expected: Finger, touchingExpected: Boolean, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Finger.entries.forEachIndexed { i, finger ->
            val done = i < completed
            val current = active && finger == expected
            val bg by animateColorAsState(
                when {
                    done -> Touch.copy(alpha = 0.22f)
                    current && touchingExpected -> Touch
                    current -> MaterialTheme.colorScheme.primary
                    else -> Color.White.copy(alpha = 0.08f)
                },
                label = "finger$i",
            )
            val fg = when {
                done -> Touch
                current -> Color.White
                else -> HudMuted
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (done) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = fg, modifier = Modifier.size(18.dp))
                } else {
                    Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.Bold)
                }
                Text(finger.label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
            }
        }
    }
}

// Barra de "cercanía" del pulgar al dedo que toca: se llena a medida que se
// acercan. La marca vertical es el umbral del nivel; pasarla cuenta como toque.
@Composable
private fun ProximityMeter(fingerLabel: String, distance: Float?, threshold: Float, touching: Boolean) {
    val range = threshold * 3f
    val target = if (distance == null) 0f else (1f - distance / range).coerceIn(0f, 1f)
    val value by animateFloatAsState(target, label = "proximity")
    val fill by animateColorAsState(if (touching) Touch else MaterialTheme.colorScheme.primary, label = "fill")
    val mark = 1f - threshold / range

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("Cercanía pulgar–$fingerLabel", style = MaterialTheme.typography.labelMedium, color = HudMuted, modifier = Modifier.weight(1f))
            Text("${(value * 100).toInt()} %", style = MaterialTheme.typography.labelMedium, color = HudText, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value)
                    .clip(RoundedCornerShape(50))
                    .background(fill),
            )
            Box(
                Modifier
                    .padding(start = maxWidth * mark)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Supera la marca blanca para que cuente el toque",
            style = MaterialTheme.typography.labelSmall,
            color = HudMuted,
        )
    }
}
