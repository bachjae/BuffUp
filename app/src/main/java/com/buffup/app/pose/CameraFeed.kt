package com.buffup.app.pose

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

/**
 * Live camera preview that also feeds every frame through pose detection. [onError] runs when no
 * camera could be opened (another app holds it, or the device has none), so the screen can say so
 * instead of showing black.
 */
@Composable
fun CameraFeed(front: Boolean, onPose: (PoseFrame?) -> Unit, modifier: Modifier = Modifier, onError: () -> Unit = {}) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val currentOnPose by rememberUpdatedState(onPose)
    val currentOnError by rememberUpdatedState(onError)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // TextureView composes correctly under the HUD on every device.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(front, owner) {
        val executor = Executors.newSingleThreadExecutor()
        val analyzer = PoseAnalyzer { currentOnPose(it) }
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener({
            if (disposed) return@addListener
            val p = runCatching { future.get() }.getOrNull() ?: return@addListener currentOnError()
            provider = p
            // Same 4:3 crop for both streams so the skeleton lines up with the picture.
            val ratio = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            val preview = Preview.Builder().setResolutionSelector(ratio.build()).build()
                .also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    ratio.setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                    ).build()
                )
                .build()
                .also { it.setAnalyzer(executor, analyzer) }
            val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val other = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            val selector = if (runCatching { p.hasCamera(wanted) }.getOrDefault(false)) wanted else other
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(owner, selector, preview, analysis)
            }.onFailure { currentOnError() }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            provider?.unbindAll()
            analyzer.close()
            executor.shutdown()
        }
    }
    AndroidView({ previewView }, modifier)
}

/** Draws the detected body over a centre-cropped preview as chunky pixel bones. */
@Composable
fun SkeletonOverlay(frame: PoseFrame?, mirrored: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val f = frame ?: return@Canvas
        val viewAspect = size.width / size.height
        val imgW = if (viewAspect > f.aspect) size.width else size.height * f.aspect
        val imgH = if (viewAspect > f.aspect) size.width / f.aspect else size.height
        val ox = (size.width - imgW) / 2
        val oy = (size.height - imgH) / 2
        fun at(p: Pt) = Offset(ox + (if (mirrored) 1 - p.x else p.x) * imgW, oy + p.y * imgH)
        val joint = 10.dp.toPx()
        for ((a, b) in PoseFrame.BONES) {
            val pa = f.get(a) ?: continue
            val pb = f.get(b) ?: continue
            drawLine(Color.Black.copy(alpha = 0.6f), at(pa), at(pb), strokeWidth = 8.dp.toPx())
            drawLine(color, at(pa), at(pb), strokeWidth = 4.dp.toPx())
        }
        for (j in Joint.entries) {
            val p = f.get(j) ?: continue
            val c = at(p)
            drawRect(Color.Black, Offset(c.x - joint / 2 - 2, c.y - joint / 2 - 2), GeoSize(joint + 4, joint + 4))
            drawRect(Color.White, Offset(c.x - joint / 2, c.y - joint / 2), GeoSize(joint, joint))
        }
    }
}
