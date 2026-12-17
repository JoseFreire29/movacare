package com.huaweirehab.ui.live

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.huaweirehab.ui.components.Pill
import com.huaweirehab.ui.components.formatClock
import com.huaweirehab.ui.theme.NumberStyle
import com.huaweirehab.ui.theme.RehabTheme

// Piezas comunes del HUD de los ejercicios en vivo. Colores fijos: van sobre
// el video de la cámara, así que no dependen del tema claro/oscuro.
internal val Glass = Color(0xCC0F141B)
internal val GlassBorder = Color(0x33FFFFFF)
internal val HudText = Color.White
internal val HudMuted = Color(0xB3FFFFFF)
internal val Touch = Color(0xFF4ADE80)
internal val Amber = Color(0xFFFBBF24)

internal const val COUNTDOWN_SECONDS = 3
internal const val TARGET_LOST_HINT_MS = 1_200L

internal enum class LivePhase { COUNTDOWN, ACTIVE, COMPLETED }

@Composable
internal fun LiveTopBar(
    title: String,
    subtitle: String,
    elapsedMs: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        FilledIconButton(
            onClick = onBack,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Glass, contentColor = HudText),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Salir")
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge, color = HudText)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = HudMuted)
        }
        Spacer(Modifier.weight(1f))
        Pill(
            formatClock(elapsedMs),
            icon = Icons.Rounded.Timer,
            container = Glass,
            content = HudText,
        )
    }
}

@Composable
internal fun StatusChip(text: String, color: Color, icon: ImageVector) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun HintBanner(icon: ImageVector, text: String, accent: Color) {
    Row(
        modifier = Modifier
            .padding(end = 320.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Glass)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = accent)
        Spacer(Modifier.width(12.dp))
        Text(text, color = HudText, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun CountdownOverlay(message: String, value: Int) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(value) {
        scale.snapTo(1.4f)
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, style = MaterialTheme.typography.titleLarge, color = HudText)
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .scale(scale.value)
                    .clip(CircleShape)
                    .background(RehabTheme.colors.brandGradient),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (value > 0) value.toString() else "¡Ya!",
                    style = NumberStyle.copy(fontSize = 72.sp),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
internal fun CompletedOverlay(target: Int) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(32.dp))
            .background(Glass)
            .padding(horizontal = 48.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.EmojiEvents, null, tint = Amber, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(12.dp))
        Text("¡Objetivo cumplido!", style = MaterialTheme.typography.headlineMedium, color = HudText)
        Text(
            "Completaste $target repeticiones.\nPreparando tus resultados…",
            style = MaterialTheme.typography.bodyLarge,
            color = HudMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun CameraPermissionGate(onClose: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    if (granted) {
        content()
        return
    }
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp).width(460.dp),
        ) {
            Box(
                Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Videocam, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
            }
            Text("Necesitamos tu cámara", style = MaterialTheme.typography.headlineSmall)
            Text(
                "MovaCare analiza tus movimientos con la cámara frontal. Las imágenes no se guardan ni se envían.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onClose) { Text("Volver") }
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("Permitir cámara") }
            }
        }
    }
}

internal fun levelText(isEasy: Boolean) = "Nivel ${if (isEasy) "fácil" else "difícil"}"
