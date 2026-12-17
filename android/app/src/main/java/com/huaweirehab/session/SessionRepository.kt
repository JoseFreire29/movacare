package com.huaweirehab.session

import android.content.Context
import android.util.Log
import com.huaweirehab.exercise.hand.Finger
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.hand.HandSessionResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

// Resumen de una sesión guardada en el historial. No incluye la señal
// completa de distancia (eso solo se muestra en el dashboard al terminar),
// pero sí el tiempo de cada repetición para poder graficarlo después.
data class SessionSummary(
    val startedAtEpochMs: Long,
    val exercise: String,
    val level: HandLevel,
    val targetReps: Int,
    val reps: Int,
    val durationMs: Long,
    val score: Int,
    val consistency: Float?,
    val repCycleMs: List<Long>,
    // Métricas extra que se envían al panel del fisioterapeuta (null en
    // sesiones guardadas antes de existir la sincronización).
    val orderAccuracy: Float? = null,
    val handVisibleRatio: Float? = null,
    val wrongTouches: Int? = null,
    val avgFingerMs: List<Long>? = null,
    // true cuando Huawei Cloud ya confirmó que la recibió.
    val synced: Boolean = false,
) {
    val avgCycleMs: Long? get() = repCycleMs.takeIf { it.isNotEmpty() }?.average()?.toLong()

    companion object {
        fun from(result: HandSessionResult, exercise: String) = SessionSummary(
            startedAtEpochMs = result.startedAtEpochMs,
            exercise = exercise,
            level = result.level,
            targetReps = result.targetReps,
            reps = result.repCount,
            durationMs = result.durationMs,
            score = result.score,
            consistency = result.consistency,
            repCycleMs = result.reps.map { it.cycleMs },
            orderAccuracy = result.orderAccuracy,
            handVisibleRatio = result.handVisibleRatio,
            wrongTouches = result.wrongTouches,
            avgFingerMs = result.avgFingerMs.takeIf { it.size == 4 }
                ?.let { m -> Finger.entries.map { m.getValue(it) } },
        )
    }
}

// Historial local en un archivo JSON dentro del almacenamiento privado de la
// app. Es la fuente de verdad del dispositivo: CloudSync sube a Huawei Cloud
// las sesiones con synced = false y luego las marca con markSynced().
class SessionRepository(context: Context) {

    private val file = File(context.filesDir, "sessions.json")

    @Synchronized
    fun load(): List<SessionSummary> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { i -> parse(array.getJSONObject(i)) }
                .sortedByDescending { it.startedAtEpochMs }
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo leer el historial", e)
            emptyList()
        }
    }

    @Synchronized
    fun add(summary: SessionSummary) {
        save((listOf(summary) + load()).take(MAX_SESSIONS))
    }

    @Synchronized
    fun pending(): List<SessionSummary> = load().filter { !it.synced }

    // Marca como sincronizadas las sesiones con esos startedAt.
    @Synchronized
    fun markSynced(startedAt: Set<Long>) {
        if (startedAt.isEmpty()) return
        save(load().map { if (it.startedAtEpochMs in startedAt) it.copy(synced = true) else it })
    }

    @Synchronized
    fun markUnsynced(startedAt: Long) {
        save(load().map { if (it.startedAtEpochMs == startedAt) it.copy(synced = false) else it })
    }

    private fun save(all: List<SessionSummary>) {
        val array = JSONArray()
        all.forEach { array.put(toJson(it)) }
        try {
            file.writeText(array.toString())
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo guardar el historial", e)
        }
    }

    @Synchronized
    fun clear() {
        file.delete()
    }

    private fun toJson(s: SessionSummary) = JSONObject().apply {
        put("startedAt", s.startedAtEpochMs)
        put("exercise", s.exercise)
        put("level", s.level.name)
        put("targetReps", s.targetReps)
        put("reps", s.reps)
        put("durationMs", s.durationMs)
        put("score", s.score)
        s.consistency?.let { put("consistency", it.toDouble()) }
        put("cycles", JSONArray().apply { s.repCycleMs.forEach { put(it) } })
        s.orderAccuracy?.let { put("orderAccuracy", it.toDouble()) }
        s.handVisibleRatio?.let { put("handVisible", it.toDouble()) }
        s.wrongTouches?.let { put("wrongTouches", it) }
        s.avgFingerMs?.let { f -> put("fingerMs", JSONArray().apply { f.forEach { put(it) } }) }
        put("synced", s.synced)
    }

    private fun parse(o: JSONObject): SessionSummary? = runCatching {
        val cycles = o.optJSONArray("cycles")
        SessionSummary(
            startedAtEpochMs = o.getLong("startedAt"),
            exercise = o.optString("exercise", "Oposición del pulgar"),
            level = HandLevel.valueOf(o.getString("level")),
            targetReps = o.getInt("targetReps"),
            reps = o.getInt("reps"),
            durationMs = o.getLong("durationMs"),
            score = o.getInt("score"),
            consistency = if (o.has("consistency")) o.getDouble("consistency").toFloat() else null,
            repCycleMs = if (cycles == null) emptyList() else (0 until cycles.length()).map { cycles.getLong(it) },
            orderAccuracy = if (o.has("orderAccuracy")) o.getDouble("orderAccuracy").toFloat() else null,
            handVisibleRatio = if (o.has("handVisible")) o.getDouble("handVisible").toFloat() else null,
            wrongTouches = if (o.has("wrongTouches")) o.getInt("wrongTouches") else null,
            avgFingerMs = o.optJSONArray("fingerMs")?.let { f -> (0 until f.length()).map { f.getLong(it) } },
            synced = o.optBoolean("synced", false),
        )
    }.getOrNull()

    companion object {
        private const val TAG = "SessionRepository"
        private const val MAX_SESSIONS = 200
    }
}

// Estadísticas agregadas para la pantalla de inicio.
data class OverallStats(
    val sessions: Int,
    val totalReps: Int,
    val totalMinutes: Int,
    val streakDays: Int,
    val bestScore: Int?,
) {
    companion object {
        fun from(history: List<SessionSummary>, nowMs: Long = System.currentTimeMillis()): OverallStats =
            OverallStats(
                sessions = history.size,
                totalReps = history.sumOf { it.reps },
                totalMinutes = (history.sumOf { it.durationMs } / 60_000L).toInt(),
                streakDays = streakDays(history.map { it.startedAtEpochMs }, nowMs),
                bestScore = history.maxOfOrNull { it.score },
            )

        // Días seguidos (hasta hoy o ayer) con al menos una sesión.
        fun streakDays(timestamps: List<Long>, nowMs: Long): Int {
            if (timestamps.isEmpty()) return 0
            val days = timestamps.map { dayIndex(it) }.toSet()
            var day = dayIndex(nowMs)
            if (day !in days) day -= 1
            var streak = 0
            while (day in days) {
                streak++
                day -= 1
            }
            return streak
        }

        private fun dayIndex(epochMs: Long): Long {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
            val offset = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
            return Math.floorDiv(epochMs + offset, 86_400_000L)
        }
    }
}
