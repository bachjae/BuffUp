package com.buffup.app

import com.buffup.app.game.Exercise
import com.buffup.app.pose.ExerciseDetector
import com.buffup.app.pose.Joint
import com.buffup.app.pose.Joint.*
import com.buffup.app.pose.PoseFrame
import com.buffup.app.pose.Pt
import com.buffup.app.pose.RepCounter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class RepCounterTest {
    private fun frame(vararg pts: Pair<Joint, Pt>) = PoseFrame(mapOf(*pts), aspect = 1f)
    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun both(l: Joint, r: Joint, x: Float, y: Float) = arrayOf(l to Pt(x - 0.05f, y), r to Pt(x + 0.05f, y))

    /** Front view of a squat: hips sink toward knee height, shins stay put. t = depth 0..1. */
    private fun squat(t: Float) = frame(
        *both(L_SHOULDER, R_SHOULDER, 0.5f, lerp(0.25f, 0.42f, t)),
        *both(L_HIP, R_HIP, 0.5f, lerp(0.50f, 0.67f, t)),
        *both(L_KNEE, R_KNEE, 0.5f, 0.70f),
        *both(L_ANKLE, R_ANKLE, 0.5f, 0.90f),
    )

    /** Side view of a push-up, head to the left. Shoulder drops and the elbow bends. */
    private fun pushUp(t: Float): PoseFrame {
        val shoulderY = lerp(0.50f, 0.66f, t)
        val wrist = Pt(0.30f, 0.72f)
        val shoulder = Pt(0.30f, shoulderY)
        val elbow = Pt(lerp(0.30f, 0.40f, t), (shoulderY + wrist.y) / 2)
        return frame(
            L_SHOULDER to shoulder, L_ELBOW to elbow, L_WRIST to wrist,
            L_HIP to Pt(0.55f, shoulderY + 0.04f), L_KNEE to Pt(0.72f, 0.68f), L_ANKLE to Pt(0.88f, 0.72f),
        )
    }

    /** Side view of a sit-up: torso swings up around the hip, knees bent. */
    private fun sitUp(t: Float): PoseFrame {
        val hip = Pt(0.5f, 0.7f)
        val a = Math.toRadians(lerp(175f, 70f, t).toDouble())
        val shoulder = Pt(hip.x + 0.25f * cos(a).toFloat(), hip.y - 0.25f * sin(a).toFloat())
        return frame(L_SHOULDER to shoulder, L_HIP to hip, L_KNEE to Pt(0.66f, 0.56f), L_ANKLE to Pt(0.78f, 0.7f))
    }

    /** Front view of a jumping jack: both arms sweep from the sides to overhead. */
    private fun jack(t: Float, rightArm: Boolean = true): PoseFrame {
        fun wrist(sx: Float, dir: Float, tt: Float): Pt {
            val a = Math.toRadians(lerp(15f, 165f, tt).toDouble())
            return Pt(sx + dir * 0.22f * sin(a).toFloat(), 0.3f + 0.22f * cos(a).toFloat())
        }
        return frame(
            L_SHOULDER to Pt(0.42f, 0.3f), R_SHOULDER to Pt(0.58f, 0.3f),
            L_HIP to Pt(0.45f, 0.55f), R_HIP to Pt(0.55f, 0.55f),
            L_WRIST to wrist(0.42f, -1f, t), R_WRIST to wrist(0.58f, 1f, if (rightArm) t else 0f),
        )
    }

    private fun run(counter: RepCounter, reps: Int, depth: Float = 1f, pose: (Float) -> PoseFrame): Pair<Int, Int> {
        var count = 0
        var perfect = 0
        var now = 0L
        repeat(reps) {
            val steps = 15
            for (i in 0..2 * steps) {
                val t = depth * (if (i <= steps) i else 2 * steps - i) / steps.toFloat()
                val u = counter.update(pose(t), now)
                if (u.repCompleted) { count++; if (u.perfect) perfect++ }
                now += 33
            }
            repeat(6) { counter.update(pose(0f), now); now += 33 }
        }
        return count to perfect
    }

    @Test fun countsSquats() = assertEquals(5 to 5, run(RepCounter(Exercise.SQUAT), 5, pose = ::squat))
    @Test fun countsPushUps() = assertEquals(5, run(RepCounter(Exercise.PUSHUP), 5, pose = ::pushUp).first)
    @Test fun countsSitUps() = assertEquals(4, run(RepCounter(Exercise.SITUP), 4, pose = ::sitUp).first)
    @Test fun countsJacks() = assertEquals(6, run(RepCounter(Exercise.JACK), 6, pose = ::jack).first)

    @Test fun shallowSquatDoesNotCount() =
        assertEquals(0, run(RepCounter(Exercise.SQUAT), 4, depth = 0.5f, pose = ::squat).first)

    @Test fun fullButNotDeepSquatIsNotPerfect() =
        assertEquals(3 to 0, run(RepCounter(Exercise.SQUAT), 3, depth = 0.85f, pose = ::squat))

    @Test fun oneArmWaveIsNotAJack() =
        assertEquals(0, run(RepCounter(Exercise.JACK), 3) { jack(it, rightArm = false) }.first)

    @Test fun standingStillIsNotAPushUpOrSitUp() {
        assertEquals(0, run(RepCounter(Exercise.PUSHUP), 3, pose = ::squat).first)
        assertEquals(0, run(RepCounter(Exercise.SITUP), 3, pose = ::squat).first)
    }

    @Test fun jitterAtThresholdCountsOnce() {
        val c = RepCounter(Exercise.SQUAT)
        var count = 0
        var now = 0L
        fun feed(t: Float) { if (c.update(squat(t), now).repCompleted) count++; now += 33 }
        repeat(10) { feed(it / 10f) }
        repeat(30) { feed(if (it % 2 == 0) 0.72f else 0.66f) } // wobble around the enter line
        repeat(10) { feed(1f - it / 10f) }
        repeat(5) { feed(0f) }
        assertEquals(1, count)
    }

    @Test fun losesTrackingWhenJointsAreMissingOrUnsure() {
        val c = RepCounter(Exercise.SQUAT)
        assertFalse(c.update(null, 0).tracking)
        assertFalse(c.update(frame(L_HIP to Pt(0.5f, 0.5f)), 33).tracking)
        val unsure = PoseFrame(squat(0f).pts.mapValues { it.value.copy(conf = 0.2f) }, 1f)
        assertFalse(c.update(unsure, 66).tracking)
        assertTrue(c.update(squat(0f), 99).tracking)
    }

    // ---- Fitting the person ----------------------------------------------------------------

    @Test fun learnsAShorterRangeAfterThreeSteadyReps() {
        val c = RepCounter(Exercise.SQUAT)
        // About two thirds of the way down: short of the default line, well past a fidget.
        val (count, _) = run(c, 8, depth = 0.6f, pose = ::squat)
        assertEquals("the first two teach, every rep from the third counts", 6, count)
        assertTrue(c.enter < RepCounter.ENTER)
        // A fresh counter given the learned line counts from the first rep.
        assertEquals(4, run(RepCounter(Exercise.SQUAT, c.enter), 4, depth = 0.6f, pose = ::squat).first)
    }

    @Test fun neverLearnsBelowTheFloor() {
        val c = RepCounter(Exercise.SQUAT)
        assertEquals(0, run(c, 8, depth = 0.45f, pose = ::squat).first)
        assertEquals(RepCounter.ENTER, c.enter, 0.001f)
        assertEquals(RepCounter.MIN_ENTER, RepCounter(Exercise.SQUAT, 0.1f).enter, 0.001f)
    }

    /** Sit-ups where the person never lies fully back: rest reads well above zero. */
    @Test fun countsFromWhereThePersonRests() {
        fun sitUpHigh(t: Float): PoseFrame {
            val hip = Pt(0.5f, 0.7f)
            val a = Math.toRadians(lerp(138f, 60f, t).toDouble())
            val shoulder = Pt(hip.x + 0.25f * cos(a).toFloat(), hip.y - 0.25f * sin(a).toFloat())
            return frame(L_SHOULDER to shoulder, L_HIP to hip, L_KNEE to Pt(0.66f, 0.56f), L_ANKLE to Pt(0.78f, 0.7f))
        }
        assertEquals(5, run(RepCounter(Exercise.SITUP), 5, pose = ::sitUpHigh).first)
    }

    /** Camera in front: the elbow bends toward the lens, so it only shows up in depth. */
    @Test fun readsAPushUpBendTowardTheCamera() {
        fun front(t: Float): PoseFrame {
            val sh = Pt(0.40f, 0.50f, z = 0f)
            val wr = Pt(0.40f, 0.62f, z = 0f)
            val bend = Math.toRadians(lerp(170f, 80f, t).toDouble())
            // Upper arm and forearm 0.1 long, folding in the y-z plane.
            val half = (Math.PI - bend) / 2
            val el = Pt(0.40f, 0.56f, z = -0.1f * kotlin.math.sin(half).toFloat())
            return frame(L_SHOULDER to sh, L_ELBOW to el, L_WRIST to wr)
        }
        // The flat picture hardly changes, so only depth can count these.
        assertEquals(4, run(RepCounter(Exercise.PUSHUP), 4, pose = ::front).first)
    }

    @Test fun aFlickeringHiddenSideDoesNotFakeReps() {
        // Side view squat at rest, with the far leg flickering low-confidence and bent.
        val c = RepCounter(Exercise.SQUAT)
        var count = 0
        var now = 0L
        repeat(120) { i ->
            val near = squat(0f).pts.filterKeys { it.name.startsWith("L_") }
            val far = if (i % 3 == 0) mapOf(
                R_HIP to Pt(0.55f, 0.68f, conf = 0.55f), R_KNEE to Pt(0.55f, 0.70f, conf = 0.55f),
                R_ANKLE to Pt(0.55f, 0.90f, conf = 0.55f),
            ) else emptyMap()
            if (c.update(PoseFrame(near.mapValues { it.value.copy(conf = 0.95f) } + far, 1f), now).repCompleted) count++
            now += 33
        }
        assertEquals(0, count)
    }

    @Test fun jumpingWideHelpsAShortArmJack() {
        fun jackLegs(t: Float): PoseFrame {
            val arms = jack(t * 0.45f) // arms only reach shoulder height
            val spread = lerp(0.05f, 0.2f, t)
            return PoseFrame(
                arms.pts + mapOf(L_ANKLE to Pt(0.5f - spread, 0.9f), R_ANKLE to Pt(0.5f + spread, 0.9f)), 1f,
            )
        }
        assertEquals(0, run(RepCounter(Exercise.JACK), 4) { jack(it * 0.45f) }.first)
        assertEquals(5, run(RepCounter(Exercise.JACK), 5, pose = ::jackLegs).first)
    }

    // ---- Telling the moves apart ---------------------------------------------------------

    private fun reps(c: RepCounter, pose: (Float) -> PoseFrame) = run(c, 3, pose = pose).first

    @Test fun eachCounterOnlyCountsItsOwnMove() {
        val poses = mapOf<Exercise, (Float) -> PoseFrame>(
            Exercise.PUSHUP to ::pushUp, Exercise.SQUAT to ::squat, Exercise.SITUP to ::sitUp, Exercise.JACK to { t -> jack(t) },
        )
        for ((move, pose) in poses) for (other in Exercise.entries) {
            val n = reps(RepCounter(other), pose)
            if (other == move) assertEquals("$other on $move", 3, n) else assertEquals("$other on $move", 0, n)
        }
    }

    /** Feeds [n] reps of [pose] to the detector and returns how many reps it credited. */
    private fun ExerciseDetector.feed(n: Int, pose: (Float) -> PoseFrame, clock: LongArray): Int {
        var credited = 0
        repeat(n) {
            for (i in 0..30) {
                val t = (if (i <= 15) i else 30 - i) / 15f
                credited += update(pose(t), clock[0]).reps.size
                clock[0] += 33
            }
            repeat(6) { credited += update(pose(0f), clock[0]).reps.size; clock[0] += 33 }
        }
        return credited
    }

    @Test fun detectsTheMoveWithoutBeingTold() {
        val d = ExerciseDetector()
        val clock = longArrayOf(0)
        assertEquals(3, d.feed(3, ::squat, clock))
        assertEquals(Exercise.SQUAT, d.current)
        // Switching takes two reps of the new move, and neither is lost.
        assertEquals(0, d.feed(1, { t -> jack(t) }, clock))
        assertEquals(Exercise.SQUAT, d.current)
        assertEquals(2, d.feed(1, { t -> jack(t) }, clock))
        assertEquals(Exercise.JACK, d.current)
        assertEquals(2, d.feed(2, { t -> jack(t) }, clock))
    }

    @Test fun aSuggestedMoveGivesWayToTheFirstRep() {
        val d = ExerciseDetector(Exercise.SITUP)
        val clock = longArrayOf(0)
        assertEquals(1, d.feed(1, ::pushUp, clock))
        assertEquals(Exercise.PUSHUP, d.current)
    }

    @Test fun aMovePickedByHandStaysPut() {
        val d = ExerciseDetector()
        val clock = longArrayOf(0)
        d.pin(Exercise.SQUAT)
        assertEquals(0, d.feed(4, { t -> jack(t) }, clock))
        assertEquals(Exercise.SQUAT, d.current)
        d.unpin()
        assertEquals(2, d.feed(2, { t -> jack(t) }, clock))
        assertEquals(Exercise.JACK, d.current)
    }

    // ---- Second overhaul -------------------------------------------------------------------

    /** A front-view squat where the arms swing out to shoulder height on the way down. */
    private fun squatArmsOut(t: Float): PoseFrame {
        val base = squat(t)
        val shoulderY = lerp(0.25f, 0.42f, t)
        val a = Math.toRadians(lerp(15f, 95f, t).toDouble())
        fun wrist(sx: Float, dir: Float) = Pt(sx + dir * 0.22f * sin(a).toFloat(), shoulderY + 0.22f * cos(a).toFloat())
        return PoseFrame(base.pts + mapOf(L_WRIST to wrist(0.45f, -1f), R_WRIST to wrist(0.55f, 1f)), 1f)
    }

    @Test fun armSwingsDuringSquatsNeverTeachOrCountJacks() {
        val d = ExerciseDetector(Exercise.SQUAT)
        val clock = longArrayOf(0L)
        assertEquals(8, d.feed(8, ::squatArmsOut, clock))
        assertEquals(Exercise.SQUAT, d.current)
        assertEquals("the jack line stays where it was", RepCounter.ENTER, d.learned().getValue(Exercise.JACK), 0f)
    }

    @Test fun aRepHalfDoneBeforeLeavingTheFrameDoesNotCountOnReturn() {
        val c = RepCounter(Exercise.SQUAT)
        var now = 0L
        var count = 0
        fun feed(f: PoseFrame?) { if (c.update(f, now).repCompleted) count++; now += 33 }
        repeat(10) { feed(squat(0f)) }
        repeat(15) { feed(squat(it / 14f)) } // all the way down...
        repeat(60) { feed(null) } // ...then two seconds out of view
        repeat(20) { feed(squat(0f)) }
        assertEquals(0, count)
        // A whole rep after coming back still counts.
        repeat(15) { feed(squat(it / 14f)) }
        repeat(15) { feed(squat(1f - it / 14f)) }
        repeat(6) { feed(squat(0f)) }
        assertEquals(1, count)
    }
}
