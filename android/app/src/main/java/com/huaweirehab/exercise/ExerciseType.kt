package com.huaweirehab.exercise

import com.huaweirehab.core.model.TrackingMode

// Catálogo de ejercicios de MovaCare. `displayName` es también la clave con la
// que se guardan las sesiones en el historial y se envían al panel del
// fisioterapeuta, así que no debe cambiar una vez publicado.
enum class ExerciseType(val displayName: String, val tracking: TrackingMode) {
    // Motricidad fina: el pulgar toca índice, medio, anular y meñique en orden.
    THUMB_OPPOSITION("Oposición secuencial del pulgar", TrackingMode.HAND),

    // Brazo de perfil: extender el codo por completo y flexionarlo llevando la
    // mano hacia el hombro.
    ELBOW_FLEXION("Flexión y extensión de codo", TrackingMode.BODY),

    // Palma hacia la cámara: inclinar la mano hacia un lado (desviación
    // radial o cubital) y volver al centro.
    WRIST_DEVIATION("Desviación lateral de muñeca", TrackingMode.HAND),
    ;

    companion object {
        fun fromDisplayName(name: String): ExerciseType? = entries.firstOrNull { it.displayName == name }
    }
}
