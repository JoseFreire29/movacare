package com.huaweirehab.core.huaweiml

import android.graphics.Bitmap
import com.huawei.hms.mlsdk.common.MLFrame
import com.huawei.hms.mlsdk.handkeypoint.MLHandKeypointAnalyzerFactory
import com.huawei.hms.mlsdk.handkeypoint.MLHandKeypointAnalyzerSetting
import com.huaweirehab.core.model.DetectedHand
import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.core.model.HandKeypoint

// Wrapper de Huawei ML Kit Hand Keypoint Detection. Aísla el SDK de Huawei
// del resto de la app: todo lo que está fuera de core.huaweiml (incluyendo
// exercise.*) solo conoce DetectedHand/HandKeypoint (core.model), nunca los
// tipos de com.huawei.hms.mlsdk.* — mismo principio de separación
// detección/lógica que deteccion.py vs manos.py en el proyecto Python.
//
// API verificada con javap sobre el SDK real (2.1.0.300 y 3.11.0.301):
// getPointX()/getPointY()/getType()/getScore(), y TYPE_*_FOURTH = 4/8/12/16/20
// para las puntas de los dedos (misma numeración que MediaPipe).
class HandKeypointSource : KeypointDetector {

    private val analyzer by lazy {
        val setting = MLHandKeypointAnalyzerSetting.Factory()
            .setSceneType(MLHandKeypointAnalyzerSetting.TYPE_KEYPOINT_ONLY)
            .setMaxHandResults(2)
            .create()
        MLHandKeypointAnalyzerFactory.getInstance().getHandKeypointAnalyzer(setting)
    }

    // Si el modelo nativo no se puede cargar (p.ej. emulador x86: las librerías
    // de ML Kit son solo ARM) se marca como no disponible y se deja de
    // reintentar, en vez de tumbar la app con un UnsatisfiedLinkError.
    @Volatile
    private var unavailable: Throwable? = null

    override fun analyze(
        bitmap: Bitmap,
        onResult: (FrameKeypoints) -> Unit,
        onError: (Exception) -> Unit,
    ) {
        unavailable?.let {
            onError(IllegalStateException("Hand Keypoint Detection no disponible", it))
            return
        }
        val task = try {
            val frame = MLFrame.Creator().setBitmap(bitmap).create()
            analyzer.asyncAnalyseFrame(frame)
        } catch (t: Throwable) {
            unavailable = t
            onError(IllegalStateException("Hand Keypoint Detection no disponible", t))
            return
        }
        task
            .addOnSuccessListener { results ->
                val hands = results.map { result ->
                    DetectedHand(
                        keypoints = result.handKeypoints.map { keypoint ->
                            HandKeypoint(
                                type = keypoint.type,
                                x = keypoint.pointX,
                                y = keypoint.pointY,
                                score = keypoint.score,
                            )
                        },
                    )
                }
                onResult(FrameKeypoints(hands, bitmap.width, bitmap.height))
            }
            .addOnFailureListener { e -> onError(e) }
    }

    override fun release() {
        if (unavailable == null) runCatching { analyzer.stop() }
    }
}
