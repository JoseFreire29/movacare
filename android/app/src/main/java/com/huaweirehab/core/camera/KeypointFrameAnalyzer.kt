package com.huaweirehab.core.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.huaweirehab.core.huaweiml.HandKeypointSource
import com.huaweirehab.core.model.FrameKeypoints
import java.util.concurrent.atomic.AtomicBoolean

// Envía frames de la cámara a Huawei ML Kit Hand Keypoint Detection.
//
// - Throttle a ~10 análisis/seg y nunca más de un análisis en curso (`busy`):
//   la inferencia es costosa y no tiene sentido encolar frames viejos.
// - Debe registrarse con un executor de fondo (no el main thread): la
//   conversión/rotación del bitmap es pesada. Los resultados se publican en el
//   main thread.
class KeypointFrameAnalyzer(
    private val handSource: HandKeypointSource,
    private val onFps: (Int) -> Unit,
    private val onFrame: (FrameKeypoints) -> Unit,
) : ImageAnalysis.Analyzer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val busy = AtomicBoolean(false)

    private var lastAnalyzedAtMs = 0L
    private val minIntervalMs = 100L

    private var frameCount = 0
    private var windowStartMs = System.currentTimeMillis()

    override fun analyze(image: ImageProxy) {
        frameCount++
        val now = System.currentTimeMillis()
        val elapsedWindow = now - windowStartMs
        if (elapsedWindow >= 1000) {
            val fps = (frameCount * 1000f / elapsedWindow).toInt()
            mainHandler.post { onFps(fps) }
            frameCount = 0
            windowStartMs = now
        }

        if (busy.get() || now - lastAnalyzedAtMs < minIntervalMs) {
            image.close()
            return
        }
        lastAnalyzedAtMs = now

        val rotationDegrees = image.imageInfo.rotationDegrees
        val bitmap = try {
            rotateIfNeeded(image.toBitmap(), rotationDegrees)
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo convertir el frame a Bitmap", e)
            null
        } finally {
            image.close()
        }
        bitmap ?: return

        busy.set(true)
        handSource.analyze(
            bitmap = bitmap,
            onResult = { hands ->
                busy.set(false)
                val result = FrameKeypoints(hands, bitmap.width, bitmap.height)
                mainHandler.post { onFrame(result) }
            },
            onError = { e ->
                Log.e(TAG, "Error en Hand Keypoint Detection", e)
                busy.set(false)
            },
        )
    }

    // image.toBitmap() entrega el bitmap en la orientación nativa del sensor;
    // sin rotarlo, los puntos del overlay quedan desalineados (bug de la Fase 3).
    private fun rotateIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    companion object {
        private const val TAG = "KeypointFrameAnalyzer"
    }
}
