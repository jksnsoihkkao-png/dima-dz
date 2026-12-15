package com.example.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class VideoQualityOption(
    val id: String,
    val label: String,
    val shortSidePx: Int?,
    val targetBitrateBps: Int?
) {
    ORIGINAL("original", "الأصلية", null, null),
    Q360P("360p", "360p", 360, 950_000),
    Q480P("480p", "480p", 480, 1_750_000),
    Q720P("720p", "720p HD", 720, 3_500_000),
    Q1080P("1080p", "1080p Full HD", 1080, 6_500_000),
    Q2K("2k", "2K", 1440, 12_000_000)
}

data class VideoEnhancementOptions(
    val clarityBoost: Boolean = false,
    val denoiseDeblur: Boolean = false,
    val lightingEnhance: Boolean = false,
    val colorEnhance: Boolean = false,
    val sharpenDetails: Boolean = false,
    val restoreOldVideo: Boolean = false
) {
    fun hasAnyFilter(): Boolean =
        clarityBoost || denoiseDeblur || lightingEnhance || colorEnhance || sharpenDetails || restoreOldVideo

    fun activeLabels(): List<String> = buildList {
        if (clarityBoost) add("وضوح")
        if (denoiseDeblur) add("تقليل التشويش")
        if (lightingEnhance) add("إضاءة")
        if (colorEnhance) add("ألوان")
        if (sharpenDetails) add("حدة")
        if (restoreOldVideo) add("ترميم قديم")
    }
}

data class SourceVideoMetadata(
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bitrateBps: Int,
    val sizeBytes: Long,
    val rotationDegrees: Int
) {
    val shortSide: Int get() = min(width, height)
    val longSide: Int get() = max(width, height)
    val isPortrait: Boolean get() = height >= width
    val supports2K: Boolean get() = VideoEnhancerEngine.supports2KResolution(width, height)
    val aspectRatio: Float
        get() = if (height > 0 && width > 0) width.toFloat() / height.toFloat() else 9f / 16f

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else "غير معروف"
}

data class EnhancedVideoResult(
    val outputUri: Uri,
    val outputFile: File,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val durationMs: Long,
    val qualityOption: VideoQualityOption,
    val appliedOptions: VideoEnhancementOptions
)

sealed interface VideoProcessingState {
    data object Idle : VideoProcessingState
    data class Processing(val progressPercent: Int) : VideoProcessingState
    data class Completed(val result: EnhancedVideoResult) : VideoProcessingState
    data class Error(val message: String) : VideoProcessingState
}

object VideoEnhancerEngine {

    fun supports2KResolution(width: Int, height: Int): Boolean {
        val s = min(width, height)
        val l = max(width, height)
        return s >= 1440 || l >= 2048
    }

    /**
     * Computes exact scaled dimensions preserving aspect ratio and ensuring
     * both width and height are even (required by H.264/AVC hardware encoders).
     */
    fun computeScaledDimensions(srcWidth: Int, srcHeight: Int, targetShortSide: Int): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0 || targetShortSide <= 0) {
            return makeEven(targetShortSide.coerceAtLeast(360)) to makeEven((targetShortSide * 16.0 / 9.0).roundToInt())
        }
        val evenTarget = makeEven(targetShortSide)
        return if (srcWidth <= srcHeight) {
            val scaledHeight = makeEven((evenTarget.toDouble() * srcHeight.toDouble() / srcWidth.toDouble()).roundToInt())
            evenTarget to scaledHeight.coerceAtLeast(2)
        } else {
            val scaledWidth = makeEven((evenTarget.toDouble() * srcWidth.toDouble() / srcHeight.toDouble()).roundToInt())
            scaledWidth.coerceAtLeast(2) to evenTarget
        }
    }

    fun makeEven(value: Int): Int {
        val positive = value.coerceAtLeast(2)
        return if (positive % 2 == 0) positive else positive + 1
    }

    fun computeTargetBitrate(quality: VideoQualityOption, sourceBitrateBps: Int): Int {
        val base = quality.targetBitrateBps ?: when {
            sourceBitrateBps in 500_000..16_000_000 -> sourceBitrateBps
            else -> 4_500_000
        }
        return if (sourceBitrateBps > 0 && quality.shortSidePx != null && quality.shortSidePx >= 1080) {
            max(base, min(sourceBitrateBps, 14_000_000))
        } else {
            base
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "غير محدد"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = bytes.toDouble() / 1024.0
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    suspend fun inspectVideoMetadata(context: Context, uri: Uri): Result<SourceVideoMetadata> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0

                val orientedWidth = if (rotation == 90 || rotation == 270) rawHeight else rawWidth
                val orientedHeight = if (rotation == 90 || rotation == 270) rawWidth else rawHeight

                var displayName = "video.mp4"
                var fileSize = 0L
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                    }
                }
                if (fileSize <= 0L) {
                    runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                            if (afd.length > 0L) fileSize = afd.length
                        }
                    }
                }

                Result.success(
                    SourceVideoMetadata(
                        uri = uri,
                        displayName = displayName,
                        width = orientedWidth.coerceAtLeast(360),
                        height = orientedHeight.coerceAtLeast(640),
                        durationMs = durationMs.coerceAtLeast(0L),
                        bitrateBps = bitrateBps.coerceAtLeast(0),
                        sizeBytes = fileSize.coerceAtLeast(0L),
                        rotationDegrees = rotation
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalStateException("تعذر قراءة بيانات الفيديو المختار", e))
            } finally {
                runCatching { retriever.release() }
            }
        }

    @OptIn(UnstableApi::class)
    fun buildEffectsList(
        meta: SourceVideoMetadata?,
        quality: VideoQualityOption,
        options: VideoEnhancementOptions,
        splitFractionRef: AtomicReference<Float>? = null,
        includeScaling: Boolean = true
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (options.hasAnyFilter()) {
            effects.add(AiVideoEnhanceGlEffect(options = options, splitFractionRef = splitFractionRef))
        }
        val targetShort = quality.shortSidePx
        if (includeScaling && targetShort != null && meta != null) {
            val (outW, outH) = computeScaledDimensions(meta.width, meta.height, targetShort)
            effects.add(
                Presentation.createForWidthAndHeight(
                    outW,
                    outH,
                    Presentation.LAYOUT_SCALE_TO_FIT
                )
            )
        }
        return effects
    }

    @OptIn(UnstableApi::class)
    class SessionController(private val context: Context) {
        private val mainHandler = Handler(Looper.getMainLooper())
        private var activeTransformer: Transformer? = null
        private var progressRunnable: Runnable? = null
        private var cancelled = false

        fun startProcessing(
            sourceUri: Uri,
            sourceMeta: SourceVideoMetadata,
            quality: VideoQualityOption,
            options: VideoEnhancementOptions,
            onProgress: (Int) -> Unit,
            onComplete: (EnhancedVideoResult) -> Unit,
            onError: (String) -> Unit
        ) {
            cancel()
            cancelled = false

            mainHandler.post {
                launchTransformerPass(
                    sourceUri = sourceUri,
                    sourceMeta = sourceMeta,
                    quality = quality,
                    options = options,
                    useCustomBitrate = true,
                    onProgress = onProgress,
                    onComplete = onComplete,
                    onError = onError
                )
            }
        }

        private fun launchTransformerPass(
            sourceUri: Uri,
            sourceMeta: SourceVideoMetadata,
            quality: VideoQualityOption,
            options: VideoEnhancementOptions,
            useCustomBitrate: Boolean,
            onProgress: (Int) -> Unit,
            onComplete: (EnhancedVideoResult) -> Unit,
            onError: (String) -> Unit
        ) {
            if (cancelled) return

            val outputDir = File(context.cacheDir, "enhanced_videos").apply { mkdirs() }
            // Keep cache bounded by cleaning older rendered files
            outputDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(4)
                ?.forEach { runCatching { it.delete() } }

            val outputFile = File(
                outputDir,
                "drama_enhanced_${quality.id}_${UUID.randomUUID().toString().take(8)}.mp4"
            )

            val videoEffects = buildEffectsList(
                meta = sourceMeta,
                quality = quality,
                options = options,
                splitFractionRef = null,
                includeScaling = true
            )

            val encoderBuilder = DefaultEncoderFactory.Builder(context)
                .setEnableFallback(true)

            if (useCustomBitrate) {
                val targetBitrate = computeTargetBitrate(quality, sourceMeta.bitrateBps)
                encoderBuilder.setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(targetBitrate)
                        .build()
                )
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setPortraitEncodingEnabled(true)
                .setEncoderFactory(encoderBuilder.build())
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        if (cancelled) {
                            runCatching { outputFile.delete() }
                            return
                        }
                        val (expectedW, expectedH) = if (quality.shortSidePx != null) {
                            computeScaledDimensions(sourceMeta.width, sourceMeta.height, quality.shortSidePx)
                        } else {
                            sourceMeta.width to sourceMeta.height
                        }
                        val outW = exportResult.width.takeIf { it > 0 } ?: expectedW
                        val outH = exportResult.height.takeIf { it > 0 } ?: expectedH
                        val outSize = if (outputFile.exists()) outputFile.length() else exportResult.fileSizeBytes
                        val outDuration = exportResult.durationMs.takeIf { it > 0 } ?: sourceMeta.durationMs

                        onProgress(100)
                        onComplete(
                            EnhancedVideoResult(
                                outputUri = Uri.fromFile(outputFile),
                                outputFile = outputFile,
                                width = outW,
                                height = outH,
                                sizeBytes = outSize.coerceAtLeast(0L),
                                durationMs = outDuration,
                                qualityOption = quality,
                                appliedOptions = options
                            )
                        )
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        stopProgressPolling()
                        activeTransformer = null
                        runCatching { outputFile.delete() }
                        if (cancelled) return

                        if (useCustomBitrate) {
                            // Automatic clean fallback without forced bitrate setting for strict device encoders
                            launchTransformerPass(
                                sourceUri = sourceUri,
                                sourceMeta = sourceMeta,
                                quality = quality,
                                options = options,
                                useCustomBitrate = false,
                                onProgress = onProgress,
                                onComplete = onComplete,
                                onError = onError
                            )
                        } else {
                            val detail = exportException.localizedMessage ?: "تعذر إتمام معالجة الفيديو"
                            onError("فشلت معالجة الفيديو على الجهاز: $detail")
                        }
                    }
                })
                .build()

            val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
                .setEffects(Effects(emptyList(), videoEffects))
                .build()

            activeTransformer = transformer
            onProgress(1)
            try {
                transformer.start(editedMediaItem, outputFile.absolutePath)
                startProgressPolling(transformer, onProgress)
            } catch (e: Exception) {
                stopProgressPolling()
                activeTransformer = null
                runCatching { outputFile.delete() }
                onError("تعذر تشغيل محرك تحسين الفيديو: ${e.localizedMessage ?: "خطأ غير متوقع"}")
            }
        }

        private fun startProgressPolling(transformer: Transformer, onProgress: (Int) -> Unit) {
            stopProgressPolling()
            val holder = ProgressHolder()
            val runnable = object : Runnable {
                override fun run() {
                    if (cancelled || activeTransformer !== transformer) return
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress.coerceIn(1, 99))
                    }
                    mainHandler.postDelayed(this, 220L)
                }
            }
            progressRunnable = runnable
            mainHandler.postDelayed(runnable, 220L)
        }

        private fun stopProgressPolling() {
            progressRunnable?.let { mainHandler.removeCallbacks(it) }
            progressRunnable = null
        }

        fun cancel() {
            cancelled = true
            mainHandler.post {
                stopProgressPolling()
                runCatching { activeTransformer?.cancel() }
                activeTransformer = null
            }
        }
    }
}

@OptIn(UnstableApi::class)
class AiVideoEnhanceGlEffect(
    private val options: VideoEnhancementOptions,
    private val splitFractionRef: AtomicReference<Float>? = null
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AiVideoEnhanceShaderProgram(
            options = options,
            useHdr = useHdr,
            splitFractionRef = splitFractionRef
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return !options.hasAnyFilter()
    }
}

@OptIn(UnstableApi::class)
private class AiVideoEnhanceShaderProgram(
    private val options: VideoEnhancementOptions,
    useHdr: Boolean,
    private val splitFractionRef: AtomicReference<Float>?
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram
    private var frameWidth: Int = 1
    private var frameHeight: Int = 1

    private val clarityStrength: Float = when {
        options.clarityBoost && options.restoreOldVideo -> 0.72f
        options.clarityBoost -> 0.55f
        options.restoreOldVideo -> 0.45f
        else -> 0.0f
    }
    private val denoiseStrength: Float = when {
        options.denoiseDeblur && options.restoreOldVideo -> 0.85f
        options.denoiseDeblur -> 0.65f
        options.restoreOldVideo -> 0.60f
        else -> 0.0f
    }
    private val lightingStrength: Float = when {
        options.lightingEnhance && options.restoreOldVideo -> 0.72f
        options.lightingEnhance -> 0.58f
        options.restoreOldVideo -> 0.42f
        else -> 0.0f
    }
    private val colorStrength: Float = when {
        options.colorEnhance && options.restoreOldVideo -> 0.68f
        options.colorEnhance -> 0.55f
        options.restoreOldVideo -> 0.40f
        else -> 0.0f
    }
    private val sharpenStrength: Float = when {
        options.sharpenDetails && options.restoreOldVideo -> 0.72f
        options.sharpenDetails -> 0.58f
        options.clarityBoost -> 0.25f
        options.restoreOldVideo -> 0.48f
        else -> 0.0f
    }
    private val restoreStrength: Float = if (options.restoreOldVideo) 1.0f else 0.0f

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            glProgram.setFloatsUniform("uTransformationMatrix", identity)
            glProgram.setFloatsUniform("uTexTransformationMatrix", identity)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth.coerceAtLeast(1)
        frameHeight = inputHeight.coerceAtLeast(1)
        return Size(frameWidth, frameHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatsUniform(
                "uTexelStep",
                floatArrayOf(1.0f / frameWidth.toFloat(), 1.0f / frameHeight.toFloat())
            )
            glProgram.setFloatUniform("uClarity", clarityStrength)
            glProgram.setFloatUniform("uDenoise", denoiseStrength)
            glProgram.setFloatUniform("uLighting", lightingStrength)
            glProgram.setFloatUniform("uColor", colorStrength)
            glProgram.setFloatUniform("uSharpen", sharpenStrength)
            glProgram.setFloatUniform("uRestore", restoreStrength)
            glProgram.setFloatUniform("uSplitX", splitFractionRef?.get() ?: -1.0f)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            uniform mat4 uTransformationMatrix;
            uniform mat4 uTexTransformationMatrix;
            varying vec2 vTexSamplingCoord;
            varying vec2 vScreenCoord;
            void main() {
                gl_Position = uTransformationMatrix * aFramePosition;
                vec4 texturePosition = vec4(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
                vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
                vScreenCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelStep;
            uniform float uClarity;
            uniform float uDenoise;
            uniform float uLighting;
            uniform float uColor;
            uniform float uSharpen;
            uniform float uRestore;
            uniform float uSplitX;
            varying vec2 vTexSamplingCoord;
            varying vec2 vScreenCoord;

            float luminance(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            void main() {
                vec4 rawSample = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 orig = rawSample.rgb;

                // Split-screen wipe: left side remains untouched original video
                if (uSplitX >= 0.0) {
                    if (abs(vScreenCoord.x - uSplitX) < 0.004) {
                        gl_FragColor = vec4(0.75, 0.52, 0.99, rawSample.a);
                        return;
                    }
                    if (vScreenCoord.x < uSplitX) {
                        gl_FragColor = rawSample;
                        return;
                    }
                }

                vec2 dx = vec2(uTexelStep.x, 0.0);
                vec2 dy = vec2(0.0, uTexelStep.y);

                vec3 nN = texture2D(uTexSampler, clamp(vTexSamplingCoord - dy, 0.0, 1.0)).rgb;
                vec3 nS = texture2D(uTexSampler, clamp(vTexSamplingCoord + dy, 0.0, 1.0)).rgb;
                vec3 nW = texture2D(uTexSampler, clamp(vTexSamplingCoord - dx, 0.0, 1.0)).rgb;
                vec3 nE = texture2D(uTexSampler, clamp(vTexSamplingCoord + dx, 0.0, 1.0)).rgb;

                vec3 color = orig;

                // 1. Edge-preserving spatial denoise & compression artifact smoothing
                if (uDenoise > 0.0) {
                    vec3 dNW = texture2D(uTexSampler, clamp(vTexSamplingCoord - dx - dy, 0.0, 1.0)).rgb;
                    vec3 dNE = texture2D(uTexSampler, clamp(vTexSamplingCoord + dx - dy, 0.0, 1.0)).rgb;
                    vec3 dSW = texture2D(uTexSampler, clamp(vTexSamplingCoord - dx + dy, 0.0, 1.0)).rgb;
                    vec3 dSE = texture2D(uTexSampler, clamp(vTexSamplingCoord + dx + dy, 0.0, 1.0)).rgb;

                    float edgeSharpness = mix(36.0, 18.0, clamp(uDenoise, 0.0, 1.0));
                    vec3 diffN = nN - orig;
                    vec3 diffS = nS - orig;
                    vec3 diffW = nW - orig;
                    vec3 diffE = nE - orig;
                    vec3 diffNW = dNW - orig;
                    vec3 diffNE = dNE - orig;
                    vec3 diffSW = dSW - orig;
                    vec3 diffSE = dSE - orig;

                    float wC = 1.0;
                    float wN = exp(-dot(diffN, diffN) * edgeSharpness);
                    float wS = exp(-dot(diffS, diffS) * edgeSharpness);
                    float wW = exp(-dot(diffW, diffW) * edgeSharpness);
                    float wE = exp(-dot(diffE, diffE) * edgeSharpness);
                    float wNW = 0.65 * exp(-dot(diffNW, diffNW) * edgeSharpness);
                    float wNE = 0.65 * exp(-dot(diffNE, diffNE) * edgeSharpness);
                    float wSW = 0.65 * exp(-dot(diffSW, diffSW) * edgeSharpness);
                    float wSE = 0.65 * exp(-dot(diffSE, diffSE) * edgeSharpness);

                    float wSum = wC + wN + wS + wW + wE + wNW + wNE + wSW + wSE;
                    vec3 denoised = (orig * wC + nN * wN + nS * wS + nW * wW + nE * wE +
                                     dNW * wNW + dNE * wNE + dSW * wSW + dSE * wSE) / wSum;
                    color = mix(color, denoised, clamp(uDenoise * 0.9, 0.0, 0.92));
                }

                // 2. Old video restoration: black-point de-fade + subtle de-haze
                if (uRestore > 0.0) {
                    vec3 defaded = clamp((color - vec3(0.022)) / 0.956, 0.0, 1.0);
                    color = mix(color, defaded, 0.78 * uRestore);
                }

                // 3. Adaptive lighting enhancement (shadow lift with highlight preservation)
                if (uLighting > 0.0) {
                    float luma = max(luminance(color), 0.0001);
                    float shadowMask = pow(1.0 - clamp(luma, 0.0, 1.0), 1.6);
                    float lifted = clamp(luma + shadowMask * (0.14 * uLighting), 0.0, 1.0);
                    vec3 litColor = clamp(color * (lifted / luma), 0.0, 1.0);
                    // Gentle highlight roll-off to keep bright details crisp
                    litColor = mix(litColor, pow(litColor, vec3(0.94)), 0.35 * uLighting);
                    color = mix(color, litColor, 0.85);
                }

                // 4. Clarity boost: midtone S-curve + local micro-contrast
                if (uClarity > 0.0) {
                    vec3 sCurve = color * color * (3.0 - 2.0 * color);
                    color = mix(color, sCurve, 0.24 * uClarity);

                    vec3 localAvg = (nN + nS + nW + nE) * 0.25;
                    vec3 microDetail = clamp(color - localAvg, -0.14, 0.14);
                    color = clamp(color + microDetail * (0.45 * uClarity), 0.0, 1.0);
                }

                // 5. Adaptive detail sharpening (halo-safe unsharp mask)
                if (uSharpen > 0.0) {
                    vec3 blurCross = (nN + nS + nW + nE) * 0.25;
                    vec3 highPass = color - blurCross;
                    // Suppress sharpening on micro-noise below threshold
                    float edgeEnergy = length(highPass);
                    float mask = smoothstep(0.012, 0.09, edgeEnergy);
                    vec3 clampedHighPass = clamp(highPass, -0.20, 0.20);
                    color = clamp(color + clampedHighPass * (1.35 * uSharpen * mask), 0.0, 1.0);
                }

                // 6. Smart color vibrance & cinema richness
                if (uColor > 0.0) {
                    float maxC = max(color.r, max(color.g, color.b));
                    float minC = min(color.r, min(color.g, color.b));
                    float sat = maxC - minC;
                    float luma = luminance(color);
                    vec3 gray = vec3(luma);
                    // Boost muted colors stronger than already saturated tones
                    float vibranceAmt = 1.0 + (0.42 * uColor) * (1.0 - clamp(sat * 1.15, 0.0, 0.85));
                    color = clamp(mix(gray, color, vibranceAmt), 0.0, 1.0);
                }

                gl_FragColor = vec4(clamp(color, 0.0, 1.0), rawSample.a);
            }
        """
    }
}
