package com.buffup.app.pose

import com.buffup.app.game.Exercise

/** What the detector concluded from one camera frame. */
data class DetectorUpdate(
    /** The move the hero is doing, as best the camera can tell. */
    val exercise: Exercise,
    val tracking: Boolean,
    /** Depth of the current move's rep, 0..1, for the depth meter. */
    val progress: Float,
    /** Reps to credit for this frame, oldest first: usually none or one. */
    val reps: List<Boolean> = emptyList(),
    /** True on the frame the detected move changed. */
    val switched: Boolean = false,
)

/**
 * Works out which of the four moves the hero is doing, so nobody has to pick one by hand.
 *
 * The approach follows ML Kit's pose classification sample (PoseClassifierProcessor): run a
 * repetition counter per exercise class side by side and let completed reps decide, rather
 * than trusting one frame's guess. Each counter only reads poses that fit its posture (a plank,
 * a sit-up fold, an upright squat, arms swinging overhead), so a move rarely fires another's.
 *
 * The first rep of any move picks it, even over a suggested move ([hint]). After that, changing move takes [SWITCH_REPS] reps of the
 * new one within [SWITCH_WINDOW_MS] with no rep of the current one in between, and those reps
 * are credited when the switch happens. A move picked by hand stays put until [unpin].
 */
class ExerciseDetector(start: Exercise? = null, enter: Map<Exercise, Float> = emptyMap()) {
    private val counters = Exercise.entries.associateWith { RepCounter(it, enter[it] ?: RepCounter.ENTER) }

    /** Each move's enter line as learned so far, to store for next time. */
    fun learned(): Map<Exercise, Float> = counters.mapValues { it.value.enter }

    /** The detected move, or null before the first rep. */
    var current: Exercise? = start
        private set
    /** True when the hero picked the move by hand; detection then stays out of the way. */
    var pinned: Boolean = false
        private set

    /** True once a rep of [current] has been seen, so it is more than a suggestion. */
    private var confirmed = false
    private val pending = mutableMapOf<Exercise, MutableList<Pair<Long, Boolean>>>()

    fun update(frame: PoseFrame?, nowMs: Long): DetectorUpdate {
        // Only the move being done may learn a shorter range. Before the first rep, or while the
        // move is only suggested, any move may, so a short first rep can still pick it.
        val learner = current.takeIf { confirmed || pinned }
        val updates = counters.mapValues { (ex, c) -> c.update(frame, nowMs, learn = learner == null || ex == learner) }
        val tracking = updates.values.any { it.tracking }
        var switched = false
        val reps = mutableListOf<Boolean>()

        for ((ex, u) in updates) {
            if (!u.repCompleted) continue
            val now = current
            when {
                ex == now -> { reps += u.perfect; confirmed = true; pending.clear() }
                now == null || (!confirmed && !pinned) -> {
                    current = ex; confirmed = true; switched = true; reps += u.perfect; pending.clear()
                }
                pinned -> Unit
                else -> {
                    val list = pending.getOrPut(ex) { mutableListOf() }
                    list.removeAll { nowMs - it.first > SWITCH_WINDOW_MS }
                    list += nowMs to u.perfect
                    if (list.size >= SWITCH_REPS) {
                        current = ex
                        switched = true
                        reps += list.map { it.second }
                        pending.clear()
                    }
                }
            }
        }

        val shown = current ?: updates.maxBy { it.value.progress }.key
        return DetectorUpdate(
            exercise = shown,
            tracking = tracking,
            progress = updates.getValue(shown).progress,
            reps = reps,
            switched = switched,
        )
    }

    /** The hero picked [ex] by hand: count only that move until they hand control back. */
    fun pin(ex: Exercise) {
        current = ex
        pinned = true
        confirmed = true
        pending.clear()
    }

    fun unpin() {
        pinned = false
        pending.clear()
    }

    /** Suggests a move without pinning it, for example the new monster's weakness. */
    fun hint(ex: Exercise) {
        if (pinned) return
        current = ex
        confirmed = false
        pending.clear()
    }

    companion object {
        const val SWITCH_REPS = 2
        const val SWITCH_WINDOW_MS = 6_000L
    }
}
