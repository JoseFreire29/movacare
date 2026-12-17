package com.huaweirehab.exercise.range

import com.huaweirehab.core.model.BodyJoint
import com.huaweirehab.core.model.DetectedBody
import com.huaweirehab.core.model.DetectedHand
import com.huaweirehab.core.model.FrameKeypoints
import com.huaweirehab.core.model.HandKeypoint
import com.huaweirehab.exercise.ExerciseType
import com.huaweirehab.exercise.hand.HandLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

// Brazo derecho sintético: hombro arriba del codo, antebrazo con la flexión
// pedida (0° = estirado hacia abajo).
private fun body(flexionDeg: Float, armVisible: Boolean = true): DetectedBody {
    val elbow = 200f to 300f
    val shoulder = 200f to 150f
    val rad = Math.toRadians(flexionDeg.toDouble())
    // Antebrazo de 140 px que gira desde "abajo" hacia "arriba" por el frente.
    val wrist = (elbow.first + 140f * sin(rad).toFloat()) to (elbow.second + 140f * cos(rad).toFloat())
    val joints = mutableListOf(
        BodyJoint(DetectedBody.RIGHT_SHOULDER, shoulder.first, shoulder.second, 0.9f),
        BodyJoint(DetectedBody.RIGHT_ELBOW, elbow.first, elbow.second, 0.9f),
    )
    if (armVisible) joints += BodyJoint(DetectedBody.RIGHT_WRIST, wrist.first, wrist.second, 0.9f)
    return DetectedBody(joints)
}

private fun bodyFrame(flexionDeg: Float) = FrameKeypoints(emptyList(), 640, 480, listOf(body(flexionDeg)))

// Mano derecha con la palma hacia la cámara: muñeca abajo, nudillos arriba;
// pulgar (índice) a la izquierda de la imagen. `tiltDeg` > 0 gira los dedos
// hacia la derecha de la imagen (hacia el meñique en esta mano).
private fun hand(tiltDeg: Float, thumbOnLeft: Boolean = true): DetectedHand {
    val rad = Math.toRadians(tiltDeg.toDouble())
    val ux = sin(rad).toFloat()
    val uy = -cos(rad).toFloat()
    // Perpendicular "a la derecha" del eje.
    val px = -uy
    val py = ux
    val wrist = 300f to 400f
    val middle = (wrist.first + 100f * ux) to (wrist.second + 100f * uy)
    val side = if (thumbOnLeft) -1f else 1f
    val index = (middle.first + side * 30f * px) to (middle.second + side * 30f * py)
    val pinky = (middle.first - side * 45f * px) to (middle.second - side * 45f * py)
    return DetectedHand(
        listOf(
            HandKeypoint(DetectedHand.WRIST, wrist.first, wrist.second, 1f),
            HandKeypoint(DetectedHand.MIDDLE_MCP, middle.first, middle.second, 1f),
            HandKeypoint(DetectedHand.INDEX_MCP, index.first, index.second, 1f),
            HandKeypoint(DetectedHand.PINKY_MCP, pinky.first, pinky.second, 1f),
        ),
    )
}

class RangeExerciseTest {

    private val th = RangeThresholds(restMax = 20f, targetMin = 80f, idealPeak = 120f)

    private fun RangeRepCounter.feed(value: Float, n: Int = 3): RangeRepCounter.Event {
        var last = RangeRepCounter.Event.NONE
        repeat(n) { update(value).let { if (it != RangeRepCounter.Event.NONE) last = it } }
        return last
    }

    @Test
    fun counter_counts_rest_target_rest() {
        val c = RangeRepCounter(th)
        c.feed(5f)
        c.feed(50f)
        c.feed(100f)
        assertTrue(c.reachedTarget)
        assertEquals(0, c.reps)
        assertEquals(RangeRepCounter.Event.REP, c.feed(5f))
        assertEquals(1, c.reps)
    }

    @Test
    fun counter_needs_to_start_at_rest() {
        val c = RangeRepCounter(th)
        c.feed(100f) // empieza flexionado: no está "armado"
        c.feed(5f)
        assertEquals(0, c.reps)
        c.feed(100f)
        c.feed(5f)
        assertEquals(1, c.reps)
    }

    @Test
    fun counter_flags_partial_movement() {
        val c = RangeRepCounter(th)
        c.feed(5f)
        c.feed(60f) // pasa de la mitad (50°) pero no llega a 80°
        assertEquals(RangeRepCounter.Event.PARTIAL, c.feed(5f))
        assertEquals(0, c.reps)
        assertEquals(1, c.partialAttempts)
    }

    @Test
    fun counter_ignores_single_noisy_reading() {
        val c = RangeRepCounter(th)
        c.feed(5f)
        c.update(100f) // un solo frame ruidoso
        c.feed(5f)
        assertEquals(0, c.reps)
        assertEquals(0, c.partialAttempts)
    }

    @Test
    fun elbow_angle_matches_geometry() {
        val ex = ElbowFlexionExercise(HandLevel.FACIL, ArmSide.RIGHT)
        // Varias lecturas para que el suavizado converja.
        var r: RangeReading? = null
        repeat(10) { r = ex.onFrame(bodyFrame(90f)) }
        assertEquals(90f, r!!.angle, 1f)
        assertEquals("Brazo derecho", r!!.detail)
    }

    @Test
    fun elbow_counts_curls_and_records_peak() {
        val ex = ElbowFlexionExercise(HandLevel.FACIL, ArmSide.AUTO)
        val rec = RangeSessionRecorder(ExerciseType.ELBOW_FLEXION, HandLevel.FACIL, 2, ex.thresholds, startedAtEpochMs = 0L)
        var t = 1_000L
        rec.start(t)
        fun hold(deg: Float, n: Int) = repeat(n) { t += 100; rec.onReading(t, ex.onFrame(bodyFrame(deg))) }
        repeat(2) {
            hold(5f, 6)
            hold(60f, 3)
            hold(120f, 6)
            hold(60f, 3)
        }
        hold(5f, 6)
        val result = rec.finish(t)
        assertEquals(2, result.repCount)
        assertTrue(result.avgPeak!! > 110f)
        assertTrue(result.score > 50)
    }

    @Test
    fun elbow_returns_null_when_arm_not_visible() {
        val ex = ElbowFlexionExercise(HandLevel.FACIL, ArmSide.RIGHT)
        val frame = FrameKeypoints(emptyList(), 640, 480, listOf(body(30f, armVisible = false)))
        assertNull(ex.onFrame(frame))
    }

    @Test
    fun wrist_tilt_and_side() {
        val straight = WristDeviationExercise.measure(hand(0f))
        assertNotNull(straight)
        assertEquals(0f, straight!!.degrees, 0.5f)

        // Pulgar a la izquierda: inclinar a la derecha = hacia el meñique.
        val right = WristDeviationExercise.measure(hand(40f))!!
        assertEquals(40f, right.degrees, 0.5f)
        assertEquals(Deviation.ULNAR, right.deviation)

        val left = WristDeviationExercise.measure(hand(-35f))!!
        assertEquals(-35f, left.degrees, 0.5f)
        assertEquals(Deviation.RADIAL, left.deviation)

        // La otra mano (pulgar a la derecha): el mismo giro es radial.
        assertEquals(Deviation.RADIAL, WristDeviationExercise.measure(hand(40f, thumbOnLeft = false))!!.deviation)
    }

    @Test
    fun wrist_counts_deviation_reps_with_side() {
        val ex = WristDeviationExercise(HandLevel.FACIL)
        var last: RangeReading? = null
        fun hold(deg: Float, n: Int) = repeat(n) {
            ex.onFrame(FrameKeypoints(listOf(hand(deg)), 640, 480))?.let { r ->
                if (r.event == RangeRepCounter.Event.REP) last = r
            }
        }
        hold(0f, 6)
        hold(45f, 6)
        hold(0f, 6)
        assertNotNull(last)
        assertEquals(1, last!!.reps)
        assertEquals("cubital", last!!.completedSide)
        assertTrue(last!!.completedPeak!! > 35f)
    }
}
