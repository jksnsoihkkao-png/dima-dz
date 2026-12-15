package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadedEpisodeEntity
import com.example.data.model.Episode
import com.example.data.model.Purchase
import com.example.data.model.SavedSeries
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistory
import com.example.ui.components.formatFirestoreDate
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricLilac
import com.example.ui.theme.FreeEmerald
import com.example.ui.theme.LuminousViolet
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.PureWhite
import com.example.ui.theme.YuanGold

@Composable
fun LibraryScreen(
    userProfile: UserProfile?,
    savedSeries: List<SavedSeries>,
    purchases: List<Purchase>,
    watchHistory: List<WatchHistory>,
    downloads: List<DownloadedEpisodeEntity>,
    episodesMap: Map<String, Episode>,
    onOpenSeries: (String) -> Unit,
    onResumeEpisode: (String, Long) -> Unit,
    onDeleteDownload: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("المحفوظة", "المدفوعات", "التنزيلات", "السجل")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Text(
            text = "مكتبتي",
            style = MaterialTheme.typography.headlineMedium,
            color = PureWhite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        // Continue Watching Last Episode Banner
        val lastWatched = watchHistory.firstOrNull()
        val lastEpId = userProfile?.lastWatchedEpisodeId?.takeIf { it.isNotBlank() } ?: lastWatched?.episodeId
        val lastPosMs = userProfile?.lastWatchedPositionMs ?: lastWatched?.positionMs ?: 0L
        if (lastEpId != null) {
            val epInfo = episodesMap[lastEpId]
            val titleText = epInfo?.let { "${it.seriesTitle} • الحلقة ${it.episodeNumber}" }
                ?: lastWatched?.let { "${it.seriesTitle} • الحلقة ${it.episodeNumber}" }
                ?: "آخر حلقة شاهدتها"
            Surface(
                color = DeepVioletContainer,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("متابعة المشاهدة من آخر نقطة", style = MaterialTheme.typography.labelMedium, color = ElectricLilac)
                        Text(titleText, style = MaterialTheme.typography.titleMedium, color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { onResumeEpisode(lastEpId, lastPosMs) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                        modifier = Modifier.testTag("resume_last_watched_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("متابعة")
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianSurface,
            contentColor = PureWhite,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = LuminousViolet
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedTab == index) PureWhite else MutedLavender
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (savedSeries.isEmpty()) {
                        item { LibraryEmptyCard(Icons.Filled.Bookmark, "لا توجد مسلسلات محفوظة بعد", "اضغط على أيقونة الحفظ داخل صفحة أي مسلسل لإضافته هنا.") }
                    } else {
                        items(savedSeries, key = { it.seriesId }) { saved ->
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenSeries(saved.seriesId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (saved.coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = saved.coverUrl,
                                            contentDescription = saved.seriesTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                            error = painterResource(R.drawable.img_cinema_hero)
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(R.drawable.img_cinema_hero),
                                            contentDescription = saved.seriesTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(saved.seriesTitle, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text(saved.channelName, style = MaterialTheme.typography.bodySmall, color = ElectricLilac)
                                    }
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "عرض", tint = LuminousViolet)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (purchases.isEmpty()) {
                        item { LibraryEmptyCard(Icons.Filled.ShoppingBag, "لا توجد مدفوعات بعد", "تُعرض هنا كل جلسات المشاهدة المدفوعة بعملة YUAN مع المرجع والرصيد المتبقي.") }
                    } else {
                        items(purchases, key = { it.id.ifBlank { "${it.episodeId}_${it.referenceNumber}" } }) { purchase ->
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, YuanGold.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onResumeEpisode(purchase.episodeId, 0L) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("الحلقة ${purchase.episodeNumber} • ${purchase.episodeTitle}", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text(
                                            "خصم ${purchase.pricePaid} YUAN • المتبقي: ${purchase.balanceAfter} YUAN",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = YuanGold
                                        )
                                        Text(
                                            "${formatFirestoreDate(purchase.createdAt)} • ${purchase.referenceNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedLavender
                                        )
                                    }
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "مشاهدة", tint = YuanGold)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (downloads.isEmpty()) {
                        item { LibraryEmptyCard(Icons.Filled.DownloadDone, "لا توجد تنزيلات", "نزّل أي حلقة متاحة لمشاهدتها دون اتصال بالإنترنت.") }
                    } else {
                        items(downloads, key = { it.episodeId }) { dl ->
                            val sizeMb = String.format(java.util.Locale.US, "%.1f MB", dl.fileSizeBytes / (1024f * 1024f))
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, FreeEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onResumeEpisode(dl.episodeId, 0L) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.DownloadDone, contentDescription = null, tint = FreeEmerald)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${dl.seriesTitle} • الحلقة ${dl.episodeNumber}", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text("${dl.episodeTitle} • $sizeMb • متاحة دون إنترنت", style = MaterialTheme.typography.bodySmall, color = FreeEmerald)
                                    }
                                    IconButton(
                                        onClick = { onDeleteDownload(dl.episodeId) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف التنزيل", tint = MutedLavender)
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    if (watchHistory.isEmpty()) {
                        item { LibraryEmptyCard(Icons.Filled.History, "سجل المشاهدة فارغ", "ستظهر هنا الحلقات التي شاهدتها ونقطة التوقف الأخيرة.") }
                    } else {
                        items(watchHistory, key = { it.episodeId }) { hist ->
                            val sec = hist.positionMs / 1000L
                            Surface(
                                color = ObsidianSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onResumeEpisode(hist.episodeId, hist.positionMs) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${hist.seriesTitle} • الحلقة ${hist.episodeNumber}", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        Text("${hist.episodeTitle} • آخر نقطة: ${sec}ث", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                                    }
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "استكمال", tint = ElectricLilac)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        color = ObsidianSurfaceHigh,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(36.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedLavender)
        }
    }
}
