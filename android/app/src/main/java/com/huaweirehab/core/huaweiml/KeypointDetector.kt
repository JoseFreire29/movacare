package com.huaweirehab.core.huaweiml

import android.graphics.Bitmap
import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.core.model.TrackingMode

// Un modelo de Huawei ML Kit que convierte un frame de la cámara en puntos
// clave. La cámara (KeypointFrameAnalyzer) no sabe qué modelo hay detrás.
interface KeypointDetector {
    fun analyze(
        bitmap: Bitmap,
        onResult: (FrameKeypoints) -> Unit,
        onError: (Exception) -> Unit,
    )

    fun release()

    companion object {
        fun forMode(mode: TrackingMode): KeypointDetector = when (mode) {
            TrackingMode.HAND -> HandKeypointSource()
            TrackingMode.BODY -> SkeletonSource()
        }
    }
}
