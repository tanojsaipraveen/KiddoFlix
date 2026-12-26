package com.example.data.remote

import com.example.util.NetworkSecurity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val isPreRelease: Boolean,
    val isBranchFallback: Boolean = false,
    val apkSha: String? = null
)

sealed interface GitHubUpdateResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo, val currentVersion: String) : GitHubUpdateResult
    data class UpToDate(val latestTag: String, val currentVersion: String, val releaseUrl: String) : GitHubUpdateResult
    data class Error(val message: String) : GitHubUpdateResult
}

/**
 * Keyless GitHub Releases update checker for public repositories.
 * Validates repo slugs, bounds response reads, and only exposes verified
 * HTTPS GitHub release/asset URLs for browser download via ACTION_VIEW.
 */
class GitHubUpdateClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun checkLatestRelease(
        repoInput: String,
        currentVersion: String
    ): GitHubUpdateResult = withContext(Dispatchers.IO) {
        val slug = parseRepoSlug(repoInput)
            ?: return@withContext GitHubUpdateResult.Error(
                "Enter a valid GitHub repository like owner/repo or https://github.com/owner/repo."
            )

        val apiUrl = "https://api.github.com/repos/$slug/releases/latest"
        if (!NetworkSecurity.isSafePublicHttpsUrl(apiUrl, resolveDns = true)) {
            return@withContext GitHubUpdateResult.Error("Unable to reach GitHub safely right now.")
        }

        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "KiddoFlix-Android/1.0")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    404 -> return@withContext checkApkDownloadFolder(slug, currentVersion)
                    403, 429 -> return@withContext GitHubUpdateResult.Error(
                        "GitHub rate limit reached. Please wait a bit and try again."
                    )
                    !in 200..299 -> return@withContext GitHubUpdateResult.Error(
                        "GitHub returned HTTP ${response.code}. Please try again later."
                    )
                }

                val bodyString = readBoundedBody(response.body)
                if (bodyString.isBlank()) {
                    return@withContext GitHubUpdateResult.Error("Received an empty response from GitHub.")
                }

                val json = JSONObject(bodyString)
                if (json.optBoolean("draft", false)) {
                    return@withContext GitHubUpdateResult.Error("Only draft releases exist on GitHub so far.")
                }

                val tagName = json.optString("tag_name").trim()
                if (tagName.isEmpty()) {
                    return@withContext GitHubUpdateResult.Error("Latest GitHub release is missing a version tag.")
                }

                val releaseUrl = json.optString("html_url").trim()
                    .takeIf { isAllowedGitHubUrl(it) }
                    ?: "https://github.com/$slug/releases"

                var apkUrl: String? = null
                var apkName: String? = null
                var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name").trim()
                        val downloadUrl = asset.optString("browser_download_url").trim()
                        if (name.endsWith(".apk", ignoreCase = true) &&
                            !name.contains("androidTest", ignoreCase = true) &&
                            isAllowedGitHubUrl(downloadUrl)
                        ) {
                            apkUrl = downloadUrl
                            apkName = name
                            apkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                            break
                        }
                    }
                }

                val release = GitHubReleaseInfo(
                    tagName = tagName,
                    title = json.optString("name").trim().ifBlank { tagName },
                    releaseNotes = json.optString("body").trim().take(2000),
                    releaseUrl = releaseUrl,
                    apkDownloadUrl = apkUrl,
                    apkName = apkName,
                    apkSizeBytes = apkSize,
                    publishedAt = json.optString("published_at").trim(),
                    isPreRelease = json.optBoolean("prerelease", false)
                )

                if (isNewerVersion(release.tagName, currentVersion)) {
                    GitHubUpdateResult.UpdateAvailable(release, currentVersion)
                } else {
                    GitHubUpdateResult.UpToDate(release.tagName, currentVersion, release.releaseUrl)
                }
            }
        } catch (_: UnknownHostException) {
            GitHubUpdateResult.Error("No internet connection. Connect to Wi-Fi and try again.")
        } catch (_: Exception) {
            GitHubUpdateResult.Error("Couldn't check GitHub for updates right now. Please try again.")
        }
    }

    private fun checkApkDownloadFolder(slug: String, currentVersion: String): GitHubUpdateResult {
        val contentsUrl = "https://api.github.com/repos/$slug/contents/$APK_DOWNLOAD_FOLDER"
        if (!NetworkSecurity.isSafePublicHttpsUrl(contentsUrl, resolveDns = true)) {
            return GitHubUpdateResult.Error("Unable to reach GitHub safely right now.")
        }

        val request = Request.Builder()
            .url(contentsUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "KiddoFlix-Android/1.0")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 404) {
                return GitHubUpdateResult.Error(
                    "No release or $APK_DOWNLOAD_FOLDER folder found in $slug."
                )
            }
            if (response.code == 403 || response.code == 429) {
                return GitHubUpdateResult.Error(
                    "GitHub rate limit reached. Please wait a bit and try again."
                )
            }
            if (!response.isSuccessful) {
                return GitHubUpdateResult.Error(
                    "GitHub returned HTTP ${response.code}. Please try again later."
                )
            }

            val body = readBoundedBody(response.body)
            if (body.isBlank()) {
                return GitHubUpdateResult.Error("Received an empty response from GitHub.")
            }

            val array = org.json.JSONArray(body)
            var apkName: String? = null
            var apkSize = 0L
            var apkSha: String? = null
            var downloadUrl: String? = null
            var fileHtmlUrl: String? = null

            for (i in 0 until array.length()) {
                val entry = array.optJSONObject(i) ?: continue
                val name = entry.optString("name").trim()
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val rawUrl = entry.optString("download_url").trim()
                val htmlUrl = entry.optString("html_url").trim()
                apkName = name
                apkSize = entry.optLong("size", 0L).coerceAtLeast(0L)
                apkSha = entry.optString("sha").trim().takeIf { it.isNotEmpty() }
                downloadUrl = rawUrl.takeIf { isAllowedGitHubUrl(it) }
                fileHtmlUrl = htmlUrl.takeIf { isAllowedGitHubUrl(it) }
                break
            }

            if (apkName == null) {
                return GitHubUpdateResult.Error("No APK file found in $slug/$APK_DOWNLOAD_FOLDER.")
            }

            val (commitSummary, commitDate) = fetchLatestFolderCommit(slug)
            val folderUrl = "https://github.com/$slug/tree/HEAD/$APK_DOWNLOAD_FOLDER"
            val notes = if (!commitSummary.isNullOrBlank()) {
                commitSummary
            } else {
                "Latest APK from $APK_DOWNLOAD_FOLDER."
            }

            val release = GitHubReleaseInfo(
                tagName = apkSha?.take(7) ?: "latest",
                title = apkName,
                releaseNotes = notes,
                releaseUrl = fileHtmlUrl ?: folderUrl,
                apkDownloadUrl = downloadUrl ?: fileHtmlUrl ?: folderUrl,
                apkName = apkName,
                apkSizeBytes = apkSize,
                publishedAt = commitDate.orEmpty(),
                isPreRelease = false,
                isBranchFallback = true,
                apkSha = apkSha
            )
            return GitHubUpdateResult.UpdateAvailable(release, currentVersion)
        }
    }

    /**
     * Downloads an APK directly from a verified HTTPS GitHub URL into [updatesDir]
     * while reporting live progress and enforcing redirect, host, and size limits.
     */
    suspend fun downloadApkToCache(
        downloadUrl: String,
        updatesDir: File,
        expectedSizeBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanUrl = downloadUrl.trim()
        if (!isAllowedGitHubUrl(cleanUrl)) {
            return@withContext Result.failure(
                SecurityException("Only verified HTTPS GitHub download URLs are allowed.")
            )
        }

        val downloadClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        updatesDir.mkdirs()
        val tempFile = File(updatesDir, "kiddoflix-update.apk.tmp")
        val finalFile = File(updatesDir, UPDATE_APK_FILE_NAME)
        if (!NetworkSecurity.isPathWithin(tempFile, updatesDir) ||
            !NetworkSecurity.isPathWithin(finalFile, updatesDir)
        ) {
            return@withContext Result.failure(SecurityException("Invalid update cache path."))
        }

        try {
            val response = executeGitHubDownloadWithRedirects(downloadClient, cleanUrl)
                ?: return@withContext Result.failure(
                    IllegalStateException("Download blocked: redirect left verified GitHub hosts.")
                )

            response.use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("GitHub download failed (HTTP ${res.code}).")
                    )
                }
                val contentType = res.header("Content-Type")?.lowercase()?.substringBefore(';')?.trim().orEmpty()
                if (contentType == "text/html" || contentType == "application/json") {
                    return@withContext Result.failure(
                        IllegalStateException("That link returned a web page instead of an APK file.")
                    )
                }

                val body = res.body ?: return@withContext Result.failure(
                    IllegalStateException("Received an empty APK file from GitHub.")
                )
                val serverTotal = body.contentLength()
                val totalBytes = when {
                    serverTotal > 0L -> serverTotal
                    expectedSizeBytes > 0L -> expectedSizeBytes
                    else -> -1L
                }
                if (totalBytes > MAX_APK_BYTES) {
                    return@withContext Result.failure(
                        IllegalStateException("APK exceeds the 150 MB safety limit.")
                    )
                }

                var downloaded = 0L
                var lastReportAt = 0L
                FileOutputStream(tempFile, false).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IllegalStateException("APK exceeds the 150 MB safety limit.")
                            }
                            output.write(buffer, 0, read)
                            val now = System.currentTimeMillis()
                            if (now - lastReportAt >= 120L) {
                                lastReportAt = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                    }
                }
                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                Result.success(finalFile)
            }
        } catch (ce: CancellationException) {
            runCatching { tempFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(e)
        }
    }

    private fun executeGitHubDownloadWithRedirects(
        client: OkHttpClient,
        initialUrl: String
    ): Response? {
        var currentUrl = initialUrl
        repeat(MAX_DOWNLOAD_REDIRECTS + 1) { hop ->
            if (!isAllowedGitHubUrl(currentUrl)) return null
            if (!NetworkSecurity.isSafePublicHttpsUrl(currentUrl, resolveDns = true)) return null
            val request = Request.Builder()
                .url(currentUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "KiddoFlix-Android/1.0")
                .get()
                .build()
            val response = client.newCall(request).execute()
            if (response.code in REDIRECT_CODES && hop < MAX_DOWNLOAD_REDIRECTS) {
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

    private fun fetchLatestFolderCommit(slug: String): Pair<String?, String?> {
        val commitsUrl = "https://api.github.com/repos/$slug/commits?path=$APK_DOWNLOAD_FOLDER&per_page=1"
        if (!NetworkSecurity.isSafePublicHttpsUrl(commitsUrl, resolveDns = true)) {
            return null to null
        }
        val request = Request.Builder()
            .url(commitsUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "KiddoFlix-Android/1.0")
            .get()
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null to null
                val body = readBoundedBody(response.body)
                val array = org.json.JSONArray(body)
                val first = array.optJSONObject(0) ?: return@use null to null
                val commit = first.optJSONObject("commit")
                val message = commit?.optString("message")?.lineSequence()?.firstOrNull()?.trim()?.take(180)
                val date = commit?.optJSONObject("committer")?.optString("date")?.trim()
                message to date
            }
        }.getOrDefault(null to null)
    }

    private fun readBoundedBody(body: ResponseBody?): String {
        if (body == null) return ""
        val out = ByteArrayOutputStream()
        body.byteStream().use { input ->
            val buf = ByteArray(8 * 1024)
            var total = 0
            while (total < MAX_RESPONSE_BYTES) {
                val read = input.read(buf, 0, minOf(buf.size, MAX_RESPONSE_BYTES - total))
                if (read == -1) break
                out.write(buf, 0, read)
                total += read
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    companion object {
        const val UPDATE_APK_FILE_NAME = "kiddoflix-update.apk"
        private const val APK_DOWNLOAD_FOLDER = "APK_DOWNLOAD"
        private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512 KB
        private const val MAX_APK_BYTES = 150L * 1024L * 1024L // 150 MB
        private const val MAX_DOWNLOAD_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val SLUG_PART_REGEX = Regex("^[A-Za-z0-9._-]{1,100}$")
        private val ALLOWED_GITHUB_HOSTS = setOf(
            "github.com",
            "www.github.com",
            "objects.githubusercontent.com",
            "raw.githubusercontent.com"
        )

        /**
         * Accepts `owner/repo` or `https://github.com/owner/repo` (with optional `.git` or trailing path)
         * and returns normalized `owner/repo`, or `null` if invalid.
         */
        fun parseRepoSlug(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return null

            val path = if (trimmed.contains("://")) {
                val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
                if (!uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.scheme.equals("http", ignoreCase = true)
                ) {
                    return null
                }
                val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
                if (host != "github.com" && host != "www.github.com") return null
                uri.path.orEmpty().trimStart('/')
            } else {
                trimmed.trimStart('/')
            }

            val segments = path.split('/').filter { it.isNotBlank() }
            if (segments.size < 2) return null

            val owner = segments[0]
            val repo = segments[1].removeSuffix(".git")
            if (!isValidSlugPart(owner) || !isValidSlugPart(repo)) return null
            return "$owner/$repo"
        }

        private fun isValidSlugPart(part: String): Boolean {
            if (part == "." || part == "..") return false
            return SLUG_PART_REGEX.matches(part)
        }

        /**
         * Ensures outgoing browser download/release links stay strictly on HTTPS GitHub hosts.
         */
        fun isAllowedGitHubUrl(rawUrl: String): Boolean {
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
            return host in ALLOWED_GITHUB_HOSTS
        }

        /**
         * Returns true when [latestTag] represents a strictly newer version than [currentVersion].
         * Supports tags like `v1.2.0`, `1.2.3`, `1.10`, and `1.2.0-beta.1`.
         */
        fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
            val latest = parseVersion(latestTag)
            val current = parseVersion(currentVersion)
            val maxLen = maxOf(latest.numbers.size, current.numbers.size)
            for (i in 0 until maxLen) {
                val a = latest.numbers.getOrElse(i) { 0 }
                val b = current.numbers.getOrElse(i) { 0 }
                if (a != b) return a > b
            }
            // Same numeric version: a stable release is newer than a pre-release
            return !latest.isPreRelease && current.isPreRelease
        }

        private data class ParsedVersion(val numbers: List<Int>, val isPreRelease: Boolean)

        private fun parseVersion(raw: String): ParsedVersion {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            val isPre = cleaned.contains('-')
            val numericPart = cleaned.substringBefore('-').substringBefore('+')
            val numbers = numericPart.split('.').mapNotNull { it.trim().toIntOrNull() }
            return ParsedVersion(
                numbers = if (numbers.isEmpty()) listOf(0) else numbers,
                isPreRelease = isPre
            )
        }
    }
}
