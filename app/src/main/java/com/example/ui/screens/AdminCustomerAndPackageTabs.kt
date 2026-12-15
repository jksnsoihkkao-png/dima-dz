package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.model.TopUpPackage
import com.example.data.model.TopUpRequest
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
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
import com.example.ui.theme.YuanGold

fun LazyListScope.adminCustomersAndSearchTab(
    users: List<UserProfile>,
    searchedAdminUser: UserProfile?,
    topUpRequests: List<TopUpRequest>,
    walletTransactions: List<WalletTransaction>,
    searchQuery: String,
    selectedUserId: String?,
    isBusy: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchByDramaId: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectUser: (String?) -> Unit,
    onAddCompensation: (String, Long, String) -> Unit,
    onSetUserFreeze: (String, Boolean, String) -> Unit
) {
    item(key = "customer_search_box") {
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("البحث عن زبون بواسطة DRAMA ID", style = MaterialTheme.typography.titleMedium, color = YuanGold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        label = { Text("DR-XXXXXXXX أو الاسم") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_search_drama_id_input")
                    )
                    Button(
                        onClick = { onSearchByDramaId(searchQuery) },
                        enabled = !isBusy && searchQuery.trim().isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                        modifier = Modifier.testTag("admin_search_drama_id_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "بحث")
                    }
                    if (searchQuery.isNotBlank() || searchedAdminUser != null || selectedUserId != null) {
                        IconButton(onClick = {
                            onSearchQueryChange("")
                            onSelectUser(null)
                            onClearSearch()
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "مسح", tint = MutedLavender)
                        }
                    }
                }
            }
        }
    }

    val targetId = selectedUserId ?: searchedAdminUser?.userId
    val activeCustomer: UserProfile? = targetId?.let { id ->
        users.firstOrNull { it.userId == id } ?: searchedAdminUser
    }

    if (activeCustomer != null) {
        item(key = "customer_inspector_${activeCustomer.userId}") {
            AdminCustomerInspectorCard(
                customer = activeCustomer,
                customerTopUps = topUpRequests.filter { it.userId == activeCustomer.userId },
                customerTransactions = walletTransactions.filter { it.userId == activeCustomer.userId },
                isBusy = isBusy,
                onClose = {
                    onSelectUser(null)
                    onClearSearch()
                },
                onAddCompensation = onAddCompensation,
                onSetUserFreeze = onSetUserFreeze
            )
        }
    }

    val filteredUsers = users.filter { usr ->
        val q = searchQuery.trim().lowercase()
        q.isBlank() ||
            usr.dramaId.lowercase().contains(q) ||
            usr.displayName.lowercase().contains(q) ||
            usr.email.lowercase().contains(q)
    }

    if (filteredUsers.isEmpty()) {
        item(key = "no_matching_users") {
            Text("لا يوجد زبائن مطابقون للبحث.", color = MutedLavender)
        }
    } else {
        items(filteredUsers, key = { it.userId }) { usr ->
            val isSelected = activeCustomer?.userId == usr.userId
            Surface(
                color = if (isSelected) DeepVioletContainer else ObsidianSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        usr.isFrozen -> HeartCrimson.copy(alpha = 0.7f)
                        isSelected -> YuanGold
                        else -> ObsidianCardBorder
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectUser(usr.userId) }
                    .testTag("admin_user_card_${usr.userId}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = usr.dramaId.ifBlank { "بدون ID" },
                                style = MaterialTheme.typography.labelLarge,
                                color = YuanGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (usr.isFrozen) "مجمد" else "نشط",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (usr.isFrozen) HeartCrimson else FreeEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text("${usr.displayName.ifBlank { "زبون" }} • ${usr.email}", style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        Text(
                            text = "الرصيد: ${formatCompactCount(usr.yuanBalance)} YUAN • المصروف: ${formatCompactCount(usr.yuanSpent)} YUAN",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricLilac
                        )
                    }
                    OutlinedButton(onClick = { onSelectUser(usr.userId) }) {
                        Text("التفاصيل", color = PureWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCustomerInspectorCard(
    customer: UserProfile,
    customerTopUps: List<TopUpRequest>,
    customerTransactions: List<WalletTransaction>,
    isBusy: Boolean,
    onClose: () -> Unit,
    onAddCompensation: (String, Long, String) -> Unit,
    onSetUserFreeze: (String, Boolean, String) -> Unit
) {
    var compAmountText by remember(customer.userId) { mutableStateOf("") }
    var compReasonText by remember(customer.userId) { mutableStateOf("") }
    var freezeReasonText by remember(customer.userId, customer.frozenReason) {
        mutableStateOf(customer.frozenReason.ifBlank { "مخالفة سياسات التطبيق" })
    }
    var ledgerFilter by remember(customer.userId) { mutableIntStateOf(0) }

    val deductions = remember(customerTransactions) {
        customerTransactions.filter { it.type == "deduction" }
    }

    Surface(
        color = ObsidianSurfaceHigh,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (customer.isFrozen) HeartCrimson else YuanGold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ملف الزبون: ${customer.dramaId}",
                        style = MaterialTheme.typography.titleLarge,
                        color = YuanGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("${customer.displayName} (${customer.email})", style = MaterialTheme.typography.bodySmall, color = PureWhite)
                    Text("تاريخ التسجيل: ${formatFirestoreDate(customer.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق الملف", tint = MutedLavender)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = ObsidianBlack,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("الرصيد الحالي", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                        Text("${formatCompactCount(customer.yuanBalance)} YUAN", style = MaterialTheme.typography.titleMedium, color = YuanGold, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    color = ObsidianBlack,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("المستهلك", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                        Text("${formatCompactCount(customer.yuanSpent)} YUAN", style = MaterialTheme.typography.titleMedium, color = ElectricLilac, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Compensation Balance Form
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, FreeEmerald.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = FreeEmerald, modifier = Modifier.size(18.dp))
                        Text("إضافة رصيد تعويضي مع تسجيل السبب", style = MaterialTheme.typography.titleSmall, color = FreeEmerald)
                    }
                    OutlinedTextField(
                        value = compAmountText,
                        onValueChange = { compAmountText = it.filter(Char::isDigit) },
                        label = { Text("كمية YUAN التعويضية") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_compensation_amount_input")
                    )
                    OutlinedTextField(
                        value = compReasonText,
                        onValueChange = { compReasonText = it },
                        label = { Text("سبب التعويض (إجباري)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_compensation_reason_input")
                    )
                    Button(
                        onClick = {
                            val amt = compAmountText.toLongOrNull() ?: 0L
                            if (amt > 0L && compReasonText.trim().length >= 3) {
                                onAddCompensation(customer.userId, amt, compReasonText.trim())
                                compAmountText = ""
                                compReasonText = ""
                            }
                        },
                        enabled = !isBusy && (compAmountText.toLongOrNull() ?: 0L) > 0L && compReasonText.trim().length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = FreeEmerald, contentColor = ObsidianBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_compensation_submit_button")
                    ) {
                        Text("إضافة الرصيد التعويضي وتوثيقه", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Account Freeze / Unfreeze Section
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (customer.isFrozen) FreeEmerald.copy(alpha = 0.5f) else HeartCrimson.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (customer.isFrozen) Icons.Filled.CheckCircle else Icons.Filled.Block,
                            contentDescription = null,
                            tint = if (customer.isFrozen) FreeEmerald else HeartCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (customer.isFrozen) "الحساب مجمد حالياً" else "تجميد الحساب المخالف",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (customer.isFrozen) HeartCrimson else PureWhite
                        )
                    }
                    if (!customer.isFrozen) {
                        OutlinedTextField(
                            value = freezeReasonText,
                            onValueChange = { freezeReasonText = it },
                            label = { Text("سبب التجميد") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            onSetUserFreeze(customer.userId, !customer.isFrozen, freezeReasonText.trim())
                        },
                        enabled = !isBusy && (customer.isFrozen || freezeReasonText.trim().length >= 3),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (customer.isFrozen) FreeEmerald else HeartCrimson,
                            contentColor = if (customer.isFrozen) ObsidianBlack else PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_freeze_toggle_button")
                    ) {
                        Text(
                            text = if (customer.isFrozen) "فك تجميد الحساب" else "تجميد الحساب فوراً",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Customer Ledger Tabs (Top-Ups / Deductions / Full Transactions)
            Text("سجل الزبون", style = MaterialTheme.typography.titleSmall, color = ElectricLilac)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = ledgerFilter == 0,
                    onClick = { ledgerFilter = 0 },
                    label = { Text("الشحن (${customerTopUps.size})") }
                )
                FilterChip(
                    selected = ledgerFilter == 1,
                    onClick = { ledgerFilter = 1 },
                    label = { Text("الخصم (${deductions.size})") }
                )
                FilterChip(
                    selected = ledgerFilter == 2,
                    onClick = { ledgerFilter = 2 },
                    label = { Text("الكل (${customerTransactions.size})") }
                )
            }

            when (ledgerFilter) {
                0 -> {
                    if (customerTopUps.isEmpty()) {
                        Text("لا توجد طلبات شحن لهذا الزبون.", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                    } else {
                        customerTopUps.take(15).forEach { req ->
                            Surface(color = ObsidianBlack, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${req.packageTitle} (+${req.yuanAmount} YUAN • ${req.amountDzd} دج)", color = YuanGold, style = MaterialTheme.typography.labelLarge)
                                    Text("الحالة: ${req.status} • المرجع: ${req.paymentReference}", color = PureWhite, style = MaterialTheme.typography.bodySmall)
                                    Text(formatFirestoreDate(req.createdAt), color = MutedLavender, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (deductions.isEmpty()) {
                        Text("لا توجد عمليات خصم لهذا الزبون.", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                    } else {
                        deductions.take(20).forEach { tx ->
                            Surface(color = ObsidianBlack, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${tx.seriesTitle} • ح${tx.episodeNumber}: ${tx.episodeTitle}", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                                    Text("-${tx.amount} YUAN • المتبقي: ${tx.balanceAfter} YUAN", color = AlertAmber, style = MaterialTheme.typography.bodySmall)
                                    Text("${formatFirestoreDate(tx.createdAt)} • ${tx.referenceNumber}", color = MutedLavender, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (customerTransactions.isEmpty()) {
                        Text("لا توجد معاملات مسجلة لهذا الزبون.", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                    } else {
                        customerTransactions.take(25).forEach { tx ->
                            val isCredit = tx.type != "deduction"
                            Surface(color = ObsidianBlack, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = when (tx.type) {
                                            "topup" -> "شحن: +${tx.amount} YUAN"
                                            "compensation" -> "تعويض: +${tx.amount} YUAN"
                                            else -> "خصم مشاهدة: -${tx.amount} YUAN"
                                        },
                                        color = if (isCredit) FreeEmerald else AlertAmber,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (tx.reason.isNotBlank()) {
                                        Text(tx.reason, color = PureWhite, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        text = "الرصيد: ${tx.balanceBefore} → ${tx.balanceAfter} YUAN • ${formatFirestoreDate(tx.createdAt)} • ${tx.referenceNumber}",
                                        color = MutedLavender,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun LazyListScope.adminPackagesTab(
    packages: List<TopUpPackage>,
    isBusy: Boolean,
    onSavePackage: (String?, String, String, Long, Long, Boolean, Long, () -> Unit) -> Unit,
    onDeletePackage: (String) -> Unit,
    onSeedDefaultPackages: () -> Unit
) {
    item(key = "admin_package_editor") {
        var editingId by remember { mutableStateOf<String?>(null) }
        var titleInput by remember { mutableStateOf("") }
        var subtitleInput by remember { mutableStateOf("") }
        var dzdInput by remember { mutableStateOf("") }
        var yuanInput by remember { mutableStateOf("") }
        var sortInput by remember { mutableStateOf((packages.size + 1).toString()) }
        var activeSwitch by remember { mutableStateOf(true) }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingId == null) "إضافة باقة شحن جديدة 🪙" else "تعديل باقة الشحن",
                            style = MaterialTheme.typography.titleMedium,
                            color = YuanGold
                        )
                        if (editingId != null) {
                            OutlinedButton(onClick = {
                                editingId = null
                                titleInput = ""
                                subtitleInput = ""
                                dzdInput = ""
                                yuanInput = ""
                            }) {
                                Text("إلغاء التعديل")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("عنوان الباقة (مثال: باقة التميز)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subtitleInput,
                        onValueChange = { subtitleInput = it },
                        label = { Text("وصف مختصر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dzdInput,
                            onValueChange = { dzdInput = it.filter(Char::isDigit) },
                            label = { Text("السعر (دج)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = yuanInput,
                            onValueChange = { yuanInput = it.filter(Char::isDigit) },
                            label = { Text("الرصيد (YUAN)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sortInput,
                            onValueChange = { sortInput = it.filter(Char::isDigit) },
                            label = { Text("الترتيب") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الباقة مفعّلة للزبائن", color = PureWhite)
                        Switch(checked = activeSwitch, onCheckedChange = { activeSwitch = it })
                    }
                    Button(
                        onClick = {
                            val dzd = dzdInput.toLongOrNull() ?: 0L
                            val yuan = yuanInput.toLongOrNull() ?: 0L
                            val sort = sortInput.toLongOrNull() ?: (packages.size + 1L)
                            if (dzd > 0L && yuan > 0L) {
                                val finalTitle = titleInput.trim().ifBlank { "باقة $yuan YUAN" }
                                val finalSub = subtitleInput.trim().ifBlank { "$dzd دج مقابل $yuan YUAN" }
                                onSavePackage(editingId, finalTitle, finalSub, dzd, yuan, activeSwitch, sort) {
                                    editingId = null
                                    titleInput = ""
                                    subtitleInput = ""
                                    dzdInput = ""
                                    yuanInput = ""
                                }
                            }
                        },
                        enabled = !isBusy && (dzdInput.toLongOrNull() ?: 0L) > 0L && (yuanInput.toLongOrNull() ?: 0L) > 0L,
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AddCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (editingId == null) "حفظ الباقة الجديدة" else "تحديث الباقة")
                    }
                }
            }

            if (packages.isEmpty()) {
                OutlinedButton(
                    onClick = onSeedDefaultPackages,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("استعادة الباقات الافتراضية (150 إلى 2000 دج)")
                }
            }

            packages.forEach { pkg ->
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (pkg.active) ObsidianCardBorder else HeartCrimson.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(pkg.title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Text(
                                text = "${pkg.amountDzd} دج → ${pkg.yuanAmount} YUAN • ${if (pkg.active) "مفعّلة" else "مخفية"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = YuanGold
                            )
                            if (pkg.subtitle.isNotBlank()) {
                                Text(pkg.subtitle, style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                            }
                        }
                        Row {
                            IconButton(onClick = {
                                editingId = pkg.id
                                titleInput = pkg.title
                                subtitleInput = pkg.subtitle
                                dzdInput = pkg.amountDzd.toString()
                                yuanInput = pkg.yuanAmount.toString()
                                sortInput = pkg.sortOrder.toString()
                                activeSwitch = pkg.active
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل الباقة", tint = ElectricLilac)
                            }
                            IconButton(onClick = { onDeletePackage(pkg.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف الباقة", tint = HeartCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}
