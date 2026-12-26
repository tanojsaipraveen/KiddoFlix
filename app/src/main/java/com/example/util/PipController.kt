package com.example.util

import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Process
import android.util.Rational
import androidx.annotation.RequiresApi
import com.example.R

object PipController {
    const val ACTION_PIP_CONTROL = "com.aistudio.kiddoflix.mqkrzp.PIP_CONTROL"
    const val EXTRA_PIP_COMMAND = "pip_command"
    const val COMMAND_PLAY_PAUSE = 1
    const val COMMAND_NEXT = 2

    private const val REQUEST_CODE_PLAY_PAUSE = 4101
    private const val REQUEST_CODE_NEXT = 4102

    // Android strictly requires PiP aspect ratio within [1/2.39, 2.39]
    private const val MIN_ASPECT_RATIO = 0.45f
    private const val MAX_ASPECT_RATIO = 2.35f

    fun isPipSupported(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    fun isPipAllowedInSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT
    }

    fun safeAspectRational(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val rawRatio = width.toFloat() / height.toFloat()
        val clamped = rawRatio.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        return Rational((clamped * 1000f).toInt(), 1000)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildPipParams(
        context: Context,
        isPlaying: Boolean,
        hasNext: Boolean,
        aspectWidth: Int,
        aspectHeight: Int,
        sourceRectHint: Rect?,
        autoEnterEnabled: Boolean
    ): PictureInPictureParams {
        val actions = mutableListOf<RemoteAction>()

        val playPauseIntent = Intent(ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_PIP_COMMAND, COMMAND_PLAY_PAUSE)
        }
        val playPausePending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_PLAY_PAUSE,
            playPauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseLabel = context.getString(
            if (isPlaying) R.string.pip_action_pause else R.string.pip_action_play
        )
        val playPauseIcon = Icon.createWithResource(
            context,
            if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
        )
        actions.add(RemoteAction(playPauseIcon, playPauseLabel, playPauseLabel, playPausePending))

        if (hasNext) {
            val nextIntent = Intent(ACTION_PIP_CONTROL).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_PIP_COMMAND, COMMAND_NEXT)
            }
            val nextPending = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_NEXT,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val nextLabel = context.getString(R.string.pip_action_next)
            val nextIcon = Icon.createWithResource(context, R.drawable.ic_pip_next)
            actions.add(RemoteAction(nextIcon, nextLabel, nextLabel, nextPending))
        }

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(safeAspectRational(aspectWidth, aspectHeight))
            .setActions(actions)

        if (sourceRectHint != null && !sourceRectHint.isEmpty) {
            builder.setSourceRectHint(sourceRectHint)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }
}
