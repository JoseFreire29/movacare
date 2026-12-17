package com.huaweirehab.exercise.range

import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel

// Lo que ve la pantalla en vivo en cada frame de un ejercicio por rango de
// movimiento (codo, muñeca).
data class RangeReading(
    // Ángulo actual (suavizado), en grados desde la posición de reposo.
    val angle: Float,
    val reps: Int,
    val zone: RangeZone?,
    // false hasta que el paciente se coloca en reposo por primera vez.
    val armed: Boolean,
    // Ya llegó al objetivo: falta volver al reposo para contar.
    val reachedTarget: Boolean,
    // Ángulo máximo del movimiento en curso.
    val peak: Float,
    val partialAttempts: Int,
    // Evento de este frame (repetición completada / intento incompleto).
    val event: RangeRepCounter.Event,
    // Pico y lado de la repetición que se acaba de completar (si event = REP).
    val completedPeak: Float? = null,
    val completedSide: String? = null,
    // Texto corto sobre qué se está midiendo: "Brazo derecho", "Hacia el meñique".
    val detail: String? = null,
    // Articulaciones a resaltar en el overlay (brazo evaluado).
    val highlightJoints: Set<Int> = emptySet(),
)

interface RangeExercise {
    val type: ExerciseType
    val level: HandLevel
    val thresholds: RangeThresholds

    // null = en este frame no se ve lo necesario (mano o brazo).
    fun onFrame(frame: FrameKeypoints): RangeReading?
}

// Suavizado exponencial del ángulo: reduce el temblor del detector a ~10 fps
// sin agregar casi retraso.
internal class AngleSmoother(private val alpha: Float = 0.6f) {
    private var value: Float? = null
    fun reset() { value = null }
    fun update(raw: Float): Float {
        val v = value?.let { it + alpha * (raw - it) } ?: raw
        value = v
        return v
    }
}
