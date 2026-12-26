package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.data.local.KiddoFlixDatabase
import com.example.data.local.VideoEntity
import com.example.util.NetworkSecurity
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.math.roundToInt

class KiddoFlixWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        return SnapStackRemoteViewsFactory(applicationContext, appWidgetId)
    }
}

private class SnapStackRemoteViewsFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var videos: List<VideoEntity> = emptyList()
    private var widgetWidthDp: Float = DEFAULT_WIDTH_DP
    private var widgetHeightDp: Float = DEFAULT_HEIGHT_DP
    private val cacheDir by lazy {
        File(context.cacheDir, "widget_thumbs").apply { mkdirs() }
    }
    private val useModernWidgetApis = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    override fun onCreate() {
        refreshWidgetDimensions()
    }

    override fun onDataSetChanged() {
        refreshWidgetDimensions()
        val db = KiddoFlixDatabase.getInstance(context)
        val favoritesOnly = com.example.data.preferences.ParentPreferencesRepository
            .isWidgetFavoritesOnlySync(context)
        val activeProfileId = com.example.data.preferences.ParentPreferencesRepository
            .getWidgetActiveProfileIdSync(context)
        videos = runCatching {
            if (favoritesOnly) {
                db.kidProfileDao().getFavoriteVideosSync(activeProfileId)
            } else {
                db.videoDao().getAllSync()
            }
        }.getOrDefault(emptyList())
    }

    override fun onDestroy() {
        videos = emptyList()
    }

    override fun getCount(): Int = videos.size

    override fun getViewAt(position: Int): RemoteViews {
        val video = videos.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_kiddoflix_loading)

        return RemoteViews(context.packageName, R.layout.widget_kiddoflix_item).apply {
            val bitmap = loadFullBleedThumbnail(video)
            if (bitmap != null) {
                setImageViewBitmap(R.id.widget_item_thumbnail, bitmap)
            } else {
                setImageViewResource(R.id.widget_item_thumbnail, R.drawable.img_hero_welcome)
            }

            // Fill-in intent tells MainActivity which video to play and to launch straight into fullscreen
            val fillInIntent = Intent().apply {
                putExtra(KiddoFlixWidgetProvider.EXTRA_VIDEO_ID, video.id)
                putExtra(KiddoFlixWidgetProvider.EXTRA_START_FULLSCREEN, true)
            }
            setOnClickFillInIntent(R.id.widget_item_root, fillInIntent)
        }
    }

    override fun getLoadingView(): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_kiddoflix_loading)

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = videos.getOrNull(position)?.id ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun refreshWidgetDimensions() {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)

        if (useModernWidgetApis) {
            val sizes: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(
                    AppWidgetManager.OPTION_APPWIDGET_SIZES,
                    SizeF::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            val portrait = sizes?.maxByOrNull { it.height }
            if (portrait != null && portrait.width > 0f && portrait.height > 0f) {
                widgetWidthDp = portrait.width.coerceIn(180f, 520f)
                widgetHeightDp = portrait.height.coerceIn(110f, 400f)
                return
            }
        }

        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        widgetWidthDp = if (minW > 0) minW.toFloat().coerceIn(180f, 520f) else DEFAULT_WIDTH_DP
        val resolvedH = if (maxH > 0) maxH else minH
        widgetHeightDp = if (resolvedH > 0) resolvedH.toFloat().coerceIn(110f, 400f) else DEFAULT_HEIGHT_DP
    }

    private fun loadFullBleedThumbnail(video: VideoEntity): Bitmap? {
        val uri = video.thumbnailUri ?: return null
        val aspect = (widgetWidthDp / widgetHeightDp).coerceIn(1.0f, 3.0f)
        val targetW = if (useModernWidgetApis) TARGET_W_HD else TARGET_W_LEGACY
        val targetH = (targetW / aspect).roundToInt().coerceIn(220, if (useModernWidgetApis) 640 else 420)

        val raw = runCatching {
            when {
                uri.startsWith("/") -> {
                    val file = File(uri)
                    if (NetworkSecurity.isPathWithin(file, context.filesDir, context.cacheDir)) {
                        decodeSampledFile(file, targetW, targetH)
                    } else null
                }
                uri.startsWith("https://", ignoreCase = true) -> {
                    val cached = File(cacheDir, "v_${video.id}.jpg")
                    if (!cached.exists() || cached.length() == 0L) {
                        downloadToFile(uri, cached)
                    }
                    if (cached.exists() && cached.length() > 0L) {
                        decodeSampledFile(cached, targetW, targetH)
                    } else null
                }
                else -> null
            }
        }.getOrNull() ?: return null

        val config = if (useModernWidgetApis) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        val cropped = centerCrop(raw, targetW, targetH, config)
        if (cropped !== raw) raw.recycle()

        if (useModernWidgetApis) {
            return cropped
        }

        val rounded = roundCorners(cropped, LEGACY_CORNER_RADIUS_PX)
        if (rounded !== cropped) cropped.recycle()
        return rounded
    }

    private fun downloadToFile(urlString: String, target: File) {
        var currentUrl = urlString.trim()
        val tempFile = File(target.parentFile, "${target.name}.tmp")
        repeat(MAX_THUMB_REDIRECTS + 1) { hop ->
            if (!NetworkSecurity.isSafePublicHttpsUrl(currentUrl, resolveDns = true)) return
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = false
            }
            try {
                val code = conn.responseCode
                if (code in 301..303 || code == 307 || code == 308) {
                    if (hop >= MAX_THUMB_REDIRECTS) return
                    val location = conn.getHeaderField("Location") ?: return
                    currentUrl = runCatching { URI(currentUrl).resolve(location).toString() }.getOrNull()
                        ?: return
                    return@repeat
                }
                if (code !in 200..299) return
                val contentType = conn.contentType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
                if (contentType.isNotEmpty() && !contentType.startsWith("image/")) return
                if (conn.contentLengthLong > MAX_THUMB_BYTES) return

                var totalRead = 0L
                conn.inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalRead += read
                            if (totalRead > MAX_THUMB_BYTES) {
                                tempFile.delete()
                                return
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (totalRead > 0L) {
                    tempFile.renameTo(target)
                } else {
                    tempFile.delete()
                }
                return
            } finally {
                conn.disconnect()
                if (tempFile.exists() && tempFile != target) {
                    runCatching { tempFile.delete() }
                }
            }
        }
    }

    private fun decodeSampledFile(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outHeight / (sampleSize * 2) >= reqHeight &&
            bounds.outWidth / (sampleSize * 2) >= reqWidth
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = if (useModernWidgetApis) {
                Bitmap.Config.RGB_565
            } else {
                Bitmap.Config.ARGB_8888
            }
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun centerCrop(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        config: Bitmap.Config
    ): Bitmap {
        val srcRatio = source.width.toFloat() / source.height.toFloat()
        val dstRatio = targetWidth.toFloat() / targetHeight.toFloat()
        val cropRect = if (srcRatio > dstRatio) {
            val newW = (source.height * dstRatio).toInt()
            val x = ((source.width - newW) / 2).coerceAtLeast(0)
            Rect(x, 0, x + newW, source.height)
        } else {
            val newH = (source.width / dstRatio).toInt()
            val y = ((source.height - newH) / 2).coerceAtLeast(0)
            Rect(0, y, source.width, y + newH)
        }
        val out = Bitmap.createBitmap(targetWidth, targetHeight, config)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, cropRect, Rect(0, 0, targetWidth, targetHeight), paint)
        return out
    }

    private fun roundCorners(source: Bitmap, radiusPx: Float): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, source.width.toFloat(), source.height.toFloat())
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    companion object {
        private const val DEFAULT_WIDTH_DP = 340f
        private const val DEFAULT_HEIGHT_DP = 180f
        private const val TARGET_W_HD = 800
        private const val TARGET_W_LEGACY = 560
        private const val LEGACY_CORNER_RADIUS_PX = 36f
        private const val MAX_THUMB_REDIRECTS = 3
        private const val MAX_THUMB_BYTES = 5L * 1024L * 1024L // 5 MB
    }
}
