package com.huaweirehab.core.model

// Espejo Kotlin de lo que hoy produce deteccion.py (find_position de MediaPipe):
// una lista de 21 puntos por mano, con el mismo índice que MediaPipe usa
// (0=muñeca, 4=punta del pulgar, 8=índice, 12=medio, 16=anular, 20=meñique).
// Huawei ML Kit Hand Keypoint Detection usa la misma numeración de 21 puntos
// (confirmado por la documentación de Huawei: "21 hand keypoints incluyendo
// yemas, nudillos y muñeca"), así que exercise.* puede reusar los mismos
// índices que ya usan manos.py / guardar_datos.py sin ningún remapeo.
data class HandKeypoint(
    val type: Int,
    val x: Float,
    val y: Float,
    val score: Float,
)

data class DetectedHand(
    val keypoints: List<HandKeypoint>,
) {
    fun keypoint(type: Int): HandKeypoint? = keypoints.firstOrNull { it.type == type }

    companion object {
        const val WRIST = 0
        const val THUMB_TIP = 4
        const val INDEX_MCP = 5
        const val INDEX_TIP = 8
        const val MIDDLE_MCP = 9
        const val MIDDLE_TIP = 12
        const val RING_TIP = 16
        const val PINKY_MCP = 17
        const val PINKY_TIP = 20
    }
}

// Resultado de analizar un frame, en coordenadas del bitmap analizado
// (width x height): manos (Hand Keypoint) o cuerpos (Skeleton), según el
// modelo que use el ejercicio.
data class FrameKeypoints(
    val hands: List<DetectedHand>,
    val width: Int,
    val height: Int,
    val bodies: List<DetectedBody> = emptyList(),
)
