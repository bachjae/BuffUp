package com.buffup.app.pose

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions

/** Runs ML Kit pose detection on camera frames and reports each result as a [PoseFrame]. */
class PoseAnalyzer(private val onPose: (PoseFrame?) -> Unit) : ImageAnalysis.Analyzer {
    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
    )

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        if (media == null) {
            proxy.close()
            return
        }
        val rotation = proxy.imageInfo.rotationDegrees
        val upright = rotation % 180 == 0
        val w = (if (upright) proxy.width else proxy.height).toFloat()
        val h = (if (upright) proxy.height else proxy.width).toFloat()
        detector.process(InputImage.fromMediaImage(media, rotation))
            .addOnSuccessListener { pose ->
                val pts = HashMap<Joint, Pt>()
                for ((joint, type) in LANDMARKS) {
                    val lm = pose.getPoseLandmark(type) ?: continue
                    pts[joint] = Pt(lm.position.x / w, lm.position.y / h, lm.inFrameLikelihood, lm.position3D.z / w)
                }
                onPose(if (pts.isEmpty()) null else PoseFrame(pts, w / h))
            }
            .addOnFailureListener { onPose(null) }
            .addOnCompleteListener { proxy.close() }
    }

    fun close() = detector.close()

    private companion object {
        val LANDMARKS = mapOf(
            Joint.NOSE to PoseLandmark.NOSE,
            Joint.L_SHOULDER to PoseLandmark.LEFT_SHOULDER,
            Joint.R_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
            Joint.L_ELBOW to PoseLandmark.LEFT_ELBOW,
            Joint.R_ELBOW to PoseLandmark.RIGHT_ELBOW,
            Joint.L_WRIST to PoseLandmark.LEFT_WRIST,
            Joint.R_WRIST to PoseLandmark.RIGHT_WRIST,
            Joint.L_HIP to PoseLandmark.LEFT_HIP,
            Joint.R_HIP to PoseLandmark.RIGHT_HIP,
            Joint.L_KNEE to PoseLandmark.LEFT_KNEE,
            Joint.R_KNEE to PoseLandmark.RIGHT_KNEE,
            Joint.L_ANKLE to PoseLandmark.LEFT_ANKLE,
            Joint.R_ANKLE to PoseLandmark.RIGHT_ANKLE,
        )
    }
}
