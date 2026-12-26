package com.example.data.remote

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class KidsBrowseCategory(
    val id: String,
    val label: String
) {
    ALL("all", "All Kids"),
    RHYMES("rhymes", "Rhymes"),
    LEARNING("learning", "ABC & 123"),
    STORIES("stories", "Stories"),
    CRAFTS("crafts", "Crafts"),
    TELUGU("telugu", "Telugu");

    companion object {
        fun fromId(id: String): KidsBrowseCategory =
            entries.firstOrNull { it.id == id && it != ALL } ?: RHYMES
    }
}

data class TrustedKidsChannel(
    val channelId: String,
    val displayName: String,
    val category: KidsBrowseCategory
)

data class KidsBrowseVideo(
    val youtubeId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val category: KidsBrowseCategory,
    val channelId: String = ""
) {
    val canonicalUrl: String get() = YouTubeUrlParser.canonicalUrl(youtubeId)
}

sealed interface KidsBrowseResponse {
    data class Success(val videos: List<KidsBrowseVideo>) : KidsBrowseResponse
    data class Error(val message: String) : KidsBrowseResponse
}

/**
 * Keyless official YouTube public Atom/RSS feed client curated strictly to trusted
 * Made-for-Kids channels. Requires zero API keys, zero quota, and zero scraping.
 */
class YouTubeKidsBrowseClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private data class CachedChannelFeed(
        val fetchedAtMs: Long,
        val videos: List<KidsBrowseVideo>
    )

    private val feedCache = ConcurrentHashMap<String, CachedChannelFeed>()

    private val blockedTerms = listOf(
        "prank", "horror", "scary", "gore", "blood", "murder", "kill ",
        "zombie", "18+", "nsfw", "roast", "diss track", "fight ", "gun "
    )

    val trustedChannels: List<TrustedKidsChannel> = listOf(
        // Rhymes & Songs
        TrustedKidsChannel("UCLsooMJoIpl_7ux2jvdPB-Q", "Super Simple Songs", KidsBrowseCategory.RHYMES),
        TrustedKidsChannel("UCbCmjCuTUZos6Inko4u57UQ", "CoComelon", KidsBrowseCategory.RHYMES),
        TrustedKidsChannel("UCBnZ16ahKA2DZ_T5W0FPUXg", "ChuChu TV", KidsBrowseCategory.RHYMES),
        // ABC, Numbers & Preschool Learning
        TrustedKidsChannel("UCoookXUzPciGrEZEXmh4Jjg", "Sesame Street", KidsBrowseCategory.LEARNING),
        TrustedKidsChannel("UCV86DYGMR1R6fplbMyEnd5A", "Numberblocks", KidsBrowseCategory.LEARNING),
        // Stories & Read-Along
        TrustedKidsChannel("UCcdwLMPsaU2ezNSJU1nFoBQ", "Pinkfong", KidsBrowseCategory.STORIES),
        TrustedKidsChannel("UCGVrxaJHUQHbPSUVDZ8sUVQ", "Geethanjali Kids", KidsBrowseCategory.STORIES),
        // Drawing & Crafts
        TrustedKidsChannel("UC5XMF3Inoi8R9nSI8ChOsdQ", "Art for Kids Hub", KidsBrowseCategory.CRAFTS),
        // Telugu Rhymes & Kids Learning
        TrustedKidsChannel("UCHvoq_rGmOKJKGId1nD1V4Q", "infobells - Telugu", KidsBrowseCategory.TELUGU),
        TrustedKidsChannel("UCCdymBMKUtoNmgfam-hxLdQ", "ChuChuTV Telugu", KidsBrowseCategory.TELUGU),
        TrustedKidsChannel("UCE750MuIvjaYeD5aGUjJcCQ", "Telugu badi", KidsBrowseCategory.TELUGU)
    )

    fun activeChannels(
        customChannels: List<TrustedKidsChannel> = emptyList(),
        hiddenBuiltInIds: Set<String> = emptySet()
    ): List<TrustedKidsChannel> {
        val visibleBuiltIn = trustedChannels.filterNot { it.channelId in hiddenBuiltInIds }
        return (visibleBuiltIn + customChannels).distinctBy { it.channelId }
    }

    /**
     * Extract a 24-character YouTube channel ID (`UC...`) from a pasted channel URL or bare ID.
     */
    fun extractChannelId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (CHANNEL_ID_REGEX.matches(trimmed)) return trimmed
        val match = CHANNEL_URL_ID_REGEX.find(trimmed)
        return match?.groupValues?.getOrNull(1)?.takeIf { CHANNEL_ID_REGEX.matches(it) }
    }

    /**
     * Validate a channel ID directly against the official YouTube public Atom/RSS feed
     * and return the verified `(channelId, feedTitle)` pair.
     */
    suspend fun verifyCustomChannel(rawInput: String): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            val channelId = extractChannelId(rawInput)
                ?: return@withContext Result.failure(
                    IllegalArgumentException(
                        "Paste a YouTube channel link containing /channel/UC… or a 24-character UC… channel ID."
                    )
                )

            val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
            val request = Request.Builder()
                .url(feedUrl)
                .header("User-Agent", "KiddoFlix/1.0")
                .get()
                .build()

            runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Couldn't verify that YouTube channel feed (HTTP ${response.code}).")
                    }
                    val xml = readBoundedBody(response.body)
                    if (xml.isBlank() || !xml.contains("<feed")) {
                        error("That link didn't return a valid YouTube channel feed.")
                    }
                    val feedTitle = parseFeedTitle(xml).ifBlank { "Trusted Kids Channel" }
                    channelId to feedTitle
                }
            }
        }

    suspend fun fetchCategoryVideos(
        category: KidsBrowseCategory,
        forceRefresh: Boolean = false,
        customChannels: List<TrustedKidsChannel> = emptyList(),
        hiddenBuiltInIds: Set<String> = emptySet()
    ): KidsBrowseResponse = withContext(Dispatchers.IO) {
        val enabledChannels = activeChannels(customChannels, hiddenBuiltInIds)
        val targetChannels = if (category == KidsBrowseCategory.ALL) {
            enabledChannels
        } else {
            enabledChannels.filter { it.category == category }
        }

        if (targetChannels.isEmpty()) {
            return@withContext KidsBrowseResponse.Success(emptyList())
        }

        val fetchedLists = coroutineScope {
            targetChannels.map { channel ->
                async {
                    fetchChannelFeed(channel, forceRefresh)
                }
            }.awaitAll()
        }

        val allVideos = fetchedLists
            .flatten()
            .distinctBy { it.youtubeId }
            .sortedByDescending { it.publishedAt }

        if (allVideos.isEmpty()) {
            KidsBrowseResponse.Error(
                "Couldn't load kids channels right now. Check your internet connection and tap Retry."
            )
        } else {
            KidsBrowseResponse.Success(allVideos)
        }
    }

    private fun fetchChannelFeed(
        channel: TrustedKidsChannel,
        forceRefresh: Boolean
    ): List<KidsBrowseVideo> {
        val now = System.currentTimeMillis()
        val cached = feedCache[channel.channelId]
        if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < CACHE_TTL_MS) {
            return cached.videos
        }

        val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=${channel.channelId}"
        val request = Request.Builder()
            .url(feedUrl)
            .header("User-Agent", "KiddoFlix/1.0")
            .get()
            .build()

        val parsed = runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val xml = readBoundedBody(response.body)
                if (xml.isBlank()) return@use emptyList()
                parseAtomFeed(xml, channel)
            }
        }.getOrDefault(emptyList())

        if (parsed.isNotEmpty()) {
            feedCache[channel.channelId] = CachedChannelFeed(now, parsed)
        }
        return parsed.ifEmpty { cached?.videos.orEmpty() }
    }

    private fun parseFeedTitle(xml: String): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        var inEntry = false
        var inTitle = false
        val builder = StringBuilder()
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "entry" -> inEntry = true
                        "title" -> if (!inEntry) inTitle = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTitle && !inEntry) builder.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "title" && inTitle && !inEntry) {
                        return builder.toString().trim()
                    }
                }
            }
            eventType = parser.next()
        }
        return ""
    }

    private fun parseAtomFeed(
        xml: String,
        channel: TrustedKidsChannel
    ): List<KidsBrowseVideo> {
        val results = mutableListOf<KidsBrowseVideo>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var inEntry = false
        var inAuthor = false
        var currentTag = ""

        var videoId = ""
        var title = ""
        var authorName = ""
        var publishedAt = ""
        var thumbnailUrl = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty()
                    currentTag = tag
                    when (tag) {
                        "entry" -> {
                            inEntry = true
                            videoId = ""
                            title = ""
                            authorName = ""
                            publishedAt = ""
                            thumbnailUrl = ""
                        }
                        "author" -> if (inEntry) inAuthor = true
                        "media:thumbnail", "thumbnail" -> if (inEntry) {
                            val urlAttr = parser.getAttributeValue(null, "url").orEmpty()
                            if (urlAttr.isNotBlank()) thumbnailUrl = urlAttr
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "yt:videoId", "videoId" -> if (text.isNotBlank()) videoId += text.trim()
                            "title" -> title += text
                            "name" -> if (inAuthor) authorName += text
                            "published" -> if (text.isNotBlank()) publishedAt += text.trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty()
                    when (tag) {
                        "author" -> inAuthor = false
                        "entry" -> {
                            val cleanId = videoId.trim()
                            val cleanTitle = title.trim()
                            val cleanChannel = authorName.trim().ifBlank { channel.displayName }
                            if (cleanId.isNotEmpty() &&
                                cleanTitle.isNotEmpty() &&
                                !containsBlockedTerm("$cleanTitle $cleanChannel")
                            ) {
                                results.add(
                                    KidsBrowseVideo(
                                        youtubeId = cleanId,
                                        title = cleanTitle,
                                        channelName = cleanChannel,
                                        thumbnailUrl = thumbnailUrl
                                            .takeIf { it.startsWith("https://", ignoreCase = true) }
                                            ?: YouTubeUrlParser.hqThumbnailUrl(cleanId),
                                        publishedAt = publishedAt.trim(),
                                        category = channel.category,
                                        channelId = channel.channelId
                                    )
                                )
                            }
                            inEntry = false
                            inAuthor = false
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return results
    }

    private fun containsBlockedTerm(text: String): Boolean {
        val lower = text.lowercase()
        return blockedTerms.any { lower.contains(it) }
    }

    private fun readBoundedBody(body: okhttp3.ResponseBody?): String {
        if (body == null) return ""
        val maxBytes = MAX_FEED_BYTES
        val out = java.io.ByteArrayOutputStream()
        body.byteStream().use { input ->
            val buf = ByteArray(8 * 1024)
            var total = 0
            while (total < maxBytes) {
                val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (read == -1) break
                out.write(buf, 0, read)
                total += read
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val CACHE_TTL_MS = 10 * 60 * 1000L
        private const val MAX_FEED_BYTES = 2 * 1024 * 1024 // 2 MB
        private val CHANNEL_ID_REGEX = Regex("^UC[a-zA-Z0-9_-]{22}$")
        private val CHANNEL_URL_ID_REGEX = Regex("channel/(UC[a-zA-Z0-9_-]{22})")
    }
}
