package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.local.DownloadedEpisodeEntity
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.ui.components.ShareUtils
import com.example.ui.components.YuanCoinSymbol
import com.example.ui.components.formatCompactCount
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerticalReelsPlayerScreen(
    episodes: List<Episode>,
    seriesMap: Map<String, Series>,
    initialEpisodeId: String?,
    initialPositionMs: Long,
    currentUserId: String,
    isAdmin: Boolean,
    isFrozen: Boolean,
    userBalance: Long,
    unlockedSessionEpisodeIds: Set<String>,
    heartedEpisodeIds: Set<String>,
    savedSeriesIds: Set<String>,
    downloadedMap: Map<String, DownloadedEpisodeEntity>,
    downloadProgress: Map<String, Float>,
    isBusy: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onEndWatchSession: () -> Unit,
    onOpenSeries: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onToggleEpisodeHeart: (Episode) -> Unit,
    onToggleSaveSeries: (Series) -> Unit,
    onRecordView: (String, String) -> Unit,
    onSaveProgress: (Episode, String, Long, Long) -> Unit,
    onStartPaidWatchSession: (Episode, String) -> Unit,
    onDownloadEpisode: (Episode, String) -> Unit,
    onGoToWallet: () -> Unit
) {
    if (showBackButton) {
        DisposableEffect(Unit) {
            onDispose { onEndWatchSession() }
        }
    }

    if (episodes.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    "لا توجد حلقات منشورة للمشاهدة حالياً",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    "ترقبوا نشر أحدث المسلسلات والحلقات الحصرية على DRAMA AI",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavender
                )
            }
        }
        return
    }

    val startIndex = remember(episodes, initialEpisodeId) {
        if (initialEpisodeId == null) 0
        else episodes.indexOfFirst { it.id == initialEpisodeId }.takeIf { it >= 0 } ?: 0
    }
    val pagerState = rememberPagerState(initialPage = startIndex) { episodes.size }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showEpisodesSheet by remember { mutableStateOf(false) }

    val loadControl = remember {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(2500, 12000, 1000, 1500)
            .build()
    }
    val preloadPlayer = remember(context) {
        ExoPlayer.Builder(context).setLoadControl(loadControl).build().apply {
            playWhenReady = false
            volume = 0f
        }
    }
    DisposableEffect(preloadPlayer) {
        onDispose { preloadPlayer.release() }
    }

    fun isUnlocked(ep: Episode): Boolean {
        if (ep.free || ep.priceYuan <= 0L || isAdmin) return true
        return unlockedSessionEpisodeIds.contains(ep.id)
    }

    // Preload next accessible video whenever settledPage changes
    LaunchedEffect(pagerState.settledPage, episodes, unlockedSessionEpisodeIds, downloadedMap) {
        val nextIdx = pagerState.settledPage + 1
        if (nextIdx in episodes.indices) {
            val nextEp = episodes[nextIdx]
            if (isUnlocked(nextEp) && nextEp.videoUrl.isNotBlank()) {
                val localPath = downloadedMap[nextEp.id]?.localFilePath?.takeIf { File(it).exists() }
                val mediaUri = if (localPath != null) Uri.fromFile(File(localPath)) else Uri.parse(nextEp.videoUrl)
                preloadPlayer.setMediaItem(MediaItem.fromUri(mediaUri))
                preloadPlayer.prepare()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("vertical_reels_pager"),
            beyondViewportPageCount = 1
        ) { page ->
            val episode = episodes[page]
            val series = seriesMap[episode.seriesId]
            val isActive = pagerState.settledPage == page
            val unlocked = isUnlocked(episode)
            val localFile = downloadedMap[episode.id]?.localFilePath?.let { File(it) }?.takeIf { it.exists() }
            val watchSessionId = remember(episode.id) {
                "ws_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            }

            ReelEpisodePage(
                episode = episode,
                series = series,
                isActive = isActive,
                isUnlocked = unlocked,
                isFrozen = isFrozen,
                localFile = localFile,
                resumePositionMs = if (episode.id == initialEpisodeId) initialPositionMs else 0L,
                userBalance = userBalance,
                isHearted = heartedEpisodeIds.contains(episode.id),
                isSaved = savedSeriesIds.contains(episode.seriesId),
                isDownloaded = localFile != null,
                downloadProgress = downloadProgress[episode.id],
                isBusy = isBusy,
                hasPreviousEpisode = page > 0,
                hasNextEpisode = page < episodes.lastIndex,
                onPreviousEpisode = {
                    if (page > 0) {
                        coroutineScope.launch { pagerState.animateScrollToPage(page - 1) }
                    }
                },
                onNextEpisode = {
                    if (page + 1 < episodes.size) {
                        coroutineScope.launch { pagerState.animateScrollToPage(page + 1) }
                    }
                },
                onEpisodeEnded = {
                    if (page + 1 < episodes.size && pagerState.settledPage == page) {
                        coroutineScope.launch { pagerState.animateScrollToPage(page + 1) }
                    }
                },
                onOpenEpisodesList = { showEpisodesSheet = true },
                onOpenSeries = { onOpenSeries(episode.seriesId) },
                onOpenChannel = { onOpenChannel(episode.channelId) },
                onToggleHeart = { onToggleEpisodeHeart(episode) },
                onToggleSaveSeries = { if (series != null) onToggleSaveSeries(series) },
                onShare = { ShareUtils.shareEpisode(context, episode) },
                onRecordView = { onRecordView(episode.seriesId, episode.id) },
                onSaveProgress = { pos, dur ->
                    onSaveProgress(episode, series?.coverUrl ?: episode.thumbnailUrl, pos, dur)
                },
                onStartWatchSession = { onStartPaidWatchSession(episode, watchSessionId) },
                onDownload = { onDownloadEpisode(episode, series?.coverUrl ?: episode.thumbnailUrl) },
                onGoToWallet = onGoToWallet
            )
        }

        if (showBackButton) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.6f))
                    .testTag("reels_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = PureWhite)
            }
        }
    }

    if (showEpisodesSheet) {
        val currentEp = episodes.getOrNull(pagerState.currentPage)
        val sheetSeriesEpisodes = remember(currentEp?.seriesId, episodes) {
            episodes.filter { it.seriesId == currentEp?.seriesId }
                .sortedWith(
                    compareBy<Episode> { it.episodeNumber }
                        .thenBy { it.createdAt?.seconds ?: 0L }
                )
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEpisodesSheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurfaceHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "قائمة الحلقات • ${currentEp?.seriesTitle ?: ""}",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sheetSeriesEpisodes, key = { it.id }) { ep ->
                        val isPlayingNow = ep.id == currentEp?.id
                        val unlocked = isUnlocked(ep)
                        Surface(
                            color = if (isPlayingNow) DeepVioletContainer else ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isPlayingNow) LuminousViolet else ObsidianCardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val targetIdx = episodes.indexOfFirst { it.id == ep.id }
                                    showEpisodesSheet = false
                                    if (targetIdx >= 0) {
                                        coroutineScope.launch { pagerState.animateScrollToPage(targetIdx) }
                                    }
                                }
                                .testTag("sheet_episode_${ep.episodeNumber}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "الحلقة ${ep.episodeNumber.toString().padStart(2, '0')} • ${ep.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isPlayingNow) ElectricLilac else PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (ep.free || ep.priceYuan <= 0L) "مجانية" else "${ep.priceYuan} YUAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ep.free || ep.priceYuan <= 0L) FreeEmerald else YuanGold
                                    )
                                }
                                Icon(
                                    imageVector = if (unlocked) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = if (isPlayingNow) LuminousViolet else MutedLavender
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ReelEpisodePage(
    episode: Episode,
    series: Series?,
    isActive: Boolean,
    isUnlocked: Boolean,
    isFrozen: Boolean,
    localFile: File?,
    resumePositionMs: Long,
    userBalance: Long,
    isHearted: Boolean,
    isSaved: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    isBusy: Boolean,
    hasPreviousEpisode: Boolean,
    hasNextEpisode: Boolean,
    onPreviousEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onEpisodeEnded: () -> Unit,
    onOpenEpisodesList: () -> Unit,
    onOpenSeries: () -> Unit,
    onOpenChannel: () -> Unit,
    onToggleHeart: () -> Unit,
    onToggleSaveSeries: () -> Unit,
    onShare: () -> Unit,
    onRecordView: () -> Unit,
    onSaveProgress: (Long, Long) -> Unit,
    onStartWatchSession: () -> Unit,
    onDownload: () -> Unit,
    onGoToWallet: () -> Unit
) {
    val context = LocalContext.current
    var userPaused by remember(episode.id) { mutableStateOf(false) }
    var positionMs by remember(episode.id) { mutableLongStateOf(0L) }
    var durationMs by remember(episode.id) { mutableLongStateOf(0L) }
    var viewRecorded by remember(episode.id) { mutableStateOf(false) }

    val exoPlayer = remember(episode.id, isUnlocked, localFile?.absolutePath) {
        if (!isUnlocked || (localFile == null && episode.videoUrl.isBlank())) {
            null
        } else {
            ExoPlayer.Builder(context).build().apply {
                val uri = if (localFile != null) Uri.fromFile(localFile) else Uri.parse(episode.videoUrl)
                setMediaItem(MediaItem.fromUri(uri))
                repeatMode = Player.REPEAT_MODE_OFF
                prepare()
                if (resumePositionMs > 0L) seekTo(resumePositionMs)
            }
        }
    }

    // Auto-advance to the next episode when playback finishes
    DisposableEffect(exoPlayer, isActive) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && isActive) {
                        onEpisodeEnded()
                    }
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
            }
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            if (exoPlayer != null) {
                onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                exoPlayer.release()
            }
        }
    }

    LaunchedEffect(isActive, userPaused, exoPlayer) {
        if (exoPlayer != null) {
            exoPlayer.playWhenReady = isActive && !userPaused
            if (isActive && !viewRecorded) {
                viewRecorded = true
                onRecordView()
            }
            if (!isActive) {
                exoPlayer.pause()
                onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            }
        }
    }

    LaunchedEffect(isActive, exoPlayer) {
        if (isActive && exoPlayer != null) {
            while (true) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
                delay(500L)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = isUnlocked && exoPlayer != null
            ) {
                userPaused = !userPaused
            }
    ) {
        if (isUnlocked && exoPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (userPaused) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = PureWhite,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }
        } else {
            val hasEnough = userBalance >= episode.priceYuan
            val remaining = (userBalance - episode.priceYuan).coerceAtLeast(0L)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(DeepVioletContainer, ObsidianBlack))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = ObsidianSurfaceHigh.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isFrozen) HeartCrimson.copy(alpha = 0.7f) else YuanGold.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(DeepVioletContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFrozen) Icons.Filled.Block else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (isFrozen) HeartCrimson else YuanGold,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "${episode.seriesTitle} • الحلقة ${episode.episodeNumber.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = if (isFrozen) {
                                "حسابك مجمد حالياً ولا يمكنك مشاهدة الحلقات المدفوعة."
                            } else {
                                "حلقة مدفوعة. يُخصم سعر المشاهدة مرة واحدة لهذه الجلسة دون تكرار الخصم عند إعادة التحميل."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isFrozen) HeartCrimson else MutedLavender
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            YuanCoinSymbol(size = 24.dp)
                            Text("${episode.priceYuan} YUAN", style = MaterialTheme.typography.titleLarge, color = YuanGold)
                        }
                        Text(
                            text = if (hasEnough && !isFrozen) {
                                "رصيدك: $userBalance YUAN ← المتبقي: $remaining YUAN"
                            } else {
                                "رصيدك الحالي: $userBalance YUAN"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricLilac
                        )
                        if (!isFrozen) {
                            if (hasEnough) {
                                Button(
                                    onClick = onStartWatchSession,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("reel_unlock_button")
                                ) {
                                    Text("خصم ${episode.priceYuan} YUAN وبدء المشاهدة")
                                }
                            } else {
                                Button(
                                    onClick = onGoToWallet,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = YuanGold, contentColor = ObsidianBlack),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    Text("رصيد غير كافٍ • شحن المحفظة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Gradient Scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.90f))
                    )
                )
        )

        // Side Vertical Actions (Hearts, Save, Download, Share) — NO COMMENTS
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ReelSideAction(
                icon = if (isHearted) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                label = formatCompactCount(episode.heartsCount),
                tint = if (isHearted) HeartCrimson else PureWhite,
                onClick = onToggleHeart,
                tag = "reel_heart_button"
            )
            ReelSideAction(
                icon = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                label = if (isSaved) "محفوظ" else "حفظ",
                tint = if (isSaved) YuanGold else PureWhite,
                onClick = onToggleSaveSeries,
                tag = "reel_save_button"
            )
            if (downloadProgress != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        color = LuminousViolet,
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 3.dp
                    )
                    Text("جاري التنزيل", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                }
            } else {
                ReelSideAction(
                    icon = if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                    label = if (isDownloaded) "محملة" else "تنزيل",
                    tint = if (isDownloaded) FreeEmerald else PureWhite,
                    onClick = onDownload,
                    tag = "reel_download_button"
                )
            }
            ReelSideAction(
                icon = Icons.Filled.Share,
                label = "مشاركة",
                tint = PureWhite,
                onClick = onShare,
                tag = "reel_share_button"
            )
        }

        // Bottom Metadata + Episode Navigation Controls (Prev / Episodes List / Next)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.80f)
                .padding(start = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isDownloaded) {
                Surface(color = FreeEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "تشغيل دون إنترنت",
                        style = MaterialTheme.typography.labelSmall,
                        color = FreeEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = episode.channelName,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricLilac,
                modifier = Modifier.clickable(onClick = onOpenChannel)
            )
            Text(
                text = "${episode.seriesTitle} — الحلقة ${episode.episodeNumber.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = episode.title,
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Episode Controls Bar: Previous | Episodes List | Next
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreviousEpisode,
                    enabled = hasPreviousEpisode,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("previous_episode_button")
                ) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "الحلقة السابقة", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("السابقة", style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = onOpenEpisodesList,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepVioletContainer.copy(alpha = 0.92f)),
                    border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("episodes_list_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("قائمة الحلقات", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                }

                OutlinedButton(
                    onClick = onNextEpisode,
                    enabled = hasNextEpisode,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("next_episode_button")
                ) {
                    Text("التالية", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.Filled.SkipNext, contentDescription = "الحلقة التالية", modifier = Modifier.size(16.dp))
                }
            }

            Button(
                onClick = onOpenSeries,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ObsidianSurfaceHigh.copy(alpha = 0.85f)),
                modifier = Modifier.testTag("continue_watching_series_button")
            ) {
                Icon(Icons.Filled.PlaylistPlay, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("صفحة المسلسل", style = MaterialTheme.typography.labelMedium, color = PureWhite)
            }

            if (isUnlocked && exoPlayer != null && durationMs > 0L) {
                Slider(
                    value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { fraction ->
                        val target = (fraction * durationMs).toLong()
                        exoPlayer.seekTo(target)
                        positionMs = target
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = LuminousViolet,
                        activeTrackColor = LuminousViolet,
                        inactiveTrackColor = PureWhite.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ReelSideAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(ObsidianBlack.copy(alpha = 0.55f))
                .border(1.dp, PureWhite.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = PureWhite)
    }
}
