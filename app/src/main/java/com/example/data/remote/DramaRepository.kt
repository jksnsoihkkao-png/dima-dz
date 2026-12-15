package com.example.data.remote

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.Purchase
import com.example.data.model.SavedSeries
import com.example.data.model.Series
import com.example.data.model.TopUpPackage
import com.example.data.model.TopUpPackageEntity
import com.example.data.model.TopUpRequest
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WatchHistory
import com.example.payment.EdahabiaGatewayService
import com.example.payment.EdahabiaVerificationResult
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

class DramaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storage: FirebaseStorage = Firebase.storage
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "amlakkdwat@gmail.com"
        const val DEFAULT_HEART_GOAL = 50_000L
        private val secureRandom = SecureRandom()

        val DEFAULT_TOPUP_PACKAGES = listOf(
            TopUpPackage(
                id = "pack_150",
                title = "باقة البداية • 70 YUAN",
                subtitle = "150 دج • 3 قطع × 50 دج مقابل 70 YUAN",
                amountDzd = 150L,
                yuanAmount = 70L,
                coinUnits50Dzd = 3,
                active = true,
                sortOrder = 1L
            ),
            TopUpPackage(
                id = "pack_300",
                title = "باقة المتابعة • 130 YUAN",
                subtitle = "300 دج • رصيد إضافي لمشاهدة الحلقات المدفوعة",
                amountDzd = 300L,
                yuanAmount = 130L,
                coinUnits50Dzd = 6,
                active = true,
                sortOrder = 2L
            ),
            TopUpPackage(
                id = "pack_500",
                title = "باقة الدراما • 220 YUAN",
                subtitle = "500 دج • مثالية للمسلسلات القصيرة",
                amountDzd = 500L,
                yuanAmount = 220L,
                coinUnits50Dzd = 10,
                active = true,
                sortOrder = 3L
            ),
            TopUpPackage(
                id = "pack_1000",
                title = "الباقة المميزة • 450 YUAN",
                subtitle = "1000 دج • توفير أكبر وعرض حصري",
                amountDzd = 1000L,
                yuanAmount = 450L,
                coinUnits50Dzd = 20,
                active = true,
                sortOrder = 4L
            ),
            TopUpPackage(
                id = "pack_2000",
                title = "باقة VIP السينمائية • 950 YUAN",
                subtitle = "2000 دج • أعلى قيمة رصيد YUAN",
                amountDzd = 2000L,
                yuanAmount = 950L,
                coinUnits50Dzd = 40,
                active = true,
                sortOrder = 5L
            )
        )

        fun generateCandidateDramaId(): String {
            val number = 10_000_000 + secureRandom.nextInt(90_000_000)
            return "DR-$number"
        }

        fun generateReferenceNumber(prefix: String = "TX"): String {
            val code = UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)
            return "$prefix-$code"
        }

        fun computeCoinUnits(amountDzd: Long): Int = (amountDzd / 50L).toInt().coerceAtLeast(1)
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول عبر Google أولاً.")

    private fun newSafeId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == BOOTSTRAPPED_ADMIN_EMAIL
    }

    suspend fun checkIsAdmin(uid: String): Boolean {
        val current = auth.currentUser ?: return false
        return current.uid == uid && isCurrentUserBootstrappedAdmin()
    }

    private fun requireMainAdmin(): String {
        val uid = requireUserId()
        if (!isCurrentUserBootstrappedAdmin()) {
            throw SecurityException("صلاحيات النشر والإدارة محصورة بالمدير الرئيسي فقط.")
        }
        return uid
    }

    private suspend fun pickUniqueDramaId(): String {
        repeat(8) {
            val candidate = generateCandidateDramaId()
            val snap = db.collection("drama_ids").document(candidate).get().await()
            if (!snap.exists()) return candidate
        }
        return generateCandidateDramaId()
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val dramaId = pickUniqueDramaId()
                val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم DRAMA AI").take(80)
                val safeEmail = (user.email?.takeIf { it.isNotBlank() } ?: "${user.uid}@drama.ai").take(160)
                val payload = buildMap<String, Any> {
                    put("userId", user.uid)
                    put("dramaId", dramaId)
                    put("displayName", safeName)
                    put("email", safeEmail)
                    user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(1000)) }
                    put("yuanBalance", 0L)
                    put("yuanSpent", 0L)
                    put("accountStatus", "active")
                    put("lastWatchedPositionMs", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                val reservation = mapOf(
                    "dramaId" to dramaId,
                    "userId" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                val batch = db.batch()
                batch.set(db.collection("drama_ids").document(dramaId), reservation)
                batch.set(docRef, payload)
                batch.commit().await()
            } else {
                val existingDramaId = snap.getString("dramaId").orEmpty()
                val existingStatus = snap.getString("accountStatus").orEmpty()
                if (existingDramaId.isBlank() || existingStatus.isBlank()) {
                    val updates = mutableMapOf<String, Any>(
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val batch = db.batch()
                    if (existingDramaId.isBlank()) {
                        val dramaId = pickUniqueDramaId()
                        updates["dramaId"] = dramaId
                        batch.set(
                            db.collection("drama_ids").document(dramaId),
                            mapOf(
                                "dramaId" to dramaId,
                                "userId" to user.uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (existingStatus.isBlank()) {
                        updates["accountStatus"] = "active"
                    }
                    batch.update(docRef, updates)
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Streams ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logFlowError(error, OperationType.GET, "users/$userId", userId); throw error }

    fun observeAppConfig(): Flow<AppConfig> =
        db.collection("app_config").document("settings")
            .snapshots()
            .map { snap ->
                snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AppConfig()
            }
            .catch { _ -> emit(AppConfig()) }

    fun observeActiveTopUpPackages(userId: String): Flow<List<TopUpPackage>> =
        db.collection("topup_packages")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(TopUpPackageEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
                    .map { it.toTopUpPackage() }
                list.ifEmpty { DEFAULT_TOPUP_PACKAGES }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, "topup_packages", userId)
                emit(DEFAULT_TOPUP_PACKAGES)
            }

    fun observeAdminTopUpPackages(userId: String): Flow<List<TopUpPackage>> =
        db.collection("topup_packages")
            .snapshots()
            .map { snap ->
                snap.toObjects(TopUpPackageEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
                    .map { it.toTopUpPackage() }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "topup_packages", userId); throw error }

    fun observeMyWalletTransactions(userId: String): Flow<List<WalletTransaction>> =
        db.collection("wallet_transactions")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "wallet_transactions", userId); throw error }

    fun observeAdminWalletTransactions(userId: String): Flow<List<WalletTransaction>> =
        db.collection("wallet_transactions")
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "wallet_transactions", userId); throw error }

    fun observePublishedSeries(userId: String): Flow<List<Series>> =
        db.collection("series")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "series", userId); throw error }

    fun observePublishedEpisodes(userId: String): Flow<List<Episode>> =
        db.collection("episodes")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<Episode> { it.episodeNumber }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                    )
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "episodes", userId); throw error }

    fun observeActiveChannels(userId: String): Flow<List<Channel>> =
        db.collection("channels")
            .whereEqualTo("status", "active")
            .snapshots()
            .map { snap ->
                snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.followersCount }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "channels", userId); throw error }

    fun observeMyChannel(userId: String): Flow<Channel?> =
        db.collection("channels")
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull { it.status == "active" }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "channels", userId); throw error }

    fun observePurchases(userId: String): Flow<List<Purchase>> =
        db.collection("users").document(userId).collection("purchases")
            .snapshots()
            .map { snap ->
                snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users/$userId/purchases", userId); throw error }

    fun observeSavedSeries(userId: String): Flow<List<SavedSeries>> =
        db.collection("users").document(userId).collection("saved_series")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedSeries::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users/$userId/saved_series", userId); throw error }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistory>> =
        db.collection("users").document(userId).collection("watch_history")
            .snapshots()
            .map { snap ->
                snap.toObjects(WatchHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users/$userId/watch_history", userId); throw error }

    fun observeMyTopUpRequests(userId: String): Flow<List<TopUpRequest>> =
        db.collection("topup_requests")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(TopUpRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "topup_requests", userId); throw error }

    fun observeMySeriesHeartIds(userId: String): Flow<Set<String>> =
        db.collection("series_hearts")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.getString("targetId") }.toSet() }
            .catch { error -> logFlowError(error, OperationType.LIST, "series_hearts", userId); throw error }

    fun observeMyEpisodeHeartIds(userId: String): Flow<Set<String>> =
        db.collection("episode_hearts")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.getString("targetId") }.toSet() }
            .catch { error -> logFlowError(error, OperationType.LIST, "episode_hearts", userId); throw error }

    fun observeMyFollowedChannelIds(userId: String): Flow<Set<String>> =
        db.collection("channel_followers")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.getString("channelId") }.toSet() }
            .catch { error -> logFlowError(error, OperationType.LIST, "channel_followers", userId); throw error }

    // --- Admin Streams ---

    fun observeAdminTopUpRequests(userId: String): Flow<List<TopUpRequest>> =
        db.collection("topup_requests")
            .snapshots()
            .map { snap ->
                snap.toObjects(TopUpRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "topup_requests", userId); throw error }

    fun observeAdminUsers(userId: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.yuanBalance }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users", userId); throw error }

    fun observeAdminSeries(userId: String): Flow<List<Series>> =
        db.collection("series")
            .snapshots()
            .map { snap ->
                snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "series", userId); throw error }

    fun observeAdminEpisodes(userId: String): Flow<List<Episode>> =
        db.collection("episodes")
            .snapshots()
            .map { snap ->
                snap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<Episode> { it.episodeNumber }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                    )
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "episodes", userId); throw error }

    fun observeAdminChannels(userId: String): Flow<List<Channel>> =
        db.collection("channels")
            .snapshots()
            .map { snap ->
                snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "channels", userId); throw error }

    // --- Media Upload (Firebase Storage) ---

    suspend fun uploadMediaToStorage(uri: Uri, folder: String, extension: String): Result<String> {
        return try {
            val uid = requireUserId()
            val fileName = "${UUID.randomUUID()}.$extension"
            val ref = storage.reference.child("$folder/$uid/$fileName")
            ref.putFile(uri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "تعذر رفع الملف إلى Firebase Storage (${e.localizedMessage ?: "تأكد من تفعيل Storage في وحدة تحكم Firebase"})",
                    e
                )
            )
        }
    }

    // --- Channel Actions ---

    // --- Channel Follow ---

    suspend fun toggleFollowChannel(channel: Channel, currentlyFollowing: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val followId = "${channel.id}_$uid"
        val path = "channels/${channel.id}"
        return try {
            val batch = db.batch()
            val followRef = db.collection("channel_followers").document(followId)
            val channelRef = db.collection("channels").document(channel.id)
            if (currentlyFollowing) {
                batch.delete(followRef)
                batch.update(
                    channelRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "channelId" to channel.id,
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    channelRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Exclusive Main-Admin Publishing Studio & Content Management ---

    private suspend fun ensureStudioChannel(uid: String): Channel {
        val studioId = "studio_official"
        val ref = db.collection("channels").document(studioId)
        val snap = ref.get().await()
        if (snap.exists()) {
            return snap.toObject(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: Channel(id = studioId, ownerId = uid, name = "DRAMA AI Studio")
        }
        val payload = mapOf(
            "ownerId" to uid,
            "name" to "DRAMA AI Studio",
            "description" to "الاستوديو الرسمي الحصري لإنتاج وبث مسلسلات DRAMA AI",
            "followersCount" to 0L,
            "seriesCount" to 0L,
            "status" to "active",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        return Channel(
            id = studioId,
            ownerId = uid,
            name = "DRAMA AI Studio",
            description = "الاستوديو الرسمي الحصري لإنتاج وبث مسلسلات DRAMA AI",
            status = "active"
        )
    }

    private suspend fun nextSeriesId(): String {
        val existingIds = db.collection("series").get().await().documents.map { it.id }.toSet()
        for (i in 1..999) {
            val candidate = String.format(Locale.US, "SERIES%03d", i)
            if (candidate !in existingIds) return candidate
        }
        return "SERIES_${UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)}"
    }

    private suspend fun nextEpisodeId(): String {
        val existingIds = db.collection("episodes").get().await().documents.map { it.id }.toSet()
        for (i in 1..9999) {
            val candidate = String.format(Locale.US, "EP%03d", i)
            if (candidate !in existingIds) return candidate
        }
        return "EP_${UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)}"
    }

    private suspend fun recalculateSeriesEpisodesCount(seriesId: String) {
        val epsSnap = db.collection("episodes").whereEqualTo("seriesId", seriesId).get().await()
        val publishedCount = epsSnap.documents.count {
            (it.getString("status") ?: "published") == "published"
        }.toLong()
        val seriesRef = db.collection("series").document(seriesId)
        if (seriesRef.get().await().exists()) {
            seriesRef.update(
                mapOf(
                    "episodesCount" to publishedCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun createSeries(
        title: String,
        description: String,
        category: String,
        coverUri: Uri?,
        coverUrlFallback: String,
        promoUri: Uri?,
        promoUrlFallback: String,
        heartGoal: Long
    ): Result<Series> {
        val uid = try { requireMainAdmin() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim()
        val cleanDesc = description.trim()
        val cleanCategory = category.trim().ifBlank { "دراما" }.take(50)
        if (cleanTitle.length !in 2..120) {
            return Result.failure(IllegalArgumentException("اسم المسلسل يجب أن يكون بين حرفين و 120 حرفاً"))
        }
        if (cleanDesc.length > 1500) {
            return Result.failure(IllegalArgumentException("وصف المسلسل طويل جداً (الحد الأقصى 1500 حرف)"))
        }

        return try {
            val coverUrl = when {
                coverUri != null -> uploadMediaToStorage(coverUri, "series_covers", "jpg").getOrThrow()
                coverUrlFallback.isNotBlank() -> coverUrlFallback.trim()
                else -> return Result.failure(IllegalArgumentException("يرجى اختيار صورة غلاف للمسلسل"))
            }
            val promoUrl = when {
                promoUri != null -> uploadMediaToStorage(promoUri, "series_promos", "jpg").getOrThrow()
                promoUrlFallback.isNotBlank() -> promoUrlFallback.trim()
                else -> ""
            }

            val studio = ensureStudioChannel(uid)
            val seriesId = nextSeriesId()
            val goal = heartGoal.coerceIn(1L, 10_000_000L)
            val seriesPayload = buildMap<String, Any> {
                put("ownerId", uid)
                put("channelId", studio.id)
                put("channelName", studio.name)
                put("title", cleanTitle)
                put("description", cleanDesc.take(1500))
                put("coverUrl", coverUrl.take(1000))
                if (promoUrl.isNotBlank()) put("promoImageUrl", promoUrl.take(1000))
                put("category", cleanCategory)
                put("viewsCount", 0L)
                put("heartsCount", 0L)
                put("heartGoal", goal)
                put("episodesCount", 0L)
                put("status", "published")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(db.collection("series").document(seriesId), seriesPayload)
            batch.update(
                db.collection("channels").document(studio.id),
                mapOf(
                    "seriesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                Series(
                    id = seriesId,
                    ownerId = uid,
                    channelId = studio.id,
                    channelName = studio.name,
                    title = cleanTitle,
                    description = cleanDesc.take(1500),
                    coverUrl = coverUrl.take(1000),
                    promoImageUrl = promoUrl.take(1000),
                    category = cleanCategory,
                    heartGoal = goal,
                    episodesCount = 0L,
                    status = "published"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "series")
            Result.failure(e)
        }
    }

    suspend fun updateSeriesDetails(
        seriesId: String,
        title: String,
        description: String,
        category: String,
        coverUri: Uri?,
        coverUrlFallback: String,
        promoUri: Uri?,
        promoUrlFallback: String,
        heartGoal: Long,
        status: String
    ): Result<Unit> {
        try { requireMainAdmin() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim()
        if (cleanTitle.length !in 2..120) {
            return Result.failure(IllegalArgumentException("اسم المسلسل يجب أن يكون بين حرفين و 120 حرفاً"))
        }
        val cleanStatus = status.takeIf { it in setOf("published", "draft", "removed") } ?: "published"

        return try {
            val finalCoverUrl = when {
                coverUri != null -> uploadMediaToStorage(coverUri, "series_covers", "jpg").getOrThrow()
                coverUrlFallback.isNotBlank() -> coverUrlFallback.trim()
                else -> return Result.failure(IllegalArgumentException("صورة الغلاف مطلوبة"))
            }
            val finalPromoUrl = when {
                promoUri != null -> uploadMediaToStorage(promoUri, "series_promos", "jpg").getOrThrow()
                else -> promoUrlFallback.trim()
            }

            val updates = buildMap<String, Any> {
                put("title", cleanTitle)
                put("description", description.trim().take(1500))
                put("category", category.trim().ifBlank { "دراما" }.take(50))
                put("coverUrl", finalCoverUrl.take(1000))
                put("promoImageUrl", finalPromoUrl.take(1000))
                put("heartGoal", heartGoal.coerceIn(1L, 10_000_000L))
                put("status", cleanStatus)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("series").document(seriesId).update(updates).await()

            // Keep parent seriesTitle synchronized across existing episodes of this series
            val epDocs = db.collection("episodes").whereEqualTo("seriesId", seriesId).get().await().documents
            if (epDocs.isNotEmpty()) {
                epDocs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc ->
                        batch.update(
                            doc.reference,
                            mapOf(
                                "seriesTitle" to cleanTitle,
                                "thumbnailUrl" to finalCoverUrl.take(1000),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "series/$seriesId")
            Result.failure(e)
        }
    }

    suspend fun publishEpisodeToSeries(
        series: Series,
        episodeNumber: Long,
        episodeTitle: String,
        episodeDescription: String,
        videoUri: Uri?,
        videoUrlFallback: String,
        isFree: Boolean,
        priceYuan: Long,
        publishStatus: String = "published",
        videoQuality: String = "",
        durationSec: Long = 60L
    ): Result<String> {
        val uid = try { requireMainAdmin() } catch (e: Exception) { return Result.failure(e) }
        if (episodeNumber < 1L) {
            return Result.failure(IllegalArgumentException("رقم الحلقة يجب أن يكون 1 على الأقل"))
        }
        val safeStatus = publishStatus.takeIf { it in setOf("published", "draft", "hidden") } ?: "published"
        val cleanEpTitle = episodeTitle.trim()
            .ifBlank { "الحلقة ${episodeNumber.toString().padStart(2, '0')}" }
            .take(120)
        val resolvedPrice = if (isFree) 0L else priceYuan.coerceIn(1L, 10000L)
        val safeDurationSec = durationSec.coerceIn(1L, 86400L)
        val cleanQuality = videoQuality.trim().take(40)

        return try {
            val videoUrl = when {
                videoUri != null -> uploadMediaToStorage(videoUri, "episode_videos", "mp4").getOrThrow()
                videoUrlFallback.isNotBlank() -> videoUrlFallback.trim()
                else -> return Result.failure(IllegalArgumentException("يرجى اختيار فيديو الحلقة من الهاتف أو إدخال رابط صالح"))
            }

            val episodeId = nextEpisodeId()
            val episodePayload = buildMap<String, Any> {
                put("seriesId", series.id)
                put("seriesTitle", series.title.take(120))
                put("channelId", series.channelId.ifBlank { "studio_official" })
                put("channelName", series.channelName.ifBlank { "DRAMA AI Studio" })
                put("ownerId", uid)
                put("episodeNumber", episodeNumber)
                put("title", cleanEpTitle)
                if (episodeDescription.isNotBlank()) put("description", episodeDescription.trim().take(1000))
                put("videoUrl", videoUrl.take(1500))
                if (series.coverUrl.isNotBlank()) put("thumbnailUrl", series.coverUrl.take(1000))
                put("priceYuan", resolvedPrice)
                put("free", isFree)
                put("viewsCount", 0L)
                put("heartsCount", 0L)
                put("durationSec", safeDurationSec)
                if (cleanQuality.isNotBlank()) put("videoQuality", cleanQuality)
                put("status", safeStatus)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("episodes").document(episodeId).set(episodePayload).await()
            recalculateSeriesEpisodesCount(series.id)
            Result.success(episodeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "episodes")
            Result.failure(e)
        }
    }

    suspend fun updateEpisodeDetails(
        episodeId: String,
        seriesId: String,
        episodeNumber: Long,
        title: String,
        description: String,
        priceYuan: Long,
        free: Boolean,
        status: String
    ): Result<Unit> {
        try { requireMainAdmin() } catch (e: Exception) { return Result.failure(e) }
        if (episodeNumber < 1L) {
            return Result.failure(IllegalArgumentException("رقم الحلقة يجب أن يكون 1 على الأقل"))
        }
        val safeStatus = status.takeIf { it in setOf("published", "draft", "hidden", "removed") } ?: "published"
        val cleanTitle = title.trim()
            .ifBlank { "الحلقة ${episodeNumber.toString().padStart(2, '0')}" }
            .take(120)
        val safePrice = if (free) 0L else priceYuan.coerceIn(1L, 10000L)

        return try {
            db.collection("episodes").document(episodeId).update(
                mapOf(
                    "episodeNumber" to episodeNumber,
                    "title" to cleanTitle,
                    "description" to description.trim().take(1000),
                    "free" to free,
                    "priceYuan" to safePrice,
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recalculateSeriesEpisodesCount(seriesId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "episodes/$episodeId")
            Result.failure(e)
        }
    }

    suspend fun deleteEpisode(episode: Episode): Result<Unit> {
        try { requireMainAdmin() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("episodes").document(episode.id).delete().await()
            recalculateSeriesEpisodesCount(episode.seriesId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "episodes/${episode.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteSeriesCompletely(seriesId: String): Result<Unit> {
        try { requireMainAdmin() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val epDocs = db.collection("episodes").whereEqualTo("seriesId", seriesId).get().await().documents
            epDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            db.collection("series").document(seriesId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "series/$seriesId")
            Result.failure(e)
        }
    }

    // --- Hearts (No Comments, Anti-Duplicate) ---

    suspend fun toggleSeriesHeart(series: Series, currentlyHearted: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val heartId = "${series.id}_$uid"
        return try {
            val batch = db.batch()
            val heartRef = db.collection("series_hearts").document(heartId)
            val seriesRef = db.collection("series").document(series.id)
            if (currentlyHearted) {
                batch.delete(heartRef)
                batch.update(
                    seriesRef,
                    mapOf(
                        "heartsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    heartRef,
                    mapOf(
                        "targetId" to series.id,
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    seriesRef,
                    mapOf(
                        "heartsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "series/${series.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleEpisodeHeart(episode: Episode, currentlyHearted: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val heartId = "${episode.id}_$uid"
        return try {
            val batch = db.batch()
            val heartRef = db.collection("episode_hearts").document(heartId)
            val episodeRef = db.collection("episodes").document(episode.id)
            if (currentlyHearted) {
                batch.delete(heartRef)
                batch.update(
                    episodeRef,
                    mapOf(
                        "heartsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    heartRef,
                    mapOf(
                        "targetId" to episode.id,
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    episodeRef,
                    mapOf(
                        "heartsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "episodes/${episode.id}")
            Result.failure(e)
        }
    }

    suspend fun recordView(seriesId: String, episodeId: String): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("episodes").document(episodeId),
                mapOf("viewsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("series").document(seriesId),
                mapOf("viewsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "episodes/$episodeId")
            Result.failure(e)
        }
    }

    // --- Pay-Per-View Watch Session & Atomic Financial Ledger ---

    /**
     * Deducts the episode price once per unique [watchSessionId] using a server-verified
     * Firestore transaction. Re-sending the same [watchSessionId] (e.g. network retry or
     * double click) returns the existing transaction idempotently without deducting twice.
     */
    suspend fun startPaidWatchSession(episode: Episode, watchSessionId: String): Result<WalletTransaction> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeSessionId = watchSessionId.trim().take(128)
        if (!safeSessionId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("معرّف جلسة المشاهدة غير صالح"))
        }
        val path = "wallet_transactions/$safeSessionId"
        return try {
            val resultTx = db.runTransaction { transaction ->
                val txRef = db.collection("wallet_transactions").document(safeSessionId)
                val existingTx = transaction.get(txRef)
                if (existingTx.exists()) {
                    return@runTransaction existingTx.toObject(
                        WalletTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: WalletTransaction(
                        id = safeSessionId,
                        userId = uid,
                        type = "deduction",
                        episodeId = episode.id,
                        episodeTitle = episode.title,
                        seriesTitle = episode.seriesTitle,
                        episodeNumber = episode.episodeNumber,
                        amount = episode.priceYuan
                    )
                }

                val userRef = db.collection("users").document(uid)
                val userSnap = transaction.get(userRef)
                if (!userSnap.exists()) {
                    throw IllegalStateException("تعذر العثور على حساب المستخدم.")
                }
                val accountStatus = userSnap.getString("accountStatus") ?: "active"
                if (accountStatus == "frozen") {
                    val reason = userSnap.getString("frozenReason").orEmpty().ifBlank { "مخالفة سياسات التطبيق" }
                    throw IllegalStateException("حسابك مجمد حالياً ($reason). لا يمكن إجراء عمليات خصم أو مشاهدة مدفوعة.")
                }

                val epSnap = transaction.get(db.collection("episodes").document(episode.id))
                if (!epSnap.exists()) {
                    throw IllegalStateException("الحلقة غير موجودة.")
                }
                val epStatus = epSnap.getString("status") ?: "published"
                if (epStatus != "published") {
                    throw IllegalStateException("هذه الحلقة غير متاحة حالياً.")
                }

                val isFree = epSnap.getBoolean("free") ?: episode.free
                val serverPrice = epSnap.getLong("priceYuan") ?: episode.priceYuan
                if (isFree || serverPrice <= 0L) {
                    val currentBal = userSnap.getLong("yuanBalance") ?: 0L
                    return@runTransaction WalletTransaction(
                        id = safeSessionId,
                        userId = uid,
                        type = "deduction",
                        amount = 0L,
                        balanceBefore = currentBal,
                        balanceAfter = currentBal,
                        episodeId = episode.id,
                        episodeTitle = episode.title
                    )
                }

                val currentBalance = userSnap.getLong("yuanBalance") ?: 0L
                val currentSpent = userSnap.getLong("yuanSpent") ?: 0L
                if (currentBalance < serverPrice) {
                    throw IllegalStateException("رصيد YUAN غير كافٍ (الرصيد: $currentBalance، المطلوب: $serverPrice). يرجى شحن المحفظة.")
                }

                val balanceAfter = currentBalance - serverPrice
                val dramaId = userSnap.getString("dramaId").takeIf { !it.isNullOrBlank() } ?: "DR-00000000"
                val refNumber = generateReferenceNumber("TX")
                val reason = "مشاهدة ${episode.seriesTitle} • الحلقة ${episode.episodeNumber}"

                transaction.update(
                    userRef,
                    mapOf(
                        "yuanBalance" to balanceAfter,
                        "yuanSpent" to (currentSpent + serverPrice),
                        "lastTxId" to safeSessionId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val txPayload = buildMap<String, Any> {
                    put("referenceNumber", refNumber)
                    put("userId", uid)
                    put("dramaId", dramaId)
                    put("type", "deduction")
                    put("amount", serverPrice)
                    put("balanceBefore", currentBalance)
                    put("balanceAfter", balanceAfter)
                    put("episodeId", episode.id)
                    put("seriesId", episode.seriesId)
                    put("episodeTitle", episode.title.take(120))
                    put("seriesTitle", episode.seriesTitle.take(120))
                    put("episodeNumber", episode.episodeNumber)
                    put("reason", reason.take(300))
                    put("createdAt", FieldValue.serverTimestamp())
                }
                transaction.set(txRef, txPayload)

                val purchasePayload = mapOf(
                    "userId" to uid,
                    "dramaId" to dramaId,
                    "episodeId" to episode.id,
                    "seriesId" to episode.seriesId,
                    "episodeTitle" to episode.title.take(120),
                    "episodeNumber" to episode.episodeNumber,
                    "pricePaid" to serverPrice,
                    "balanceAfter" to balanceAfter,
                    "referenceNumber" to refNumber,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                transaction.set(userRef.collection("purchases").document(safeSessionId), purchasePayload)

                WalletTransaction(
                    id = safeSessionId,
                    referenceNumber = refNumber,
                    userId = uid,
                    dramaId = dramaId,
                    type = "deduction",
                    amount = serverPrice,
                    balanceBefore = currentBalance,
                    balanceAfter = balanceAfter,
                    episodeId = episode.id,
                    seriesId = episode.seriesId,
                    episodeTitle = episode.title,
                    seriesTitle = episode.seriesTitle,
                    episodeNumber = episode.episodeNumber,
                    reason = reason
                )
            }.await()
            Result.success(resultTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitBaridiMobTopUpRequest(
        userProfile: UserProfile,
        pkg: TopUpPackage,
        paymentReference: String,
        receiptUri: Uri?
    ): Result<TopUpRequest> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (userProfile.isFrozen) {
            return Result.failure(IllegalStateException("الحساب مجمد حالياً ولا يمكن إرسال طلبات شحن."))
        }
        val cleanRef = paymentReference.trim()
        if (cleanRef.length !in 3..120) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم العملية المرجعي من وصل بريدي موب (3 أحرف على الأقل)."))
        }
        val resolvedDramaId = userProfile.dramaId.takeIf { it.matches(Regex("^DR-[0-9]{8}$")) }
            ?: return Result.failure(IllegalStateException("جاري تهيئة معرّف الزبون DRAMA ID، حاول بعد لحظة."))
        val requestId = newSafeId("topup")
        val requestNumber = generateReferenceNumber("REQ")
        val path = "topup_requests/$requestId"
        return try {
            val uploadedReceiptUrl = if (receiptUri != null) {
                uploadMediaToStorage(receiptUri, "topup_receipts", "jpg").getOrThrow().take(1200)
            } else ""
            val safeEmail = userProfile.email.ifBlank { auth.currentUser?.email ?: "user@drama.ai" }.take(160)
            val safeName = userProfile.displayName.ifBlank { "مستخدم" }.take(80)
            val payload = buildMap<String, Any> {
                put("requestNumber", requestNumber)
                put("userId", uid)
                put("dramaId", resolvedDramaId)
                put("userEmail", safeEmail)
                put("userName", safeName)
                put("packageId", pkg.id.take(60))
                put("packageTitle", pkg.title.take(100))
                put("amountDzd", pkg.amountDzd)
                put("yuanAmount", pkg.yuanAmount)
                put("paymentReference", cleanRef)
                put("paymentMethod", "BaridiMob")
                if (uploadedReceiptUrl.isNotBlank()) put("receiptUrl", uploadedReceiptUrl)
                put("status", "pending")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("topup_requests").document(requestId).set(payload).await()
            Result.success(
                TopUpRequest(
                    id = requestId,
                    requestNumber = requestNumber,
                    userId = uid,
                    dramaId = resolvedDramaId,
                    userEmail = safeEmail,
                    userName = safeName,
                    packageId = pkg.id,
                    packageTitle = pkg.title,
                    amountDzd = pkg.amountDzd,
                    yuanAmount = pkg.yuanAmount,
                    paymentReference = cleanRef,
                    paymentMethod = "BaridiMob",
                    receiptUrl = uploadedReceiptUrl,
                    status = "pending"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun startEdahabiaTopUp(
        userProfile: UserProfile,
        pkg: TopUpPackage,
        gatewayBaseUrl: String
    ): Result<Pair<TopUpRequest, String>> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (userProfile.isFrozen) {
            return Result.failure(IllegalStateException("الحساب مجمد حالياً ولا يمكن إرسال طلبات شحن."))
        }
        val resolvedDramaId = userProfile.dramaId.takeIf { it.matches(Regex("^DR-[0-9]{8}$")) }
            ?: return Result.failure(IllegalStateException("جاري تهيئة معرّف الزبون DRAMA ID، حاول بعد لحظة."))
        if (!EdahabiaGatewayService.isValidGatewayBaseUrl(gatewayBaseUrl)) {
            return Result.failure(
                IllegalStateException(
                    "بوابة الدفع الإلكتروني بالبطاقة الذهبية (Edahabia) غير مفعّلة بعد. يتطلب ربط عقد التاجر وخادم تحقق HTTPS من لوحة الإدارة أو استخدام بريدي موب."
                )
            )
        }

        val requestId = newSafeId("topup")
        val requestNumber = generateReferenceNumber("REQ")
        val paymentRef = "EDA-${requestNumber.removePrefix("REQ-")}"
        val path = "topup_requests/$requestId"

        return try {
            val idToken = auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            val safeEmail = userProfile.email.ifBlank { auth.currentUser?.email ?: "user@drama.ai" }.take(160)
            val safeName = userProfile.displayName.ifBlank { "مستخدم" }.take(80)

            val payload = mapOf(
                "requestNumber" to requestNumber,
                "userId" to uid,
                "dramaId" to resolvedDramaId,
                "userEmail" to safeEmail,
                "userName" to safeName,
                "packageId" to pkg.id.take(60),
                "packageTitle" to pkg.title.take(100),
                "amountDzd" to pkg.amountDzd,
                "yuanAmount" to pkg.yuanAmount,
                "paymentReference" to paymentRef,
                "paymentMethod" to "Edahabia",
                "status" to "awaiting_gateway",
                "adminNote" to "بانتظار إتمام الدفع عبر البوابة الرسمية للبطاقة الذهبية",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection("topup_requests").document(requestId)
            docRef.set(payload).await()

            val sessionResult = EdahabiaGatewayService.createCheckoutSession(
                gatewayBaseUrl = gatewayBaseUrl,
                firebaseIdToken = idToken,
                requestId = requestId,
                requestNumber = requestNumber,
                dramaId = resolvedDramaId,
                packageId = pkg.id,
                amountDzd = pkg.amountDzd,
                yuanAmount = pkg.yuanAmount
            )

            sessionResult.fold(
                onSuccess = { session ->
                    docRef.update(
                        mapOf(
                            "gatewayCheckoutId" to session.checkoutId.take(120),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    val created = TopUpRequest(
                        id = requestId,
                        requestNumber = requestNumber,
                        userId = uid,
                        dramaId = resolvedDramaId,
                        userEmail = safeEmail,
                        userName = safeName,
                        packageId = pkg.id,
                        packageTitle = pkg.title,
                        amountDzd = pkg.amountDzd,
                        yuanAmount = pkg.yuanAmount,
                        paymentReference = paymentRef,
                        paymentMethod = "Edahabia",
                        gatewayCheckoutId = session.checkoutId,
                        status = "awaiting_gateway"
                    )
                    Result.success(created to session.checkoutUrl)
                },
                onFailure = { error ->
                    runCatching {
                        docRef.update(
                            mapOf(
                                "status" to "cancelled",
                                "adminNote" to (error.message ?: "تعذر الاتصال ببوابة الدفع").take(300),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    Result.failure(error)
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyEdahabiaPayment(
        request: TopUpRequest,
        gatewayBaseUrl: String
    ): Result<EdahabiaVerificationResult> {
        return try {
            requireUserId()
            val idToken = auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            val verifyRes = EdahabiaGatewayService.verifyCheckoutSession(
                gatewayBaseUrl = gatewayBaseUrl,
                firebaseIdToken = idToken,
                requestId = request.id,
                checkoutId = request.gatewayCheckoutId
            ).getOrThrow()

            if (verifyRes.status == "failed" || verifyRes.status == "cancelled") {
                val docRef = db.collection("topup_requests").document(request.id)
                val snap = docRef.get().await()
                if (snap.getString("status") == "awaiting_gateway") {
                    docRef.update(
                        mapOf(
                            "status" to "cancelled",
                            "adminNote" to verifyRes.message.ifBlank { "تم إلغاء أو رفض الدفع من البوابة" }.take(300),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(verifyRes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelEdahabiaRequest(requestId: String, note: String = "تم إلغاء الدفع من قبل الزبون"): Result<Unit> {
        return try {
            requireUserId()
            db.collection("topup_requests").document(requestId).update(
                mapOf(
                    "status" to "cancelled",
                    "adminNote" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "topup_requests/$requestId")
            Result.failure(e)
        }
    }

    // --- Library & Watch History ---

    suspend fun toggleSaveSeries(series: Series, currentlySaved: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid/saved_series/${series.id}"
        return try {
            val ref = db.collection("users").document(uid).collection("saved_series").document(series.id)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "seriesId" to series.id,
                        "seriesTitle" to series.title,
                        "coverUrl" to series.coverUrl,
                        "channelName" to series.channelName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWatchProgress(episode: Episode, coverUrl: String, positionMs: Long, durationMs: Long): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val path = "users/$uid/watch_history/${episode.id}"
        return try {
            val batch = db.batch()
            batch.set(
                db.collection("users").document(uid).collection("watch_history").document(episode.id),
                mapOf(
                    "userId" to uid,
                    "seriesId" to episode.seriesId,
                    "seriesTitle" to episode.seriesTitle,
                    "episodeId" to episode.id,
                    "episodeNumber" to episode.episodeNumber,
                    "episodeTitle" to episode.title,
                    "coverUrl" to coverUrl.ifBlank { episode.thumbnailUrl },
                    "positionMs" to safePos,
                    "durationMs" to safeDur,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "lastWatchedSeriesId" to episode.seriesId,
                    "lastWatchedEpisodeId" to episode.id,
                    "lastWatchedPositionMs" to safePos,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Admin Actions (Protected Server-Side in firestore.rules) ---

    suspend fun seedDefaultPackagesIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            val existing = db.collection("topup_packages").get().await()
            if (existing.isEmpty) {
                val batch = db.batch()
                DEFAULT_TOPUP_PACKAGES.forEach { pkg ->
                    batch.set(
                        db.collection("topup_packages").document(pkg.id),
                        mapOf(
                            "title" to pkg.title,
                            "subtitle" to pkg.subtitle,
                            "amountDzd" to pkg.amountDzd,
                            "yuanAmount" to pkg.yuanAmount,
                            "coinUnits50Dzd" to pkg.coinUnits50Dzd.toLong(),
                            "active" to pkg.active,
                            "sortOrder" to pkg.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "topup_packages")
            Result.failure(e)
        }
    }

    suspend fun saveTopUpPackage(
        packageId: String?,
        title: String,
        subtitle: String,
        amountDzd: Long,
        yuanAmount: Long,
        active: Boolean,
        sortOrder: Long
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            if (cleanTitle.length !in 2..100) {
                return Result.failure(IllegalArgumentException("اسم الباقة يجب أن يكون بين حرفين و 100 حرف"))
            }
            if (amountDzd <= 0L || yuanAmount <= 0L) {
                return Result.failure(IllegalArgumentException("السعر وكمية YUAN يجب أن يكونا أكبر من الصفر"))
            }
            val cleanSubtitle = subtitle.trim().ifBlank { "$amountDzd دج مقابل $yuanAmount YUAN" }.take(160)
            val id = packageId?.takeIf { it.isNotBlank() } ?: newSafeId("pack")
            val docRef = db.collection("topup_packages").document(id)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "subtitle" to cleanSubtitle,
                        "amountDzd" to amountDzd,
                        "yuanAmount" to yuanAmount,
                        "coinUnits50Dzd" to computeCoinUnits(amountDzd).toLong(),
                        "active" to active,
                        "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "title" to cleanTitle,
                        "subtitle" to cleanSubtitle,
                        "amountDzd" to amountDzd,
                        "yuanAmount" to yuanAmount,
                        "coinUnits50Dzd" to computeCoinUnits(amountDzd).toLong(),
                        "active" to active,
                        "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "topup_packages")
            Result.failure(e)
        }
    }

    suspend fun deleteTopUpPackage(packageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("topup_packages").document(packageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "topup_packages/$packageId")
            Result.failure(e)
        }
    }

    suspend fun findUserByDramaId(rawDramaId: String): Result<UserProfile?> {
        val cleanId = rawDramaId.trim().uppercase(Locale.US)
        if (!cleanId.matches(Regex("^DR-[0-9]{8}$"))) {
            return Result.failure(IllegalArgumentException("صيغة المعرّف غير صحيحة (مثال: DR-82519473)"))
        }
        return try {
            requireUserId()
            val resSnap = db.collection("drama_ids").document(cleanId).get().await()
            val uid = resSnap.getString("userId") ?: return Result.success(null)
            val userSnap = db.collection("users").document(uid).get().await()
            val profile = userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "drama_ids/$cleanId")
            Result.failure(e)
        }
    }

    suspend fun markTopUpUnderReview(
        request: TopUpRequest,
        note: String = "الطلب قيد المراجعة والتحقق من وصول المبلغ"
    ): Result<Unit> {
        return try {
            requireMainAdmin()
            db.collection("topup_requests").document(request.id).update(
                mapOf(
                    "status" to "under_review",
                    "adminNote" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "topup_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun approveTopUpRequest(request: TopUpRequest): Result<Unit> {
        return try {
            requireMainAdmin()
            db.runTransaction { tx ->
                val reqRef = db.collection("topup_requests").document(request.id)
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) {
                    throw IllegalStateException("طلب الشحن غير موجود")
                }
                val currentStatus = reqSnap.getString("status") ?: "pending"
                if (currentStatus !in setOf("pending", "under_review", "awaiting_gateway")) {
                    throw IllegalStateException("تمت معالجة هذا الطلب مسبقاً")
                }

                val txId = "topup_${request.id}"
                val txRef = db.collection("wallet_transactions").document(txId)
                if (tx.get(txRef).exists()) {
                    throw IllegalStateException("تم شحن هذا الطلب مسبقاً في السجل المالي")
                }

                val targetUserId = reqSnap.getString("userId") ?: request.userId
                val yuanToCredit = reqSnap.getLong("yuanAmount") ?: request.yuanAmount
                val amountDzd = reqSnap.getLong("amountDzd") ?: request.amountDzd
                val pkgTitle = reqSnap.getString("packageTitle") ?: request.packageTitle
                val paymentRef = reqSnap.getString("paymentReference") ?: request.paymentReference

                val userRef = db.collection("users").document(targetUserId)
                val userSnap = tx.get(userRef)
                if (!userSnap.exists()) {
                    throw IllegalStateException("حساب الزبون غير موجود")
                }
                val balanceBefore = userSnap.getLong("yuanBalance") ?: 0L
                val balanceAfter = balanceBefore + yuanToCredit
                val dramaId = (reqSnap.getString("dramaId") ?: request.dramaId)
                    .ifBlank { userSnap.getString("dramaId") ?: "DR-00000000" }
                val refNumber = generateReferenceNumber("TP")

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to "approved",
                        "adminNote" to "تم تأكيد الدفع وشحن $yuanToCredit YUAN ($refNumber)".take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "yuanBalance" to balanceAfter,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "referenceNumber" to refNumber,
                        "userId" to targetUserId,
                        "dramaId" to dramaId,
                        "type" to "topup",
                        "amount" to yuanToCredit,
                        "balanceBefore" to balanceBefore,
                        "balanceAfter" to balanceAfter,
                        "reason" to "شحن $pkgTitle ($amountDzd دج • $paymentRef)".take(300),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "topup_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun rejectTopUpRequest(request: TopUpRequest, note: String): Result<Unit> {
        val cleanNote = note.trim()
        if (cleanNote.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى كتابة سبب واضح لرفض طلب الشحن."))
        }
        return try {
            requireMainAdmin()
            db.collection("topup_requests").document(request.id).update(
                mapOf(
                    "status" to "rejected",
                    "adminNote" to cleanNote.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "topup_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun addCompensationBalance(targetUserId: String, amount: Long, reason: String): Result<Unit> {
        if (amount <= 0L) {
            return Result.failure(IllegalArgumentException("مبلغ التعويض يجب أن يكون أكبر من الصفر"))
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 2) {
            return Result.failure(IllegalArgumentException("يرجى تسجيل سبب إضافة الرصيد التعويضي"))
        }
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val userRef = db.collection("users").document(targetUserId)
                val userSnap = tx.get(userRef)
                if (!userSnap.exists()) {
                    throw IllegalStateException("المستخدم غير موجود")
                }
                val balanceBefore = userSnap.getLong("yuanBalance") ?: 0L
                val balanceAfter = balanceBefore + amount
                val dramaId = userSnap.getString("dramaId") ?: "DR-00000000"
                val txId = newSafeId("comp")
                val refNumber = generateReferenceNumber("CP")

                tx.update(
                    userRef,
                    mapOf(
                        "yuanBalance" to balanceAfter,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("wallet_transactions").document(txId),
                    mapOf(
                        "referenceNumber" to refNumber,
                        "userId" to targetUserId,
                        "dramaId" to dramaId,
                        "type" to "compensation",
                        "amount" to amount,
                        "balanceBefore" to balanceBefore,
                        "balanceAfter" to balanceAfter,
                        "reason" to "تعويض إداري: $cleanReason".take(300),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun setUserFreezeStatus(targetUserId: String, freeze: Boolean, reason: String): Result<Unit> {
        return try {
            requireUserId()
            val cleanReason = if (freeze) reason.trim().ifBlank { "مخالفة شروط الاستخدام" }.take(300) else ""
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "accountStatus" to if (freeze) "frozen" else "active",
                    "frozenReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun updateEpisodePricing(episodeId: String, priceYuan: Long, free: Boolean): Result<Unit> {
        return try {
            requireMainAdmin()
            val safePrice = if (free) 0L else priceYuan.coerceIn(1L, 10000L)
            db.collection("episodes").document(episodeId).update(
                mapOf(
                    "free" to free,
                    "priceYuan" to safePrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "episodes/$episodeId")
            Result.failure(e)
        }
    }

    suspend fun updateSeriesHeartGoal(seriesId: String, heartGoal: Long): Result<Unit> {
        return try {
            requireMainAdmin()
            db.collection("series").document(seriesId).update(
                mapOf(
                    "heartGoal" to heartGoal.coerceIn(1L, 10_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "series/$seriesId")
            Result.failure(e)
        }
    }

    suspend fun setContentStatus(collection: String, docId: String, status: String): Result<Unit> {
        return try {
            requireMainAdmin()
            val ref = db.collection(collection).document(docId)
            ref.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (collection == "episodes") {
                val seriesId = ref.get().await().getString("seriesId").orEmpty()
                if (seriesId.isNotBlank()) recalculateSeriesEpisodesCount(seriesId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$collection/$docId")
            Result.failure(e)
        }
    }

    suspend fun adjustUserBalance(targetUserId: String, newBalance: Long): Result<Unit> {
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "yuanBalance" to newBalance.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }

    suspend fun updateAppConfig(
        defaultEpisodePrice: Long,
        defaultHeartGoal: Long,
        firstPackageDzd: Long,
        firstPackageYuan: Long,
        maintenanceMode: Boolean,
        baridiMobRip: String,
        ccpAccountNumber: String,
        ccpAccountHolder: String,
        paymentGatewayUrl: String
    ): Result<Unit> {
        val normalizedGateway = EdahabiaGatewayService.normalizeBaseUrl(paymentGatewayUrl)
        if (normalizedGateway.isNotBlank() && !EdahabiaGatewayService.isValidGatewayBaseUrl(normalizedGateway)) {
            return Result.failure(
                IllegalArgumentException("رابط بوابة الدفع يجب أن يكون رابط HTTPS عام وآمن (مثال: https://pay.example.com)")
            )
        }
        return try {
            requireMainAdmin()
            db.collection("app_config").document("settings").set(
                mapOf(
                    "defaultEpisodePrice" to defaultEpisodePrice.coerceIn(1L, 10000L),
                    "defaultHeartGoal" to defaultHeartGoal.coerceIn(1L, 10_000_000L),
                    "firstPackageDzd" to firstPackageDzd.coerceAtLeast(1L),
                    "firstPackageYuan" to firstPackageYuan.coerceAtLeast(1L),
                    "maintenanceMode" to maintenanceMode,
                    "baridiMobRip" to baridiMobRip.trim().take(60),
                    "ccpAccountNumber" to ccpAccountNumber.trim().take(40),
                    "ccpAccountHolder" to ccpAccountHolder.trim().take(120),
                    "paymentGatewayUrl" to normalizedGateway.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_config/settings")
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, operationType: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence<Throwable>(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
