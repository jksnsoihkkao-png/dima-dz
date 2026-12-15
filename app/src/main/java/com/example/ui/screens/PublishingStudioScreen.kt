package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.media.EnhancedVideoResult
import com.example.media.SourceVideoMetadata
import com.example.media.VideoEnhancementOptions
import com.example.media.VideoEnhancerEngine
import com.example.media.VideoProcessingState
import com.example.media.VideoQualityOption
import com.example.ui.components.VideoEnhancementPanel
import com.example.ui.components.YuanCoinSymbol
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublishingStudioScreen(
    isAdmin: Boolean,
    allSeries: List<Series>,
    allEpisodes: List<Episode>,
    preselectedSeriesId: String?,
    defaultEpisodePrice: Long,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenSeriesDetail: (String) -> Unit,
    onCreateSeries: (
        title: String,
        description: String,
        category: String,
        coverUri: Uri?,
        coverUrlFallback: String,
        promoUri: Uri?,
        promoUrlFallback: String,
        onSuccess: (Series) -> Unit
    ) -> Unit,
    onPublishEpisode: (
        series: Series,
        episodeNumber: Long,
        episodeTitle: String,
        episodeDescription: String,
        videoUri: Uri?,
        videoUrlFallback: String,
        isFree: Boolean,
        priceYuan: Long,
        publishStatus: String,
        videoQuality: String,
        durationSec: Long,
        onSuccess: () -> Unit
    ) -> Unit
) {
    if (!isAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = HeartCrimson,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        "استوديو النشر محصور بالمدير الرئيسي",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                    Text(
                        "حسابك مخصص للمشاهدة وشراء الحلقات والتفاعل بالقلوب فقط. صلاحية إنشاء المسلسلات ونشر الحلقات محمية لحساب المدير الرئيسي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLavender
                    )
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet)
                    ) {
                        Text("العودة")
                    }
                }
            }
        }
        return
    }

    var selectedTab by remember(preselectedSeriesId) {
        mutableIntStateOf(if (!preselectedSeriesId.isNullOrBlank()) 1 else 0)
    }
    var showCreateSeriesSheet by remember { mutableStateOf(false) }

    // Episode composer state
    var selectedSeriesId by remember(preselectedSeriesId, allSeries) {
        mutableStateOf(
            preselectedSeriesId?.takeIf { id -> allSeries.any { it.id == id } }
                ?: allSeries.firstOrNull()?.id
                ?: ""
        )
    }
    val selectedSeries = allSeries.firstOrNull { it.id == selectedSeriesId } ?: allSeries.firstOrNull()
    val seriesEpisodes = remember(selectedSeries?.id, allEpisodes) {
        allEpisodes.filter { it.seriesId == selectedSeries?.id }.sortedBy { it.episodeNumber }
    }
    val suggestedNextNumber = remember(seriesEpisodes) {
        (seriesEpisodes.maxOfOrNull { it.episodeNumber } ?: 0L) + 1L
    }

    val context = LocalContext.current
    var epNumberText by remember(selectedSeries?.id, suggestedNextNumber) {
        mutableStateOf(suggestedNextNumber.toString())
    }
    var epTitle by remember { mutableStateOf("") }
    var epDesc by remember { mutableStateOf("") }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var videoUrlFallback by remember { mutableStateOf("") }
    var isFree by remember { mutableStateOf(false) }
    var priceText by remember(defaultEpisodePrice) {
        mutableStateOf(defaultEpisodePrice.coerceAtLeast(5L).toString())
    }
    var saveAsDraft by remember { mutableStateOf(false) }

    // Video quality & AI shader enhancement state
    var sourceMeta by remember { mutableStateOf<SourceVideoMetadata?>(null) }
    var isInspectingVideo by remember { mutableStateOf(false) }
    var selectedQuality by remember { mutableStateOf(VideoQualityOption.ORIGINAL) }
    var enhancementOptions by remember { mutableStateOf(VideoEnhancementOptions()) }
    var processingState by remember { mutableStateOf<VideoProcessingState>(VideoProcessingState.Idle) }
    var enhancedResult by remember { mutableStateOf<EnhancedVideoResult?>(null) }
    var useEnhancedForPublish by remember { mutableStateOf(false) }
    val sessionController = remember(context) { VideoEnhancerEngine.SessionController(context) }

    DisposableEffect(sessionController) {
        onDispose { sessionController.cancel() }
    }

    LaunchedEffect(videoUri) {
        val currentUri = videoUri
        if (currentUri == null) {
            sourceMeta = null
            isInspectingVideo = false
        } else {
            isInspectingVideo = true
            val result = VideoEnhancerEngine.inspectVideoMetadata(context, currentUri)
            sourceMeta = result.getOrNull()
            isInspectingVideo = false
        }
    }

    val isEnhancedOutdated = remember(enhancedResult, selectedQuality, enhancementOptions) {
        val res = enhancedResult
        res != null && (res.qualityOption != selectedQuality || res.appliedOptions != enhancementOptions)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            sessionController.cancel()
            videoUri = uri
            selectedQuality = VideoQualityOption.ORIGINAL
            enhancementOptions = VideoEnhancementOptions()
            processingState = VideoProcessingState.Idle
            enhancedResult = null
            useEnhancedForPublish = false
        }
    }

    LaunchedEffect(allSeries) {
        if (selectedSeriesId.isBlank() && allSeries.isNotEmpty()) {
            selectedSeriesId = allSeries.first().id
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Studio Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("studio_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = PureWhite)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "استوديو النشر الحصري 🎬",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "إدارة إنشاء المسلسلات ونشر الحلقات المرتبطة تلقائياً",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLilac
                )
            }
            Surface(
                color = YuanGold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.45f))
            ) {
                Text(
                    "المدير الرئيسي",
                    style = MaterialTheme.typography.labelSmall,
                    color = YuanGold,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = LuminousViolet,
                trackColor = ObsidianSurface
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianSurface,
            contentColor = ElectricLilac
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("studio_tab_series"),
                text = { Text("نشر مسلسل جديد") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("studio_tab_episode"),
                text = { Text("إضافة حلقة") }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        color = DeepVioletContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "أيقونة وغلاف واحد لكل مسلسل",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "عند إنشاء مسلسل، يحصل على معرّف فريد (مثل SERIES001) ويظهر مباشرة بأيقونة واحدة في الصفحة الرئيسية. جميع حلقاته تُجمع بداخله بالترتيب.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedLavender
                            )
                            Button(
                                onClick = { showCreateSeriesSheet = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("open_create_series_dialog")
                            ) {
                                Icon(Icons.Filled.MovieCreation, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("إنشاء مسلسل", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                item {
                    Text(
                        "المسلسلات المنشورة (${allSeries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                }

                if (allSeries.isEmpty()) {
                    item {
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "لا توجد مسلسلات بعد. اضغط «إنشاء مسلسل» لإضافة أول مسلسل في DRAMA AI.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedLavender,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(allSeries, key = { it.id }) { series ->
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSeriesDetail(series.id) }
                                .testTag("studio_series_card_${series.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = series.coverUrl,
                                    contentDescription = series.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 68.dp, height = 90.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DeepVioletContainer)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = DeepVioletContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                series.id,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricLilac,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            series.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedLavender
                                        )
                                    }
                                    Text(
                                        series.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${series.episodesCount} حلقة منشورة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FreeEmerald
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            selectedSeriesId = series.id
                                            selectedTab = 1
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricLilac)
                                        Spacer(Modifier.width(4.dp))
                                        Text("إضافة حلقة", style = MaterialTheme.typography.labelMedium, color = ElectricLilac)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Section 2: Publish New Episode
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "نشر حلقة جديدة",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )

                // 1. Select Parent Series
                Text(
                    "1. اختيار المسلسل الذي ستنتمي إليه الحلقة",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricLilac
                )
                if (allSeries.isEmpty()) {
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "يجب إنشاء مسلسل أولاً قبل إضافة أي حلقة.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = YuanGold
                            )
                            Button(
                                onClick = { showCreateSeriesSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet)
                            ) {
                                Text("إنشاء مسلسل الآن")
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allSeries.forEach { series ->
                            val isSelected = selectedSeries?.id == series.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedSeriesId = series.id },
                                label = { Text("${series.id} • ${series.title}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LuminousViolet,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    if (selectedSeries != null) {
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = selectedSeries.coverUrl,
                                    contentDescription = selectedSeries.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${selectedSeries.title} (${selectedSeries.id})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite
                                    )
                                    Text(
                                        "الحلقات الحالية: ${seriesEpisodes.size} • الترتيب التلقائي حسب الرقم",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedLavender
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Video Picker from phone or direct URL
                Text(
                    "2. اختيار فيديو الحلقة من الهاتف",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricLilac
                )
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("studio_pick_video_button")
                ) {
                    Icon(
                        imageVector = if (videoUri != null) Icons.Filled.CheckCircle else Icons.Filled.VideoFile,
                        contentDescription = null,
                        tint = if (videoUri != null) FreeEmerald else ElectricLilac
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (videoUri != null) "تم اختيار الفيديو من الهاتف بنجاح ✓" else "اختيار فيديو الحلقة من الهاتف",
                        color = if (videoUri != null) FreeEmerald else PureWhite
                    )
                }

                if (videoUri != null) {
                    VideoEnhancementPanel(
                        sourceUri = videoUri!!,
                        sourceMeta = sourceMeta,
                        isInspecting = isInspectingVideo,
                        selectedQuality = selectedQuality,
                        onSelectQuality = { selectedQuality = it },
                        enhancementOptions = enhancementOptions,
                        onUpdateEnhancements = { enhancementOptions = it },
                        processingState = processingState,
                        enhancedResult = enhancedResult,
                        isEnhancedOutdated = isEnhancedOutdated,
                        useEnhancedForPublish = useEnhancedForPublish,
                        onSelectPublishVersion = { useEnhanced ->
                            if (!useEnhanced || enhancedResult != null) {
                                useEnhancedForPublish = useEnhanced
                            }
                        },
                        onStartProcessing = {
                            val srcUri = videoUri ?: return@VideoEnhancementPanel
                            val meta = sourceMeta ?: return@VideoEnhancementPanel
                            processingState = VideoProcessingState.Processing(1)
                            sessionController.startProcessing(
                                sourceUri = srcUri,
                                sourceMeta = meta,
                                quality = selectedQuality,
                                options = enhancementOptions,
                                onProgress = { pct ->
                                    processingState = VideoProcessingState.Processing(pct)
                                },
                                onComplete = { result ->
                                    enhancedResult = result
                                    processingState = VideoProcessingState.Completed(result)
                                    useEnhancedForPublish = true
                                },
                                onError = { msg ->
                                    processingState = VideoProcessingState.Error(msg)
                                }
                            )
                        },
                        onCancelProcessing = {
                            sessionController.cancel()
                            processingState = VideoProcessingState.Idle
                        }
                    )
                }

                OutlinedTextField(
                    value = videoUrlFallback,
                    onValueChange = { videoUrlFallback = it },
                    label = { Text("أو رابط فيديو مباشر MP4 (اختياري عند رفع ملف)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_video_url_input")
                )

                // 3 & 4. Episode Number & Title
                val parsedEpNum = epNumberText.toLongOrNull()?.coerceAtLeast(1L) ?: suggestedNextNumber
                val formattedEpBadge = "الحلقة ${parsedEpNum.toString().padStart(2, '0')}"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = epNumberText,
                        onValueChange = { epNumberText = it.filter(Char::isDigit) },
                        label = { Text("3. رقم الحلقة") },
                        supportingText = { Text("سيظهر باسم: $formattedEpBadge", color = ElectricLilac) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("studio_episode_number_input")
                    )
                    OutlinedTextField(
                        value = epTitle,
                        onValueChange = { epTitle = it },
                        label = { Text("4. اسم الحلقة") },
                        placeholder = { Text(formattedEpBadge) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("studio_episode_title_input")
                    )
                }

                // 5. Optional Description
                OutlinedTextField(
                    value = epDesc,
                    onValueChange = { epDesc = it },
                    label = { Text("5. وصف الحلقة (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_episode_desc_input")
                )

                // 6 & 7. Free vs Paid + Price in YUAN
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "6 و 7. التسعير وعملة YUAN",
                            style = MaterialTheme.typography.titleSmall,
                            color = YuanGold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = isFree,
                                onClick = { isFree = true },
                                label = { Text("حلقة مجانية (0 YUAN)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_free_chip")
                            )
                            FilterChip(
                                selected = !isFree,
                                onClick = { isFree = false },
                                label = { Text("حلقة مدفوعة (YUAN)") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_paid_chip")
                            )
                        }

                        if (!isFree) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(5L, 10L, 25L, 50L).forEach { preset ->
                                    FilterChip(
                                        selected = priceText == preset.toString(),
                                        onClick = { priceText = preset.toString() },
                                        label = { Text("$preset YUAN") }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { priceText = it.filter(Char::isDigit) },
                                label = { Text("سعر الحلقة باليوان (YUAN)") },
                                leadingIcon = { YuanCoinSymbol(size = 20.dp, showFiftyText = false) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_episode_price_input")
                            )
                        }
                    }
                }

                // Draft vs Publish toggle
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حفظ كمسودة (Draft)", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                            Text(
                                "عند التفعيل لن تظهر الحلقة للزبائن حتى تقوم بنشرها لاحقاً.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedLavender
                            )
                        }
                        Switch(
                            checked = saveAsDraft,
                            onCheckedChange = { saveAsDraft = it }
                        )
                    }
                }

                // 8. Publish Episode CTA
                val isVideoProcessing = processingState is VideoProcessingState.Processing
                Button(
                    onClick = {
                        val targetSeries = selectedSeries ?: return@Button
                        val parsedNumber = epNumberText.toLongOrNull() ?: suggestedNextNumber
                        val parsedPrice = priceText.toLongOrNull() ?: defaultEpisodePrice
                        val activeEnhanced = enhancedResult
                        val finalVideoUri = if (useEnhancedForPublish && activeEnhanced != null) {
                            activeEnhanced.outputUri
                        } else {
                            videoUri
                        }
                        val finalVideoQuality = when {
                            useEnhancedForPublish && activeEnhanced != null -> activeEnhanced.qualityOption.label
                            sourceMeta != null && videoUri != null -> "الأصلية (${sourceMeta!!.shortSide}p)"
                            else -> ""
                        }
                        val finalDurationSec = (
                            (if (useEnhancedForPublish && activeEnhanced != null) activeEnhanced.durationMs else sourceMeta?.durationMs)
                                ?.div(1000L)
                                ?: 60L
                            ).coerceAtLeast(1L)

                        onPublishEpisode(
                            targetSeries,
                            parsedNumber,
                            epTitle,
                            epDesc,
                            finalVideoUri,
                            videoUrlFallback,
                            isFree,
                            parsedPrice,
                            if (saveAsDraft) "draft" else "published",
                            finalVideoQuality,
                            finalDurationSec
                        ) {
                            epTitle = ""
                            epDesc = ""
                            videoUri = null
                            videoUrlFallback = ""
                            sourceMeta = null
                            enhancedResult = null
                            useEnhancedForPublish = false
                            processingState = VideoProcessingState.Idle
                            selectedQuality = VideoQualityOption.ORIGINAL
                            enhancementOptions = VideoEnhancementOptions()
                        }
                    },
                    enabled = !isBusy && !isVideoProcessing && selectedSeries != null,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (saveAsDraft) ObsidianSurfaceHigh else LuminousViolet
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("studio_publish_episode_button")
                ) {
                    val publishCtaLabel = when {
                        isVideoProcessing -> "انتظر اكتمال معالجة الفيديو..."
                        saveAsDraft -> "حفظ الحلقة كمسودة"
                        useEnhancedForPublish && enhancedResult != null -> "نشر الحلقة بالنسخة المحسّنة (${enhancedResult!!.qualityOption.label})"
                        else -> "نشر الحلقة"
                    }
                    Text(
                        text = publishCtaLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreateSeriesSheet) {
        CreateSeriesBottomSheet(
            isBusy = isBusy,
            onDismiss = { showCreateSeriesSheet = false },
            onSubmit = { title, desc, category, coverUri, coverUrl, promoUri, promoUrl ->
                onCreateSeries(title, desc, category, coverUri, coverUrl, promoUri, promoUrl) { created ->
                    showCreateSeriesSheet = false
                    selectedSeriesId = created.id
                    selectedTab = 1
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSeriesBottomSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        category: String,
        coverUri: Uri?,
        coverUrlFallback: String,
        promoUri: Uri?,
        promoUrlFallback: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("دراما") }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var coverUrlFallback by remember { mutableStateOf("") }
    var promoUri by remember { mutableStateOf<Uri?>(null) }
    var promoUrlFallback by remember { mutableStateOf("") }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) coverUri = uri }

    val promoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) promoUri = uri }

    val categories = remember { listOf("دراما", "رومانسي", "أكشن", "غموض", "كوميدي", "تاريخي", "خيال علمي") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurfaceHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "إنشاء مسلسل جديد 🎬",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("اسم المسلسل") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_series_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("وصف المسلسل") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_series_desc_input")
            )

            Text("تصنيف المسلسل", style = MaterialTheme.typography.titleSmall, color = ElectricLilac)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LuminousViolet,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            // Cover Image Picker
            Text("صورة غلاف المسلسل", style = MaterialTheme.typography.titleSmall, color = ElectricLilac)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (coverUri != null) {
                    AsyncImage(
                        model = coverUri,
                        contentDescription = "معاينة الغلاف",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 56.dp, height = 74.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                OutlinedButton(
                    onClick = {
                        coverPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("studio_pick_cover_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = ElectricLilac)
                    Spacer(Modifier.width(6.dp))
                    Text(if (coverUri != null) "تم اختيار الغلاف ✓" else "اختيار صورة الغلاف")
                }
            }
            OutlinedTextField(
                value = coverUrlFallback,
                onValueChange = { coverUrlFallback = it },
                label = { Text("أو رابط صورة الغلاف (اختياري)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_series_cover_url_input")
            )

            // Promo Image Picker
            Text("صورة ترويجية (اختيارية للبانر الرئيسي)", style = MaterialTheme.typography.titleSmall, color = ElectricLilac)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (promoUri != null) {
                    AsyncImage(
                        model = promoUri,
                        contentDescription = "معاينة الصورة الترويجية",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 76.dp, height = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                OutlinedButton(
                    onClick = {
                        promoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("studio_pick_promo_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = YuanGold)
                    Spacer(Modifier.width(6.dp))
                    Text(if (promoUri != null) "تم اختيار الترويجية ✓" else "اختيار صورة ترويجية")
                }
            }
            OutlinedTextField(
                value = promoUrlFallback,
                onValueChange = { promoUrlFallback = it },
                label = { Text("أو رابط الصورة الترويجية (اختياري)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_series_promo_url_input")
            )

            Button(
                onClick = {
                    onSubmit(
                        title,
                        description,
                        category,
                        coverUri,
                        coverUrlFallback,
                        promoUri,
                        promoUrlFallback
                    )
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("studio_create_series_submit")
            ) {
                Text("إنشاء المسلسل", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
