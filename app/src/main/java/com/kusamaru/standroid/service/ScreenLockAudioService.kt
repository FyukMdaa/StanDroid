package com.kusamaru.standroid.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import com.kusamaru.standroid.MainActivity
import com.kusamaru.standroid.R

/** The foreground service holds the *same* player while the screen is locked. */
object ScreenLockAudioSession {
    var player: ExoPlayer? = null
    var state: NicoVideoPlayServiceHandoffState? = null
    var ownerAttached = false
    var stoppedByUser = false

    fun detachOwner(candidate: ExoPlayer): Boolean {
        if (player !== candidate) return false
        ownerAttached = false
        if (stoppedByUser) {
            player = null
            state = null
            return false
        }
        return true
    }
}

class ScreenLockAudioService : Service() {
    companion object {
        const val ACTION_STOP = "com.kusamaru.standroid.SCREEN_LOCK_AUDIO_STOP"
        private const val CHANNEL = "screen_lock_audio"
        private const val NOTIFICATION_ID = 866
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = ScreenLockAudioSession.player
        if (intent?.action == ACTION_STOP) {
            player?.playWhenReady = false
            ScreenLockAudioSession.stoppedByUser = true
            stopSelf()
            return START_NOT_STICKY
        }
        if (player == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val channel = NotificationChannel(CHANNEL, getString(R.string.screen_lock_audio_title), NotificationManager.IMPORTANCE_LOW)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 0, Intent(this, ScreenLockAudioService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_background_icon)
            .setContentTitle(getString(R.string.screen_lock_audio_title))
            .setContentText(ScreenLockAudioSession.state?.videoId ?: "")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(R.drawable.ic_clear_black, getString(R.string.finish), stop)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        player.setWakeMode(C.WAKE_MODE_LOCAL)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val player = ScreenLockAudioSession.player
        if (player != null) {
            player.setWakeMode(C.WAKE_MODE_NONE)
            if (!ScreenLockAudioSession.ownerAttached) {
                player.release()
                ScreenLockAudioSession.player = null
                ScreenLockAudioSession.state = null
            } else {
                // A service stopped outside the normal unlock handoff must not
                // leave an invisible player running without foreground support.
                player.playWhenReady = false
                ScreenLockAudioSession.stoppedByUser = true
            }
        }
        super.onDestroy()
    }
}
