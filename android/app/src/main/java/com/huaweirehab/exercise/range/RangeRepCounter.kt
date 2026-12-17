package com.huaweirehab.exercise.range

import kotlin.math.max

// Zonas del movimiento según el ángulo medido (en grados, 0 = posición de
// reposo: brazo extendido o mano recta).
enum class RangeZone { REST, MIDDLE, TARGET }

// Umbrales de un ejercicio por rango de movimiento.
// - restMax: hasta este ángulo se considera que volvió al reposo.
// - targetMin: desde este ángulo se considera que llegó al objetivo.
// - idealPeak: ángulo de un movimiento completo (para la puntuación y la
//   escala del indicador en pantalla).
data class RangeThresholds(
    val restMax: Float,
    val targetMin: Float,
    val idealPeak: Float,
) {
    // Un intento que pasa de la mitad del camino pero no llega al objetivo
    // cuenta como "movimiento incompleto".
    val partialMin: Float get() = (restMax + targetMin) / 2f

    fun zoneOf(value: Float): RangeZone = when {
        value <= restMax -> RangeZone.REST
        value >= targetMin -> RangeZone.TARGET
        else -> RangeZone.MIDDLE
    }
}

// Contador genérico de repeticiones por rango de movimiento, con histéresis:
// una repetición = REPOSO -> OBJETIVO -> REPOSO. Es el mismo patrón
// toca/suelta de FingerEdgeCounter, pero sobre un ángulo en vez de una
// distancia, y con dos umbrales separados para que el ruido del detector
// alrededor de un único umbral no cuente repeticiones falsas.
//
// - Debounce: la zona cambia solo tras `requiredStreak` lecturas seguidas en
//   la nueva zona (~0,2 s a ~10 lecturas/seg).
// - Hay que empezar en reposo (`armed`): si la sesión arranca con el brazo ya
//   flexionado, primero hay que extenderlo.
// - Si el movimiento vuelve al reposo sin llegar al objetivo pero pasó de la
//   mitad, se cuenta como intento incompleto.
class RangeRepCounter(
    val thresholds: RangeThresholds,
    private val requiredStreak: Int = 2,
) {
    enum class Event { NONE, REP, PARTIAL }

    var reps = 0
        private set
    var partialAttempts = 0
        private set

    // Zona estable (tras el debounce); null hasta la primera lectura estable.
    var zone: RangeZone? = null
        private set
    var armed = false
        private set

    // Llegó al objetivo en el movimiento en curso: falta volver al reposo.
    var reachedTarget = false
        private set

    // Ángulo máximo del movimiento en curso.
    var peak = 0f
        private set

    private var pending: RangeZone? = null
    private var streak = 0
    private var excursion = false

    fun update(value: Float): Event {
        val raw = thresholds.zoneOf(value)
        if (raw == pending) streak++ else { pending = raw; streak = 1 }
        if (streak >= requiredStreak) zone = raw
        val z = zone ?: return Event.NONE

        if (!armed) {
            if (z == RangeZone.REST) armed = true
            return Event.NONE
        }

        return when (z) {
            RangeZone.REST -> {
                val event = when {
                    reachedTarget -> { reps++; Event.REP }
                    excursion && peak >= thresholds.partialMin -> { partialAttempts++; Event.PARTIAL }
                    else -> Event.NONE
                }
                reachedTarget = false
                excursion = false
                if (event == Event.NONE) peak = 0f
                event
            }
            RangeZone.MIDDLE -> {
                excursion = true
                peak = max(peak, value)
                Event.NONE
            }
            RangeZone.TARGET -> {
                excursion = true
                reachedTarget = true
                peak = max(peak, value)
                Event.NONE
            }
        }
    }

    // El pico del movimiento que acaba de terminar se lee justo después de un
    // evento REP/PARTIAL; luego se reinicia para el siguiente.
    fun consumePeak(): Float = peak.also { peak = 0f }
}
