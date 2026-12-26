package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

@JsonClass(generateAdapter = true)
data class YouTubeOEmbedResponse(
    val title: String,
    @Json(name = "author_name") val authorName: String,
    @Json(name = "author_url") val authorUrl: String? = null,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @Json(name = "provider_name") val providerName: String? = null
)

interface YouTubeOEmbedApi {
    @GET("oembed")
    suspend fun getVideoInfo(
        @Query("url") videoUrl: String,
        @Query("format") format: String = "json"
    ): YouTubeOEmbedResponse
}

data class YouTubePreview(
    val videoId: String,
    val canonicalUrl: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String
)

object YouTubeUrlParser {
    private val VIDEO_ID_REGEX = Pattern.compile("^[A-Za-z0-9_-]{11}$")
    private val PATH_PATTERNS = listOf(
        Pattern.compile("(?:https?://)?(?:www\\.|m\\.|music\\.)?youtube\\.com/watch\\?.*v=([A-Za-z0-9_-]{11}).*"),
        Pattern.compile("(?:https?://)?(?:www\\.)?youtu\\.be/([A-Za-z0-9_-]{11}).*"),
        Pattern.compile("(?:https?://)?(?:www\\.|m\\.)?youtube\\.com/embed/([A-Za-z0-9_-]{11}).*"),
        Pattern.compile("(?:https?://)?(?:www\\.|m\\.)?youtube\\.com/shorts/([A-Za-z0-9_-]{11}).*"),
        Pattern.compile("(?:https?://)?(?:www\\.|m\\.)?youtube\\.com/live/([A-Za-z0-9_-]{11}).*")
    )

    fun extractVideoId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (VIDEO_ID_REGEX.matcher(trimmed).matches()) {
            return trimmed
        }
        for (pattern in PATH_PATTERNS) {
            val matcher = pattern.matcher(trimmed)
            if (matcher.matches()) {
                return matcher.group(1)
            }
        }
        return null
    }

    fun extractSharedUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val urlRegex = Pattern.compile("https?://[^\\s<>\"']+")
        val matcher = urlRegex.matcher(rawText)
        val urls = mutableListOf<String>()
        while (matcher.find()) {
            val cleaned = matcher.group().trimEnd('.', ',', ')', ']', ';')
            urls.add(cleaned)
        }
        // Prefer a valid YouTube link when multiple URLs appear in shared text
        return urls.firstOrNull { extractVideoId(it) != null } ?: urls.firstOrNull()
    }

    fun canonicalUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"

    fun hqThumbnailUrl(videoId: String): String = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
}

class YouTubeOEmbedClient {
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: YouTubeOEmbedApi = Retrofit.Builder()
        .baseUrl("https://www.youtube.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YouTubeOEmbedApi::class.java)

    suspend fun fetchPreview(rawUrl: String): Result<YouTubePreview> = runCatching {
        val videoId = YouTubeUrlParser.extractVideoId(rawUrl)
            ?: throw IllegalArgumentException("Please paste a valid YouTube video link (youtube.com or youtu.be).")
        val canonical = YouTubeUrlParser.canonicalUrl(videoId)
        val response = api.getVideoInfo(videoUrl = canonical)
        val thumb = response.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: YouTubeUrlParser.hqThumbnailUrl(videoId)
        YouTubePreview(
            videoId = videoId,
            canonicalUrl = canonical,
            title = response.title.trim().ifBlank { "Untitled Video" },
            channelName = response.authorName.trim().ifBlank { "YouTube" },
            thumbnailUrl = thumb
        )
    }
}
