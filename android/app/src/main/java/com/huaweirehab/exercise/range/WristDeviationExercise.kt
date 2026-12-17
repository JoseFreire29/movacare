package com.huaweirehab.exercise.range

import com.huaweirehab.core.model.DetectedHand
import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sign
import kotlin.math.sqrt

// Hacia dónde se inclina la mano respecto del antebrazo.
enum class Deviation(val label: String, val towards: String) {
    // Hacia el lado del pulgar.
    RADIAL("radial", "hacia el pulgar"),

    // Hacia el lado del meñique.
    ULNAR("cubital", "hacia el meñique"),
}

// Desviación lateral de muñeca con Huawei ML Kit Hand Keypoint Detection.
//
// Con la palma hacia la cámara, el antebrazo vertical y los dedos hacia
// arriba (como en el video de referencia), se mide la inclinación del eje de
// la mano (muñeca -> nudillo del dedo medio) respecto de la vertical de la
// imagen. Una repetición = mano recta -> inclinar hasta el objetivo -> volver
// al centro. Cuenta hacia cualquiera de los dos lados y registra cuál:
// radial (hacia el pulgar) o cubital (hacia el meñique), según de qué lado
// del eje quedan los nudillos del índice respecto de los del meñique.
class WristDeviationExercise(
    override val level: HandLevel,
) : RangeExercise {

    override val type = ExerciseType.WRIST_DEVIATION

    override val thresholds = when (level) {
        HandLevel.FACIL -> RangeThresholds(restMax = 15f, targetMin = 25f, idealPeak = 45f)
        HandLevel.DIFICIL -> RangeThresholds(restMax = 12f, targetMin = 40f, idealPeak = 60f)
    }

    private val counter = RangeRepCounter(thresholds)
    private val smoother = AngleSmoother()
    private var peakDeviation: Deviation? = null

    override fun onFrame(frame: FrameKeypoints): RangeReading? {
        val hand = frame.hands.firstOrNull()
        val tilt = hand?.let(::measure)
        if (tilt == null) {
            smoother.reset()
            return null
        }

        val angle = smoother.update(abs(tilt.degrees))
        val previousPeak = counter.peak
        val event = counter.update(angle)
        if (counter.peak > previousPeak || peakDeviation == null) peakDeviation = tilt.deviation

        var completedPeak: Float? = null
        var completedSide: String? = null
        if (event != RangeRepCounter.Event.NONE) {
            completedPeak = counter.consumePeak()
            completedSide = peakDeviation?.label
            peakDeviation = null
        } else if (counter.zone == RangeZone.REST) {
            peakDeviation = null
        }

        return RangeReading(
            angle = angle,
            reps = counter.reps,
            zone = counter.zone,
            armed = counter.armed,
            reachedTarget = counter.reachedTarget,
            peak = counter.peak,
            partialAttempts = counter.partialAttempts,
            event = event,
            completedPeak = completedPeak.takeIf { event == RangeRepCounter.Event.REP },
            completedSide = completedSide.takeIf { event == RangeRepCounter.Event.REP },
            detail = if (angle > thresholds.restMax) "Inclinación ${tilt.deviation.towards}" else "Mano al centro",
        )
    }

    data class Tilt(val degrees: Float, val deviation: Deviation)

    companion object {
        // Inclinación con signo (0° = dedos hacia arriba, + = hacia la derecha
        // de la imagen) y lado anatómico. null si faltan puntos o la mano está
        // muy girada (dedos hacia abajo).
        fun measure(hand: DetectedHand): Tilt? {
            val wrist = hand.keypoint(DetectedHand.WRIST) ?: return null
            val middle = hand.keypoint(DetectedHand.MIDDLE_MCP) ?: return null
            val index = hand.keypoint(DetectedHand.INDEX_MCP) ?: return null
            val pinky = hand.keypoint(DetectedHand.PINKY_MCP) ?: return null

            val ux = middle.x - wrist.x
            val uy = middle.y - wrist.y
            val len = sqrt(ux * ux + uy * uy)
            if (len < 1f) return null

            // Eje Y de la imagen hacia abajo: dedos arriba => uy < 0.
            val degrees = Math.toDegrees(atan2(ux.toDouble(), (-uy).toDouble())).toFloat()
            if (abs(degrees) > MAX_TILT) return null

            // Perpendicular "a la derecha" del eje de la mano; el pulgar está
            // del lado hacia donde apunta índice - meñique.
            val px = -uy / len
            val py = ux / len
            val thumbSide = sign((index.x - pinky.x) * px + (index.y - pinky.y) * py)
            val deviation = if (sign(degrees) == thumbSide) Deviation.RADIAL else Deviation.ULNAR
            return Tilt(degrees, deviation)
        }

        private const val MAX_TILT = 120f
    }
}
