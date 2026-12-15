package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.TopUpPackage
import com.example.data.model.TopUpRequest
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.payment.EdahabiaGatewayService
import com.example.ui.components.CustomerIdentityCard
import com.example.ui.components.YuanCoinSymbol
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatFirestoreDate
import com.example.ui.theme.AlertAmber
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
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.YuanGold

private enum class AlgerianPaymentTrack {
    EDAHABIA,
    BARIDIMOB
}

@Composable
fun WalletScreen(
    userProfile: UserProfile?,
    appConfig: AppConfig,
    packages: List<TopUpPackage>,
    topUpRequests: List<TopUpRequest>,
    walletTransactions: List<WalletTransaction>,
    isBusy: Boolean,
    onSubmitBaridiMobTopUp: (TopUpPackage, String, Uri?, (TopUpRequest) -> Unit) -> Unit,
    onStartEdahabiaPayment: (TopUpPackage, (TopUpRequest, String) -> Unit) -> Unit,
    onVerifyEdahabiaPayment: (TopUpRequest) -> Unit,
    onCancelEdahabiaPayment: (String) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedPackageId by remember { mutableStateOf(packages.firstOrNull()?.id.orEmpty()) }
    LaunchedEffect(packages) {
        if (packages.isNotEmpty() && packages.none { it.id == selectedPackageId }) {
            selectedPackageId = packages.first().id
        }
    }
    val selectedPackage = packages.firstOrNull { it.id == selectedPackageId } ?: packages.firstOrNull()

    var selectedTrack by remember { mutableStateOf(AlgerianPaymentTrack.BARIDIMOB) }
    var baridiReference by remember { mutableStateOf("") }
    var receiptImageUri by remember { mutableStateOf<Uri?>(null) }
    var historyTab by remember { mutableIntStateOf(0) }
    var previewReceiptUrl by remember { mutableStateOf<String?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            receiptImageUri = uri
        }
    }

    val deductionTransactions = remember(walletTransactions) {
        walletTransactions.filter { it.type == "deduction" }
    }
    val awaitingGatewayRequests = remember(topUpRequests) {
        topUpRequests.filter { it.status == "awaiting_gateway" }
    }
    val latestStatusRequest = remember(topUpRequests) { topUpRequests.firstOrNull() }
    val gatewayConfigured = remember(appConfig.paymentGatewayUrl) {
        EdahabiaGatewayService.isValidGatewayBaseUrl(appConfig.paymentGatewayUrl)
    }

    if (previewReceiptUrl != null) {
        AlertDialog(
            onDismissRequest = { previewReceiptUrl = null },
            containerColor = ObsidianSurfaceHigh,
            title = { Text("صورة وصل الدفع", color = PureWhite) },
            text = {
                AsyncImage(
                    model = previewReceiptUrl,
                    contentDescription = "إثبات الدفع",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 420.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = { previewReceiptUrl = null }) {
                    Text("إغلاق", color = ElectricLilac)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "محفظة YUAN والشحن 💳",
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite
            )
        }

        // Customer Identity Card (DRAMA ID + Copy ID + Account Creation Date)
        item {
            CustomerIdentityCard(
                userProfile = userProfile,
                onCopied = { id -> onNotify("تم نسخ المعرّف: $id") }
            )
        }

        // Balance Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(DeepVioletContainer, RoyalPurple.copy(alpha = 0.72f), ObsidianSurfaceHigh)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("الرصيد الحالي", style = MaterialTheme.typography.bodyMedium, color = ElectricLilac)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    YuanCoinSymbol(size = 34.dp)
                                    Text(
                                        text = "${formatCompactCount(userProfile?.yuanBalance ?: 0L)} YUAN",
                                        style = MaterialTheme.typography.displaySmall,
                                        color = YuanGold,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Image(
                                painter = painterResource(R.drawable.img_yuan_coin),
                                contentDescription = "عملة YUAN",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, YuanGold, CircleShape)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.48f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("إجمالي المستهلك", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                                    Text(
                                        "${formatCompactCount(userProfile?.yuanSpent ?: 0L)} YUAN",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite
                                    )
                                }
                            }
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.48f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("حالة الحساب", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                                    Text(
                                        text = if (userProfile?.isFrozen == true) "مجمد" else "نشط ومؤمّن",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (userProfile?.isFrozen == true) HeartCrimson else FreeEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Latest Top-Up Status Alert Banner (Immediate visual feedback on pending/approved/rejected)
        if (latestStatusRequest != null) {
            item {
                val (bannerColor, bannerTitle, bannerIcon) = when (latestStatusRequest.status) {
                    "approved" -> Triple(FreeEmerald, "تم الشحن ✓ (+${latestStatusRequest.yuanAmount} YUAN)", Icons.Filled.CheckCircle)
                    "rejected" -> Triple(HeartCrimson, "طلب شحن مرفوض", Icons.Filled.Warning)
                    "cancelled" -> Triple(MutedLavender, "عملية شحن ملغاة", Icons.Filled.Cancel)
                    "awaiting_gateway" -> Triple(ElectricLilac, "بانتظار تأكيد بوابة البطاقة الذهبية", Icons.Filled.CreditCard)
                    else -> Triple(AlertAmber, "طلبك قيد المراجعة", Icons.Filled.HourglassTop)
                }
                Surface(
                    color = bannerColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(bannerIcon, contentDescription = null, tint = bannerColor)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(bannerTitle, style = MaterialTheme.typography.labelLarge, color = bannerColor, fontWeight = FontWeight.Bold)
                            Text(
                                text = "رقم الطلب: ${latestStatusRequest.requestNumber.ifBlank { latestStatusRequest.id }} • ${latestStatusRequest.amountDzd} دج • ${latestStatusRequest.paymentMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite
                            )
                            if (latestStatusRequest.adminNote.isNotBlank()) {
                                Text(latestStatusRequest.adminNote, style = MaterialTheme.typography.bodySmall, color = ElectricLilac)
                            }
                        }
                    }
                }
            }
        }

        // Pending Edahabia Gateway Sessions Verification Banner
        items(awaitingGatewayRequests, key = { "gw_${it.id}" }) { gwReq ->
            Surface(
                color = DeepVioletContainer,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            painter = painterResource(R.drawable.ic_edahabia_badge),
                            contentDescription = "البطاقة الذهبية",
                            modifier = Modifier.size(36.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("بانتظار تأكيد الدفع الإلكتروني", style = MaterialTheme.typography.titleMedium, color = YuanGold)
                            Text(
                                text = "طلب ${gwReq.requestNumber} • ${gwReq.amountDzd} دج ← ${gwReq.yuanAmount} YUAN",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onVerifyEdahabiaPayment(gwReq) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = FreeEmerald, contentColor = ObsidianBlack),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("verify_edahabia_button_${gwReq.id}")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تحقق من حالة الدفع", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onCancelEdahabiaPayment(gwReq.id) },
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.6f))
                        ) {
                            Text("إلغاء", color = HeartCrimson)
                        }
                    }
                }
            }
        }

        // Step 1: Select Package
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("1. اختر باقة شحن YUAN 🪙", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                Text("اضغط لاختيار المبلغ بالدينار الجزائري والرصيد المضاف", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
            }
        }

        items(packages, key = { it.id }) { pkg ->
            val isSelected = selectedPackage?.id == pkg.id
            Surface(
                color = if (isSelected) DeepVioletContainer.copy(alpha = 0.85f) else ObsidianSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) YuanGold else ObsidianCardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = userProfile?.isFrozen != true) { selectedPackageId = pkg.id }
                    .testTag("topup_package_${pkg.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    YuanCoinSymbol(size = 44.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${pkg.yuanAmount} YUAN",
                            style = MaterialTheme.typography.titleMedium,
                            color = YuanGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(pkg.title, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        if (pkg.subtitle.isNotBlank()) {
                            Text(pkg.subtitle, style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                        }
                    }
                    Surface(
                        color = if (isSelected) YuanGold else YuanGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${pkg.amountDzd} دج",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) ObsidianBlack else YuanGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Step 2: Select Payment Method (Edahabia vs BaridiMob)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. اختر طريقة الدفع في الجزائر 🇩🇿", style = MaterialTheme.typography.titleLarge, color = PureWhite)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaymentMethodSelectorCard(
                        title = "البطاقة الذهبية",
                        subtitle = "Edahabia • دفع فوري",
                        drawableRes = R.drawable.ic_edahabia_badge,
                        selected = selectedTrack == AlgerianPaymentTrack.EDAHABIA,
                        accentColor = YuanGold,
                        onClick = { selectedTrack = AlgerianPaymentTrack.EDAHABIA },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_edahabia_method")
                    )
                    PaymentMethodSelectorCard(
                        title = "بريدي موب",
                        subtitle = "BaridiMob • CCP/RIP",
                        drawableRes = R.drawable.ic_baridimob_badge,
                        selected = selectedTrack == AlgerianPaymentTrack.BARIDIMOB,
                        accentColor = LuminousViolet,
                        onClick = { selectedTrack = AlgerianPaymentTrack.BARIDIMOB },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_baridimob_method")
                    )
                }
            }
        }

        // Step 3: Checkout / Transfer Execution Card
        if (selectedPackage != null) {
            item {
                if (selectedTrack == AlgerianPaymentTrack.EDAHABIA) {
                    EdahabiaCheckoutPanel(
                        userProfile = userProfile,
                        selectedPackage = selectedPackage,
                        gatewayConfigured = gatewayConfigured,
                        isBusy = isBusy,
                        onPayNow = {
                            onStartEdahabiaPayment(selectedPackage) { _, checkoutUrl ->
                                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(checkoutUrl))
                                runCatching { context.startActivity(browserIntent) }
                                    .onFailure { onNotify("تعذر فتح المتصفح لإتمام الدفع") }
                            }
                        }
                    )
                } else {
                    BaridiMobTransferPanel(
                        userProfile = userProfile,
                        appConfig = appConfig,
                        selectedPackage = selectedPackage,
                        paymentReference = baridiReference,
                        receiptImageUri = receiptImageUri,
                        isBusy = isBusy,
                        onReferenceChange = { baridiReference = it },
                        onPickReceipt = {
                            receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onClearReceipt = { receiptImageUri = null },
                        onCopyText = { label, value ->
                            clipboard.setText(AnnotatedString(value))
                            onNotify("تم نسخ $label")
                        },
                        onLaunchBaridiMob = {
                            val launchIntent = context.packageManager.getLaunchIntentForPackage("dz.poste.baridimob")
                            if (launchIntent != null) {
                                runCatching { context.startActivity(launchIntent) }
                                    .onFailure { onNotify("تعذر فتح تطبيق بريدي موب") }
                            } else {
                                val storeIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://play.google.com/store/apps/details?id=dz.poste.baridimob")
                                )
                                runCatching { context.startActivity(storeIntent) }
                                    .onFailure { onNotify("تطبيق بريدي موب غير مثبت على هذا الهاتف") }
                            }
                        },
                        onSubmit = {
                            onSubmitBaridiMobTopUp(selectedPackage, baridiReference, receiptImageUri) {
                                baridiReference = ""
                                receiptImageUri = null
                                historyTab = 0
                            }
                        }
                    )
                }
            }
        }

        // History Tabs: سجل الشحن | سجل خصم YUAN | كل المعاملات
        item {
            TabRow(
                selectedTabIndex = historyTab,
                containerColor = ObsidianSurface,
                contentColor = PureWhite,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[historyTab]),
                        color = LuminousViolet
                    )
                },
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = historyTab == 0,
                    onClick = { historyTab = 0 },
                    text = { Text("طلبات الشحن (${topUpRequests.size})") }
                )
                Tab(
                    selected = historyTab == 1,
                    onClick = { historyTab = 1 },
                    text = { Text("الخصم (${deductionTransactions.size})") }
                )
                Tab(
                    selected = historyTab == 2,
                    onClick = { historyTab = 2 },
                    text = { Text("السجل (${walletTransactions.size})") }
                )
            }
        }

        when (historyTab) {
            0 -> {
                if (topUpRequests.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد عمليات شحن مسجلة بعد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLavender
                        )
                    }
                } else {
                    items(topUpRequests, key = { it.id }) { req ->
                        val (statusLabel, statusColor, statusIcon) = topUpStatusMeta(req.status)
                        val isEdahabia = req.paymentMethod.contains("Edahabia", ignoreCase = true)
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(
                                            if (isEdahabia) R.drawable.ic_edahabia_badge else R.drawable.ic_baridimob_badge
                                        ),
                                        contentDescription = req.paymentMethod,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${req.yuanAmount} YUAN (${req.amountDzd} دج)",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = YuanGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "رقم الطلب: ${req.requestNumber.ifBlank { req.id.take(10) }} • ${req.paymentMethod}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PureWhite
                                        )
                                        Text(
                                            text = "المرجع: ${req.paymentReference} • ${formatFirestoreDate(req.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedLavender
                                        )
                                    }
                                    Surface(
                                        color = statusColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(14.dp))
                                            Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (req.adminNote.isNotBlank()) {
                                    Text(
                                        text = req.adminNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (req.status == "rejected") HeartCrimson else ElectricLilac
                                    )
                                }
                                if (req.receiptUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { previewReceiptUrl = req.receiptUrl },
                                        border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.6f))
                                    ) {
                                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricLilac)
                                        Spacer(Modifier.width(6.dp))
                                        Text("عرض وصل الدفع المرفق", color = ElectricLilac)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (deductionTransactions.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد عمليات خصم للمشاهدة بعد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLavender
                        )
                    }
                } else {
                    items(deductionTransactions, key = { it.id }) { tx ->
                        WalletTransactionRow(tx = tx)
                    }
                }
            }

            else -> {
                if (walletTransactions.isEmpty()) {
                    item {
                        Text(
                            text = "سجل المعاملات المالية فارغ حالياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLavender
                        )
                    }
                } else {
                    items(walletTransactions, key = { it.id }) { tx ->
                        WalletTransactionRow(tx = tx)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentMethodSelectorCard(
    title: String,
    subtitle: String,
    drawableRes: Int,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) accentColor.copy(alpha = 0.14f) else ObsidianSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else ObsidianCardBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(drawableRes),
                    contentDescription = title,
                    modifier = Modifier.size(40.dp)
                )
                if (selected) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = "محدد", tint = accentColor, modifier = Modifier.size(20.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) accentColor else MutedLavender,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EdahabiaCheckoutPanel(
    userProfile: UserProfile?,
    selectedPackage: TopUpPackage,
    gatewayConfigured: Boolean,
    isBusy: Boolean,
    onPayNow: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_edahabia_badge),
                    contentDescription = "البطاقة الذهبية",
                    modifier = Modifier.size(40.dp)
                )
                Column {
                    Text("الدفع الآمن بالبطاقة الذهبية 💳", style = MaterialTheme.typography.titleMedium, color = YuanGold)
                    Text("توجيه مشفر لبوابة الدفع الرسمية المعتمدة", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                }
            }

            Surface(
                color = ObsidianBlack,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SummaryRow("المبلغ المطلوب:", "${selectedPackage.amountDzd} دج", PureWhite)
                    SummaryRow("الرصيد المضاف:", "${selectedPackage.yuanAmount} YUAN", YuanGold)
                    SummaryRow("معرّف الزبون المرتبط:", userProfile?.dramaId.orEmpty().ifBlank { "DR-..." }, ElectricLilac)
                }
            }

            Surface(
                color = FreeEmerald.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FreeEmerald.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = FreeEmerald, modifier = Modifier.size(20.dp))
                    Text(
                        text = "حماية البيانات: يتم إدخال معلومات البطاقة الذهبية فقط في صفحة الدفع الرسمية (HTTPS). لا يجمع التطبيق رقم البطاقة أو CVV أو رمز OTP، ولا يُضاف الرصيد إلا بعد تحقق الخادم من نجاح العملية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite
                    )
                }
            }

            if (!gatewayConfigured) {
                Surface(
                    color = AlertAmber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = "بوابة الدفع الفوري بالبطاقة الذهبية غير مربوطة بعد بعقد تاجر وخادم تحقق HTTPS (مثل Chargily Pay / SATIM). يمكنك إضافة رابط البوابة من لوحة الإدارة أو استخدام طريقة بريدي موب أدناه فوراً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                    }
                }
            }

            Button(
                onClick = onPayNow,
                enabled = !isBusy && gatewayConfigured && userProfile?.isFrozen != true,
                colors = ButtonDefaults.buttonColors(
                    containerColor = YuanGold,
                    contentColor = ObsidianBlack,
                    disabledContainerColor = ObsidianSurfaceHigh,
                    disabledContentColor = MutedLavender
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("edahabia_pay_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ObsidianBlack)
                    Spacer(Modifier.width(8.dp))
                    Text("جاري فتح بوابة الدفع...")
                } else {
                    Icon(Icons.Filled.CreditCard, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (gatewayConfigured) "متابعة إلى بوابة الدفع (${selectedPackage.amountDzd} دج)" else "بانتظار تفعيل بوابة التاجر",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun BaridiMobTransferPanel(
    userProfile: UserProfile?,
    appConfig: AppConfig,
    selectedPackage: TopUpPackage,
    paymentReference: String,
    receiptImageUri: Uri?,
    isBusy: Boolean,
    onReferenceChange: (String) -> Unit,
    onPickReceipt: () -> Unit,
    onClearReceipt: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onLaunchBaridiMob: () -> Unit,
    onSubmit: () -> Unit
) {
    val hasPaymentDestination = appConfig.baridiMobRip.isNotBlank() || appConfig.ccpAccountNumber.isNotBlank()

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_baridimob_badge),
                    contentDescription = "بريدي موب",
                    modifier = Modifier.size(40.dp)
                )
                Column {
                    Text("الدفع عبر تطبيق بريدي موب 📱", style = MaterialTheme.typography.titleMedium, color = ElectricLilac)
                    Text("حوّل المبلغ ثم أرسل رقم العملية المرجعي أو صورة الوصل", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                }
            }

            Surface(
                color = ObsidianBlack,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SummaryRow("المبلغ للتحويل:", "${selectedPackage.amountDzd} دج", PureWhite)
                    SummaryRow("الرصيد بعد التأكيد:", "${selectedPackage.yuanAmount} YUAN", YuanGold)
                    SummaryRow("معرّف حسابك:", userProfile?.dramaId.orEmpty().ifBlank { "DR-..." }, ElectricLilac)
                }
            }

            // Admin CCP / RIP Destination Box
            Surface(
                color = DeepVioletContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("بيانات الحساب المستقبِل للتحويل", style = MaterialTheme.typography.labelLarge, color = YuanGold)
                    if (!hasPaymentDestination) {
                        Text(
                            text = "لم تضف الإدارة بيانات RIP أو CCP بعد. يرجى تحديث بيانات التحويل من «لوحة الإدارة ← الإعدادات» قبل إرسال الطلب.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertAmber
                        )
                    } else {
                        if (appConfig.ccpAccountHolder.isNotBlank()) {
                            Text("اسم المستفيد: ${appConfig.ccpAccountHolder}", style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        }
                        if (appConfig.baridiMobRip.isNotBlank()) {
                            CopyableAccountRow(
                                label = "رقم RIP (بريدي موب)",
                                value = appConfig.baridiMobRip,
                                onCopy = { onCopyText("رقم RIP", appConfig.baridiMobRip) }
                            )
                        }
                        if (appConfig.ccpAccountNumber.isNotBlank()) {
                            CopyableAccountRow(
                                label = "رقم الحساب البريدي CCP",
                                value = appConfig.ccpAccountNumber,
                                onCopy = { onCopyText("رقم CCP", appConfig.ccpAccountNumber) }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onLaunchBaridiMob,
                        border = BorderStroke(1.dp, ElectricLilac.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_baridimob_app_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فتح تطبيق بريدي موب للتحويل", color = PureWhite, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            OutlinedTextField(
                value = paymentReference,
                onValueChange = onReferenceChange,
                label = { Text("رقم المرجع / العملية من وصل بريدي موب") },
                placeholder = { Text("مثال: 0014829104 أو رقم الحوالة") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LuminousViolet,
                    unfocusedBorderColor = ObsidianCardBorder,
                    focusedTextColor = PureWhite,
                    unfocusedTextColor = PureWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topup_reference_input")
            )

            // Optional Receipt Upload via zero-permission Photo Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickReceipt,
                    border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_baridimob_receipt_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, tint = YuanGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (receiptImageUri == null) "إرفاق صورة وصل الدفع (اختياري)" else "تغيير صورة الوصل",
                        color = YuanGold
                    )
                }
                if (receiptImageUri != null) {
                    IconButton(onClick = onClearReceipt) {
                        Icon(Icons.Filled.Close, contentDescription = "إزالة الصورة", tint = HeartCrimson)
                    }
                }
            }

            if (receiptImageUri != null) {
                AsyncImage(
                    model = receiptImageUri,
                    contentDescription = "معاينة وصل الدفع",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, FreeEmerald.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                )
            }

            Button(
                onClick = onSubmit,
                enabled = !isBusy && paymentReference.trim().length >= 3 && userProfile?.isFrozen != true,
                colors = ButtonDefaults.buttonColors(containerColor = YuanGold, contentColor = ObsidianBlack),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_topup_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ObsidianBlack)
                    Spacer(Modifier.width(8.dp))
                    Text("جاري إرسال الطلب...")
                } else {
                    Text("إرسال طلب الشحن للمراجعة", fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "تبقى حالة الطلب «قيد المراجعة» ولا يُضاف رصيد YUAN إلا بعد تحقق الإدارة الفعلي من وصول التحويل.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender
            )
        }
    }
}

@Composable
private fun CopyableAccountRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Surface(
        color = ObsidianBlack.copy(alpha = 0.72f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                Text(value, style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ $label", tint = YuanGold)
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedLavender)
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

private fun topUpStatusMeta(status: String) = when (status) {
    "approved" -> Triple("تم الشحن", FreeEmerald, Icons.Filled.CheckCircle)
    "rejected" -> Triple("مرفوض", HeartCrimson, Icons.Filled.Warning)
    "cancelled" -> Triple("ملغى", MutedLavender, Icons.Filled.Cancel)
    "awaiting_gateway" -> Triple("بانتظار البوابة", ElectricLilac, Icons.Filled.CreditCard)
    "under_review" -> Triple("قيد المراجعة", AlertAmber, Icons.Filled.HourglassTop)
    else -> Triple("قيد المراجعة", AlertAmber, Icons.Filled.HourglassTop)
}

@Composable
fun WalletTransactionRow(tx: WalletTransaction) {
    val isDeduction = tx.type == "deduction"
    val isComp = tx.type == "compensation"
    val accentColor = when (tx.type) {
        "deduction" -> YuanGold
        "compensation" -> ElectricLilac
        else -> FreeEmerald
    }
    val icon = when (tx.type) {
        "deduction" -> Icons.Filled.ArrowUpward
        "compensation" -> Icons.Filled.CardGiftcard
        else -> Icons.Filled.ArrowDownward
    }
    val titleText = when {
        isDeduction && tx.episodeTitle.isNotBlank() ->
            "${tx.seriesTitle.ifBlank { "مسلسل" }} • ح${tx.episodeNumber}: ${tx.episodeTitle}"
        isComp -> "رصيد تعويضي من الإدارة"
        else -> "شحن رصيد YUAN"
    }

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(titleText, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                if (tx.reason.isNotBlank()) {
                    Text(tx.reason, style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                }
                Text(
                    text = "التاريخ: ${formatFirestoreDate(tx.createdAt)} • مرجع: ${tx.referenceNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLilac
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isDeduction) "-${tx.amount} YUAN" else "+${tx.amount} YUAN",
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "المتبقي: ${tx.balanceAfter} YUAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite.copy(alpha = 0.85f)
                )
            }
        }
    }
}
