package com.huaweirehab.core.huaweiml

import android.graphics.Bitmap
import com.huawei.hms.mlsdk.common.MLFrame
import com.huawei.hms.mlsdk.skeleton.MLSkeletonAnalyzerFactory
import com.huawei.hms.mlsdk.skeleton.MLSkeletonAnalyzerSetting
import com.huaweirehab.core.model.BodyJoint
import com.huaweirehab.core.model.DetectedBody
import com.huaweirehab.core.model.FrameKeypoints

// Wrapper de Huawei ML Kit Skeleton Detection (14 articulaciones del cuerpo).
// Igual que HandKeypointSource: fuera de core.huaweiml nadie ve tipos de
// com.huawei.hms.mlsdk.*, solo DetectedBody/BodyJoint.
//
// API verificada con javap sobre ml-computer-vision-skeleton 3.11.0.301:
// MLSkeleton.getJoints(), MLJoint.getPointX()/getPointY()/getType()/getScore(),
// MLSkeletonAnalyzerSetting.TYPE_NORMAL = 0.
class SkeletonSource : KeypointDetector {

    private val analyzer by lazy {
        val setting = MLSkeletonAnalyzerSetting.Factory()
            .setAnalyzerType(MLSkeletonAnalyzerSetting.TYPE_NORMAL)
            .create()
        MLSkeletonAnalyzerFactory.getInstance().getSkeletonAnalyzer(setting)
    }

    // Igual que en HandKeypointSource: si el modelo nativo no carga (p. ej.
    // emulador x86) se deja de reintentar en vez de cerrar la app.
    @Volatile
    private var unavailable: Throwable? = null

    override fun analyze(
        bitmap: Bitmap,
        onResult: (FrameKeypoints) -> Unit,
        onError: (Exception) -> Unit,
    ) {
        unavailable?.let {
            onError(IllegalStateException("Skeleton Detection no disponible", it))
            return
        }
        val task = try {
            val frame = MLFrame.Creator().setBitmap(bitmap).create()
            analyzer.asyncAnalyseFrame(frame)
        } catch (t: Throwable) {
            unavailable = t
            onError(IllegalStateException("Skeleton Detection no disponible", t))
            return
        }
        task
            .addOnSuccessListener { skeletons ->
                val bodies = skeletons.orEmpty().map { skeleton ->
                    DetectedBody(
                        joints = skeleton.joints.orEmpty().map { joint ->
                            BodyJoint(
                                type = joint.type,
                                x = joint.pointX,
                                y = joint.pointY,
                                score = joint.score,
                            )
                        },
                    )
                }
                onResult(FrameKeypoints(hands = emptyList(), width = bitmap.width, height = bitmap.height, bodies = bodies))
            }
            .addOnFailureListener { e -> onError(e) }
    }

    override fun release() {
        if (unavailable == null) runCatching { analyzer.stop() }
    }
}
