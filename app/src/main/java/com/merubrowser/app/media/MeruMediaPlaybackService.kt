package com.merubrowser.app.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.merubrowser.app.MainActivity
import com.merubrowser.app.R
import com.merubrowser.app.model.ActiveMediaState

interface MeruMediaCommandHandler {
    fun onPlay()
    fun onPause()
    fun onStop()
    fun onSeekTo(positionMs: Long)
    fun onSeekForward()
    fun onSeekBackward()
    fun onNextTrack()
    fun onPreviousTrack()
}

object MeruMediaBridge {
    @Volatile
    var latestState: ActiveMediaState = ActiveMediaState()

    @Volatile
    var commandHandler: MeruMediaCommandHandler? = null

    fun syncService(context: Context, state: ActiveMediaState) {
        latestState = state
        val appCtx = context.applicationContext
        if (!state.isActive) {
            runCatching {
                appCtx.stopService(Intent(appCtx, MeruMediaPlaybackService::class.java))
            }
            return
        }
        val intent = Intent(appCtx, MeruMediaPlaybackService::class.java).apply {
            action = MeruMediaPlaybackService.ACTION_SYNC
        }
        runCatching {
            if (state.isPlaying) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                appCtx.startService(intent)
            }
        }
    }
}

class MeruMediaPlaybackService : Service() {

    companion object {
        const val ACTION_SYNC = "com.merubrowser.app.media.ACTION_SYNC"
        const val ACTION_PLAY = "com.merubrowser.app.media.ACTION_PLAY"
        const val ACTION_PAUSE = "com.merubrowser.app.media.ACTION_PAUSE"
        const val ACTION_PREV = "com.merubrowser.app.media.ACTION_PREV"
        const val ACTION_NEXT = "com.merubrowser.app.media.ACTION_NEXT"
        const val ACTION_STOP = "com.merubrowser.app.media.ACTION_STOP"

        private const val CHANNEL_ID = "meru_media_playback"
        private const val NOTIFICATION_ID = 4108
    }

    private var mediaSession: MediaSession? = null
    private var noisyReceiverRegistered = false
    private var isInForeground = false

    private val noisyAudioReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                MeruMediaBridge.commandHandler?.onPause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        mediaSession = MediaSession(this, "MeruBrowserMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    MeruMediaBridge.commandHandler?.onPlay()
                }

                override fun onPause() {
                    MeruMediaBridge.commandHandler?.onPause()
                }

                override fun onStop() {
                    MeruMediaBridge.commandHandler?.onStop()
                }

                override fun onSeekTo(pos: Long) {
                    MeruMediaBridge.commandHandler?.onSeekTo(pos)
                }

                override fun onFastForward() {
                    MeruMediaBridge.commandHandler?.onSeekForward()
                }

                override fun onRewind() {
                    MeruMediaBridge.commandHandler?.onSeekBackward()
                }

                override fun onSkipToNext() {
                    MeruMediaBridge.commandHandler?.onNextTrack()
                }

                override fun onSkipToPrevious() {
                    MeruMediaBridge.commandHandler?.onPreviousTrack()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> MeruMediaBridge.commandHandler?.onPlay()
            ACTION_PAUSE -> MeruMediaBridge.commandHandler?.onPause()
            ACTION_PREV -> MeruMediaBridge.commandHandler?.onSeekBackward()
            ACTION_NEXT -> MeruMediaBridge.commandHandler?.onSeekForward()
            ACTION_STOP -> {
                MeruMediaBridge.commandHandler?.onStop()
                stopSelfCleanly()
                return START_NOT_STICKY
            }
        }

        val state = MeruMediaBridge.latestState
        if (!state.isActive) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        updateMediaSession(state)
        val notification = buildMediaNotification(state)

        if (state.isPlaying) {
            registerNoisyReceiver()
            runCatching {
                val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
                isInForeground = true
            }
        } else {
            unregisterNoisyReceiver()
            if (isInForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                isInForeground = false
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            runCatching { nm?.notify(NOTIFICATION_ID, notification) }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterNoisyReceiver()
        mediaSession?.apply {
            isActive = false
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun stopSelfCleanly() {
        unregisterNoisyReceiver()
        if (isInForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isInForeground = false
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        ContextCompat.registerReceiver(
            this,
            noisyAudioReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        noisyReceiverRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(noisyAudioReceiver) }
        noisyReceiverRegistered = false
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Lock-screen and notification controls for active web audio and video"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateMediaSession(state: ActiveMediaState) {
        val session = mediaSession ?: return
        val displayTitle = when {
            state.isPrivate -> "Private Media"
            state.title.isNotBlank() -> state.title
            state.host.isNotBlank() -> state.host
            else -> "Playing Media"
        }
        val displayArtist = when {
            state.isPrivate -> "Meru Private"
            state.artist.isNotBlank() -> state.artist
            state.host.isNotBlank() -> state.host
            else -> "Meru Browser"
        }

        val metadataBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, displayTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, displayArtist)
        if (state.durationMs > 0L) {
            metadataBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs)
        }
        val bmp = if (state.isPrivate) null else state.artwork
        if (bmp != null && !bmp.isRecycled) {
            metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bmp)
        }
        session.setMetadata(metadataBuilder.build())

        val playbackActions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_FAST_FORWARD or
            PlaybackState.ACTION_REWIND or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS

        val playbackState = PlaybackState.Builder()
            .setActions(playbackActions)
            .setState(
                if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                state.positionMs.coerceAtLeast(0L),
                if (state.isPlaying) state.playbackRate.coerceAtLeast(0.25f) else 0f
            )
            .build()
        session.setPlaybackState(playbackState)
    }

    private fun buildMediaNotification(state: ActiveMediaState): Notification {
        val displayTitle = when {
            state.isPrivate -> "Private Media"
            state.title.isNotBlank() -> state.title
            state.host.isNotBlank() -> state.host
            else -> "Playing Media"
        }
        val displayArtist = when {
            state.isPrivate -> "Meru Private"
            state.artist.isNotBlank() -> state.artist
            state.host.isNotBlank() -> state.host
            else -> "Meru Browser"
        }

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = buildNotificationAction(
            iconRes = android.R.drawable.ic_media_rew,
            label = "Rewind",
            action = ACTION_PREV,
            requestCode = 1
        )
        val playPauseAction = if (state.isPlaying) {
            buildNotificationAction(
                iconRes = android.R.drawable.ic_media_pause,
                label = "Pause",
                action = ACTION_PAUSE,
                requestCode = 2
            )
        } else {
            buildNotificationAction(
                iconRes = android.R.drawable.ic_media_play,
                label = "Play",
                action = ACTION_PLAY,
                requestCode = 2
            )
        }
        val nextAction = buildNotificationAction(
            iconRes = android.R.drawable.ic_media_ff,
            label = "Forward",
            action = ACTION_NEXT,
            requestCode = 3
        )
        val stopAction = buildNotificationAction(
            iconRes = android.R.drawable.ic_menu_close_clear_cancel,
            label = "Stop",
            action = ACTION_STOP,
            requestCode = 4
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_meru_mark)
            .setContentTitle(displayTitle)
            .setContentText(displayArtist)
            .setContentIntent(contentIntent)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(
                if (state.isPrivate) Notification.VISIBILITY_PRIVATE else Notification.VISIBILITY_PUBLIC
            )
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)

        val bmp = if (state.isPrivate) null else state.artwork
        if (bmp != null && !bmp.isRecycled) {
            builder.setLargeIcon(bmp)
        }

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }
        builder.setStyle(mediaStyle)

        return builder.build()
    }

    private fun buildNotificationAction(
        iconRes: Int,
        label: String,
        action: String,
        requestCode: Int
    ): Notification.Action {
        val intent = Intent(this, MeruMediaPlaybackService::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Action.Builder(
            Icon.createWithResource(this, iconRes),
            label,
            pi
        ).build()
    }
}
