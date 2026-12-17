package com.huaweirehab.core.camera

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.huaweirehab.core.huaweiml.KeypointDetector
import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.core.model.TrackingMode
import java.util.concurrent.Executors

// Preview de la cámara frontal + Huawei ML Kit (Hand Keypoint Detection o
// Skeleton Detection, según `tracking`) + overlay de los puntos detectados.
// La pantalla del ejercicio recibe los keypoints por `onFrame`.
@Composable
fun CameraPreviewScreen(
    modifier: Modifier = Modifier,
    tracking: TrackingMode = TrackingMode.HAND,
    showKeypoints: Boolean = true,
    // Articulaciones del cuerpo a resaltar (p. ej. el brazo que se evalúa).
    bodyHighlight: Set<Int> = emptySet(),
    showFps: Boolean = false,
    onFrame: (FrameKeypoints) -> Unit = {},
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var fps by remember { mutableIntStateOf(0) }
    var frame by remember { mutableStateOf<FrameKeypoints?>(null) }
    val detector = remember(tracking) { KeypointDetector.forMode(tracking) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    // El analyzer se crea una sola vez (factory del AndroidView); sin esto se
    // quedaría llamando al primer `onFrame` recibido y no vería cambios de
    // estado posteriores.
    val currentOnFrame by rememberUpdatedState(onFrame)

    DisposableEffect(Unit) {
        onDispose {
            detector.release()
            analysisExecutor.shutdown()
        }
    }

    // Si cambia la orientación de la pantalla se recrea la vista y se vuelve a
    // enlazar la cámara: la rotación de Preview/ImageAnalysis se fija al
    // crearlos y si no se actualiza el bitmap analizado queda girado respecto
    // al preview.
    val orientation = LocalConfiguration.current.orientation

    Box(modifier = modifier.fillMaxSize()) {
        key(orientation, tracking) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        // TextureView: se puede componer con capas de Compose encima
                        // (HUD, cuenta regresiva) sin problemas de z-order.
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()

                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { imageAnalysis ->
                                imageAnalysis.setAnalyzer(
                                    analysisExecutor,
                                    KeypointFrameAnalyzer(
                                        detector = detector,
                                        onFps = { newFps -> fps = newFps },
                                        onFrame = { result ->
                                            frame = result
                                            currentOnFrame(result)
                                        },
                                    ),
                                )
                            }

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview,
                                analysis,
                            )
                        } catch (e: Exception) {
                            Log.e("CameraPreviewScreen", "No se pudo enlazar la cámara", e)
                        }
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                },
            )
        }

        if (showKeypoints) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val current = frame ?: return@Canvas
                if (current.width <= 0 || current.height <= 0) return@Canvas
                val mapper = ImageToViewMapper(
                    srcWidth = current.width,
                    srcHeight = current.height,
                    viewWidth = size.width,
                    viewHeight = size.height,
                    mirror = true, // cámara frontal
                )
                drawHands(current.hands, mapper)
                drawBodies(current.bodies, mapper, bodyHighlight)
            }
        }

        if (showFps) {
            Text(
                text = "fps: $fps",
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}
