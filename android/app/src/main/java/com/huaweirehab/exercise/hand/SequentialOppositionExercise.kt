package com.huaweirehab.exercise.hand

import com.huaweirehab.core.model.DetectedHand

// Los 4 dedos que el pulgar debe tocar, en el orden del ejercicio.
enum class Finger(val label: String, val tipIndex: Int) {
    INDEX("Índice", DetectedHand.INDEX_TIP),
    MIDDLE("Medio", DetectedHand.MIDDLE_TIP),
    RING("Anular", DetectedHand.RING_TIP),
    PINKY("Meñique", DetectedHand.PINKY_TIP),
}

// Oposición secuencial del pulgar: port de guardar_datos.Almacenar.contador(opcion=1)
// (el "Ejercicio 1" del proyecto Python).
//
// Una repetición = el pulgar toca y suelta, EN ORDEN, el índice, el medio, el
// anular y el meñique. Igual que en el Python:
// - cada dedo se da por hecho con el patrón toca/suelta de FingerEdgeCounter
//   (cont_ejercicio1_1..4);
// - solo se "escucha" al dedo que toca en la secuencia: tocar otro dedo no
//   avanza ni cuenta (y tampoco reinicia la secuencia);
// - la repetición se suma al soltar el meñique.
//
// Endurecimientos sobre el original (los mismos que ya tenía el ejercicio de
// oposición simple, por la señal más ruidosa de Huawei ML Kit a ~10 fps):
// 1. El dedo que "toca" es el MÁS CERCANO al pulgar y bajo NIVEL (el Python
//    exigía que fuera el único bajo NIVEL; en 2D un dedo vecino puede quedar
//    también cerca y bloquear el conteo).
// 2. Debounce de 2 lecturas consecutivas antes de aceptar un cambio de dedo.
//
// Además se cuentan los toques fuera de orden (`wrongTouches`) para dar
// feedback en pantalla y en el dashboard.
class SequentialOppositionExercise(private val level: HandLevel) {

    data class Reading(
        val reps: Int,
        // Dedo que toca ahora en la secuencia (índice -> meñique).
        val expected: Finger,
        // Cuántos dedos de la repetición en curso ya se completaron (0..3).
        val completedInRep: Int,
        // Dedo que el pulgar está tocando (estable), o null.
        val touching: Finger?,
        // Distancia "cuarto" (deteccion.py) del pulgar a cada dedo.
        val distances: Map<Finger, Float>,
        // Total de toques a un dedo fuera de orden en la sesión.
        val wrongTouches: Int,
        // Total de dedos completados en la sesión (para detectar avances).
        val fingersCompleted: Int,
        // El dedo que se toca ahora está fuera de orden.
        val touchIsWrong: Boolean,
    ) {
        val touchingExpected: Boolean get() = touching == expected
        val expectedDistance: Float get() = distances.getValue(expected)
    }

    private var step = 0
    private var reps = 0
    private var fingersCompleted = 0
    private var wrongTouches = 0
    private var edge = FingerEdgeCounter()
    private var bounceGuard: Finger? = null
    private var bounceFramesLeft = 0
    private var currentTouchWrong = false

    private var stableTouching: Finger? = null
    private var pending: Finger? = null
    private var pendingStreak = 0
    private val requiredStreak = 2

    fun onHand(hand: DetectedHand): Reading? {
        val thumb = hand.keypoint(DetectedHand.THUMB_TIP) ?: return null
        val distances = LinkedHashMap<Finger, Float>(4)
        for (f in Finger.entries) {
            val tip = hand.keypoint(f.tipIndex) ?: return null
            distances[f] = quarterDistance(thumb, tip)
        }

        val closest = distances.minBy { it.value }
        val raw = if (closest.value < level.nivel) closest.key else null

        // Debounce: el dedo "tocando" cambia solo tras 2 lecturas iguales.
        if (raw == pending) pendingStreak++ else { pending = raw; pendingStreak = 1 }
        val previous = stableTouching
        if (pendingStreak >= requiredStreak) stableTouching = raw

        val expected = Finger.entries[step]
        val current = stableTouching

        // El perdón por rebote solo dura unas pocas lecturas tras soltar.
        if (bounceFramesLeft > 0) bounceFramesLeft-- else bounceGuard = null

        // Toque nuevo a un dedo que no toca ahora -> fuera de orden. Se perdona
        // UNA vez volver a tocar el dedo recién completado si ocurre justo
        // después de soltarlo (rebote del detector), no más tarde.
        if (current != previous) {
            currentTouchWrong = false
            if (current != null && current != expected) {
                if (current == bounceGuard) {
                    bounceGuard = null
                } else {
                    wrongTouches++
                    currentTouchWrong = true
                }
            }
        }
        if (current != null && current != bounceGuard) bounceGuard = null

        if (edge.update(current == expected) == 1) {
            // Dedo completado (tocó y soltó).
            fingersCompleted++
            bounceGuard = expected
            bounceFramesLeft = BOUNCE_WINDOW_FRAMES
            // El contador del dedo siguiente arranca "suelto": si el pulgar ya
            // está sobre él, al levantarlo y volver a tocar se reconoce igual.
            edge = FingerEdgeCounter().also { it.update(false) }
            step++
            if (step == Finger.entries.size) {
                reps++
                step = 0
            }
        }

        return Reading(
            reps = reps,
            expected = Finger.entries[step],
            completedInRep = step,
            touching = current,
            distances = distances,
            wrongTouches = wrongTouches,
            fingersCompleted = fingersCompleted,
            touchIsWrong = current != null && currentTouchWrong,
        )
    }

    companion object {
        // ~0,3 s a ~10 lecturas/seg.
        private const val BOUNCE_WINDOW_FRAMES = 3
    }
}
