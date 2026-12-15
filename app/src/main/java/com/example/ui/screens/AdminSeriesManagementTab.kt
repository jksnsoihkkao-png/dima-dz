package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.ui.components.formatCompactCount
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

fun LazyListScope.adminSeriesAndEpisodesTab(
    seriesList: List<Series>,
    episodes: List<Episode>,
    isBusy: Boolean,
    onOpenStudioForSeries: (String?) -> Unit,
    onRequestEditSeries: (Series) -> Unit,
    onRequestDeleteSeries: (Series) -> Unit,
    onRequestEditEpisode: (Episode) -> Unit,
    onToggleEpisodeVisibility: (Episode) -> Unit,
    onRequestDeleteEpisode: (Episode) -> Unit
) {
    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "إدارة المسلسلات والحلقات (${seriesList.size})",
                style = MaterialTheme.typography.titleMedium,
                color = ElectricLilac
            )
            Button(
                onClick = { onOpenStudioForSeries(null) },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("admin_tab_open_studio")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("استوديو النشر", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    if (seriesList.isEmpty()) {
        item {
            Text("لا توجد مسلسلات منشورة حتى الآن.", color = MutedLavender)
        }
    } else {
        items(seriesList, key = { it.id }) { ser ->
            val seriesEpisodes = remember(ser.id, episodes) {
                episodes.filter { it.seriesId == ser.id }
                    .sortedWith(
                        compareBy<Episode> { it.episodeNumber }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                    )
            }
            var expanded by remember(ser.id) { mutableStateOf(true) }

            Surface(
                color = ObsidianSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = ser.coverUrl,
                            contentDescription = ser.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 56.dp, height = 74.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeepVioletContainer)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = DeepVioletContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        ser.id,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricLilac,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = when (ser.status) {
                                        "published" -> "منشور"
                                        "draft" -> "مسودة"
                                        else -> "محذوف"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ser.status == "published") FreeEmerald else AlertAmber
                                )
                            }
                            Text(
                                ser.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${ser.category} • ${seriesEpisodes.size} حلقة • ${formatCompactCount(ser.heartsCount)} / ${formatCompactCount(ser.heartGoal)} قلب",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedLavender
                            )
                        }
                    }

                    // Series Actions Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onRequestEditSeries(ser) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElectricLilac)
                            Spacer(Modifier.width(4.dp))
                            Text("تعديل", style = MaterialTheme.typography.labelSmall, color = ElectricLilac)
                        }
                        OutlinedButton(
                            onClick = { onOpenStudioForSeries(ser.id) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = FreeEmerald)
                            Spacer(Modifier.width(4.dp))
                            Text("إضافة حلقة", style = MaterialTheme.typography.labelSmall, color = FreeEmerald)
                        }
                        OutlinedButton(
                            onClick = { onRequestDeleteSeries(ser) },
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, HeartCrimson.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("delete_series_${ser.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = HeartCrimson)
                            Spacer(Modifier.width(4.dp))
                            Text("حذف المسلسل", style = MaterialTheme.typography.labelSmall, color = HeartCrimson)
                        }
                    }

                    // Episodes grouped inside this series
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "الحلقات المرتبطة (${seriesEpisodes.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = YuanGold
                        )
                        TextButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "إخفاء القائمة" else "عرض الحلقات", color = ElectricLilac)
                        }
                    }

                    if (expanded) {
                        if (seriesEpisodes.isEmpty()) {
                            Text(
                                "لا توجد حلقات في هذا المسلسل بعد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedLavender
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                seriesEpisodes.forEach { ep ->
                                    Surface(
                                        color = ObsidianBlack.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ObsidianCardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "الحلقة ${ep.episodeNumber.toString().padStart(2, '0')} • ${ep.title}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PureWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(
                                                        text = if (ep.free || ep.priceYuan <= 0L) "مجانية" else "${ep.priceYuan} YUAN",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (ep.free || ep.priceYuan <= 0L) FreeEmerald else YuanGold
                                                    )
                                                    Text(
                                                        text = when (ep.status) {
                                                            "published" -> "• منشورة"
                                                            "draft" -> "• مسودة"
                                                            "hidden" -> "• مخفية"
                                                            else -> "• محذوفة"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (ep.status == "published") FreeEmerald else AlertAmber
                                                    )
                                                }
                                            }

                                            IconButton(
                                                onClick = { onRequestEditEpisode(ep) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = "تعديل الحلقة", tint = ElectricLilac, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { onToggleEpisodeVisibility(ep) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (ep.status == "published") Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                    contentDescription = "إخفاء أو نشر الحلقة",
                                                    tint = if (ep.status == "published") FreeEmerald else AlertAmber,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRequestDeleteEpisode(ep) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = "حذف الحلقة", tint = HeartCrimson, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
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
fun EditSeriesDialog(
    series: Series,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: String,
        coverUrl: String,
        promoUrl: String,
        heartGoal: Long,
        status: String
    ) -> Unit
) {
    var title by remember(series.id) { mutableStateOf(series.title) }
    var description by remember(series.id) { mutableStateOf(series.description) }
    var category by remember(series.id) { mutableStateOf(series.category) }
    var coverUrl by remember(series.id) { mutableStateOf(series.coverUrl) }
    var promoUrl by remember(series.id) { mutableStateOf(series.promoImageUrl) }
    var heartGoalText by remember(series.id) { mutableStateOf(series.heartGoal.toString()) }
    var status by remember(series.id) { mutableStateOf(series.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceHigh,
        title = { Text("تعديل المسلسل (${series.id})", color = PureWhite) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم المسلسل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف المسلسل") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("التصنيف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = coverUrl,
                    onValueChange = { coverUrl = it },
                    label = { Text("رابط صورة الغلاف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = promoUrl,
                    onValueChange = { promoUrl = it },
                    label = { Text("رابط الصورة الترويجية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = heartGoalText,
                    onValueChange = { heartGoalText = it.filter(Char::isDigit) },
                    label = { Text("هدف القلوب") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("حالة المسلسل", style = MaterialTheme.typography.labelMedium, color = ElectricLilac)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("published" to "منشور", "draft" to "مسودة", "removed" to "محذوف").forEach { (key, label) ->
                        FilterChip(
                            selected = status == key,
                            onClick = { status = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        description,
                        category,
                        coverUrl,
                        promoUrl,
                        heartGoalText.toLongOrNull() ?: 50000L,
                        status
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet)
            ) {
                Text("حفظ التعديلات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = MutedLavender) }
        }
    )
}

@Composable
fun EditEpisodeDialog(
    episode: Episode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        episodeNumber: Long,
        title: String,
        description: String,
        priceYuan: Long,
        free: Boolean,
        status: String
    ) -> Unit
) {
    var epNumText by remember(episode.id) { mutableStateOf(episode.episodeNumber.toString()) }
    var title by remember(episode.id) { mutableStateOf(episode.title) }
    var description by remember(episode.id) { mutableStateOf(episode.description) }
    var free by remember(episode.id) { mutableStateOf(episode.free) }
    var priceText by remember(episode.id) { mutableStateOf(episode.priceYuan.toString()) }
    var status by remember(episode.id) { mutableStateOf(episode.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceHigh,
        title = { Text("تعديل الحلقة (${episode.id})", color = PureWhite) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = epNumText,
                    onValueChange = { epNumText = it.filter(Char::isDigit) },
                    label = { Text("رقم الحلقة (الترتيب)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم الحلقة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف الحلقة") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حلقة مجانية", color = PureWhite)
                    Switch(checked = free, onCheckedChange = { free = it })
                }
                if (!free) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5L, 10L, 25L, 50L).forEach { preset ->
                            FilterChip(
                                selected = priceText.toLongOrNull() == preset,
                                onClick = { priceText = preset.toString() },
                                label = { Text("$preset") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter(Char::isDigit) },
                        label = { Text("السعر (YUAN)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("حالة النشر", style = MaterialTheme.typography.labelMedium, color = ElectricLilac)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "published" to "منشورة",
                        "hidden" to "مخفية مؤقتاً",
                        "draft" to "مسودة"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = status == key,
                            onClick = { status = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        epNumText.toLongOrNull()?.coerceAtLeast(1L) ?: episode.episodeNumber,
                        title,
                        description,
                        priceText.toLongOrNull() ?: 10L,
                        free,
                        status
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = LuminousViolet)
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = MutedLavender) }
        }
    )
}
