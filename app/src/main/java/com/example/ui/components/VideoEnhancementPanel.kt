package com.example.ui.components

import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOff
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Details
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.media.AiVideoEnhanceGlEffect
import com.example.media.EnhancedVideoResult
import com.example.media.SourceVideoMetadata
import com.example.media.VideoEnhancementOptions
import com.example.media.VideoEnhancerEngine
import com.example.media.VideoProcessingState
import com.example.media.VideoQualityOption
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricLilac
import com.example.ui.theme.FreeEmerald
import com.example.ui.theme.HeartCrimson
import com.example.ui.theme.LuminousViolet
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.PureWhite
import com.example.ui.theme.YuanGold
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay

private enum class PreviewMode(val label: String) {
    ORIGINAL("الأصلي"),
    ENHANCED("المحسّن"),
    COMPARE("مقارنة قبل / بعد")
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoEnhancementPanel(
    sourceUri: Uri,
    sourceMeta: SourceVideoMetadata?,
    isInspecting: Boolean,
    selectedQuality: VideoQualityOption,
    onSelectQuality: (VideoQualityOption) -> Unit,
    enhancementOptions: VideoEnhancementOptions,
    onUpdateEnhancements: (VideoEnhancementOptions) -> Unit,
    processingState: VideoProcessingState,
    enhancedResult: EnhancedVideoResult?,
    isEnhancedOutdated: Boolean,
    useEnhancedForPublish: Boolean,
    onSelectPublishVersion: (Boolean) -> Unit,
    onStartProcessing: () -> Unit,
    onCancelProcessing: () -> Unit
) {
    val context = LocalContext.current
    var previewMode by remember(sourceUri) { mutableStateOf(PreviewMode.ORIGINAL) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val splitFractionRef = remember { AtomicReference(0.5f) }
    var isPlaying by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurMs by remember { mutableLongStateOf(1L) }

    // Switch preview automatically to ENHANCED when processing completes
    LaunchedEffect(processingState) {
        if (processingState is VideoProcessingState.Completed) {
            previewMode = PreviewMode.ENHANCED
        }
    }

    // Create dedicated preview ExoPlayer
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val d = exoPlayer.duration
                    if (d > 0L) totalDurMs = d
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Pause preview playback while hardware Transformer is transcoding to prevent codec contention
    LaunchedEffect(processingState) {
        if (processingState is VideoProcessingState.Processing && exoPlayer.isPlaying) {
            exoPlayer.pause()
        }
    }

    // Sync mute state
    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    // Keep splitFraction atomic ref synced for GLSL shader
    LaunchedEffect(splitFraction) {
        splitFractionRef.set(splitFraction.coerceIn(0.05f, 0.95f))
    }

    // Apply real MediaItem + OpenGL VideoEffects according to selected PreviewMode
    LaunchedEffect(
        sourceUri,
        previewMode,
        enhancementOptions,
        enhancedResult,
        isEnhancedOutdated
    ) {
        val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val shouldPlay = exoPlayer.playWhenReady

        val targetUri: Uri
        val effects = when (previewMode) {
            PreviewMode.ORIGINAL -> {
                targetUri = sourceUri
                emptyList()
            }
            PreviewMode.ENHANCED -> {
                if (enhancedResult != null && !isEnhancedOutdated) {
                    targetUri = enhancedResult.outputUri
                    emptyList()
                } else {
                    targetUri = sourceUri
                    VideoEnhancerEngine.buildEffectsList(
                        meta = sourceMeta,
                        quality = VideoQualityOption.ORIGINAL,
                        options = enhancementOptions,
                        splitFractionRef = null,
                        includeScaling = false
                    )
                }
            }
            PreviewMode.COMPARE -> {
                targetUri = sourceUri
                if (enhancementOptions.hasAnyFilter()) {
                    listOf(AiVideoEnhanceGlEffect(enhancementOptions, splitFractionRef))
                } else {
                    emptyList()
                }
            }
        }

        exoPlayer.stop()
        exoPlayer.setVideoEffects(effects)
        exoPlayer.setMediaItem(MediaItem.fromUri(targetUri))
        exoPlayer.prepare()
        if (resumePos > 0L) {
            exoPlayer.seekTo(resumePos)
        }
        exoPlayer.playWhenReady = shouldPlay
    }

    // Poll playback position for scrubber
    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val d = exoPlayer.duration
            if (d > 0L) totalDurMs = d
            delay(if (isPlaying) 200L else 600L)
        }
    }

    val needsProcessing = selectedQuality != VideoQualityOption.ORIGINAL || enhancementOptions.hasAnyFilter()
    val hasFreshEnhanced = enhancedResult != null && !isEnhancedOutdated
    val isProcessing = processingState is VideoProcessingState.Processing

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_enhancement_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(DeepVioletContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = "تحسين جودة الفيديو",
                            tint = ElectricLilac,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "تحسين جودة الفيديو",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "معالجة حقيقية اختيارية • لا يُعدّل الفيديو الأصلي دون موافقتك",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedLavender
                        )
                    }
                }
            }

            // Source Video Info
            if (isInspecting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBlack.copy(alpha = 0.6f))
                        .padding(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = ElectricLilac,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "جاري فحص أبعاد وجودة الفيديو الأصلي...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavender
                    )
                }
            } else if (sourceMeta != null) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sourceMeta.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = if (sourceMeta.supports2K) FreeEmerald.copy(alpha = 0.16f) else DeepVioletContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (sourceMeta.supports2K) "يدعم 2K ✓" else "أصل: ${sourceMeta.shortSide}p",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sourceMeta.supports2K) FreeEmerald else ElectricLilac,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "الأبعاد: ${sourceMeta.resolutionLabel} (${if (sourceMeta.isPortrait) "عمودي" else "أفقي"}) • المدة: ${VideoEnhancerEngine.formatDuration(sourceMeta.durationMs)} • الحجم: ${VideoEnhancerEngine.formatFileSize(sourceMeta.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedLavender
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianCardBorder)

            // 1. Quality Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.HighQuality, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(18.dp))
                    Text(
                        text = "1. خيارات الجودة النهائية",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricLilac,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoQualityOption.entries.forEach { quality ->
                        val enabled = when (quality) {
                            VideoQualityOption.Q2K -> sourceMeta?.supports2K == true
                            else -> true
                        }
                        val selected = selectedQuality == quality
                        FilterChip(
                            selected = selected,
                            enabled = enabled && !isProcessing,
                            onClick = { onSelectQuality(quality) },
                            label = {
                                Text(
                                    text = if (quality == VideoQualityOption.Q2K && !enabled) "2K (غير مدعوم)" else quality.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousViolet,
                                selectedLabelColor = PureWhite,
                                disabledContainerColor = ObsidianBlack.copy(alpha = 0.4f),
                                disabledLabelColor = MutedLavender.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.testTag("quality_chip_${quality.id}")
                        )
                    }
                }

                if (sourceMeta != null && selectedQuality.shortSidePx != null) {
                    val (targetW, targetH) = VideoEnhancerEngine.computeScaledDimensions(
                        sourceMeta.width,
                        sourceMeta.height,
                        selectedQuality.shortSidePx
                    )
                    Text(
                        text = "الأبعاد المستهدفة: ${targetW}×${targetH} (نفس الأبعاد النسبية الأصلية بدون قص أو تشويه)",
                        style = MaterialTheme.typography.labelSmall,
                        color = FreeEmerald
                    )
                } else if (sourceMeta != null && !sourceMeta.supports2K) {
                    Text(
                        text = "ملاحظة: خيار 2K يتفعل تلقائياً فقط عندما يدعم الفيديو الأصلي دقة 2K فأعلى.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedLavender.copy(alpha = 0.85f)
                    )
                }
            }

            HorizontalDivider(color = ObsidianCardBorder)

            // 2. AI Video Enhancement Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = YuanGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "2. تحسين الفيديو بالذكاء الاصطناعي",
                            style = MaterialTheme.typography.titleSmall,
                            color = YuanGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            enabled = !isProcessing,
                            onClick = {
                                onUpdateEnhancements(
                                    VideoEnhancementOptions(
                                        clarityBoost = true,
                                        denoiseDeblur = true,
                                        lightingEnhance = true,
                                        colorEnhance = true,
                                        sharpenDetails = true,
                                        restoreOldVideo = false
                                    )
                                )
                            }
                        ) {
                            Text("الكل", style = MaterialTheme.typography.labelSmall, color = ElectricLilac)
                        }
                        if (enhancementOptions.hasAnyFilter()) {
                            TextButton(
                                enabled = !isProcessing,
                                onClick = { onUpdateEnhancements(VideoEnhancementOptions()) }
                            ) {
                                Text("إيقاف", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                            }
                        }
                    }
                }

                EnhancementToggleRow(
                    icon = Icons.Filled.HighQuality,
                    title = "زيادة وضوح الصورة",
                    subtitle = "تحسين التباين الدقيق وصفاء المشهد",
                    checked = enhancementOptions.clarityBoost,
                    enabled = !isProcessing,
                    tag = "enhance_clarity_switch",
                    onCheckedChange = { onUpdateEnhancements(enhancementOptions.copy(clarityBoost = it)) }
                )
                EnhancementToggleRow(
                    icon = Icons.Filled.BlurOff,
                    title = "تقليل التشويش والضبابية",
                    subtitle = "تنعيم التحبب وضغط المقاطع مع الحفاظ على الحواف",
                    checked = enhancementOptions.denoiseDeblur,
                    enabled = !isProcessing,
                    tag = "enhance_denoise_switch",
                    onCheckedChange = { onUpdateEnhancements(enhancementOptions.copy(denoiseDeblur = it)) }
                )
                EnhancementToggleRow(
                    icon = Icons.Filled.BrightnessHigh,
                    title = "تحسين الإضاءة",
                    subtitle = "إبراز تفاصيل الظلال دون حرق المناطق الساطعة",
                    checked = enhancementOptions.lightingEnhance,
                    enabled = !isProcessing,
                    tag = "enhance_lighting_switch",
                    onCheckedChange = { onUpdateEnhancements(enhancementOptions.copy(lightingEnhance = it)) }
                )
                EnhancementToggleRow(
                    icon = Icons.Filled.Palette,
                    title = "تحسين الألوان",
                    subtitle = "تشبع ذكي متوازن يمنح ألواناً سينمائية غنية",
                    checked = enhancementOptions.colorEnhance,
                    enabled = !isProcessing,
                    tag = "enhance_color_switch",
                    onCheckedChange = { onUpdateEnhancements(enhancementOptions.copy(colorEnhance = it)) }
                )
                EnhancementToggleRow(
                    icon = Icons.Filled.Details,
                    title = "زيادة حدة التفاصيل",
                    subtitle = "إبراز الملامح والحواف بدقة متزنة",
                    checked = enhancementOptions.sharpenDetails,
                    enabled = !isProcessing,
                    tag = "enhance_sharpen_switch",
                    onCheckedChange = { onUpdateEnhancements(enhancementOptions.copy(sharpenDetails = it)) }
                )
                EnhancementToggleRow(
                    icon = Icons.Filled.HistoryToggleOff,
                    title = "تحسين الفيديوهات القديمة قدر الإمكان",
                    subtitle = "وضع ترميم شامل لإصلاح البهتان والتشويش والتفاصيل القديمة",
                    checked = enhancementOptions.restoreOldVideo,
                    enabled = !isProcessing,
                    tag = "enhance_restore_switch",
                    onCheckedChange = { checked ->
                        onUpdateEnhancements(
                            if (checked) {
                                enhancementOptions.copy(
                                    restoreOldVideo = true,
                                    denoiseDeblur = true,
                                    clarityBoost = true,
                                    sharpenDetails = true
                                )
                            } else {
                                enhancementOptions.copy(restoreOldVideo = false)
                            }
                        )
                    }
                )
            }

            HorizontalDivider(color = ObsidianCardBorder)

            // 3. Video Preview & Before/After Comparison
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Compare, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(18.dp))
                    Text(
                        text = "3. معاينة ومقارنة الجودة قبل وبعد",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricLilac,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Mode Switch Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewMode.entries.forEach { mode ->
                        val isSelected = previewMode == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = { previewMode = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousViolet,
                                selectedLabelColor = PureWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                // ExoPlayer Viewport
                val previewRatio = (sourceMeta?.aspectRatio ?: (9f / 16f)).coerceIn(0.52f, 1.85f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp, max = 330.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, ObsidianCardBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(previewRatio)
                            .fillMaxSize()
                            .clickable {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                LayoutInflater.from(ctx)
                                    .inflate(R.layout.view_preview_player, null) as PlayerView
                            },
                            update = { view ->
                                if (view.player !== exoPlayer) {
                                    view.player = exoPlayer
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Overlay Badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        when (previewMode) {
                            PreviewMode.ORIGINAL -> {
                                PreviewBadge("النسخة الأصلية", ObsidianSurfaceHigh, PureWhite)
                            }
                            PreviewMode.ENHANCED -> {
                                if (hasFreshEnhanced) {
                                    PreviewBadge("النسخة المحسّنة (MP4 جاهز) ✓", FreeEmerald.copy(alpha = 0.85f), ObsidianBlack)
                                } else {
                                    PreviewBadge("معاينة التحسين الفورية GPU", LuminousViolet.copy(alpha = 0.9f), PureWhite)
                                }
                            }
                            PreviewMode.COMPARE -> {
                                PreviewBadge("الأصلي", ObsidianSurfaceHigh, MutedLavender)
                                PreviewBadge("المحسّن بالذكاء الاصطناعي", LuminousViolet.copy(alpha = 0.9f), PureWhite)
                            }
                        }
                    }

                    if (!isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.72f))
                                .border(1.dp, ElectricLilac.copy(alpha = 0.7f), CircleShape)
                                .clickable { exoPlayer.play() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "تشغيل المعاينة",
                                tint = PureWhite,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // Interactive Split Comparison Slider when in COMPARE mode
                if (previewMode == PreviewMode.COMPARE) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!enhancementOptions.hasAnyFilter()) {
                            Text(
                                text = "فعّل أحد خيارات التحسين أعلاه لمشاهدة الفرق المباشر عند سحب المؤشر.",
                                style = MaterialTheme.typography.labelSmall,
                                color = YuanGold
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("اسحب للمقارنة: قبل (يسار) | بعد (يمين)", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                                Text("${(splitFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ElectricLilac)
                            }
                            Slider(
                                value = splitFraction,
                                onValueChange = { splitFraction = it },
                                valueRange = 0.05f..0.95f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricLilac,
                                    activeTrackColor = LuminousViolet
                                ),
                                modifier = Modifier.testTag("compare_split_slider")
                            )
                        }
                    }
                }

                // Scrubber + Play/Mute Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                            tint = PureWhite
                        )
                    }
                    Slider(
                        value = (currentPosMs.toFloat() / totalDurMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            val target = (frac * totalDurMs).toLong().coerceAtLeast(0L)
                            currentPosMs = target
                            exoPlayer.seekTo(target)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricLilac,
                            activeTrackColor = LuminousViolet
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = VideoEnhancerEngine.formatDuration(currentPosMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedLavender
                    )
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "إلغاء الكتم" else "كتم الصوت",
                            tint = MutedLavender
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianCardBorder)

            // 4. Real GPU Processing Action & Progress
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.VideoSettings, contentDescription = null, tint = FreeEmerald, modifier = Modifier.size(18.dp))
                    Text(
                        text = "4. معالجة الفيديو والنسخة النهائية للنشر",
                        style = MaterialTheme.typography.titleSmall,
                        color = FreeEmerald,
                        fontWeight = FontWeight.Bold
                    )
                }

                when (processingState) {
                    is VideoProcessingState.Processing -> {
                        Surface(
                            color = DeepVioletContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, LuminousViolet),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "جاري معالجة وتحسين الفيديو (${selectedQuality.label})...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${processingState.progressPercent}%",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ElectricLilac,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { processingState.progressPercent / 100f },
                                    color = ElectricLilac,
                                    trackColor = ObsidianBlack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                OutlinedButton(
                                    onClick = onCancelProcessing,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("إلغاء المعالجة", color = HeartCrimson)
                                }
                            }
                        }
                    }

                    is VideoProcessingState.Error -> {
                        Surface(
                            color = HeartCrimson.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = processingState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = HeartCrimson,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    else -> Unit
                }

                if (!isProcessing) {
                    Button(
                        onClick = onStartProcessing,
                        enabled = sourceMeta != null && needsProcessing,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepVioletContainer,
                            contentColor = PureWhite
                        ),
                        border = BorderStroke(1.dp, if (needsProcessing) ElectricLilac else ObsidianCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_video_enhance_button")
                    ) {
                        Icon(
                            imageVector = if (hasFreshEnhanced) Icons.Filled.Refresh else Icons.Filled.AutoFixHigh,
                            contentDescription = null,
                            tint = if (needsProcessing) ElectricLilac else MutedLavender
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                !needsProcessing -> "اختر جودة أو ميزة تحسين لتوليد النسخة المحسّنة"
                                isEnhancedOutdated -> "تحديث ومعالجة النسخة المحسّنة بالإعدادات الجديدة"
                                hasFreshEnhanced -> "إعادة معالجة الفيديو بجودة ${selectedQuality.label}"
                                else -> "بدء معالجة وتحسين الفيديو (${selectedQuality.label})"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Side-by-side result metrics comparison if processed
                if (enhancedResult != null && sourceMeta != null) {
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isEnhancedOutdated) YuanGold.copy(alpha = 0.5f) else FreeEmerald.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isEnhancedOutdated) {
                                    "توجد نسخة محسّنة سابقة (تم تعديل الإعدادات بعدها)"
                                } else {
                                    "نتيجة المعالجة جاهزة للمعاينة والنشر ✓"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isEnhancedOutdated) YuanGold else FreeEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "الأصلي: ${sourceMeta.resolutionLabel} • ${VideoEnhancerEngine.formatFileSize(sourceMeta.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLavender
                                )
                                Text(
                                    text = "المحسّن: ${enhancedResult.width}×${enhancedResult.height} • ${VideoEnhancerEngine.formatFileSize(enhancedResult.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FreeEmerald
                                )
                            }
                        }
                    }
                }

                // Explicit Admin Choice: Publish Original vs Publish Enhanced
                Text(
                    text = "اختيار النسخة التي سيتم رفعها ونشرها:",
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !useEnhancedForPublish,
                        enabled = !isProcessing,
                        onClick = { onSelectPublishVersion(false) },
                        label = { Text("نشر النسخة الأصلية") },
                        leadingIcon = if (!useEnhancedForPublish) {
                            { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ObsidianSurfaceHigh,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("choose_original_version_chip")
                    )

                    FilterChip(
                        selected = useEnhancedForPublish,
                        enabled = !isProcessing && enhancedResult != null,
                        onClick = { onSelectPublishVersion(true) },
                        label = {
                            Text(
                                if (enhancedResult != null) "نشر النسخة المحسّنة (${enhancedResult.qualityOption.label})"
                                else "النسخة المحسّنة (عالج أولاً)"
                            )
                        },
                        leadingIcon = if (useEnhancedForPublish && enhancedResult != null) {
                            { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FreeEmerald.copy(alpha = 0.25f),
                            selectedLabelColor = FreeEmerald
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("choose_enhanced_version_chip")
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewBadge(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EnhancementToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = if (checked) DeepVioletContainer.copy(alpha = 0.42f) else ObsidianBlack.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (checked) LuminousViolet.copy(alpha = 0.7f) else ObsidianCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) ElectricLilac else MutedLavender,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite,
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedLavender
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = LuminousViolet,
                    uncheckedThumbColor = MutedLavender,
                    uncheckedTrackColor = ObsidianSurfaceHigh
                ),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}
