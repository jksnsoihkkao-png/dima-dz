package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.data.model.UserProfile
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
import com.example.ui.theme.YuanGoldDark
import com.example.ui.theme.YuanSilver
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

fun formatCompactCount(count: Long): String {
    return NumberFormat.getNumberInstance(Locale.US).format(count)
}

fun formatFirestoreDate(timestamp: Timestamp?): String {
    if (timestamp == null) return "الآن"
    val sdf = SimpleDateFormat("yyyy/MM/dd • HH:mm", Locale.US)
    return sdf.format(timestamp.toDate())
}

@Composable
fun YuanCoinSymbol(
    size: Dp = 26.dp,
    showFiftyText: Boolean = true
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(
                brush = Brush.linearGradient(listOf(YuanGold, YuanGoldDark, YuanGold)),
                radius = radius,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White, YuanSilver, Color(0xFFB8C4D4))),
                radius = radius * 0.74f,
                center = center
            )
            drawCircle(
                color = YuanGoldDark.copy(alpha = 0.6f),
                radius = radius * 0.88f,
                center = center,
                style = Stroke(width = radius * 0.08f)
            )
        }
        if (showFiftyText) {
            Text(
                text = "50",
                color = Color(0xFF2B2312),
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.34f).sp
            )
        }
    }
}

@Composable
fun YuanBalancePill(
    balance: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("yuan_balance_pill"),
        color = DeepVioletContainer.copy(alpha = 0.9f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, YuanGold.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            YuanCoinSymbol(size = 22.dp, showFiftyText = true)
            Text(
                text = "${formatCompactCount(balance)} YUAN",
                style = MaterialTheme.typography.labelMedium,
                color = YuanGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CustomerIdentityCard(
    userProfile: UserProfile?,
    modifier: Modifier = Modifier,
    onCopied: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var copiedRecently by remember { mutableStateOf(false) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(2000)
            copiedRecently = false
        }
    }

    val dramaIdText = userProfile?.dramaId?.takeIf { it.isNotBlank() } ?: "جاري التخصيص..."
    val isFrozen = userProfile?.isFrozen == true

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isFrozen) HeartCrimson.copy(alpha = 0.8f) else LuminousViolet.copy(alpha = 0.5f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            ObsidianSurfaceHigh,
                            DeepVioletContainer.copy(alpha = 0.55f),
                            ObsidianSurface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!userProfile?.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userProfile?.photoUrl,
                        contentDescription = userProfile?.displayName ?: "صورة الحساب",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, YuanGold, CircleShape),
                        error = painterResource(R.drawable.ic_drama_ai_emblem)
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.ic_drama_ai_emblem),
                        contentDescription = "صورة الحساب",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, YuanGold, CircleShape)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = userProfile?.displayName?.ifBlank { "زبون DRAMA AI" } ?: "زبون DRAMA AI",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (isFrozen) Icons.Filled.Block else Icons.Filled.VerifiedUser,
                            contentDescription = if (isFrozen) "حساب مجمد" else "حساب موثق",
                            tint = if (isFrozen) HeartCrimson else FreeEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = userProfile?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavender,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "تاريخ الإنشاء: ${formatFirestoreDate(userProfile?.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricLilac
                    )
                }
            }

            // Immutable DRAMA ID Pill with Copy Button
            Surface(
                color = ObsidianBlack.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, YuanGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("معرّف الزبون الدائم • DRAMA ID", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                        Text(
                            text = dramaIdText,
                            style = MaterialTheme.typography.titleLarge,
                            color = YuanGold,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("customer_drama_id_text")
                        )
                    }
                    Button(
                        onClick = {
                            if (userProfile?.dramaId?.isNotBlank() == true) {
                                clipboard.setText(AnnotatedString(userProfile.dramaId))
                                copiedRecently = true
                                onCopied(userProfile.dramaId)
                            }
                        },
                        enabled = userProfile?.dramaId?.isNotBlank() == true,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (copiedRecently) FreeEmerald else DeepVioletContainer,
                            contentColor = if (copiedRecently) ObsidianBlack else PureWhite
                        ),
                        modifier = Modifier.testTag("copy_drama_id_button")
                    ) {
                        Icon(
                            imageVector = if (copiedRecently) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = "نسخ ID",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copiedRecently) "تم النسخ" else "نسخ ID", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isFrozen) {
                Surface(
                    color = HeartCrimson.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = HeartCrimson)
                        Column {
                            Text("الحساب مجمد لمخالفة السياسات", style = MaterialTheme.typography.labelLarge, color = HeartCrimson)
                            if (!userProfile?.frozenReason.isNullOrBlank()) {
                                Text(userProfile!!.frozenReason, style = MaterialTheme.typography.bodySmall, color = PureWhite)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeriesPosterCard(
    series: Series,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(168.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianSurfaceHigh)
            .border(1.dp, ObsidianCardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("series_card_${series.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
            ) {
                if (series.coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = series.coverUrl,
                        contentDescription = series.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = painterResource(R.drawable.img_cinema_hero),
                        placeholder = painterResource(R.drawable.img_cinema_hero)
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
                                    Color.Transparent,
                                    Color.Transparent,
                                    ObsidianBlack.copy(alpha = 0.92f)
                                )
                            )
                        )
                )

                Surface(
                    color = RoyalPurple.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${series.episodesCount} حلقة",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.65f))
                        .border(1.dp, LuminousViolet.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = ElectricLilac,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = series.channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricLilac,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = MutedLavender, modifier = Modifier.size(13.dp))
                            Text(formatCompactCount(series.viewsCount), style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = HeartCrimson, modifier = Modifier.size(13.dp))
                            Text(formatCompactCount(series.heartsCount), style = MaterialTheme.typography.labelSmall, color = PureWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeartGoalProgressCard(
    heartsCount: Long,
    heartGoal: Long,
    modifier: Modifier = Modifier
) {
    val safeGoal = heartGoal.coerceAtLeast(1L)
    val progress = (heartsCount.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ObsidianSurfaceHigh,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = HeartCrimson, modifier = Modifier.size(18.dp))
                    Text("هدف القلوب للمسلسل", style = MaterialTheme.typography.labelLarge, color = PureWhite)
                }
                Text(
                    text = "${formatCompactCount(heartsCount)} / ${formatCompactCount(safeGoal)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricLilac,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = HeartCrimson,
                trackColor = ObsidianBlack
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (heartsCount >= safeGoal) "تم تحقيق هدف القلوب بنجاح!" else "تفاعل بالقلب لدعم المسلسل نحو الهدف",
                style = MaterialTheme.typography.bodySmall,
                color = if (heartsCount >= safeGoal) FreeEmerald else MutedLavender
            )
        }
    }
}

@Composable
fun PurchaseEpisodeDialog(
    episode: Episode,
    userBalance: Long,
    isFrozen: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmPurchase: () -> Unit,
    onGoToWallet: () -> Unit
) {
    val hasEnough = userBalance >= episode.priceYuan
    val remaining = (userBalance - episode.priceYuan).coerceAtLeast(0L)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceHigh,
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(DeepVioletContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFrozen) Icons.Filled.Block else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (isFrozen) HeartCrimson else YuanGold,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = "مشاهدة الحلقة ${episode.episodeNumber}",
                style = MaterialTheme.typography.headlineSmall,
                color = PureWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${episode.seriesTitle} — ${episode.title}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = ElectricLilac
                )
                Surface(
                    color = ObsidianBlack,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("سعر المشاهدة:", style = MaterialTheme.typography.bodyMedium, color = MutedLavender)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                YuanCoinSymbol(size = 20.dp)
                                Text("${episode.priceYuan} YUAN", style = MaterialTheme.typography.titleMedium, color = YuanGold)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("رصيدك الحالي:", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                            Text(
                                text = "$userBalance YUAN",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasEnough) FreeEmerald else HeartCrimson
                            )
                        }
                        if (hasEnough && !isFrozen) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("الرصيد المتبقي بعد الخصم:", style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                                Text(
                                    text = "$remaining YUAN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = YuanGold
                                )
                            }
                        }
                    }
                }
                when {
                    isFrozen -> {
                        Text(
                            text = "لا يمكن المشاهدة أو الخصم لأن هذا الحساب مجمد حالياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HeartCrimson
                        )
                    }
                    !hasEnough -> {
                        Text(
                            text = "رصيدك غير كافٍ لمشاهدة هذه الحلقة. يرجى شحن محفظتك بعملة YUAN أولاً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HeartCrimson
                        )
                    }
                    else -> {
                        Text(
                            text = "يتم الخصم مرة واحدة لهذه الجلسة (لن يتم الخصم مجدداً عند إعادة التحميل أو انقطاع الاتصال أثناء المشاهدة).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedLavender
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isFrozen) {
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = HeartCrimson)) {
                    Text("إغلاق")
                }
            } else if (hasEnough) {
                Button(
                    onClick = onConfirmPurchase,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                    modifier = Modifier.testTag("confirm_purchase_button")
                ) {
                    Text("تأكيد الخصم والمشاهدة")
                }
            } else {
                Button(
                    onClick = onGoToWallet,
                    colors = ButtonDefaults.buttonColors(containerColor = YuanGold, contentColor = ObsidianBlack),
                    modifier = Modifier.testTag("go_to_wallet_from_dialog")
                ) {
                    Text("شحن رصيد YUAN", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!isFrozen) {
                OutlinedButton(onClick = onDismiss) {
                    Text("إلغاء", color = MutedLavender)
                }
            }
        }
    )
}

object ShareUtils {
    fun shareSeries(context: Context, series: Series) {
        val deepLink = "https://drama-ai.app/series/${series.id}"
        val appScheme = "dramaai://series/${series.id}"
        val message = buildString {
            append("🎬 ${series.title}\n")
            append("لمتابعة هذا المسلسل ومشاهدة جميع الحلقات، اضغط على الرابط أو حمّل تطبيق DRAMA AI:\n")
            append("$deepLink\n")
            append("رابط فتح مباشر داخل التطبيق: $appScheme")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, series.title)
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة المسلسل"))
    }

    fun shareEpisode(context: Context, episode: Episode) {
        val deepLink = "https://drama-ai.app/series/${episode.seriesId}"
        val message = buildString {
            append("🎬 ${episode.seriesTitle} - الحلقة ${episode.episodeNumber}: ${episode.title}\n")
            append("لمتابعة هذا المسلسل ومشاهدة جميع الحلقات، اضغط على الرابط أو حمّل تطبيق DRAMA AI:\n")
            append(deepLink)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, episode.title)
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الحلقة"))
    }
}
