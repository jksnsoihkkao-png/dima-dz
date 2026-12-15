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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Series
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistory
import com.example.ui.components.SeriesPosterCard
import com.example.ui.components.YuanBalancePill
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricLilac
import com.example.ui.theme.LuminousViolet
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.YuanGold
import com.google.firebase.Timestamp

@Composable
fun HomeScreen(
    seriesState: UiState<List<Series>>,
    userProfile: UserProfile?,
    watchHistory: List<WatchHistory>,
    isAdmin: Boolean,
    onOpenSeries: (String) -> Unit,
    onOpenPublish: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenReels: (String?) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("الكل") }
    val categories = remember { listOf("الكل", "دراما", "تشويق", "رومانسي", "أكشن", "كوميديا", "خيال") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        painter = painterResource(R.drawable.ic_drama_ai_emblem),
                        contentDescription = "DRAMA AI",
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column {
                        Text(
                            text = "DRAMA AI",
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "سينما المسلسلات العمودية",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricLilac
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YuanBalancePill(
                        balance = userProfile?.yuanBalance ?: 0L,
                        onClick = onOpenWallet
                    )
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(DeepVioletContainer)
                                .border(1.dp, YuanGold.copy(alpha = 0.6f), CircleShape)
                                .testTag("admin_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "لوحة تحكم المدير",
                                tint = YuanGold
                            )
                        }
                    }
                }
            }
        }

        // Admin Studio Bar (visible strictly to main Admin) + Search
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isAdmin) {
                    Button(
                        onClick = onOpenPublish,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("admin_studio_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(listOf(RoyalPurple, LuminousViolet))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AddCircle, contentDescription = null, tint = YuanGold)
                                Text(
                                    text = "استوديو النشر 🎬",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن مسلسل أو قناة...", color = MutedLavender) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricLilac) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LuminousViolet,
                        unfocusedBorderColor = ObsidianCardBorder,
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousViolet,
                                selectedLabelColor = PureWhite,
                                containerColor = ObsidianSurfaceHigh,
                                labelColor = MutedLavender
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedCategory == category,
                                borderColor = ObsidianCardBorder
                            )
                        )
                    }
                }
            }
        }

        when (seriesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = LuminousViolet)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Surface(
                        color = ObsidianSurfaceHigh,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = seriesState.message,
                            color = PureWhite,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val allSeries = seriesState.data
                val filtered = allSeries.filter { series ->
                    val matchesCategory = selectedCategory == "الكل" || series.category == selectedCategory
                    val q = searchQuery.trim()
                    val matchesQuery = q.isEmpty() ||
                        series.title.contains(q, ignoreCase = true) ||
                        series.channelName.contains(q, ignoreCase = true)
                    matchesCategory && matchesQuery
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyCatalogHero(isAdmin = isAdmin, onOpenPublish = onOpenPublish)
                    }
                } else {
                    val latestSeries = filtered.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    val mostViewed = filtered.sortedByDescending { it.viewsCount }
                    val mostHearted = filtered.sortedByDescending { it.heartsCount }
                    val watchedSeriesIds = watchHistory.map { it.seriesId }.toSet()
                    val suggested = filtered.sortedByDescending { series ->
                        (if (watchedSeriesIds.contains(series.id)) 10_000L else 0L) + series.heartsCount + series.viewsCount
                    }
                    val newReleases = filtered.filter { it.episodesCount <= 3L }.ifEmpty { latestSeries }

                    // Featured Hero Banner
                    val featured = mostHearted.firstOrNull() ?: latestSeries.first()
                    item {
                        FeaturedSeriesHero(
                            series = featured,
                            onWatchNow = { onOpenReels(featured.id) },
                            onOpenDetails = { onOpenSeries(featured.id) }
                        )
                    }

                    // 1. أحدث المسلسلات
                    item {
                        SeriesCarouselSection(
                            title = "أحدث المسلسلات",
                            seriesList = latestSeries,
                            onSeriesClick = onOpenSeries
                        )
                    }

                    // 2. المسلسلات الأكثر مشاهدة
                    item {
                        SeriesCarouselSection(
                            title = "المسلسلات الأكثر مشاهدة",
                            seriesList = mostViewed,
                            onSeriesClick = onOpenSeries
                        )
                    }

                    // 3. المسلسلات الأكثر حصولاً على القلوب
                    item {
                        SeriesCarouselSection(
                            title = "الأكثر حصولاً على القلوب ❤️",
                            seriesList = mostHearted,
                            onSeriesClick = onOpenSeries
                        )
                    }

                    // 4. مسلسلات مقترحة
                    item {
                        SeriesCarouselSection(
                            title = "مسلسلات مقترحة لك",
                            seriesList = suggested,
                            onSeriesClick = onOpenSeries
                        )
                    }

                    // 5. المسلسلات الجديدة
                    item {
                        SeriesCarouselSection(
                            title = "المسلسلات الجديدة",
                            seriesList = newReleases,
                            onSeriesClick = onOpenSeries
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedSeriesHero(
    series: Series,
    onWatchNow: () -> Unit,
    onOpenDetails: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(230.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, LuminousViolet.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetails)
            .testTag("featured_series_hero")
    ) {
        val heroBannerUrl = series.promoImageUrl.ifBlank { series.coverUrl }
        if (heroBannerUrl.isNotBlank()) {
            AsyncImage(
                model = heroBannerUrl,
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
                        listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.94f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = YuanGold.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, YuanGold.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "${series.category} • ${series.channelName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = YuanGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(
                text = series.title,
                style = MaterialTheme.typography.headlineSmall,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onWatchNow,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("شاهد الآن")
                }
                Button(
                    onClick = onOpenDetails,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianSurfaceHigh)
                ) {
                    Text("الحلقات (${series.episodesCount})")
                }
            }
        }
    }
}

@Composable
private fun SeriesCarouselSection(
    title: String,
    seriesList: List<Series>,
    onSeriesClick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(seriesList, key = { "${title}_${it.id}" }) { series ->
                SeriesPosterCard(
                    series = series,
                    onClick = { onSeriesClick(series.id) }
                )
            }
        }
    }
}

@Composable
private fun EmptyCatalogHero(
    isAdmin: Boolean,
    onOpenPublish: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_creator_stage),
                contentDescription = "منصة المسلسلات",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = if (isAdmin) "استوديو DRAMA AI جاهز للنشر" else "مسلسلات جديدة قريباً",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
            Text(
                text = if (isAdmin) {
                    "لا توجد مسلسلات منشورة في هذا التصنيف حالياً. افتح استوديو النشر لإنشاء مسلسل وإضافة حلقاته."
                } else {
                    "لا توجد مسلسلات مطابقة حالياً. ترقبوا إضافة أحدث الإنتاجات الحصرية قريباً."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedLavender
            )
            if (isAdmin) {
                Button(
                    onClick = onOpenPublish,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                    modifier = Modifier.testTag("empty_studio_button")
                ) {
                    Text("فتح استوديو النشر 🎬")
                }
            }
        }
    }
}
