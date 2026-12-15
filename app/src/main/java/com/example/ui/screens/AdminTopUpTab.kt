package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.TopUpRequest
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

fun LazyListScope.adminTopUpManagementTab(
    topUpRequests: List<TopUpRequest>,
    walletTransactions: List<WalletTransaction>,
    searchQuery: String,
    selectedFilter: Int,
    isBusy: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (Int) -> Unit,
    onMarkUnderReview: (TopUpRequest) -> Unit,
    onApproveTopUp: (TopUpRequest) -> Unit,
    onRequestReject: (TopUpRequest) -> Unit,
    onInspectReceipt: (TopUpRequest) -> Unit
) {
    val newCount = topUpRequests.count { it.status == "pending" || it.status == "awaiting_gateway" }
    val reviewCount = topUpRequests.count { it.status == "under_review" }
    val approvedCount = topUpRequests.count { it.status == "approved" }
    val rejectedCount = topUpRequests.count { it.status == "rejected" || it.status == "cancelled" }
    val topUpLedger = walletTransactions.filter { it.type == "topup" }

    item(key = "admin_topup_search_and_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("إدارة الشحن والتحقق المالي 💳", style = MaterialTheme.typography.titleMedium, color = YuanGold)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        label = { Text("بحث بـ DRAMA ID أو رقم الطلب أو المرجع") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricLilac) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "مسح البحث", tint = MutedLavender)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_topup_search_input")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == 0,
                    onClick = { onSelectFilter(0) },
                    label = { Text("الكل (${topUpRequests.size})") }
                )
                FilterChip(
                    selected = selectedFilter == 1,
                    onClick = { onSelectFilter(1) },
                    label = { Text("الجديدة ($newCount)") }
                )
                FilterChip(
                    selected = selectedFilter == 2,
                    onClick = { onSelectFilter(2) },
                    label = { Text("قيد المراجعة ($reviewCount)") }
                )
                FilterChip(
                    selected = selectedFilter == 3,
                    onClick = { onSelectFilter(3) },
                    label = { Text("المقبولة ($approvedCount)") }
                )
                FilterChip(
                    selected = selectedFilter == 4,
                    onClick = { onSelectFilter(4) },
                    label = { Text("المرفوضة ($rejectedCount)") }
                )
                FilterChip(
                    selected = selectedFilter == 5,
                    onClick = { onSelectFilter(5) },
                    label = { Text("سجل الشحن (${topUpLedger.size})") }
                )
            }
        }
    }

    val cleanQuery = searchQuery.trim().lowercase()

    if (selectedFilter == 5) {
        val filteredLedger = topUpLedger.filter { tx ->
            cleanQuery.isBlank() ||
                tx.dramaId.lowercase().contains(cleanQuery) ||
                tx.referenceNumber.lowercase().contains(cleanQuery) ||
                tx.reason.lowercase().contains(cleanQuery)
        }
        if (filteredLedger.isEmpty()) {
            item(key = "empty_topup_ledger") {
                Text("لا توجد عمليات شحن مؤكدة في السجل.", color = MutedLavender)
            }
        } else {
            items(filteredLedger, key = { "ledger_${it.id}" }) { tx ->
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FreeEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${tx.dramaId} • ${tx.referenceNumber}", color = YuanGold, fontWeight = FontWeight.Bold)
                            Text("+${tx.amount} YUAN", color = FreeEmerald, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(tx.reason, style = MaterialTheme.typography.bodySmall, color = PureWhite)
                        Text(
                            text = "الرصيد: ${tx.balanceBefore} → ${tx.balanceAfter} YUAN • ${formatFirestoreDate(tx.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedLavender
                        )
                    }
                }
            }
        }
        return
    }

    val filteredRequests = topUpRequests.filter { req ->
        val matchesTab = when (selectedFilter) {
            1 -> req.status == "pending" || req.status == "awaiting_gateway"
            2 -> req.status == "under_review"
            3 -> req.status == "approved"
            4 -> req.status == "rejected" || req.status == "cancelled"
            else -> true
        }
        val matchesQuery = cleanQuery.isBlank() ||
            req.dramaId.lowercase().contains(cleanQuery) ||
            req.requestNumber.lowercase().contains(cleanQuery) ||
            req.id.lowercase().contains(cleanQuery) ||
            req.paymentReference.lowercase().contains(cleanQuery) ||
            req.userName.lowercase().contains(cleanQuery) ||
            req.userEmail.lowercase().contains(cleanQuery)
        matchesTab && matchesQuery
    }

    if (filteredRequests.isEmpty()) {
        item(key = "no_matching_topup_requests") {
            Text("لا توجد طلبات شحن مطابقة للتصفية الحالية.", color = MutedLavender)
        }
    } else {
        items(filteredRequests, key = { it.id }) { req ->
            val isEdahabia = req.paymentMethod.contains("Edahabia", ignoreCase = true)
            val (statusLabel, statusColor) = when (req.status) {
                "approved" -> "تم الشحن ✓" to FreeEmerald
                "rejected" -> "مرفوض" to HeartCrimson
                "cancelled" -> "ملغى" to MutedLavender
                "under_review" -> "قيد المراجعة" to AlertAmber
                "awaiting_gateway" -> "بانتظار البوابة" to ElectricLilac
                else -> "جديد • بانتظار التأكيد" to AlertAmber
            }
            val canProcess = req.status in setOf("pending", "under_review", "awaiting_gateway")

            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (canProcess) AlertAmber.copy(alpha = 0.45f) else ObsidianCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(
                                    if (isEdahabia) R.drawable.ic_edahabia_badge else R.drawable.ic_baridimob_badge
                                ),
                                contentDescription = req.paymentMethod,
                                modifier = Modifier.size(34.dp)
                            )
                            Column {
                                Text("${req.userName} (${req.userEmail})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                Text(
                                    text = "DRAMA ID: ${req.dramaId.ifBlank { "غير متوفر" }} • طلب: ${req.requestNumber.ifBlank { req.id.take(10) }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = YuanGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            color = statusColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "${req.packageTitle.ifBlank { "باقة شحن" }} • ${req.amountDzd} دج ← ${req.yuanAmount} YUAN",
                        style = MaterialTheme.typography.bodyMedium,
                        color = YuanGold,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "الطريقة: ${req.paymentMethod} • المرجع: ${req.paymentReference}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricLilac
                    )
                    Text(
                        text = "تاريخ الطلب: ${formatFirestoreDate(req.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedLavender
                    )
                    if (req.adminNote.isNotBlank()) {
                        Text(
                            text = "ملاحظة: ${req.adminNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (req.status == "rejected") HeartCrimson else ElectricLilac
                        )
                    }

                    if (req.receiptUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onInspectReceipt(req) },
                            border = BorderStroke(1.dp, LuminousViolet.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = ElectricLilac, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشاهدة إثبات الدفع المرفق", color = ElectricLilac)
                        }
                    }

                    if (canProcess) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (req.status != "under_review") {
                                OutlinedButton(
                                    onClick = { onMarkUnderReview(req) },
                                    enabled = !isBusy,
                                    border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.7f)),
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مراجعة", color = AlertAmber)
                                }
                            }
                            Button(
                                onClick = { onApproveTopUp(req) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = FreeEmerald, contentColor = ObsidianBlack),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("approve_topup_${req.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("قبول وشحن", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRequestReject(req) },
                                enabled = !isBusy,
                                border = BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("reject_topup_${req.id}")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, tint = HeartCrimson, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("رفض", color = HeartCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminTopUpRejectDialog(
    request: TopUpRequest,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember(request.id) { mutableStateOf("لم يصل المبلغ أو مرجع الدفع غير مطابق") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceHigh,
        title = { Text("رفض طلب الشحن", color = HeartCrimson) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "طلب ${request.requestNumber.ifBlank { request.id }} • ${request.dramaId} (${request.amountDzd} دج)",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الرفض (يظهر للزبون)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason) },
                enabled = !isBusy && reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = HeartCrimson, contentColor = PureWhite),
                modifier = Modifier.testTag("confirm_reject_topup_button")
            ) {
                Text("تأكيد الرفض")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = MutedLavender)
            }
        }
    )
}

@Composable
fun AdminReceiptInspectionDialog(
    request: TopUpRequest,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceHigh,
        title = { Text("فحص إثبات الدفع", color = PureWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = AlertAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = "تحذير أمني: لا تعتمد على صورة الوصل وحدها. تحقق أولاً من وصول المبلغ الفعلي إلى حساب CCP أو تطبيق بريدي موب بالمرجع ${request.paymentReference}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                    }
                }
                AsyncImage(
                    model = request.receiptUrl,
                    contentDescription = "صورة وصل الشحن",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 380.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = ElectricLilac)
            }
        }
    )
}
