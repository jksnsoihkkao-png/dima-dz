package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadedEpisodeEntity
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.ui.components.HeartGoalProgressCard
import com.example.ui.components.PurchaseEpisodeDialog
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
import java.util.UUID

@Composable
fun SeriesDetailScreen(
    series: Series?,
    episodes: List<Episode>,
    channel: Channel?,
    currentUserId: String,
    isAdmin: Boolean,
    isFrozen: Boolean,
    userBalance: Long,
    unlockedSessionEpisodeIds: Set<String>,
    isSeriesHearted: Boolean,
    isSeriesSaved: Boolean,
    isChannelFollowed: Boolean,
    downloadedMap: Map<String, DownloadedEpisodeEntity>,
    downloadProgress: Map<String, Float>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onWatchEpisode: (Episode) -> Unit,
    onToggleSeriesHeart: (Series) -> Unit,
    onToggleSaveSeries: (Series) -> Unit,
    onToggleFollowChannel: (Channel) -> Unit,
    onOpenChannel: (String) -> Unit,
    onStartPaidWatchSession: (Episode, String, () -> Unit) -> Unit,
    onDownloadEpisode: (Episode, String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddEpisodeToSeries: (String) -> Unit,
    onGoToWallet: () -> Unit
) {
    val context = LocalContext.current
    var pendingPurchaseEpisode by remember { mutableStateOf<Episode?>(null) }

    if (series == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("جاري تحميل تفاصيل المسلسل...", color = MutedLavender)
                OutlinedButton(onClick = onBack) { Text("عودة") }
            }
        }
        return
    }

    val sortedEpisodes = remember(episodes) {
        episodes.sortedWith(
            compareBy<Episode> { it.episodeNumber }
                .thenBy { it.createdAt?.seconds ?: 0L }
        )
    }

    fun isEpisodeAccessibleNow(ep: Episode): Boolean {
        if (ep.free || ep.priceYuan <= 0L || isAdmin) return true
        return unlockedSessionEpisodeIds.contains(ep.id)
    }

    if (pendingPurchaseEpisode != null) {
        val target = pendingPurchaseEpisode!!
        val watchSessionId = remember(target.id) {
            "ws_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        PurchaseEpisodeDialog(
            episode = target,
            userBalance = userBalance,
            isFrozen = isFrozen,
            isBusy = isBusy,
            onDismiss = { pendingPurchaseEpisode = null },
            onConfirmPurchase = {
                onStartPaidWatchSession(target, watchSessionId) {
                    pendingPurchaseEpisode = null
                    onWatchEpisode(target)
                }
            },
            onGoToWallet = {
                pendingPurchaseEpisode = null
                onGoToWallet()
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cover Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            ) {
                if (series.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = series.coverUrl,
                        contentDescription = series.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = painterResource(R.drawable.img_cinema_hero)
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_cinema_hero),
                        contentDescription = series.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianBlack.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    ObsidianBlack.copy(alpha = 0.96f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.65f))
                            .testTag("series_detail_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = PureWhite)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { onToggleSaveSeries(series) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                                .testTag("save_series_button")
                        ) {
                            Icon(
                                imageVector = if (isSeriesSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "حفظ في مكتبتي",
                                tint = if (isSeriesSaved) YuanGold else PureWhite
                            )
                        }
                        IconButton(
                            onClick = { ShareUtils.shareSeries(context, series) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ObsidianBlack.copy(alpha = 0.65f))
                                .testTag("share_series_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة المسلسل", tint = PureWhite)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = MutedLavender, modifier = Modifier.size(16.dp))
                            Text("${formatCompactCount(series.viewsCount)} مشاهدة", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = HeartCrimson, modifier = Modifier.size(16.dp))
                            Text("${formatCompactCount(series.heartsCount)} قلب", style = MaterialTheme.typography.bodySmall, color = PureWhite)
                        }
                    }
                }
            }
        }

        // Channel Card + Story + Actions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChannel(series.channelId) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("القناة الناشرة", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                            Text(series.channelName, style = MaterialTheme.typography.titleMedium, color = ElectricLilac)
                            if (channel != null) {
                                Text("${formatCompactCount(channel.followersCount)} متابع", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                            }
                        }
                        if (channel != null && channel.ownerId != currentUserId) {
                            Button(
                                onClick = { onToggleFollowChannel(channel) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isChannelFollowed) ObsidianSurfaceHigh else LuminousViolet
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (isChannelFollowed) "متابَع" else "متابعة")
                            }
                        }
                    }
                }

                if (series.description.isNotBlank()) {
                    Text(
                        text = series.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PureWhite.copy(alpha = 0.9f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val firstEpisode = sortedEpisodes.firstOrNull()
                    Button(
                        onClick = {
                            if (firstEpisode != null) {
                                if (isEpisodeAccessibleNow(firstEpisode)) {
                                    onWatchEpisode(firstEpisode)
                                } else {
                                    pendingPurchaseEpisode = firstEpisode
                                }
                            }
                        },
                        enabled = firstEpisode != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("watch_first_episode_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("ابدأ المشاهدة")
                    }

                    OutlinedButton(
                        onClick = { onToggleSeriesHeart(series) },
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSeriesHearted) HeartCrimson else ObsidianCardBorder
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("series_heart_button")
                    ) {
                        Icon(
                            imageVector = if (isSeriesHearted) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "إعجاب بالقلب",
                            tint = if (isSeriesHearted) HeartCrimson else PureWhite
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = formatCompactCount(series.heartsCount),
                            color = PureWhite
                        )
                    }
                }

                HeartGoalProgressCard(
                    heartsCount = series.heartsCount,
                    heartGoal = series.heartGoal
                )
            }
        }

        // Episodes Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الحلقات (${sortedEpisodes.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
                if (isAdmin) {
                    OutlinedButton(
                        onClick = { onAddEpisodeToSeries(series.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("series_add_episode_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة حلقة", color = ElectricLilac)
                    }
                }
            }
        }

        if (sortedEpisodes.isEmpty()) {
            item {
                Text(
                    text = "لم تُنشر حلقات بعد لهذا المسلسل.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedLavender,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(sortedEpisodes, key = { it.id }) { episode ->
                val isUnlocked = isEpisodeAccessibleNow(episode)
                val isSessionPaid = unlockedSessionEpisodeIds.contains(episode.id)
                val isDownloaded = downloadedMap.containsKey(episode.id)
                val progress = downloadProgress[episode.id]

                EpisodeRowCard(
                    episode = episode,
                    isUnlocked = isUnlocked,
                    isSessionPaid = isSessionPaid,
                    isDownloaded = isDownloaded,
                    downloadProgress = progress,
                    onClick = {
                        if (isUnlocked) onWatchEpisode(episode) else pendingPurchaseEpisode = episode
                    },
                    onDownloadClick = {
                        if (isUnlocked) {
                            onDownloadEpisode(episode, series.coverUrl)
                        } else {
                            pendingPurchaseEpisode = episode
                        }
                    },
                    onDeleteDownload = { onDeleteDownload(episode.id) }
                )
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: Episode,
    isUnlocked: Boolean,
    isSessionPaid: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onDeleteDownload: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isUnlocked) ObsidianCardBorder else YuanGold.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("episode_row_${episode.episodeNumber}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isUnlocked) DeepVioletContainer else Color(0xFF2B200B)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isUnlocked) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                    contentDescription = if (isUnlocked) "تشغيل" else "مدفوعة",
                    tint = if (isUnlocked) ElectricLilac else YuanGold
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "الحلقة ${episode.episodeNumber.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    if (episode.free || episode.priceYuan <= 0L) {
                        Surface(color = FreeEmerald.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "مجانية",
                                style = MaterialTheme.typography.labelSmall,
                                color = FreeEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (isSessionPaid) {
                        Surface(color = LuminousViolet.copy(alpha = 0.22f), shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(12.dp))
                                Text("جلسة نشطة", style = MaterialTheme.typography.labelSmall, color = ElectricLilac)
                            }
                        }
                    } else {
                        Surface(color = YuanGold.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                YuanCoinSymbol(size = 14.dp, showFiftyText = false)
                                Text("${episode.priceYuan} YUAN", style = MaterialTheme.typography.labelSmall, color = YuanGold)
                            }
                        }
                    }
                    if (episode.videoQuality.isNotBlank()) {
                        Surface(color = DeepVioletContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = episode.videoQuality,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricLilac,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedLavender,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatCompactCount(episode.viewsCount)} مشاهدة • ${formatCompactCount(episode.heartsCount)} قلب",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavender.copy(alpha = 0.8f)
                )
            }

            if (downloadProgress != null) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        color = LuminousViolet,
                        trackColor = ObsidianBlack,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp
                    )
                }
            } else if (isDownloaded) {
                Row {
                    IconButton(
                        onClick = onClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.DownloadDone, contentDescription = "تم التنزيل", tint = FreeEmerald)
                    }
                    IconButton(
                        onClick = onDeleteDownload,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف التنزيل", tint = MutedLavender)
                    }
                }
            } else if (isUnlocked) {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("download_episode_${episode.episodeNumber}")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = "تنزيل للمشاهدة دون إنترنت", tint = ElectricLilac)
                }
            }
        }
    }
}
