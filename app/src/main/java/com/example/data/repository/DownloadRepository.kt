package com.example.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.download.VideoDownloadWorker
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.DownloadWithVideo
import com.example.data.local.SourceType
import com.example.data.local.VideoDao
import com.example.data.local.VideoEntity
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.remote.YouTubeUrlParser
import com.example.util.NetworkSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI
import java.util.UUID

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val videoDao: VideoDao,
    private val parentPreferences: ParentPreferencesRepository
) {
    private val workManager: WorkManager = WorkManager.getInstance(context)

    val downloadsWithVideos: Flow<List<DownloadWithVideo>> = combine(
        downloadDao.observeAll(),
        videoDao.observeAll()
    ) { tasks, videos ->
        val videoMap = videos.associateBy { it.id }
        tasks.mapNotNull { task ->
            videoMap[task.videoId]?.let { video -> DownloadWithVideo(task, video) }
        }
    }

    fun getDownloadsDir(): File = File(context.filesDir, "downloads").apply { mkdirs() }

    suspend fun getUsedStorageBytes(): Long = withContext(Dispatchers.IO) {
        val dlBytes = getDownloadsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val thumbBytes = File(context.filesDir, "thumbnails").takeIf { it.exists() }
            ?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        dlBytes + thumbBytes
    }

    fun validateDirectVideoUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return "Please paste a direct video URL."
        if (YouTubeUrlParser.extractVideoId(trimmed) != null) {
            return "YouTube videos cannot be downloaded directly. Use the YouTube tab for official embedded playback."
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return "That URL doesn't look valid."
        if (uri.scheme?.lowercase() != "https") {
            return "Please use a secure https:// video link."
        }
        if (uri.host.isNullOrBlank()) {
            return "Missing website host in URL."
        }
        if (!NetworkSecurity.isSafePublicHttpsUrl(trimmed, resolveDns = true)) {
            return "Please use a public https:// video link (local or private network addresses are blocked)."
        }
        return null
    }

    suspend fun enqueueDirectDownload(
        title: String,
        sourceName: String,
        url: String,
        categoryId: Long?,
        playlistIds: List<Long>,
        playlistAddAction: suspend (Long, Long) -> Unit
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val validationError = validateDirectVideoUrl(url)
            if (validationError != null) throw IllegalArgumentException(validationError)

            val safeExt = inferExtension(url)
            val fileName = "video_${UUID.randomUUID().toString().take(8)}.$safeExt"
            val targetFile = File(getDownloadsDir(), fileName)

            val videoId = videoDao.insert(
                VideoEntity(
                    title = title.trim().ifBlank { "Offline Video" },
                    channelName = sourceName.trim().ifBlank { "Authorized Download" },
                    sourceType = SourceType.DIRECT_DOWNLOAD.name,
                    sourceUrl = url.trim(),
                    categoryId = categoryId
                )
            )
            playlistIds.forEach { playlistId -> playlistAddAction(playlistId, videoId) }

            val taskId = downloadDao.insert(
                DownloadTaskEntity(
                    videoId = videoId,
                    sourceUrl = url.trim(),
                    targetPath = targetFile.absolutePath,
                    status = DownloadStatus.QUEUED.name
                )
            )
            startWorker(taskId)
            taskId
        }
    }

    suspend fun pauseDownload(taskId: Long) = withContext(Dispatchers.IO) {
        val task = downloadDao.getById(taskId) ?: return@withContext
        downloadDao.updateProgress(
            taskId = taskId,
            status = DownloadStatus.PAUSED.name,
            bytesDownloaded = File(task.targetPath).takeIf { it.exists() }?.length() ?: task.bytesDownloaded,
            totalBytes = task.totalBytes,
            errorMessage = null
        )
        workManager.cancelUniqueWork(VideoDownloadWorker.uniqueWorkName(taskId))
    }

    suspend fun resumeDownload(taskId: Long) = withContext(Dispatchers.IO) {
        val task = downloadDao.getById(taskId) ?: return@withContext
        if (task.parsedStatus == DownloadStatus.COMPLETED) return@withContext
        startWorker(taskId)
    }

    suspend fun cancelDownload(taskId: Long, removeVideoIfNotReady: Boolean = true) =
        withContext(Dispatchers.IO) {
            val task = downloadDao.getById(taskId) ?: return@withContext
            downloadDao.updateProgress(
                taskId = taskId,
                status = DownloadStatus.CANCELLED.name,
                bytesDownloaded = task.bytesDownloaded,
                totalBytes = task.totalBytes,
                errorMessage = null
            )
            workManager.cancelUniqueWork(VideoDownloadWorker.uniqueWorkName(taskId))
            val targetFile = File(task.targetPath)
            if (NetworkSecurity.isPathWithin(targetFile, getDownloadsDir())) {
                runCatching { targetFile.delete() }
            }
            downloadDao.deleteById(taskId)
            if (removeVideoIfNotReady) {
                val video = videoDao.getById(task.videoId)
                if (video != null && video.localUri.isNullOrBlank()) {
                    videoDao.deleteById(video.id)
                }
            }
        }

    suspend fun deleteDownloadedFile(video: VideoEntity) = withContext(Dispatchers.IO) {
        val downloadsDir = getDownloadsDir()
        val thumbnailsDir = File(context.filesDir, "thumbnails")
        val task = downloadDao.getByVideoId(video.id)
        if (task != null) {
            workManager.cancelUniqueWork(VideoDownloadWorker.uniqueWorkName(task.id))
            val targetFile = File(task.targetPath)
            if (NetworkSecurity.isPathWithin(targetFile, downloadsDir)) {
                runCatching { targetFile.delete() }
            }
            downloadDao.deleteById(task.id)
        }
        video.localUri?.takeIf { it.startsWith("file://") }?.let { local ->
            runCatching {
                val localFile = File(java.net.URI(local))
                if (NetworkSecurity.isPathWithin(localFile, downloadsDir)) {
                    localFile.delete()
                }
            }
        }
        video.thumbnailUri?.takeIf { it.startsWith("/") }?.let { thumb ->
            val thumbFile = File(thumb)
            if (NetworkSecurity.isPathWithin(thumbFile, thumbnailsDir)) {
                runCatching { thumbFile.delete() }
            }
        }
        videoDao.delete(video)
    }

    private suspend fun startWorker(taskId: Long) {
        val wifiOnly = parentPreferences.isWifiOnlyDownloadsEnabled()
        val request = OneTimeWorkRequestBuilder<VideoDownloadWorker>()
            .setInputData(workDataOf(VideoDownloadWorker.KEY_TASK_ID to taskId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build()
            )
            .build()

        downloadDao.updateWorkIdAndStatus(
            taskId = taskId,
            workId = request.id.toString(),
            status = DownloadStatus.QUEUED.name
        )
        workManager.enqueueUniqueWork(
            VideoDownloadWorker.uniqueWorkName(taskId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun inferExtension(url: String): String {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".webm") -> "webm"
            path.endsWith(".mkv") -> "mkv"
            path.endsWith(".mov") -> "mov"
            else -> "mp4"
        }
    }
}
