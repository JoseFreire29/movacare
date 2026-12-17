package com.huaweirehab.exercise.range

import com.huaweirehab.core.model.BodyJoint
import com.huaweirehab.core.model.DetectedBody
import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import kotlin.math.acos
import kotlin.math.sqrt

enum class ArmSide(val label: String) {
    AUTO("Automático"),
    RIGHT("Derecho"),
    LEFT("Izquierdo"),
}

// Flexión y extensión de codo con Huawei ML Kit Skeleton Detection.
//
// Se mide el ángulo del codo (hombro–codo–muñeca) y se convierte a grados de
// flexión como en goniometría: 0° = brazo extendido, ~140° = mano en el
// hombro. Una repetición = extender -> flexionar hasta el objetivo -> volver
// a extender.
//
// El paciente se coloca de perfil a la cámara (como en el video de
// referencia), así el movimiento queda en el plano de la imagen y el ángulo
// 2D se parece al real. En AUTO se elige el brazo que el detector ve con más
// confianza y se mantiene (no salta de un brazo a otro por ruido); solo se
// cambia si el elegido deja de verse varias lecturas seguidas.
class ElbowFlexionExercise(
    override val level: HandLevel,
    private val side: ArmSide = ArmSide.AUTO,
) : RangeExercise {

    override val type = ExerciseType.ELBOW_FLEXION

    override val thresholds = when (level) {
        HandLevel.FACIL -> RangeThresholds(restMax = 35f, targetMin = 80f, idealPeak = 130f)
        HandLevel.DIFICIL -> RangeThresholds(restMax = 25f, targetMin = 110f, idealPeak = 140f)
    }

    private val counter = RangeRepCounter(thresholds)
    private val smoother = AngleSmoother()
    private var tracked: ArmSide? = if (side == ArmSide.AUTO) null else side
    private var missingStreak = 0

    private data class Arm(val side: ArmSide, val flexion: Float, val confidence: Float)

    override fun onFrame(frame: FrameKeypoints): RangeReading? {
        val body = frame.bodies.firstOrNull() ?: return lost()
        val arm = pickArm(body) ?: return lost()

        val angle = smoother.update(arm.flexion)
        val event = counter.update(angle)
        val completedPeak = if (event != RangeRepCounter.Event.NONE) counter.consumePeak() else null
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
            completedSide = arm.side.label.lowercase().takeIf { event == RangeRepCounter.Event.REP },
            detail = "Brazo ${arm.side.label.lowercase()}",
            highlightJoints = jointsOf(arm.side).toSet(),
        )
    }

    private fun lost(): RangeReading? {
        smoother.reset()
        return null
    }

    private fun pickArm(body: DetectedBody): Arm? {
        if (side != ArmSide.AUTO) return measure(body, side)

        val right = measure(body, ArmSide.RIGHT)
        val left = measure(body, ArmSide.LEFT)
        val current = tracked?.let { if (it == ArmSide.RIGHT) right else left }
        if (current != null) {
            missingStreak = 0
            return current
        }
        val best = listOfNotNull(right, left).maxByOrNull { it.confidence } ?: return null
        // Primer brazo detectado, o el elegido lleva varias lecturas sin verse.
        if (tracked == null || ++missingStreak >= SWITCH_AFTER_MISSING) {
            tracked = best.side
            missingStreak = 0
            smoother.reset()
            return best
        }
        return null
    }

    private fun measure(body: DetectedBody, side: ArmSide): Arm? {
        val (s, e, w) = jointsOf(side)
        val shoulder = body.joint(s) ?: return null
        val elbow = body.joint(e) ?: return null
        val wrist = body.joint(w) ?: return null
        val inner = jointAngle(shoulder, elbow, wrist) ?: return null
        return Arm(side, 180f - inner, minOf(shoulder.score, elbow.score, wrist.score))
    }

    companion object {
        private const val SWITCH_AFTER_MISSING = 5

        fun jointsOf(side: ArmSide): List<Int> = when (side) {
            ArmSide.LEFT -> listOf(DetectedBody.LEFT_SHOULDER, DetectedBody.LEFT_ELBOW, DetectedBody.LEFT_WRIST)
            else -> listOf(DetectedBody.RIGHT_SHOULDER, DetectedBody.RIGHT_ELBOW, DetectedBody.RIGHT_WRIST)
        }

        // Ángulo interior en `vertex` (0°..180°) entre los segmentos hacia a y b.
        fun jointAngle(a: BodyJoint, vertex: BodyJoint, b: BodyJoint): Float? {
            val ax = a.x - vertex.x
            val ay = a.y - vertex.y
            val bx = b.x - vertex.x
            val by = b.y - vertex.y
            val la = sqrt(ax * ax + ay * ay)
            val lb = sqrt(bx * bx + by * by)
            if (la < 1f || lb < 1f) return null
            val cos = ((ax * bx + ay * by) / (la * lb)).coerceIn(-1f, 1f)
            return Math.toDegrees(acos(cos).toDouble()).toFloat()
        }
    }
}
