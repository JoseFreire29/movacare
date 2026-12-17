package com.huaweirehab.core.model

// Espejo, sin tipos del SDK, de lo que entrega Huawei ML Kit Skeleton
// Detection: 14 articulaciones por persona. Los códigos son los de
// com.huawei.hms.mlsdk.skeleton.MLJoint (verificados con javap sobre
// ml-computer-vision-skeleton 3.11.0.301). Los lados son anatómicos: RIGHT es
// el brazo derecho de la persona, no el lado derecho de la imagen.
data class BodyJoint(
    val type: Int,
    val x: Float,
    val y: Float,
    val score: Float,
) {
    // Las articulaciones no detectadas llegan con puntuación ~0 en (0, 0).
    val isValid: Boolean get() = score >= MIN_SCORE && (x != 0f || y != 0f)

    companion object {
        const val MIN_SCORE = 0.1f
    }
}

data class DetectedBody(
    val joints: List<BodyJoint>,
) {
    fun joint(type: Int): BodyJoint? = joints.firstOrNull { it.type == type }?.takeIf { it.isValid }

    companion object {
        const val RIGHT_SHOULDER = 101
        const val RIGHT_ELBOW = 102
        const val RIGHT_WRIST = 103
        const val LEFT_SHOULDER = 104
        const val LEFT_ELBOW = 105
        const val LEFT_WRIST = 106
        const val RIGHT_HIP = 107
        const val RIGHT_KNEE = 108
        const val RIGHT_ANKLE = 109
        const val LEFT_HIP = 110
        const val LEFT_KNEE = 111
        const val LEFT_ANKLE = 112
        const val HEAD_TOP = 113
        const val NECK = 114
    }
}

// Qué modelo de Huawei ML Kit usa cada ejercicio.
enum class TrackingMode {
    // Hand Keypoint Detection: 21 puntos de la mano.
    HAND,

    // Skeleton Detection: 14 articulaciones del cuerpo.
    BODY,
}
