package com.buffup.app.pose

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.sqrt

enum class Joint {
    NOSE,
    L_SHOULDER, R_SHOULDER, L_ELBOW, R_ELBOW, L_WRIST, R_WRIST,
    L_HIP, R_HIP, L_KNEE, R_KNEE, L_ANKLE, R_ANKLE,
}

/**
 * A landmark in image space: x and y are 0..1 of the upright frame, y grows downward. [z] is
 * depth toward the camera on the same scale as x, when the detector gives one.
 */
data class Pt(val x: Float, val y: Float, val conf: Float = 1f, val z: Float? = null)

/** One detected body. [aspect] is frame width / height, used to keep angles true. */
class PoseFrame(val pts: Map<Joint, Pt>, val aspect: Float = 0.75f) {
    fun get(j: Joint, minConf: Float = MIN_CONF): Pt? = pts[j]?.takeIf { it.conf >= minConf }

    companion object {
        const val MIN_CONF = 0.5f
        val BONES = listOf(
            Joint.L_SHOULDER to Joint.R_SHOULDER, Joint.L_HIP to Joint.R_HIP,
            Joint.L_SHOULDER to Joint.L_ELBOW, Joint.L_ELBOW to Joint.L_WRIST,
            Joint.R_SHOULDER to Joint.R_ELBOW, Joint.R_ELBOW to Joint.R_WRIST,
            Joint.L_SHOULDER to Joint.L_HIP, Joint.R_SHOULDER to Joint.R_HIP,
            Joint.L_HIP to Joint.L_KNEE, Joint.L_KNEE to Joint.L_ANKLE,
            Joint.R_HIP to Joint.R_KNEE, Joint.R_KNEE to Joint.R_ANKLE,
        )
    }
}

internal object PoseMath {
    /** Distance in units of frame height, so it is comparable across axes. */
    fun dist(a: Pt, b: Pt, aspect: Float): Float = hypot((a.x - b.x) * aspect, a.y - b.y)

    /** Interior angle at [b] in degrees, 0..180. */
    fun angle(a: Pt, b: Pt, c: Pt, aspect: Float): Float {
        val v1x = (a.x - b.x) * aspect
        val v1y = a.y - b.y
        val v2x = (c.x - b.x) * aspect
        val v2y = c.y - b.y
        val n = hypot(v1x, v1y) * hypot(v2x, v2y)
        if (n < 1e-6f) return 180f
        val cos = ((v1x * v2x + v1y * v2y) / n).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos).toDouble()).toFloat()
    }

    /**
     * Interior angle at [b] in degrees using depth too, so a bend pointed at the camera still
     * reads as a bend. Falls back to the flat angle when any point lacks depth.
     */
    fun angle3(a: Pt, b: Pt, c: Pt, aspect: Float): Float {
        val az = a.z ?: return angle(a, b, c, aspect)
        val bz = b.z ?: return angle(a, b, c, aspect)
        val cz = c.z ?: return angle(a, b, c, aspect)
        val v1x = (a.x - b.x) * aspect; val v1y = a.y - b.y; val v1z = (az - bz) * aspect
        val v2x = (c.x - b.x) * aspect; val v2y = c.y - b.y; val v2z = (cz - bz) * aspect
        val n = sqrt(v1x * v1x + v1y * v1y + v1z * v1z) * sqrt(v2x * v2x + v2y * v2y + v2z * v2z)
        if (n < 1e-6f) return 180f
        val cos = ((v1x * v2x + v1y * v2y + v1z * v2z) / n).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(cos).toDouble()).toFloat()
    }

    /** Maps [value] to 0..1 as it moves from [rest] to [full], whichever way that runs. */
    fun progress(value: Float, rest: Float, full: Float): Float =
        if (abs(full - rest) < 1e-6f) 0f else ((value - rest) / (full - rest)).coerceIn(0f, 1f)
}
