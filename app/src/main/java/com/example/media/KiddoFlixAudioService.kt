package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.MainActivity
import com.example.R

/**
 * In-process bridge allowing KiddoFlix's local/offline ExoPlayer instance to attach
 * to [KiddoFlixAudioService] while Audio-Only Bedtime Mode is active.
 * Strictly for offline/local videos — never used for YouTube playback.
 */
object LocalBedtimeAudioBridge {
    @Volatile
    var activePlayer: Player? = null

    @Volatile
    var activeTitle: String = ""

    @Volatile
    var isRunning: Boolean = false

    @Volatile
    var onDetachRequested: ((Player) -> Unit)? = null
}

/**
 * Foreground Media3 [MediaSessionService] that enables screen-off bedtime audio
 * playback with standard lock-screen and notification controls for offline/local videos.
 */
@OptIn(UnstableApi::class)
class KiddoFlixAudioService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var attachedPlayer: Player? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        LocalBedtimeAudioBridge.onDetachRequested = { player ->
            if (attachedPlayer === player) {
                releaseSessionOnly()
            }
        }
        attachToCurrentPlayer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val player = LocalBedtimeAudioBridge.activePlayer
        if (player == null) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        if (attachedPlayer !== player) {
            releaseSessionOnly()
            attachToCurrentPlayer()
        }

        val title = intent?.getStringExtra(EXTRA_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: LocalBedtimeAudioBridge.activeTitle.ifBlank { getString(R.string.app_name) }

        val notification = buildNotification(title, mediaSession)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
        }
        LocalBedtimeAudioBridge.isRunning = true
        return START_NOT_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Pause and clean up when the parent swipes KiddoFlix away from Recents
        attachedPlayer?.pause()
        stopSelfCleanly()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        LocalBedtimeAudioBridge.onDetachRequested = null
        releaseSessionOnly()
        LocalBedtimeAudioBridge.isRunning = false
        super.onDestroy()
    }

    private fun attachToCurrentPlayer() {
        val player = LocalBedtimeAudioBridge.activePlayer ?: return
        attachedPlayer = player
        val sessionActivity = PendingIntent.getActivity(
            this,
            SESSION_ACTIVITY_REQUEST_CODE,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        mediaSession = MediaSession.Builder(this, player)
            .setId("kiddoflix_bedtime_audio")
            .setSessionActivity(sessionActivity)
            .build()
            .also { session -> addSession(session) }
    }

    private fun releaseSessionOnly() {
        mediaSession?.let { session ->
            removeSession(session)
            session.release()
        }
        mediaSession = null
        attachedPlayer = null
    }

    private fun stopSelfCleanly() {
        LocalBedtimeAudioBridge.isRunning = false
        releaseSessionOnly()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(title: String, session: MediaSession?): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            OPEN_APP_REQUEST_CODE,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            Intent(this, KiddoFlixAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pip_play)
            .setContentTitle(title)
            .setContentText(getString(R.string.bedtime_audio_mode))
            .setContentIntent(openAppIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                R.drawable.ic_pip_pause,
                getString(R.string.pip_action_pause),
                stopIntent
            )

        if (session != null) {
            builder.setStyle(MediaStyleNotificationHelper.MediaStyle(session))
        }
        return builder.build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.audio_notification_channel),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.audio_notification_desc)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "kiddoflix_bedtime_audio"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_STOP = "com.aistudio.kiddoflix.mqkrzp.AUDIO_STOP"
        private const val EXTRA_TITLE = "audio_title"
        private const val SESSION_ACTIVITY_REQUEST_CODE = 4210
        private const val OPEN_APP_REQUEST_CODE = 4211
        private const val STOP_REQUEST_CODE = 4212

        fun start(context: Context, player: Player, title: String) {
            LocalBedtimeAudioBridge.activePlayer = player
            LocalBedtimeAudioBridge.activeTitle = title
            val intent = Intent(context, KiddoFlixAudioService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun updateTitle(context: Context, player: Player, title: String) {
            if (!LocalBedtimeAudioBridge.isRunning) {
                start(context, player, title)
                return
            }
            LocalBedtimeAudioBridge.activePlayer = player
            LocalBedtimeAudioBridge.activeTitle = title
            val intent = Intent(context, KiddoFlixAudioService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
            }
            runCatching {
                context.startService(intent)
            }
        }

        fun detachIfMatches(context: Context, player: Player) {
            if (LocalBedtimeAudioBridge.activePlayer === player) {
                LocalBedtimeAudioBridge.onDetachRequested?.invoke(player)
                LocalBedtimeAudioBridge.activePlayer = null
                LocalBedtimeAudioBridge.activeTitle = ""
                if (LocalBedtimeAudioBridge.isRunning) {
                    LocalBedtimeAudioBridge.isRunning = false
                    runCatching {
                        context.stopService(Intent(context, KiddoFlixAudioService::class.java))
                    }
                }
            }
        }

        fun stop(context: Context) {
            val existing = LocalBedtimeAudioBridge.activePlayer
            if (existing != null) {
                LocalBedtimeAudioBridge.onDetachRequested?.invoke(existing)
            }
            LocalBedtimeAudioBridge.activePlayer = null
            LocalBedtimeAudioBridge.activeTitle = ""
            if (!LocalBedtimeAudioBridge.isRunning) return
            LocalBedtimeAudioBridge.isRunning = false
            runCatching {
                context.stopService(Intent(context, KiddoFlixAudioService::class.java))
            }
        }
    }
}
