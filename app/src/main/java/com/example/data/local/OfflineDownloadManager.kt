package com.example.data.local

import android.content.Context
import com.example.data.model.Episode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class OfflineDownloadManager(
    context: Context,
    private val dao: DownloadedEpisodeDao = DramaLocalDatabase.getInstance(context).downloadedEpisodeDao()
) {
    private val appContext = context.applicationContext
    private val downloadsDir: File = File(appContext.filesDir, "offline_episodes").apply {
        if (!exists()) mkdirs()
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    fun observeDownloads(userId: String): Flow<List<DownloadedEpisodeEntity>> =
        dao.observeDownloads(userId)

    suspend fun getLocalFileIfValid(userId: String, episodeId: String): File? = withContext(Dispatchers.IO) {
        val record = dao.getDownload(userId, episodeId) ?: return@withContext null
        val file = File(record.localFilePath)
        if (file.exists() && file.length() > 0L) file else null
    }

    suspend fun downloadEpisode(
        userId: String,
        episode: Episode,
        hasAccess: Boolean,
        coverUrl: String
    ): Result<DownloadedEpisodeEntity> = withContext(Dispatchers.IO) {
        if (!hasAccess) {
            return@withContext Result.failure(IllegalStateException("يجب شراء الحلقة أولاً قبل التنزيل"))
        }
        if (episode.videoUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("رابط الفيديو غير متاح"))
        }
        val safeUserDir = File(downloadsDir, userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")).apply {
            if (!exists()) mkdirs()
        }
        val safeEpId = episode.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val destFile = File(safeUserDir, "$safeEpId.mp4")
        val tempFile = File(safeUserDir, "$safeEpId.mp4.tmp")

        try {
            _downloadProgress.update { it + (episode.id to 0.02f) }

            if (episode.videoUrl.startsWith("http://") || episode.videoUrl.startsWith("https://")) {
                val request = Request.Builder().url(episode.videoUrl).build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("فشل التنزيل (${response.code})")
                    }
                    val body = response.body ?: error("ملف الفيديو فارغ")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val progress = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.99f)
                                } else {
                                    0.5f
                                }
                                _downloadProgress.update { it + (episode.id to progress) }
                            }
                        }
                    }
                }
            } else {
                // Handle local content:// or file:// URIs if provided during creator testing
                val uri = android.net.Uri.parse(episode.videoUrl)
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: error("تعذر قراءة ملف الفيديو")
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val entity = DownloadedEpisodeEntity(
                episodeId = episode.id,
                userId = userId,
                seriesId = episode.seriesId,
                seriesTitle = episode.seriesTitle,
                channelName = episode.channelName,
                episodeNumber = episode.episodeNumber,
                episodeTitle = episode.title,
                coverUrl = coverUrl.ifBlank { episode.thumbnailUrl },
                localFilePath = destFile.absolutePath,
                fileSizeBytes = destFile.length(),
                downloadedAtEpochMs = System.currentTimeMillis()
            )
            dao.upsertDownload(entity)
            _downloadProgress.update { it - episode.id }
            Result.success(entity)
        } catch (e: Exception) {
            tempFile.delete()
            _downloadProgress.update { it - episode.id }
            Result.failure(e)
        }
    }

    suspend fun deleteDownload(userId: String, episodeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val record = dao.getDownload(userId, episodeId)
            if (record != null) {
                File(record.localFilePath).delete()
                dao.deleteDownload(userId, episodeId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
