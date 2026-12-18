package kr.aialbum.app.ai

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.tasks.await
import kr.aialbum.app.data.BitmapOps
import kr.aialbum.app.domain.Analysis
import kr.aialbum.app.domain.ImageSignals
import kr.aialbum.app.domain.PhotoRef
import kr.aialbum.app.domain.SceneLabels
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException

/**
 * Face detection and image labeling run on device through Play services ML Kit.
 * The model may download once; bitmaps are never uploaded. If a model cannot be opened,
 * heuristics still score the photo.
 */
class OnDeviceAnalyzer {
    private val faceBroken = AtomicBoolean(false)
    private val labelBroken = AtomicBoolean(false)
    private var faceDetector: FaceDetector? = null
    private var labeler: ImageLabeler? = null
    private var faceInit = false
    private var labelInit = false

    val faceAvailable: Boolean get() = !faceBroken.get()
    val labelAvailable: Boolean get() = !labelBroken.get()

    /** Asks Play services to fetch the on-device models. Safe to call when offline. */
    suspend fun prepare(context: Context) {
        val face = detector()
        val labels = labeler()
        if (face == null && labels == null) return
        try {
            val request = ModuleInstallRequest.Builder().apply {
                if (face != null) addApi(face)
                if (labels != null) addApi(labels)
            }.build()
            ModuleInstall.getClient(context).installModules(request).await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // A missing model is retried per photo. A hard failure is recorded there.
        }
    }

    suspend fun analyze(photo: PhotoRef, bitmap: Bitmap): Analysis {
        val gray = BitmapOps.toGray(bitmap, 160)
        val sharpness = ImageSignals.laplacianVariance(gray)
        val hash = ImageSignals.averageHash(gray)
        val luminance = BitmapOps.meanLuminance(gray)
        val (whiteRatio, colorfulness) = BitmapOps.paperStats(bitmap)
        var screenshot = ImageSignals.isScreenshotName(photo.displayName, photo.bucket, photo.relativePath)
        var document = ImageSignals.looksLikePaper(whiteRatio, colorfulness)
        val labels = mutableListOf<String>()
        var faceCount = 0
        var smile = -1f
        var eyesClosed = false

        val image = InputImage.fromBitmap(bitmap, 0)
        val faces = detectFaces(image)
        if (faces != null) {
            faceCount = faces.size
            var anyClosed = false
            var anyOpen = false
            for (face in faces) {
                val left = face.leftEyeOpenProbability
                val right = face.rightEyeOpenProbability
                if (left != null && right != null && left >= 0f && right >= 0f) {
                    if (left < 0.28f && right < 0.28f) anyClosed = true
                    if (left > 0.55f && right > 0.55f) anyOpen = true
                }
                val smiling = face.smilingProbability
                if (smiling != null && smiling >= 0f && smiling > smile) smile = smiling
            }
            eyesClosed = faceCount > 0 && anyClosed && !anyOpen
        }
        if (!screenshot) {
            val found = readLabels(image)
            if (found != null) {
                for (label in found) {
                    when (ImageSignals.labelExclusion(label.text, label.confidence, whiteRatio)) {
                        "screenshot" -> screenshot = true
                        "document" -> document = true
                    }
                    if (label.confidence >= 0.60f && SceneLabels.isKnown(label.text)) {
                        labels += label.text
                    }
                }
            }
        }
        if (screenshot) document = false
        return Analysis(
            photo = photo,
            sharpness = sharpness,
            luminance = luminance,
            hash = hash,
            faceCount = faceCount,
            smile = smile,
            eyesClosed = eyesClosed,
            labels = labels.distinct(),
            screenshot = screenshot,
            document = document,
            blurry = ImageSignals.isBlurry(sharpness),
            dark = luminance < 82.0,
        )
    }

    fun close() {
        faceDetector?.close()
        labeler?.close()
        faceDetector = null
        labeler = null
    }

    private suspend fun detectFaces(image: InputImage) = try {
        detector()?.process(image)?.await()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        if (!isModelDownloading(error)) faceBroken.set(true)
        null
    }

    private suspend fun readLabels(image: InputImage) = try {
        labeler()?.process(image)?.await()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        if (!isModelDownloading(error)) labelBroken.set(true)
        null
    }

    private fun detector(): FaceDetector? {
        if (faceBroken.get()) return null
        if (!faceInit) {
            faceInit = true
            faceDetector = try {
                val options = FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                    .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                    .setMinFaceSize(0.12f)
                    .build()
                FaceDetection.getClient(options)
            } catch (_: Throwable) {
                faceBroken.set(true)
                null
            }
        }
        return faceDetector
    }

    private fun labeler(): ImageLabeler? {
        if (labelBroken.get()) return null
        if (!labelInit) {
            labelInit = true
            labeler = try {
                val options = ImageLabelerOptions.Builder()
                    .setConfidenceThreshold(0.55f)
                    .build()
                ImageLabeling.getClient(options)
            } catch (_: Throwable) {
                labelBroken.set(true)
                null
            }
        }
        return labeler
    }

    private fun isModelDownloading(error: Throwable): Boolean {
        val ml = error as? MlKitException ?: error.cause as? MlKitException
        return ml?.errorCode == MlKitException.UNAVAILABLE
    }
}
