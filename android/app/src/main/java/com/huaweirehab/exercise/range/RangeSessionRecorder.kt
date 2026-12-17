package com.huaweirehab.exercise.range

import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import kotlin.math.sqrt

// Un instante de la sesión: ángulo medido (null = no se vio la mano/brazo).
data class AngleSample(
    val tMs: Long,
    val angle: Float?,
)

// Una repetición completa.
// - cycleMs: tiempo desde la repetición anterior (o desde el inicio).
// - peak: ángulo máximo alcanzado (rango de movimiento de esa repetición).
// - side: "derecho"/"izquierdo" (codo) o "radial"/"cubital" (muñeca).
data class RangeRep(
    val number: Int,
    val completedAtMs: Long,
    val cycleMs: Long,
    val peak: Float,
    val side: String?,
)

// Resultado de una sesión de un ejercicio por rango de movimiento. Las
// métricas derivadas se calculan aquí (no en la UI) para poder probarlas.
data class RangeSessionResult(
    val exercise: ExerciseType,
    val startedAtEpochMs: Long,
    val level: HandLevel,
    val targetReps: Int,
    val thresholds: RangeThresholds,
    val durationMs: Long,
    val reps: List<RangeRep>,
    val samples: List<AngleSample>,
    val visibleRatio: Float,
    val partialAttempts: Int,
) {
    val repCount: Int get() = reps.size

    val completion: Float
        get() = if (targetReps <= 0) 0f else (repCount.toFloat() / targetReps).coerceAtMost(1f)

    val avgCycleMs: Long?
        get() = reps.takeIf { it.isNotEmpty() }?.map { it.cycleMs }?.average()?.toLong()

    val fastestCycleMs: Long? get() = reps.minOfOrNull { it.cycleMs }

    val repsPerMinute: Float
        get() = if (durationMs <= 0) 0f else repCount * 60_000f / durationMs

    // Rango de movimiento promedio y máximo (grados).
    val avgPeak: Float? get() = reps.takeIf { it.isNotEmpty() }?.map { it.peak }?.average()?.toFloat()
    val maxPeak: Float? get() = reps.maxOfOrNull { it.peak }

    // Movimientos completos / (completos + incompletos).
    val fullRangeRatio: Float?
        get() {
            val total = repCount + partialAttempts
            return if (total == 0) null else repCount.toFloat() / total
        }

    // Repeticiones por lado (p. ej. radial/cubital).
    val repsBySide: Map<String, Int>
        get() = reps.mapNotNull { it.side }.groupingBy { it }.eachCount()

    // Regularidad del ritmo (1 - coeficiente de variación del tiempo por rep).
    val consistency: Float?
        get() = regularity(reps.map { it.cycleMs.toDouble() })

    // Regularidad de la amplitud: ¿cada repetición llega igual de lejos?
    val rangeConsistency: Float?
        get() = regularity(reps.map { it.peak.toDouble() })

    // Calidad del rango: amplitud promedio frente a un movimiento completo.
    val rangeQuality: Float?
        get() = avgPeak?.let { (it / thresholds.idealPeak).coerceIn(0f, 1f) }

    // Puntuación global 0-100: 45 % objetivo cumplido, 20 % amplitud del
    // movimiento, 15 % ritmo regular, 10 % movimientos completos (sin
    // quedarse a medias), 10 % visible para la cámara.
    val score: Int
        get() {
            if (repCount == 0) return 0
            val c = consistency ?: 0.5f
            val q = rangeQuality ?: 0f
            val f = fullRangeRatio ?: 0f
            return ((completion * 0.45f + q * 0.20f + c * 0.15f + f * 0.10f + visibleRatio * 0.10f) * 100f)
                .toInt()
                .coerceIn(0, 100)
        }

    private fun regularity(values: List<Double>): Float? {
        if (values.size < 2) return null
        val mean = values.average()
        if (mean <= 0.0) return null
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
        return (1.0 - sd / mean).toFloat().coerceIn(0f, 1f)
    }
}

// Acumula los datos de una sesión a partir de las lecturas de un
// RangeExercise. Determinista: el llamador pasa el tiempo (`nowMs`).
class RangeSessionRecorder(
    private val exercise: ExerciseType,
    private val level: HandLevel,
    private val targetReps: Int,
    private val thresholds: RangeThresholds,
    private val startedAtEpochMs: Long = System.currentTimeMillis(),
) {
    private var startMs: Long? = null
    private var lastMs = 0L
    private var lastRepAtMs = 0L

    private val samples = ArrayList<AngleSample>()
    private val reps = ArrayList<RangeRep>()
    private var frames = 0
    private var framesVisible = 0
    private var partialAttempts = 0

    val repCount: Int get() = reps.size

    fun start(nowMs: Long) {
        startMs = nowMs
        lastMs = nowMs
        lastRepAtMs = nowMs
    }

    // `reading` null = no se vio la mano/brazo en este frame.
    fun onReading(nowMs: Long, reading: RangeReading?) {
        val start = startMs ?: run { start(nowMs); nowMs }
        lastMs = nowMs
        frames++
        val t = nowMs - start
        if (samples.size < MAX_SAMPLES) samples.add(AngleSample(t, reading?.angle))
        if (reading == null) return
        framesVisible++
        partialAttempts = reading.partialAttempts

        if (reading.event == RangeRepCounter.Event.REP) {
            reps.add(
                RangeRep(
                    number = reps.size + 1,
                    completedAtMs = t,
                    cycleMs = nowMs - lastRepAtMs,
                    peak = reading.completedPeak ?: reading.angle,
                    side = reading.completedSide,
                ),
            )
            lastRepAtMs = nowMs
        }
    }

    fun finish(nowMs: Long = lastMs): RangeSessionResult {
        val start = startMs ?: nowMs
        return RangeSessionResult(
            exercise = exercise,
            startedAtEpochMs = startedAtEpochMs,
            level = level,
            targetReps = targetReps,
            thresholds = thresholds,
            durationMs = (maxOf(nowMs, lastMs) - start).coerceAtLeast(0L),
            reps = reps.toList(),
            samples = samples.toList(),
            visibleRatio = if (frames == 0) 0f else framesVisible.toFloat() / frames,
            partialAttempts = partialAttempts,
        )
    }

    companion object {
        // ~10 lecturas/seg -> 10 minutos de sesión.
        private const val MAX_SAMPLES = 6_000
    }
}
