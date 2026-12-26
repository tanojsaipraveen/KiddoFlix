package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.KiddoFlixDatabase
import java.util.concurrent.Executors

object KiddoFlixWidgetUpdater {
    private val executor = Executors.newSingleThreadExecutor()

    fun notifyDataChanged(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val ids = manager.getAppWidgetIds(ComponentName(appContext, KiddoFlixWidgetProvider::class.java))
        if (ids.isEmpty()) return

        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_video_stack)
        syncIndicatorVisibilityAsync(appContext, manager, ids)
    }

    internal fun syncIndicatorVisibilityAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        onDone: (() -> Unit)? = null
    ) {
        executor.execute {
            try {
                val db = KiddoFlixDatabase.getInstance(context)
                val favoritesOnly = com.example.data.preferences.ParentPreferencesRepository
                    .isWidgetFavoritesOnlySync(context)
                val activeProfileId = com.example.data.preferences.ParentPreferencesRepository
                    .getWidgetActiveProfileIdSync(context)
                val count = runCatching {
                    if (favoritesOnly) {
                        db.kidProfileDao().getFavoriteVideosSync(activeProfileId).size
                    } else {
                        db.videoDao().getAllSync().size
                    }
                }.getOrDefault(0)
                val visibility = if (count > 1) View.VISIBLE else View.GONE
                val emptyTitle = if (favoritesOnly) "No favorites yet" else context.getString(R.string.widget_empty_title)
                val emptySubtitle = if (favoritesOnly) {
                    "Tap the heart on a video in KiddoFlix"
                } else {
                    context.getString(R.string.widget_empty_subtitle)
                }
                appWidgetIds.forEach { appWidgetId ->
                    val partial = RemoteViews(context.packageName, R.layout.widget_kiddoflix)
                    partial.setViewVisibility(R.id.widget_swipe_indicator, visibility)
                    partial.setTextViewText(R.id.widget_empty_title, emptyTitle)
                    partial.setTextViewText(R.id.widget_empty_subtitle, emptySubtitle)
                    appWidgetManager.partiallyUpdateAppWidget(appWidgetId, partial)
                }
            } finally {
                onDone?.invoke()
            }
        }
    }
}

class KiddoFlixWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId)
        }
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_video_stack)
        val pendingResult = goAsync()
        KiddoFlixWidgetUpdater.syncIndicatorVisibilityAsync(
            context = context.applicationContext,
            appWidgetManager = appWidgetManager,
            appWidgetIds = appWidgetIds,
            onDone = { pendingResult.finish() }
        )
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        // Re-size full-bleed thumbnails whenever the widget is resized on the home screen
        updateWidget(context, appWidgetManager, appWidgetId)
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_video_stack)
        val pendingResult = goAsync()
        KiddoFlixWidgetUpdater.syncIndicatorVisibilityAsync(
            context = context.applicationContext,
            appWidgetManager = appWidgetManager,
            appWidgetIds = intArrayOf(appWidgetId),
            onDone = { pendingResult.finish() }
        )
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val adapterIntent = Intent(context, KiddoFlixWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }

        val views = RemoteViews(context.packageName, R.layout.widget_kiddoflix).apply {
            setRemoteAdapter(R.id.widget_video_stack, adapterIntent)
            setEmptyView(R.id.widget_video_stack, R.id.widget_empty_view)

            // Tapping the empty state opens KiddoFlix home
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setOnClickPendingIntent(R.id.widget_empty_view, openAppPendingIntent)

            // Template PendingIntent filled per thumbnail to open that video immediately in FULL SCREEN
            val playTemplateIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_PLAY_WIDGET_VIDEO
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse("kiddoflix://widget/$appWidgetId")
            }
            val playTemplatePendingIntent = PendingIntent.getActivity(
                context,
                3000 + appWidgetId,
                playTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            setPendingIntentTemplate(R.id.widget_video_stack, playTemplatePendingIntent)
        }

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        const val ACTION_PLAY_WIDGET_VIDEO = "com.example.action.PLAY_WIDGET_VIDEO"
        const val EXTRA_VIDEO_ID = "extra_widget_video_id"
        const val EXTRA_START_FULLSCREEN = "extra_widget_start_fullscreen"
    }
}
