package com.huaweirehab.exercise.hand

import com.huaweirehab.core.model.DetectedHand
import com.huaweirehab.core.model.HandKeypoint
import com.huaweirehab.session.OverallStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Mano sintética: pulgar en (0,0). El dedo `touching` queda a distancia
// real 20 (cuarto = 5 < NIVEL 20); el resto a distancia real 200+ (cuarto ≥ 50).
private fun hand(touching: Finger?) = DetectedHand(
    listOf(HandKeypoint(DetectedHand.THUMB_TIP, 0f, 0f, 1f)) +
        Finger.entries.mapIndexed { i, f ->
            val d = if (f == touching) 20f else 200f + i * 40f
            HandKeypoint(f.tipIndex, d, 0f, 1f)
        },
)

class SequentialOppositionTest {

    private class Session(level: HandLevel = HandLevel.FACIL, target: Int = 10) {
        val exercise = SequentialOppositionExercise(level)
        val recorder = HandSessionRecorder(level, target, startedAtEpochMs = 0L)
        var t = 1_000L
        var last: SequentialOppositionExercise.Reading? = null

        init { recorder.start(t) }

        fun frames(n: Int, touching: Finger?) = repeat(n) {
            t += 100
            last = exercise.onHand(hand(touching))
            recorder.onReading(t, last)
        }

        fun noHand(n: Int) = repeat(n) { t += 100; recorder.onReading(t, null) }

        // Toca y suelta un dedo: 3 frames tocando + 3 frames con la mano abierta.
        fun tap(f: Finger) { frames(3, f); frames(3, null) }

        fun fullRep() = Finger.entries.forEach { tap(it) }
    }


    @Test
    fun countsOnlyAfterTouchingAllFourFingersInOrder() {
        val s = Session()
        s.frames(3, null)
        s.tap(Finger.INDEX)
        s.tap(Finger.MIDDLE)
        s.tap(Finger.RING)
        assertEquals(0, s.last!!.reps)
        assertEquals(Finger.PINKY, s.last!!.expected)
        s.tap(Finger.PINKY)
        assertEquals(1, s.last!!.reps)
        assertEquals(Finger.INDEX, s.last!!.expected)
        assertEquals(0, s.last!!.wrongTouches)
    }

    @Test
    fun touchingOnlyThePinkyNeverCounts() {
        val s = Session()
        s.frames(3, null)
        repeat(5) { s.tap(Finger.PINKY) }
        assertEquals(0, s.last!!.reps)
        assertEquals(Finger.INDEX, s.last!!.expected)
        assertEquals(5, s.last!!.wrongTouches)
    }

    @Test
    fun skippingAFingerDoesNotCount() {
        val s = Session()
        s.frames(3, null)
        s.tap(Finger.INDEX)
        s.tap(Finger.MIDDLE)
        s.tap(Finger.PINKY) // se saltó el anular
        assertEquals(0, s.last!!.reps)
        assertEquals(Finger.RING, s.last!!.expected)
        assertEquals(1, s.last!!.wrongTouches)
        // Retoma desde el anular, como en el Python original.
        s.tap(Finger.RING)
        s.tap(Finger.PINKY)
        assertEquals(1, s.last!!.reps)
    }

    @Test
    fun singleFrameNoiseIsIgnored() {
        val s = Session()
        s.frames(3, null)
        s.frames(1, Finger.INDEX) // un solo frame: ruido
        s.frames(3, null)
        assertEquals(0, s.last!!.completedInRep)
        assertEquals(0, s.last!!.wrongTouches)
    }

    @Test
    fun bounceOnJustCompletedFingerIsNotAMistake() {
        val s = Session()
        s.frames(3, null)
        s.tap(Finger.INDEX)
        s.tap(Finger.INDEX) // rebote: vuelve a tocar el índice una vez
        assertEquals(0, s.last!!.wrongTouches)
        assertEquals(Finger.MIDDLE, s.last!!.expected)
    }

    @Test
    fun lateRetouchOfCompletedFingerIsAMistake() {
        val s = Session()
        s.frames(3, null)
        s.fullRep()
        s.frames(5, null) // pasa medio segundo con la mano abierta
        s.tap(Finger.PINKY) // vuelve al meñique en vez de empezar por el índice
        assertEquals(1, s.last!!.reps)
        assertEquals(1, s.last!!.wrongTouches)
        assertEquals(Finger.INDEX, s.last!!.expected)
    }

    @Test
    fun recorderMeasuresEachFingerAndRepetition() {
        val s = Session(target = 3)
        s.frames(3, null)
        repeat(3) { s.fullRep() }
        val r = s.recorder.finish(s.t)
        assertEquals(3, r.repCount)
        assertEquals(1f, r.completion, 1e-6f)
        // Cada dedo: 6 frames (3 tocando + 3 soltando) = 600 ms.
        r.reps.drop(1).forEach { rep ->
            assertEquals(listOf(600L, 600L, 600L, 600L), rep.fingerMs)
            assertEquals(2_400L, rep.cycleMs)
        }
        assertEquals(1f, r.orderAccuracy!!, 1e-6f)
        assertEquals(12, r.fingersCompleted)
        assertTrue("score ${r.score}", r.score >= 90)
        assertEquals(setOf(Finger.INDEX, Finger.MIDDLE, Finger.RING, Finger.PINKY), r.avgFingerMs.keys)
    }

    @Test
    fun mistakesAndMissingHandLowerTheScore() {
        val clean = Session(target = 3).apply { frames(3, null); repeat(3) { fullRep() } }.let { it.recorder.finish(it.t) }
        val messy = Session(target = 3).apply {
            frames(3, null)
            noHand(15)
            repeat(3) { tap(Finger.PINKY); fullRep() }
        }.let { it.recorder.finish(it.t) }
        assertEquals(3, messy.repCount)
        assertTrue(messy.wrongTouches > 0)
        assertTrue(messy.orderAccuracy!! < 1f)
        assertTrue(messy.handVisibleRatio < 1f)
        assertTrue(messy.samples.any { !it.inOrder && it.touching != null })
        assertTrue(messy.score < clean.score)
    }

    @Test
    fun emptySessionHasNoDerivedMetrics() {
        val recorder = HandSessionRecorder(HandLevel.DIFICIL, targetReps = 5, startedAtEpochMs = 0L)
        recorder.start(0L)
        val r = recorder.finish(5_000L)
        assertEquals(0, r.repCount)
        assertEquals(5_000L, r.durationMs)
        assertNull(r.avgCycleMs)
        assertNull(r.consistency)
        assertNull(r.orderAccuracy)
        assertEquals(0, r.score)
    }

    @Test
    fun consistencyIsHighForARegularRhythm() {
        val s = Session(target = 5).apply { frames(3, null); repeat(5) { fullRep() } }
        val c = s.recorder.finish(s.t).consistency
        assertNotNull(c)
        assertTrue("consistencia $c", c!! > 0.85f)
    }

    @Test
    fun streakCountsConsecutiveDaysEndingTodayOrYesterday() {
        val day = 86_400_000L
        val now = 100 * day + 12 * 3_600_000L
        assertEquals(3, OverallStats.streakDays(listOf(now, now - day, now - 2 * day, now - 5 * day), now))
        assertEquals(2, OverallStats.streakDays(listOf(now - day, now - 2 * day), now))
        assertEquals(0, OverallStats.streakDays(listOf(now - 3 * day), now))
    }
}
