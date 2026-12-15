package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Channel
import com.example.data.model.Series
import com.example.data.model.UserProfile
import com.example.ui.components.CustomerIdentityCard
import com.example.ui.components.SeriesPosterCard
import com.example.ui.components.YuanCoinSymbol
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatFirestoreDate
import com.example.ui.theme.DeepVioletContainer
import com.example.ui.theme.ElectricLilac
import com.example.ui.theme.HeartCrimson
import com.example.ui.theme.LuminousViolet
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.PureWhite
import com.example.ui.theme.YuanGold

/**
 * Viewer account hub ("حسابي").
 * Regular users have viewer permissions only (watch, purchase, save, heart).
 * Only the single main Admin sees shortcuts to Publishing Studio and Admin Panel.
 */
@Composable
fun AccountScreen(
    userProfile: UserProfile?,
    isAdmin: Boolean,
    savedCount: Int,
    purchasesCount: Int,
    watchedCount: Int,
    onOpenStudio: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenWallet: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "حسابي",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isAdmin) "حساب المدير الرئيسي لـ DRAMA AI" else "بطاقة الزبون ومحفظة المشاهدة",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isAdmin) YuanGold else ElectricLilac
                )
            }
        }

        item {
            CustomerIdentityCard(
                userProfile = userProfile,
                onCopied = { copiedId ->
                    onNotify("تم نسخ معرّف الزبون: $copiedId")
                }
            )
        }

        item {
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        YuanCoinSymbol(size = 28.dp)
                        Column {
                            Text("رصيد YUAN الحالي", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
                            Text(
                                text = "${formatCompactCount(userProfile?.yuanBalance ?: 0L)} YUAN",
                                style = MaterialTheme.typography.titleLarge,
                                color = YuanGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Button(
                        onClick = onOpenWallet,
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("المحفظة والشحن")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccountStatBox("المحفوظة", savedCount.toString(), Modifier.weight(1f))
                AccountStatBox("المشتريات", purchasesCount.toString(), Modifier.weight(1f))
                AccountStatBox("المشاهدات", watchedCount.toString(), Modifier.weight(1f))
            }
        }

        if (isAdmin) {
            item {
                Surface(
                    color = DeepVioletContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, YuanGold.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "صلاحيات المدير الرئيسي الحصرية 👑",
                            style = MaterialTheme.typography.titleMedium,
                            color = YuanGold,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = onOpenStudio,
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("account_studio_button")
                        ) {
                            Icon(Icons.Filled.MovieCreation, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("استوديو النشر 🎬", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenAdmin,
                            border = BorderStroke(1.dp, YuanGold),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("account_admin_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = YuanGold)
                            Spacer(Modifier.width(8.dp))
                            Text("لوحة تحكم المدير", color = YuanGold)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "البريد: ${userProfile?.email ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedLavender
                    )
                    Text(
                        text = "تاريخ إنشاء الحساب: ${formatFirestoreDate(userProfile?.createdAt)} • المستهلك: ${formatCompactCount(userProfile?.yuanSpent ?: 0L)} YUAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricLilac
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = HeartCrimson)
                        Spacer(Modifier.width(8.dp))
                        Text("تسجيل الخروج", color = HeartCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = ElectricLilac, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedLavender)
        }
    }
}

/**
 * Read-only official studio channel showcase when opened from a Series card.
 */
@Composable
fun PublicChannelScreen(
    channel: Channel?,
    isFollowing: Boolean,
    channelSeries: List<Series>,
    onBack: () -> Unit,
    onToggleFollow: (Channel) -> Unit,
    onOpenSeries: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (channel != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    if (channel.coverUrl.isNotBlank()) {
                        AsyncImage(
                            model = channel.coverUrl,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = painterResource(R.drawable.img_cinema_hero)
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.img_cinema_hero),
                            contentDescription = channel.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, ObsidianBlack)))
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.65f))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = PureWhite)
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_drama_ai_emblem),
                            contentDescription = channel.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .border(2.dp, LuminousViolet, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(channel.name, style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                            Text(
                                "${formatCompactCount(channel.followersCount)} متابع • ${channelSeries.size} مسلسل",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricLilac
                            )
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (channel.description.isNotBlank()) {
                        Text(channel.description, style = MaterialTheme.typography.bodyMedium, color = MutedLavender)
                    }
                    Button(
                        onClick = { onToggleFollow(channel) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowing) ObsidianSurfaceHigh else LuminousViolet
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isFollowing) "متابَع" else "متابعة القناة")
                    }
                }
            }

            item {
                Text(
                    text = "المسلسلات المنشورة (${channelSeries.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            if (channelSeries.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد مسلسلات منشورة في هذه القناة حتى الآن.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLavender,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                items(channelSeries.chunked(2)) { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { series ->
                            SeriesPosterCard(
                                series = series,
                                onClick = { onOpenSeries(series.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("جاري تحميل معلومات القناة...", color = MutedLavender)
                    OutlinedButton(onClick = onBack) { Text("عودة") }
                }
            }
        }
    }
}
