package com.buffup.app.pose

import com.buffup.app.game.Exercise
import com.buffup.app.pose.Joint.*
import com.buffup.app.pose.PoseMath.angle
import com.buffup.app.pose.PoseMath.angle3
import com.buffup.app.pose.PoseMath.dist
import com.buffup.app.pose.PoseMath.progress

/** What the counter concluded from one camera frame. */
data class RepUpdate(
    /** True when the joints this exercise needs are confidently in frame. */
    val tracking: Boolean,
    /** 0 at the rest position, 1 at full depth. Drives the on-screen depth meter. */
    val progress: Float,
    val repCompleted: Boolean = false,
    val perfect: Boolean = false,
)

/**
 * Counts reps for one exercise from a stream of poses.
 *
 * Each exercise reduces the pose to a single "depth" number between 0 (rest) and 1 (full rep).
 * A rep is counted when depth rises past the enter line and then returns below [EXIT]; the gap
 * between the two stops jitter near either one from double counting.
 *
 * Two things adapt to the person in front of the camera, after the repetition counter in ML
 * Kit's pose classification sample and RepDetect:
 * - **Rest level.** Depth is measured from where this person actually rests, so a camera angle
 *   or soft elbows that never read as a clean 0 don't stop reps from finishing.
 * - **Enter line.** Starts at [ENTER]. When someone keeps stopping just short of it in a steady
 *   rhythm, the line moves down to meet them, never below [MIN_ENTER]. [enter] can be stored
 *   and passed back in next time so the counter starts where it left off.
 */
class RepCounter(val exercise: Exercise, enter: Float = ENTER) {
    /** The depth a rep has to reach to count, learned from this person's range. */
    var enter: Float = enter.coerceIn(MIN_ENTER, ENTER)
        private set

    private var smoothed = 0f
    private var rest = -1f
    private var active = false
    private var peak = 0f
    private var enteredAt = 0L
    private var lastRepAt = Long.MIN_VALUE / 2
    /** Longest arm seen so far, as a stable ruler when the arm is foreshortened. */
    private var armRuler = 0f

    /** Depth peaks that rose well off rest but stopped short of [enter], with their times. */
    private var nearPeak = 0f
    private var nearActive = false
    private val misses = ArrayDeque<Pair<Long, Float>>()
    /** When this move's posture was last seen, so a long gap starts the rep afresh. */
    private var seenAt = Long.MIN_VALUE / 2

    /**
     * Reads one frame. [learn] lets short reps teach the enter line and count; it should only be
     * on for the move actually being done, or a squat's forward arm swing teaches the jumping
     * jack counter that half a jack is a jack.
     */
    fun update(frame: PoseFrame?, nowMs: Long, learn: Boolean = true): RepUpdate {
        val raw = frame?.let { depth(it) } ?: return RepUpdate(tracking = false, progress = level())
        if (nowMs - seenAt > RESET_GAP_MS) {
            // Back after leaving the frame or changing posture: whatever half-done rep was in
            // progress is gone, so it can't finish as a phantom rep now.
            smoothed = raw
            active = false
            nearActive = false
            nearPeak = 0f
        }
        seenAt = nowMs
        smoothed += SMOOTHING * (raw - smoothed)
        // Rest follows the lowest point quickly and creeps back up slowly, so a held rep
        // barely moves it but a new resting posture is picked up within a few seconds.
        rest = when {
            rest < 0f -> smoothed
            smoothed < rest -> smoothed
            else -> minOf(rest + REST_DRIFT, MAX_REST)
        }
        val d = level()

        var completed = false
        var perfect = false
        if (!active) {
            if (d >= enter && nowMs - lastRepAt >= MIN_GAP_MS) {
                active = true
                peak = d
                enteredAt = nowMs
                nearActive = false
                nearPeak = 0f
            } else if (d >= MIN_ENTER - NEAR_MARGIN) {
                nearActive = true
                nearPeak = maxOf(nearPeak, d)
            } else if (nearActive && d <= EXIT) {
                nearActive = false
                if (learn && learnFrom(nearPeak, nowMs) && nowMs - lastRepAt >= MIN_GAP_MS) {
                    completed = true
                    lastRepAt = nowMs
                }
                nearPeak = 0f
            }
        } else {
            if (d > peak) peak = d
            if (d <= EXIT) {
                active = false
                if (nowMs - enteredAt >= MIN_HOLD_MS) {
                    completed = true
                    perfect = peak >= PERFECT
                    lastRepAt = nowMs
                }
            }
        }
        return RepUpdate(tracking = true, progress = d, repCompleted = completed, perfect = perfect)
    }

    private fun level(): Float = if (rest < 0f) smoothed else ((smoothed - rest) / (1f - rest)).coerceIn(0f, 1f)

    /**
     * Notes a rep that stopped at [peak], short of the enter line. Three such reps in a steady
     * rhythm and at a similar depth mean this is the person's range: the line moves down to just
     * under them and the latest one counts. Returns true when it should count.
     */
    private fun learnFrom(peak: Float, nowMs: Long): Boolean {
        if (peak < MIN_ENTER) return false
        misses.addLast(nowMs to peak)
        while (misses.isNotEmpty() && nowMs - misses.first().first > LEARN_WINDOW_MS) misses.removeFirst()
        while (misses.size > LEARN_REPS) misses.removeFirst()
        if (misses.size < LEARN_REPS) return false
        val peaks = misses.map { it.second }
        if (peaks.max() - peaks.min() > LEARN_SPREAD) return false
        enter = (peaks.min() * 0.95f).coerceIn(MIN_ENTER, ENTER)
        misses.clear()
        return true
    }

    private fun depth(f: PoseFrame): Float? = when (exercise) {
        Exercise.PUSHUP -> pushUp(f)
        Exercise.SQUAT -> squat(f)
        Exercise.SITUP -> sitUp(f)
        Exercise.JACK -> jack(f)
    }

    private class Side(val shoulder: Pt?, val elbow: Pt?, val wrist: Pt?, val hip: Pt?, val knee: Pt?, val ankle: Pt?)

    private fun sides(f: PoseFrame) = listOf(
        Side(f.get(L_SHOULDER), f.get(L_ELBOW), f.get(L_WRIST), f.get(L_HIP), f.get(L_KNEE), f.get(L_ANKLE)),
        Side(f.get(R_SHOULDER), f.get(R_ELBOW), f.get(R_WRIST), f.get(R_HIP), f.get(R_KNEE), f.get(R_ANKLE)),
    )

    /** One side's reading and how sure the detector was of the joints behind it. */
    private data class Reading(val value: Float, val conf: Float)

    private fun reading(value: Float, vararg pts: Pt) = Reading(value, pts.minOf { it.conf })

    /**
     * Combines the two sides. When one side is much less certain (an arm hidden behind the body
     * in a side view), only the clearer side is used, so the value doesn't jump as the hidden
     * side flickers in and out.
     */
    private fun List<Reading>.combined(): Float? = when (size) {
        0 -> null
        1 -> this[0].value
        else -> {
            val (a, b) = this[0] to this[1]
            when {
                a.conf - b.conf > SIDE_TRUST_GAP -> a.value
                b.conf - a.conf > SIDE_TRUST_GAP -> b.value
                else -> (a.value + b.value) / 2
            }
        }
    }

    /** True when the body is clearly upright: hips well under shoulders, knees well under hips. */
    private fun standing(s: Side, aspect: Float): Boolean {
        val sh = s.shoulder ?: return false
        val hip = s.hip ?: return false
        val knee = s.knee ?: return false
        val torso = dist(sh, hip, aspect)
        return hip.y - sh.y > 0.8f * torso && knee.y - hip.y > 0.5f * torso
    }

    /**
     * Elbow bend, plus how far the shoulder has dropped toward the hands. The bend uses depth
     * when the detector gives it, so it still reads with the camera in front; the drop covers
     * phones that give no depth.
     */
    private fun pushUp(f: PoseFrame): Float? {
        val values = sides(f).mapNotNull { s ->
            val sh = s.shoulder ?: return@mapNotNull null
            val el = s.elbow ?: return@mapNotNull null
            val wr = s.wrist ?: return@mapNotNull null
            if (standing(s, f.aspect)) return@mapNotNull null
            if (wr.y < sh.y) return@mapNotNull null // hands must be below the shoulders
            // The body must make a straight plank, on toes or knees. A sit-up folds at the hip.
            val hip = s.hip
            val knee = s.knee
            if (hip != null && knee != null && angle(sh, hip, knee, f.aspect) < PLANK_MIN_DEG) return@mapNotNull null
            val arm = dist(sh, el, f.aspect) + dist(el, wr, f.aspect)
            armRuler = maxOf(armRuler * 0.999f, arm)
            val bend = progress(angle3(sh, el, wr, f.aspect), 160f, 85f)
            val drop = progress((wr.y - sh.y) / armRuler, 0.9f, 0.4f)
            reading(maxOf(bend, drop), sh, el, wr)
        }
        return values.combined()
    }

    /**
     * Hip height above the knee, measured in shin lengths: about 1 standing, 0 at parallel.
     * Unlike the knee angle this reads the same from the front and from the side.
     */
    private fun squat(f: PoseFrame): Float? {
        val values = sides(f).mapNotNull { s ->
            val hip = s.hip ?: return@mapNotNull null
            val knee = s.knee ?: return@mapNotNull null
            val ankle = s.ankle ?: return@mapNotNull null
            val sh = s.shoulder
            val shin = dist(knee, ankle, f.aspect)
            if (shin < 0.03f) return@mapNotNull null
            // Torso and shins must stand up, so a plank or a sit-up never reads as a squat.
            if (sh != null && hip.y - sh.y < UPRIGHT * dist(sh, hip, f.aspect)) return@mapNotNull null
            if (ankle.y - knee.y < UPRIGHT * shin) return@mapNotNull null
            reading(progress((knee.y - hip.y) / shin, 0.95f, 0.25f), hip, knee, ankle)
        }
        return values.combined()
    }

    /** Angle between torso and thighs: wide when lying back, tight at the top of the sit-up. */
    private fun sitUp(f: PoseFrame): Float? {
        val values = sides(f).mapNotNull { s ->
            val sh = s.shoulder ?: return@mapNotNull null
            val hip = s.hip ?: return@mapNotNull null
            val knee = s.knee ?: return@mapNotNull null
            if (standing(s, f.aspect)) return@mapNotNull null
            reading(progress(angle3(sh, hip, knee, f.aspect), 125f, 65f), sh, hip, knee)
        }
        return values.combined()
    }

    /**
     * How high both arms are raised, from hanging at the sides to overhead. When the feet are
     * in view, jumping them apart also counts toward the rep, so someone who only gets their
     * arms to shoulder height but jumps wide still scores.
     */
    private fun jack(f: PoseFrame): Float? {
        val values = sides(f).mapNotNull { s ->
            val sh = s.shoulder ?: return@mapNotNull null
            val wr = s.wrist ?: return@mapNotNull null
            val hip = s.hip ?: return@mapNotNull null
            if (sh.y > hip.y) return@mapNotNull null
            progress(angle(hip, sh, wr, f.aspect), 30f, 140f)
        }
        // Both arms have to go up, so a wave with one hand does not count.
        if (values.size != 2) return null
        val arms = minOf(values[0], values[1])
        val legs = legSpread(f) ?: return arms
        return maxOf(arms, LEG_SHARE_ARMS * arms + (1 - LEG_SHARE_ARMS) * legs)
    }

    /** Feet apart, in hip widths: 0 together, 1 jumped wide. Null when the feet aren't clear. */
    private fun legSpread(f: PoseFrame): Float? {
        val la = f.get(L_ANKLE) ?: return null
        val ra = f.get(R_ANKLE) ?: return null
        val lh = f.get(L_HIP) ?: return null
        val rh = f.get(R_HIP) ?: return null
        val hips = dist(lh, rh, f.aspect)
        if (hips < 0.02f) return null // side on: hip width tells nothing
        return progress(dist(la, ra, f.aspect) / hips, 1.3f, 2.6f)
    }

    companion object {
        const val ENTER = 0.7f
        /** The enter line never learns its way below this, so fidgets never count. */
        const val MIN_ENTER = 0.55f
        const val EXIT = 0.3f
        const val PERFECT = 0.95f
        const val SMOOTHING = 0.6f
        const val MIN_HOLD_MS = 150L
        const val MIN_GAP_MS = 250L
        /** Out of view this long and a half-done rep is dropped. */
        const val RESET_GAP_MS = 1_000L
        /** Shoulder-hip-knee angle below which the body is folded, not a push-up plank. */
        const val PLANK_MIN_DEG = 145f
        /** Share of a bone's length that must run vertically for it to count as upright. */
        const val UPRIGHT = 0.5f
        /** How far rest may creep up per frame, and its ceiling. */
        const val REST_DRIFT = 0.002f
        const val MAX_REST = 0.4f
        /** Short reps that teach the enter line: how many, how close in depth, within how long. */
        const val LEARN_REPS = 3
        const val LEARN_SPREAD = 0.15f
        const val LEARN_WINDOW_MS = 10_000L
        private const val NEAR_MARGIN = 0.05f
        /** Confidence gap past which the clearer side is trusted alone. */
        const val SIDE_TRUST_GAP = 0.25f
        /** In a jumping jack read with the feet, the arms' share of the blend. */
        const val LEG_SHARE_ARMS = 0.5f
    }
}
