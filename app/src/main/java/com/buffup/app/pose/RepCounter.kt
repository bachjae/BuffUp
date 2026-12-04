package com.buffup.app.pose

import com.buffup.app.game.Exercise
import com.buffup.app.pose.Joint.*
import com.buffup.app.pose.PoseMath.angle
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
 * A rep is counted when depth rises past [ENTER] and then returns below [EXIT]; the gap between
 * the two thresholds stops jitter near either one from double counting.
 */
class RepCounter(val exercise: Exercise) {
    private var smoothed = 0f
    private var active = false
    private var peak = 0f
    private var enteredAt = 0L
    private var lastRepAt = Long.MIN_VALUE / 2
    /** Longest arm seen so far, as a stable ruler when the arm is foreshortened. */
    private var armRuler = 0f

    fun update(frame: PoseFrame?, nowMs: Long): RepUpdate {
        val raw = frame?.let { depth(it) } ?: return RepUpdate(tracking = false, progress = smoothed)
        smoothed += SMOOTHING * (raw - smoothed)

        var completed = false
        var perfect = false
        if (!active) {
            if (smoothed >= ENTER && nowMs - lastRepAt >= MIN_GAP_MS) {
                active = true
                peak = smoothed
                enteredAt = nowMs
            }
        } else {
            if (smoothed > peak) peak = smoothed
            if (smoothed <= EXIT) {
                active = false
                if (nowMs - enteredAt >= MIN_HOLD_MS) {
                    completed = true
                    perfect = peak >= PERFECT
                    lastRepAt = nowMs
                }
            }
        }
        return RepUpdate(tracking = true, progress = smoothed, repCompleted = completed, perfect = perfect)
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

    /** True when the body is clearly upright: hips well under shoulders, knees well under hips. */
    private fun standing(s: Side, aspect: Float): Boolean {
        val sh = s.shoulder ?: return false
        val hip = s.hip ?: return false
        val knee = s.knee ?: return false
        val torso = dist(sh, hip, aspect)
        return hip.y - sh.y > 0.8f * torso && knee.y - hip.y > 0.5f * torso
    }

    /**
     * Elbow bend, plus how far the shoulder has dropped toward the hands. The second signal
     * keeps working when the camera is in front and the elbow bend is hidden.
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
            val bend = progress(angle(sh, el, wr, f.aspect), 160f, 85f)
            val drop = progress((wr.y - sh.y) / armRuler, 0.9f, 0.4f)
            maxOf(bend, drop)
        }
        return values.averageOrNull()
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
            progress((knee.y - hip.y) / shin, 0.95f, 0.25f)
        }
        return values.averageOrNull()
    }

    /** Angle between torso and thighs: wide when lying back, tight at the top of the sit-up. */
    private fun sitUp(f: PoseFrame): Float? {
        val values = sides(f).mapNotNull { s ->
            val sh = s.shoulder ?: return@mapNotNull null
            val hip = s.hip ?: return@mapNotNull null
            val knee = s.knee ?: return@mapNotNull null
            if (standing(s, f.aspect)) return@mapNotNull null
            progress(angle(sh, hip, knee, f.aspect), 125f, 65f)
        }
        return values.averageOrNull()
    }

    /** How high both arms are raised, from hanging at the sides to overhead. */
    private fun jack(f: PoseFrame): Float? {
        val values = sides(f).mapNotNull { s ->
            val sh = s.shoulder ?: return@mapNotNull null
            val wr = s.wrist ?: return@mapNotNull null
            val hip = s.hip ?: return@mapNotNull null
            if (sh.y > hip.y) return@mapNotNull null
            progress(angle(hip, sh, wr, f.aspect), 30f, 140f)
        }
        // Both arms have to go up, so a wave with one hand does not count.
        return if (values.size == 2) minOf(values[0], values[1]) else null
    }

    private fun List<Float>.averageOrNull(): Float? = if (isEmpty()) null else sum() / size

    companion object {
        const val ENTER = 0.7f
        const val EXIT = 0.3f
        const val PERFECT = 0.95f
        const val SMOOTHING = 0.6f
        const val MIN_HOLD_MS = 150L
        const val MIN_GAP_MS = 250L
        /** Shoulder-hip-knee angle below which the body is folded, not a push-up plank. */
        const val PLANK_MIN_DEG = 145f
        /** Share of a bone's length that must run vertically for it to count as upright. */
        const val UPRIGHT = 0.5f
    }
}
