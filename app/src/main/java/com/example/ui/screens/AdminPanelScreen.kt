package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConfig
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.data.model.TopUpPackage
import com.example.data.model.TopUpRequest
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.ui.components.formatFirestoreDate
import com.example.ui.theme.AlertAmber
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

@Composable
fun AdminPanelScreen(
    isAdmin: Boolean,
    topUpRequests: List<TopUpRequest>,
    users: List<UserProfile>,
    searchedAdminUser: UserProfile?,
    topUpPackages: List<TopUpPackage>,
    walletTransactions: List<WalletTransaction>,
    channels: List<Channel>,
    seriesList: List<Series>,
    episodes: List<Episode>,
    appConfig: AppConfig,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenStudio: (String?) -> Unit,
    onSearchByDramaId: (String) -> Unit,
    onClearSearchedUser: () -> Unit,
    onMarkTopUpUnderReview: (TopUpRequest) -> Unit,
    onApproveTopUp: (TopUpRequest) -> Unit,
    onRejectTopUp: (TopUpRequest, String) -> Unit,
    onAddCompensation: (String, Long, String) -> Unit,
    onSetUserFreeze: (String, Boolean, String) -> Unit,
    onSavePackage: (String?, String, String, Long, Long, Boolean, Long, () -> Unit) -> Unit,
    onDeletePackage: (String) -> Unit,
    onSeedDefaultPackages: () -> Unit,
    onUpdateSeriesDetails: (String, String, String, String, String, String, Long, String, () -> Unit) -> Unit,
    onDeleteSeriesCompletely: (String, String, () -> Unit) -> Unit,
    onUpdateEpisodeDetails: (String, String, Long, String, String, Long, Boolean, String, () -> Unit) -> Unit,
    onDeleteEpisode: (Episode, () -> Unit) -> Unit,
    onSetContentStatus: (String, String, String) -> Unit,
    onUpdateAppConfig: (Long, Long, Long, Long, Boolean, String, String, String, String) -> Unit
) {
    if (!isAdmin) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("صلاحيات المدير الرئيسي مطلوبة", style = MaterialTheme.typography.titleLarge, color = HeartCrimson)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onBack) { Text("عودة") }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var topUpSearchQuery by remember { mutableStateOf("") }
    var topUpFilterTab by remember { mutableIntStateOf(0) }
    var rejectingTopUp by remember { mutableStateOf<TopUpRequest?>(null) }
    var inspectingReceiptRequest by remember { mutableStateOf<TopUpRequest?>(null) }
    var customerSearchQuery by remember { mutableStateOf("") }
    var selectedCustomerUid by remember { mutableStateOf<String?>(null) }

    var editingSeries by remember { mutableStateOf<Series?>(null) }
    var deletingSeries by remember { mutableStateOf<Series?>(null) }
    var editingEpisode by remember { mutableStateOf<Episode?>(null) }
    var deletingEpisode by remember { mutableStateOf<Episode?>(null) }

    val tabs = listOf(
        "إدارة الشحن",
        "الزبائن والبحث بالـ ID",
        "باقات الشحن",
        "المسلسلات والحلقات",
        "القنوات",
        "الإعدادات"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = PureWhite)
                }
                Text("لوحة تحكم المدير 👑", style = MaterialTheme.typography.titleLarge, color = YuanGold)
            }
            Button(
                onClick = { onOpenStudio(null) },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("admin_open_studio_button")
            ) {
                Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("استوديو النشر", style = MaterialTheme.typography.labelMedium)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminMetricChip("الزبائن", users.size.toString(), Modifier.weight(1f))
            AdminMetricChip("المسلسلات", seriesList.size.toString(), Modifier.weight(1f))
            AdminMetricChip("الحلقات", episodes.size.toString(), Modifier.weight(1f))
            AdminMetricChip(
                label = "شحن معلق",
                value = topUpRequests.count { it.status in setOf("pending", "under_review", "awaiting_gateway") }.toString(),
                modifier = Modifier.weight(1f)
            )
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianSurface,
            contentColor = PureWhite,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = YuanGold
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                // 0: Admin Top-Up Management
                0 -> {
                    adminTopUpManagementTab(
                        topUpRequests = topUpRequests,
                        walletTransactions = walletTransactions,
                        searchQuery = topUpSearchQuery,
                        selectedFilter = topUpFilterTab,
                        isBusy = isBusy,
                        onSearchQueryChange = { topUpSearchQuery = it },
                        onSelectFilter = { topUpFilterTab = it },
                        onMarkUnderReview = onMarkTopUpUnderReview,
                        onApproveTopUp = onApproveTopUp,
                        onRequestReject = { rejectingTopUp = it },
                        onInspectReceipt = { inspectingReceiptRequest = it }
                    )
                }

                // 1: Customers Search by DRAMA ID, Compensation, Freeze, Ledger
                1 -> {
                    adminCustomersAndSearchTab(
                        users = users,
                        searchedAdminUser = searchedAdminUser,
                        topUpRequests = topUpRequests,
                        walletTransactions = walletTransactions,
                        searchQuery = customerSearchQuery,
                        selectedUserId = selectedCustomerUid,
                        isBusy = isBusy,
                        onSearchQueryChange = { customerSearchQuery = it },
                        onSearchByDramaId = { q ->
                            selectedCustomerUid = null
                            onSearchByDramaId(q)
                        },
                        onClearSearch = onClearSearchedUser,
                        onSelectUser = { selectedCustomerUid = it },
                        onAddCompensation = onAddCompensation,
                        onSetUserFreeze = onSetUserFreeze
                    )
                }

                // 2: Dynamic Top-Up Packages Management
                2 -> {
                    adminPackagesTab(
                        packages = topUpPackages,
                        isBusy = isBusy,
                        onSavePackage = onSavePackage,
                        onDeletePackage = onDeletePackage,
                        onSeedDefaultPackages = onSeedDefaultPackages
                    )
                }

                // 3: Exclusive Admin Series & Episodes Management
                3 -> {
                    adminSeriesAndEpisodesTab(
                        seriesList = seriesList,
                        episodes = episodes,
                        isBusy = isBusy,
                        onOpenStudioForSeries = onOpenStudio,
                        onRequestEditSeries = { editingSeries = it },
                        onRequestDeleteSeries = { deletingSeries = it },
                        onRequestEditEpisode = { editingEpisode = it },
                        onToggleEpisodeVisibility = { ep ->
                            val nextStatus = if (ep.status == "published") "hidden" else "published"
                            onSetContentStatus("episodes", ep.id, nextStatus)
                        },
                        onRequestDeleteEpisode = { deletingEpisode = it }
                    )
                }

                // 4: Studio Channels
                4 -> {
                    item { Text("إدارة القناة الرسمية", style = MaterialTheme.typography.titleMedium, color = ElectricLilac) }
                    items(channels, key = { it.id }) { ch ->
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.name, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                    Text("${ch.followersCount} متابع • الحالة: ${ch.status}", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                                }
                                IconButton(
                                    onClick = {
                                        val next = if (ch.status == "active") "removed" else "active"
                                        onSetContentStatus("channels", ch.id, next)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (ch.status == "active") Icons.Filled.Delete else Icons.Filled.Restore,
                                        contentDescription = "إدارة القناة",
                                        tint = if (ch.status == "active") HeartCrimson else FreeEmerald
                                    )
                                }
                            }
                        }
                    }
                }

                // 5: App & Payment Config
                5 -> {
                    item {
                        var defaultPrice by remember(appConfig) { mutableStateOf(appConfig.defaultEpisodePrice.toString()) }
                        var defaultGoal by remember(appConfig) { mutableStateOf(appConfig.defaultHeartGoal.toString()) }
                        var packDzd by remember(appConfig) { mutableStateOf(appConfig.firstPackageDzd.toString()) }
                        var packYuan by remember(appConfig) { mutableStateOf(appConfig.firstPackageYuan.toString()) }
                        var maintenance by remember(appConfig) { mutableStateOf(appConfig.maintenanceMode) }
                        var baridiRip by remember(appConfig) { mutableStateOf(appConfig.baridiMobRip) }
                        var ccpNumber by remember(appConfig) { mutableStateOf(appConfig.ccpAccountNumber) }
                        var ccpHolder by remember(appConfig) { mutableStateOf(appConfig.ccpAccountHolder) }
                        var gatewayUrl by remember(appConfig) { mutableStateOf(appConfig.paymentGatewayUrl) }

                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("إعدادات التطبيق والدفع 💳", style = MaterialTheme.typography.titleLarge, color = PureWhite)

                                Text("بيانات استقبال بريدي موب / CCP", style = MaterialTheme.typography.titleSmall, color = YuanGold)
                                OutlinedTextField(
                                    value = ccpHolder,
                                    onValueChange = { ccpHolder = it },
                                    label = { Text("اسم صاحب الحساب المستفيد") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = baridiRip,
                                    onValueChange = { baridiRip = it },
                                    label = { Text("رقم RIP الخاص ببريدي موب (20 رقم)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_baridi_rip_input")
                                )
                                OutlinedTextField(
                                    value = ccpNumber,
                                    onValueChange = { ccpNumber = it },
                                    label = { Text("رقم الحساب البريدي CCP") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text("بوابة الدفع بالبطاقة الذهبية (Edahabia)", style = MaterialTheme.typography.titleSmall, color = ElectricLilac)
                                OutlinedTextField(
                                    value = gatewayUrl,
                                    onValueChange = { gatewayUrl = it },
                                    label = { Text("رابط خادم البوابة المعتمد (HTTPS)") },
                                    placeholder = { Text("https://pay.yourdomain.com") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_gateway_url_input")
                                )
                                Text(
                                    text = "يوفر الخادم نقطتي نهاية: POST /api/edahabia/checkout و GET /api/edahabia/verify لربط بوابة التاجر الرسمية (مثل Chargily Pay / SATIM) بأمان.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedLavender
                                )

                                Text("الأسعار والأهداف العامة", style = MaterialTheme.typography.titleSmall, color = ElectricLilac)
                                OutlinedTextField(
                                    value = defaultPrice,
                                    onValueChange = { defaultPrice = it.filter(Char::isDigit) },
                                    label = { Text("السعر الافتراضي للحلقة (YUAN)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = defaultGoal,
                                    onValueChange = { defaultGoal = it.filter(Char::isDigit) },
                                    label = { Text("هدف القلوب الافتراضي") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = packDzd,
                                        onValueChange = { packDzd = it.filter(Char::isDigit) },
                                        label = { Text("سعر الباقة 1 (دج)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = packYuan,
                                        onValueChange = { packYuan = it.filter(Char::isDigit) },
                                        label = { Text("كمية YUAN") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("وضع الصيانة", color = PureWhite)
                                    Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                                }
                                Button(
                                    onClick = {
                                        onUpdateAppConfig(
                                            defaultPrice.toLongOrNull() ?: 10L,
                                            defaultGoal.toLongOrNull() ?: 50000L,
                                            packDzd.toLongOrNull() ?: 150L,
                                            packYuan.toLongOrNull() ?: 70L,
                                            maintenance,
                                            baridiRip,
                                            ccpNumber,
                                            ccpHolder,
                                            gatewayUrl
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_admin_config_button")
                                ) {
                                    Text("حفظ إعدادات التطبيق والدفع")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectingTopUp?.let { req ->
        AdminTopUpRejectDialog(
            request = req,
            isBusy = isBusy,
            onDismiss = { rejectingTopUp = null },
            onConfirmReject = { reason ->
                onRejectTopUp(req, reason)
                rejectingTopUp = null
            }
        )
    }

    inspectingReceiptRequest?.let { req ->
        AdminReceiptInspectionDialog(
            request = req,
            onDismiss = { inspectingReceiptRequest = null }
        )
    }

    editingSeries?.let { ser ->
        EditSeriesDialog(
            series = ser,
            isBusy = isBusy,
            onDismiss = { editingSeries = null },
            onSave = { title, desc, cat, coverUrl, promoUrl, goal, status ->
                onUpdateSeriesDetails(ser.id, title, desc, cat, coverUrl, promoUrl, goal, status) {
                    editingSeries = null
                }
            }
        )
    }

    deletingSeries?.let { ser ->
        val epCount = episodes.count { it.seriesId == ser.id }
        AlertDialog(
            onDismissRequest = { deletingSeries = null },
            containerColor = ObsidianSurfaceHigh,
            title = { Text("تأكيد حذف المسلسل", color = HeartCrimson) },
            text = {
                Text(
                    "هل أنت متأكد من حذف مسلسل «${ser.title}» (${ser.id}) وجميع حلقاته المرتبطة ($epCount حلقة) نهائياً؟ لا يمكن التراجع عن هذا الإجراء.",
                    color = PureWhite
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSeriesCompletely(ser.id, ser.title) {
                            deletingSeries = null
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = HeartCrimson),
                    modifier = Modifier.testTag("confirm_delete_series_button")
                ) {
                    Text("نعم، حذف المسلسل بالكامل")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSeries = null }) {
                    Text("إلغاء", color = MutedLavender)
                }
            }
        )
    }

    editingEpisode?.let { ep ->
        EditEpisodeDialog(
            episode = ep,
            isBusy = isBusy,
            onDismiss = { editingEpisode = null },
            onSave = { epNum, title, desc, price, free, status ->
                onUpdateEpisodeDetails(ep.id, ep.seriesId, epNum, title, desc, price, free, status) {
                    editingEpisode = null
                }
            }
        )
    }

    deletingEpisode?.let { ep ->
        AlertDialog(
            onDismissRequest = { deletingEpisode = null },
            containerColor = ObsidianSurfaceHigh,
            title = { Text("تأكيد حذف الحلقة", color = HeartCrimson) },
            text = {
                Text(
                    "هل تريد حذف الحلقة ${ep.episodeNumber.toString().padStart(2, '0')} (${ep.title}) من مسلسل ${ep.seriesTitle}؟",
                    color = PureWhite
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEpisode(ep) {
                            deletingEpisode = null
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = HeartCrimson),
                    modifier = Modifier.testTag("confirm_delete_episode_button")
                ) {
                    Text("حذف الحلقة")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEpisode = null }) {
                    Text("إلغاء", color = MutedLavender)
                }
            }
        )
    }
}

@Composable
private fun AdminMetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = YuanGold, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedLavender)
        }
    }
}
