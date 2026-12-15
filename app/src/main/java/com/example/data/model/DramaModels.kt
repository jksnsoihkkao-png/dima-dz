package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dramaId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val yuanBalance: Long = 0L,
    val yuanSpent: Long = 0L,
    val accountStatus: String = "active",
    val frozenReason: String = "",
    val lastTxId: String = "",
    val lastWatchedSeriesId: String = "",
    val lastWatchedEpisodeId: String = "",
    val lastWatchedPositionMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isFrozen: Boolean get() = accountStatus == "frozen"
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "settings",
    val defaultEpisodePrice: Long = 10L,
    val defaultHeartGoal: Long = 50000L,
    val firstPackageDzd: Long = 150L,
    val firstPackageYuan: Long = 70L,
    val maintenanceMode: Boolean = false,
    val baridiMobRip: String = "",
    val ccpAccountNumber: String = "",
    val ccpAccountHolder: String = "",
    val paymentGatewayUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TopUpPackageEntity(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val amountDzd: Long = 0L,
    val yuanAmount: Long = 0L,
    val coinUnits50Dzd: Long = 1L,
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toTopUpPackage(): TopUpPackage = TopUpPackage(
        id = id,
        title = title,
        subtitle = subtitle,
        amountDzd = amountDzd,
        yuanAmount = yuanAmount,
        coinUnits50Dzd = coinUnits50Dzd.toInt().coerceAtLeast(1),
        active = active,
        sortOrder = sortOrder
    )
}

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val followersCount: Long = 0L,
    val seriesCount: Long = 0L,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Series(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val title: String = "",
    val description: String = "",
    val coverUrl: String = "",
    val promoImageUrl: String = "",
    val category: String = "دراما",
    val viewsCount: Long = 0L,
    val heartsCount: Long = 0L,
    val heartGoal: Long = 50000L,
    val episodesCount: Long = 0L,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Episode(
    @DocumentId val id: String = "",
    val seriesId: String = "",
    val seriesTitle: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val ownerId: String = "",
    val episodeNumber: Long = 1L,
    val title: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val priceYuan: Long = 0L,
    val free: Boolean = true,
    val viewsCount: Long = 0L,
    val heartsCount: Long = 0L,
    val durationSec: Long = 0L,
    val videoQuality: String = "",
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dramaId: String = "",
    val episodeId: String = "",
    val seriesId: String = "",
    val episodeTitle: String = "",
    val episodeNumber: Long = 1L,
    val pricePaid: Long = 0L,
    val balanceAfter: Long = 0L,
    val referenceNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val referenceNumber: String = "",
    val userId: String = "",
    val dramaId: String = "",
    val type: String = "deduction", // deduction | topup | compensation
    val amount: Long = 0L,
    val balanceBefore: Long = 0L,
    val balanceAfter: Long = 0L,
    val episodeId: String = "",
    val seriesId: String = "",
    val episodeTitle: String = "",
    val seriesTitle: String = "",
    val episodeNumber: Long = 0L,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TopUpRequest(
    @DocumentId val id: String = "",
    val requestNumber: String = "",
    val userId: String = "",
    val dramaId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val packageId: String = "",
    val packageTitle: String = "",
    val amountDzd: Long = 0L,
    val yuanAmount: Long = 0L,
    val paymentReference: String = "",
    val paymentMethod: String = "",
    val receiptUrl: String = "",
    val gatewayCheckoutId: String = "",
    val status: String = "pending", // pending | under_review | awaiting_gateway | approved | rejected | cancelled
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedSeries(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seriesId: String = "",
    val seriesTitle: String = "",
    val coverUrl: String = "",
    val channelName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seriesId: String = "",
    val seriesTitle: String = "",
    val episodeId: String = "",
    val episodeNumber: Long = 1L,
    val episodeTitle: String = "",
    val coverUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TopUpPackage(
    val id: String,
    val title: String,
    val subtitle: String,
    val amountDzd: Long,
    val yuanAmount: Long,
    val coinUnits50Dzd: Int,
    val active: Boolean = true,
    val sortOrder: Long = 0L
)
