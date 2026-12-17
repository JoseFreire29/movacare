package com.huaweirehab.exercise.hand

import kotlin.math.sqrt

// Qué pasaba en un instante de la sesión.
// - touching: dedo que el pulgar tocaba (null = ninguno).
// - inOrder: el toque corresponde al dedo que tocaba en la secuencia.
// - handVisible: false si en ese frame no se detectó la mano.
data class TouchSample(
    val tMs: Long,
    val touching: Finger?,
    val inOrder: Boolean,
    val handVisible: Boolean,
)

// Una repetición completada (índice -> medio -> anular -> meñique).
// - cycleMs: tiempo desde la repetición anterior (o desde el inicio, para la 1.ª).
// - fingerMs: tiempo que llevó cada dedo, en orden (desde que se soltó el
//   dedo anterior hasta que se soltó este).
// - wrongTouches: toques a un dedo fuera de orden durante esta repetición.
data class RepRecord(
    val number: Int,
    val completedAtMs: Long,
    val cycleMs: Long,
    val fingerMs: List<Long>,
    val wrongTouches: Int,
)

// Resultado completo de una sesión, con las métricas que se muestran en el
// dashboard. Todo lo derivado se calcula aquí (no en la UI) para poder
// probarlo con tests unitarios.
data class HandSessionResult(
    val startedAtEpochMs: Long,
    val level: HandLevel,
    val targetReps: Int,
    val durationMs: Long,
    val reps: List<RepRecord>,
    val samples: List<TouchSample>,
    val handVisibleRatio: Float,
    val fingersCompleted: Int,
    val wrongTouches: Int,
) {
    val repCount: Int get() = reps.size

    val completion: Float
        get() = if (targetReps <= 0) 0f else (repCount.toFloat() / targetReps).coerceAtMost(1f)

    val avgCycleMs: Long?
        get() = reps.takeIf { it.isNotEmpty() }?.map { it.cycleMs }?.average()?.toLong()

    val fastestCycleMs: Long? get() = reps.minOfOrNull { it.cycleMs }

    val repsPerMinute: Float
        get() = if (durationMs <= 0) 0f else repCount * 60_000f / durationMs

    // Tiempo promedio de cada dedo en las repeticiones completas.
    val avgFingerMs: Map<Finger, Long>
        get() = if (reps.isEmpty()) emptyMap()
        else Finger.entries.associateWith { f -> reps.map { it.fingerMs[f.ordinal] }.average().toLong() }

    // Precisión del orden: toques correctos / (correctos + fuera de orden).
    val orderAccuracy: Float?
        get() {
            val total = fingersCompleted + wrongTouches
            return if (total == 0) null else fingersCompleted.toFloat() / total
        }

    // Regularidad del ritmo: 100 % = todas las repeticiones tardaron lo mismo.
    // 1 - coeficiente de variación de los tiempos por repetición.
    val consistency: Float?
        get() {
            if (reps.size < 2) return null
            val cycles = reps.map { it.cycleMs.toDouble() }
            val mean = cycles.average()
            if (mean <= 0.0) return null
            val sd = sqrt(cycles.sumOf { (it - mean) * (it - mean) } / cycles.size)
            return (1.0 - sd / mean).toFloat().coerceIn(0f, 1f)
        }

    // Puntuación global 0-100: 50 % cumplir el objetivo, 20 % respetar el
    // orden de los dedos, 20 % ritmo regular, 10 % mano visible.
    val score: Int
        get() {
            if (repCount == 0 && fingersCompleted == 0) return 0
            val c = consistency ?: if (repCount > 0) 0.5f else 0f
            val a = orderAccuracy ?: 0f
            return ((completion * 0.50f + a * 0.20f + c * 0.20f + handVisibleRatio * 0.10f) * 100f)
                .toInt()
                .coerceIn(0, 100)
        }
}

// Acumula los datos de una sesión a partir de las lecturas de
// SequentialOppositionExercise.
//
// No conoce relojes ni Android: el llamador pasa el tiempo (`nowMs`), así que
// es determinista y fácil de probar.
class HandSessionRecorder(
    private val level: HandLevel,
    private val targetReps: Int,
    private val startedAtEpochMs: Long = System.currentTimeMillis(),
) {
    private var startMs: Long? = null
    private var lastMs = 0L

    private val samples = ArrayList<TouchSample>()
    private val reps = ArrayList<RepRecord>()

    private var frames = 0
    private var framesWithHand = 0

    private var lastReps = 0
    private var lastFingersCompleted = 0
    private var lastWrongTouches = 0
    private var wrongAtRepStart = 0
    private var lastRepAtMs = 0L
    private var lastFingerAtMs = 0L
    private val currentFingerMs = ArrayList<Long>(4)

    val repCount: Int get() = reps.size
    val elapsedMs: Long get() = startMs?.let { lastMs - it } ?: 0L

    fun start(nowMs: Long) {
        startMs = nowMs
        lastMs = nowMs
        lastRepAtMs = nowMs
        lastFingerAtMs = nowMs
    }

    // `reading` null = no se detectó la mano en este frame.
    fun onReading(nowMs: Long, reading: SequentialOppositionExercise.Reading?) {
        val start = startMs ?: run { start(nowMs); nowMs }
        lastMs = nowMs
        frames++
        val t = nowMs - start

        if (reading == null) {
            if (samples.size < MAX_SAMPLES) samples.add(TouchSample(t, null, false, false))
            return
        }
        framesWithHand++

        val inOrder = reading.touching != null && !reading.touchIsWrong
        if (samples.size < MAX_SAMPLES) samples.add(TouchSample(t, reading.touching, inOrder, true))

        lastWrongTouches = reading.wrongTouches

        // Dedos completados en este frame (normalmente 0 o 1).
        repeat(reading.fingersCompleted - lastFingersCompleted) {
            currentFingerMs.add(nowMs - lastFingerAtMs)
            lastFingerAtMs = nowMs
        }
        lastFingersCompleted = reading.fingersCompleted

        if (reading.reps > lastReps) {
            reps.add(
                RepRecord(
                    number = reps.size + 1,
                    completedAtMs = t,
                    cycleMs = nowMs - lastRepAtMs,
                    fingerMs = currentFingerMs.takeLast(Finger.entries.size)
                        .let { List(Finger.entries.size - it.size) { 0L } + it },
                    wrongTouches = reading.wrongTouches - wrongAtRepStart,
                ),
            )
            currentFingerMs.clear()
            lastReps = reading.reps
            lastRepAtMs = nowMs
            wrongAtRepStart = reading.wrongTouches
        }
    }

    fun finish(nowMs: Long = lastMs): HandSessionResult {
        val start = startMs ?: nowMs
        return HandSessionResult(
            startedAtEpochMs = startedAtEpochMs,
            level = level,
            targetReps = targetReps,
            durationMs = (maxOf(nowMs, lastMs) - start).coerceAtLeast(0L),
            reps = reps.toList(),
            samples = samples.toList(),
            handVisibleRatio = if (frames == 0) 0f else framesWithHand.toFloat() / frames,
            fingersCompleted = lastFingersCompleted,
            wrongTouches = lastWrongTouches,
        )
    }

    companion object {
        // ~10 lecturas/seg -> 10 minutos de sesión.
        private const val MAX_SAMPLES = 6_000
    }
}
