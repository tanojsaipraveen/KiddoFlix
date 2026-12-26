package com.example.data.download

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.local.DownloadStatus
import com.example.data.local.KiddoFlixDatabase
import com.example.data.media.LocalVideoImporter
import com.example.data.remote.YouTubeUrlParser
import com.example.util.NetworkSecurity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

class VideoDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)
        if (taskId <= 0L) return@withContext Result.failure()

        val db = KiddoFlixDatabase.getInstance(applicationContext)
        val downloadDao = db.downloadDao()
        val videoDao = db.videoDao()

        val task = downloadDao.getById(taskId) ?: return@withContext Result.failure()

        // Hard safety guard: never attempt to download YouTube URLs.
        if (YouTubeUrlParser.extractVideoId(task.sourceUrl) != null) {
            downloadDao.updateProgress(
                taskId = taskId,
                status = DownloadStatus.FAILED.name,
                bytesDownloaded = task.bytesDownloaded,
                totalBytes = task.totalBytes,
                errorMessage = "YouTube videos can only be played via the official embedded player."
            )
            return@withContext Result.failure()
        }

        val downloadsDir = File(applicationContext.filesDir, "downloads").apply { mkdirs() }
        val targetFile = File(task.targetPath)
        if (!NetworkSecurity.isPathWithin(targetFile, downloadsDir)) {
            downloadDao.updateProgress(
                taskId = taskId,
                status = DownloadStatus.FAILED.name,
                bytesDownloaded = 0L,
                totalBytes = task.totalBytes,
                errorMessage = "Invalid download destination."
            )
            return@withContext Result.failure()
        }
        targetFile.parentFile?.mkdirs()

        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
        var totalBytes = task.totalBytes

        downloadDao.updateProgress(
            taskId = taskId,
            status = DownloadStatus.DOWNLOADING.name,
            bytesDownloaded = existingBytes,
            totalBytes = totalBytes,
            errorMessage = null
        )

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        try {
            val response = executeWithSafeRedirects(client, task.sourceUrl, existingBytes)
                ?: run {
                    downloadDao.updateProgress(
                        taskId = taskId,
                        status = DownloadStatus.FAILED.name,
                        bytesDownloaded = existingBytes,
                        totalBytes = totalBytes,
                        errorMessage = "Download blocked: only public https:// links are allowed."
                    )
                    return@withContext Result.failure()
                }
            response.use { res ->
                // If server ignored Range (200 instead of 206), restart cleanly.
                val isResumed = res.code == 206 && existingBytes > 0L
                if (!res.isSuccessful && res.code != 416) {
                    downloadDao.updateProgress(
                        taskId = taskId,
                        status = DownloadStatus.FAILED.name,
                        bytesDownloaded = existingBytes,
                        totalBytes = totalBytes,
                        errorMessage = "Server returned error ${res.code}. Check the link."
                    )
                    return@withContext Result.failure()
                }

                if (res.code == 416 && existingBytes > 0L) {
                    finalizeDownload(taskId, task.videoId, targetFile, existingBytes)
                    return@withContext Result.success()
                }

                val contentType = res.header("Content-Type")?.lowercase()?.substringBefore(';')?.trim().orEmpty()
                if (contentType in BLOCKED_CONTENT_TYPES) {
                    downloadDao.updateProgress(
                        taskId = taskId,
                        status = DownloadStatus.FAILED.name,
                        bytesDownloaded = existingBytes,
                        totalBytes = totalBytes,
                        errorMessage = "That link returned a web page instead of a video file."
                    )
                    return@withContext Result.failure()
                }

                val body = res.body ?: run {
                    downloadDao.updateProgress(
                        taskId = taskId,
                        status = DownloadStatus.FAILED.name,
                        bytesDownloaded = existingBytes,
                        totalBytes = totalBytes,
                        errorMessage = "Empty file received from server."
                    )
                    return@withContext Result.failure()
                }

                val contentLength = body.contentLength()
                totalBytes = when {
                    isResumed && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> totalBytes
                }
                if (totalBytes > MAX_DOWNLOAD_BYTES) {
                    downloadDao.updateProgress(
                        taskId = taskId,
                        status = DownloadStatus.FAILED.name,
                        bytesDownloaded = existingBytes,
                        totalBytes = totalBytes,
                        errorMessage = "This video exceeds the 2 GB offline safety limit."
                    )
                    return@withContext Result.failure()
                }

                var downloaded = if (isResumed) existingBytes else 0L
                var lastReportAt = 0L

                FileOutputStream(targetFile, isResumed).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (isStopped) {
                                // Respect pause or cancel triggered by the user.
                                val current = downloadDao.getById(taskId)
                                val nextStatus = when (current?.parsedStatus) {
                                    DownloadStatus.CANCELLED -> DownloadStatus.CANCELLED
                                    else -> DownloadStatus.PAUSED
                                }
                                if (nextStatus == DownloadStatus.CANCELLED) {
                                    targetFile.delete()
                                    downloadDao.deleteById(taskId)
                                } else {
                                    downloadDao.updateProgress(
                                        taskId = taskId,
                                        status = DownloadStatus.PAUSED.name,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        errorMessage = null
                                    )
                                }
                                return@withContext Result.success()
                            }

                            val read = input.read(buffer)
                            if (read == -1) break
                            if (downloaded + read > MAX_DOWNLOAD_BYTES) {
                                output.flush()
                                targetFile.delete()
                                downloadDao.updateProgress(
                                    taskId = taskId,
                                    status = DownloadStatus.FAILED.name,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                    errorMessage = "This video exceeds the 2 GB offline safety limit."
                                )
                                return@withContext Result.failure()
                            }
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportAt >= 300L) {
                                lastReportAt = now
                                downloadDao.updateProgress(
                                    taskId = taskId,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                    errorMessage = null
                                )
                                setProgress(
                                    workDataOf(
                                        KEY_BYTES_DOWNLOADED to downloaded,
                                        KEY_TOTAL_BYTES to totalBytes
                                    )
                                )
                            }
                        }
                    }
                }

                finalizeDownload(taskId, task.videoId, targetFile, downloaded)
                return@withContext Result.success()
            }
        } catch (_: CancellationException) {
            val current = downloadDao.getById(taskId)
            val currentLength = if (targetFile.exists()) targetFile.length() else existingBytes
            if (current?.parsedStatus == DownloadStatus.CANCELLED) {
                targetFile.delete()
                downloadDao.deleteById(taskId)
            } else if (current != null && current.parsedStatus != DownloadStatus.COMPLETED) {
                downloadDao.updateProgress(
                    taskId = taskId,
                    status = DownloadStatus.PAUSED.name,
                    bytesDownloaded = currentLength,
                    totalBytes = totalBytes,
                    errorMessage = null
                )
            }
            return@withContext Result.success()
        } catch (e: Exception) {
            val currentLength = if (targetFile.exists()) targetFile.length() else existingBytes
            downloadDao.updateProgress(
                taskId = taskId,
                status = DownloadStatus.FAILED.name,
                bytesDownloaded = currentLength,
                totalBytes = totalBytes,
                errorMessage = e.localizedMessage?.take(120) ?: "Download failed. Check your connection."
            )
            return@withContext Result.failure()
        }
    }

    private suspend fun finalizeDownload(
        taskId: Long,
        videoId: Long,
        targetFile: File,
        finalSize: Long
    ) {
        val db = KiddoFlixDatabase.getInstance(applicationContext)
        val importer = LocalVideoImporter(applicationContext)
        val (durationMs, thumbPath) = importer.extractFromFile(targetFile, "dl_$videoId")

        db.videoDao().attachDownloadedFile(
            videoId = videoId,
            localUri = Uri.fromFile(targetFile).toString(),
            sizeBytes = finalSize,
            durationMs = durationMs,
            thumbnailUri = thumbPath
        )
        db.downloadDao().updateProgress(
            taskId = taskId,
            status = DownloadStatus.COMPLETED.name,
            bytesDownloaded = finalSize,
            totalBytes = finalSize,
            errorMessage = null
        )
    }

    private fun executeWithSafeRedirects(
        client: OkHttpClient,
        initialUrl: String,
        existingBytes: Long
    ): Response? {
        var currentUrl = initialUrl.trim()
        repeat(MAX_REDIRECTS + 1) { hop ->
            if (YouTubeUrlParser.extractVideoId(currentUrl) != null) return null
            if (!NetworkSecurity.isSafePublicHttpsUrl(currentUrl, resolveDns = true)) return null

            val requestBuilder = Request.Builder()
                .url(currentUrl)
                .header("User-Agent", "KiddoFlix-Android/1.0")
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            val response = client.newCall(requestBuilder.build()).execute()
            if (response.code in REDIRECT_CODES && hop < MAX_REDIRECTS) {
                val location = response.header("Location")
                response.close()
                if (location.isNullOrBlank()) return null
                currentUrl = runCatching { URI(currentUrl).resolve(location).toString() }.getOrNull()
                    ?: return null
            } else {
                return response
            }
        }
        return null
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val KEY_BYTES_DOWNLOADED = "bytes_downloaded"
        const val KEY_TOTAL_BYTES = "total_bytes"
        private const val MAX_REDIRECTS = 5
        private const val MAX_DOWNLOAD_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val BLOCKED_CONTENT_TYPES = setOf(
            "text/html",
            "application/xhtml+xml",
            "application/json",
            "application/xml",
            "text/xml",
            "text/plain"
        )

        fun uniqueWorkName(taskId: Long): String = "kiddoflix_download_$taskId"
    }
}
