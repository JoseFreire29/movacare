package com.huaweirehab.session

import android.content.Context
import android.util.Log
import com.huaweirehab.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

// Estado de la sincronización que muestra la pantalla de inicio.
data class CloudStatus(
    val configured: Boolean,
    val patientName: String,
    val pending: Int,
    val syncing: Boolean = false,
    val lastSyncAtMs: Long? = null,
    val lastError: String? = null,
)

// Sube a Huawei Cloud (backend MovaCare en ECS) el resumen de cada sesión.
//
// - Solo viajan números (repeticiones, tiempos, puntuación); nunca video.
// - Las sesiones se guardan primero en el dispositivo (SessionRepository) y
//   se suben después: si no hay internet, quedan pendientes y se reintentan
//   en la siguiente sincronización. El servidor ignora duplicados.
// - La URL y la API key vienen de local.properties (ver build.gradle.kts).
class CloudSync(context: Context, private val repository: SessionRepository) {

    private val prefs = context.getSharedPreferences("cloud_sync", Context.MODE_PRIVATE)
    private val baseUrl = BuildConfig.CLOUD_BASE_URL.trimEnd('/')
    private val apiKey = BuildConfig.CLOUD_API_KEY

    val configured: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank()

    // Identificador anónimo del dispositivo/paciente (no es el IMEI ni nada personal).
    val deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }

    var patientName: String
        get() = prefs.getString(KEY_PATIENT_NAME, null)?.takeIf { it.isNotBlank() }
            ?: "Paciente ${deviceId.take(4).uppercase()}"
        set(value) {
            prefs.edit().putString(KEY_PATIENT_NAME, value.trim().take(80)).apply()
            // El nombre viaja con cada sesión: reenviar la última para que el panel lo actualice.
            repository.load().firstOrNull()?.let { repository.markUnsynced(it.startedAtEpochMs) }
        }

    private val lastSyncAtMs: Long?
        get() = prefs.getLong(KEY_LAST_SYNC, 0L).takeIf { it > 0 }

    fun status(): CloudStatus = CloudStatus(
        configured = configured,
        patientName = patientName,
        pending = repository.pending().size,
        lastSyncAtMs = lastSyncAtMs,
    )

    suspend fun syncPending(): CloudStatus = withContext(Dispatchers.IO) {
        if (!configured) return@withContext status()
        val sent = HashSet<Long>()
        var error: String? = null
        for (s in repository.pending().sortedBy { it.startedAtEpochMs }) {
            try {
                post(payload(s))
                sent += s.startedAtEpochMs
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo sincronizar la sesión ${s.startedAtEpochMs}", e)
                error = e.message ?: e.javaClass.simpleName
                break // sin red o servidor caído: se reintenta la próxima vez
            }
        }
        repository.markSynced(sent)
        if (error == null) prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
        status().copy(lastError = error)
    }

    private fun payload(s: SessionSummary) = JSONObject().apply {
        put("deviceId", deviceId)
        put("patientName", patientName)
        put("startedAt", s.startedAtEpochMs)
        put("exercise", s.exercise)
        put("level", s.level.name)
        put("targetReps", s.targetReps)
        put("reps", s.reps)
        put("durationMs", s.durationMs)
        put("score", s.score)
        s.consistency?.let { put("consistency", it.toDouble()) }
        s.orderAccuracy?.let { put("orderAccuracy", it.toDouble()) }
        s.handVisibleRatio?.let { put("handVisibleRatio", it.toDouble()) }
        s.wrongTouches?.let { put("wrongTouches", it) }
        put("cycles", JSONArray().apply { s.repCycleMs.forEach { put(it) } })
        s.avgFingerMs?.let { f -> put("avgFingerMs", JSONArray().apply { f.forEach { put(it) } }) }
        s.avgRangeDeg?.let { put("avgRangeDeg", it.toDouble()) }
        s.maxRangeDeg?.let { put("maxRangeDeg", it.toDouble()) }
        s.partialReps?.let { put("partialReps", it) }
    }

    private fun post(body: JSONObject) {
        val conn = URL("$baseUrl/api/sessions").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("X-API-Key", apiKey)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val detail = conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(200)
                throw IllegalStateException(
                    when (code) {
                        401 -> "API key rechazada por el servidor"
                        422 -> "El servidor rechazó los datos ($detail)"
                        else -> "Error HTTP $code"
                    },
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val TAG = "CloudSync"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_PATIENT_NAME = "patient_name"
        private const val KEY_LAST_SYNC = "last_sync_at"
    }
}
