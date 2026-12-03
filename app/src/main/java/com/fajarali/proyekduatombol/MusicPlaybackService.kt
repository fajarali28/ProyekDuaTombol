package com.fajarali.proyekduatombol

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import java.io.File

class MusicPlaybackService : Service() {
    companion object {
        const val ACTION_PLAY = "com.fajarali.proyekduatombol.action.PLAY"
        const val ACTION_PAUSE = "com.fajarali.proyekduatombol.action.PAUSE"
        const val ACTION_TOGGLE = "com.fajarali.proyekduatombol.action.TOGGLE"
        const val ACTION_NEXT = "com.fajarali.proyekduatombol.action.NEXT"
        const val ACTION_PREVIOUS = "com.fajarali.proyekduatombol.action.PREVIOUS"
        const val ACTION_STOP = "com.fajarali.proyekduatombol.action.STOP"
        const val EXTRA_PATH = "track_path"
        const val ACTION_STATE_CHANGED = "com.fajarali.proyekduatombol.action.STATE_CHANGED"
        const val EXTRA_IS_PLAYING = "is_playing"
        private const val CHANNEL_ID = "bebep_music_playback"
        private const val NOTIFICATION_ID = 2401

        @Volatile var player: MediaPlayer? = null
            private set
        @Volatile var currentTrackPath: String? = null
            private set
        @Volatile var isActive: Boolean = false
            private set
        @Volatile var isPlaying: Boolean = false
            private set
    }

    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pemutaran musik", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Kontrol musik Pilih Mood Bebep Hari Ini"
                }
            )
        }
        mediaSession = MediaSessionCompat(this, "BebepMusic").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { resumePlayback() }
                override fun onPause() { pausePlayback() }
                override fun onSkipToNext() { playAdjacent(1) }
                override fun onSkipToPrevious() { playAdjacent(-1) }
                override fun onStop() { stopPlaybackAndService() }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPlaybackAndService()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        when (intent?.action) {
            ACTION_PLAY -> intent.getStringExtra(EXTRA_PATH)?.let { startTrack(it) }
            ACTION_PAUSE -> pausePlayback()
            ACTION_TOGGLE -> if (isPlaying) pausePlayback() else resumePlayback()
            ACTION_NEXT -> playAdjacent(1)
            ACTION_PREVIOUS -> playAdjacent(-1)
        }
        return START_STICKY
    }

    private fun startTrack(path: String) {
        val file = File(path)
        if (!file.isFile) return
        releasePlayer()
        currentTrackPath = path
        isActive = true
        val nextPlayer = MediaPlayer()
        player = nextPlayer
        try {
            nextPlayer.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            nextPlayer.setDataSource(path)
            nextPlayer.setOnPreparedListener { ready ->
                if (player !== ready) return@setOnPreparedListener
                ready.start()
                isPlaying = true
                updateMediaState()
                broadcastPlaybackState()
            }
            nextPlayer.setOnCompletionListener { playAdjacent(1) }
            nextPlayer.setOnErrorListener { _, _, _ ->
                isPlaying = false
                updateMediaState()
                broadcastPlaybackState()
                true
            }
            nextPlayer.prepareAsync()
            updateMediaState()
        } catch (_: Exception) {
            releasePlayer()
            updateMediaState()
        }
    }

    private fun playAdjacent(direction: Int) {
        val folder = File(filesDir, "music")
        val tracks = folder.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in setOf("mp3", "m4a", "aac", "ogg", "wav", "flac") }
            ?.sortedBy { it.name.lowercase() } ?: emptyList()
        if (tracks.isEmpty()) return
        val index = tracks.indexOfFirst { it.absolutePath == currentTrackPath }
        val next = if (index < 0) 0 else (index + direction + tracks.size) % tracks.size
        startTrack(tracks[next].absolutePath)
    }

    private fun resumePlayback() {
        try {
            if (player == null) playAdjacent(1) else {
                player?.start()
                isPlaying = true
                updateMediaState()
            }
        } catch (_: Exception) { }
    }

    private fun pausePlayback() {
        try { player?.pause() } catch (_: Exception) { }
        isPlaying = false
        updateMediaState()
        broadcastPlaybackState()
    }

    private fun stopPlaybackAndService() {
        releasePlayer()
        currentTrackPath = null
        isActive = false
        broadcastPlaybackState()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else stopForeground(true)
        stopSelf()
    }

    private fun broadcastPlaybackState() {
        sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_IS_PLAYING, isPlaying)
        )
    }

    private fun releasePlayer() {
        try { player?.release() } catch (_: Exception) { }
        player = null
        isPlaying = false
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MusicPlaybackService::class.java).setAction(action)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getService(this, requestCode, intent, flags)
    }

    private fun buildNotification(): android.app.Notification {
        val title = currentTrackPath?.let { File(it).nameWithoutExtension } ?: "Pemutar Musik Bebep"
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        var contentIntent: PendingIntent? = null
        if (launch != null) {
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
            contentIntent = PendingIntent.getActivity(this, 10, launch, flags)
        }
        val toggleAction = if (isPlaying) ACTION_PAUSE else ACTION_TOGGLE
        val toggleIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText("Pilih Mood Bebep Hari Ini")
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(isActive)
            .addAction(android.R.drawable.ic_media_previous, "Sebelumnya", servicePendingIntent(ACTION_PREVIOUS, 1))
            .addAction(toggleIcon, if (isPlaying) "Jeda" else "Putar", servicePendingIntent(toggleAction, 2))
            .addAction(android.R.drawable.ic_media_next, "Berikutnya", servicePendingIntent(ACTION_NEXT, 3))
            .setStyle(MediaStyle().setMediaSession(mediaSession.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun safeDuration(): Long = try { player?.duration?.toLong() ?: 0L } catch (_: Exception) { 0L }
    private fun safePosition(): Long = try { player?.currentPosition?.toLong() ?: 0L } catch (_: Exception) { 0L }

    private fun updateMediaState() {
        val title = currentTrackPath?.let { File(it).nameWithoutExtension } ?: "Musik Bebep"
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "Koleksi musik perangkat")
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, safeDuration())
                .build()
        )
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_STOP
                )
                .setState(state, safePosition(), if (isPlaying) 1f else 0f)
                .build()
        )
        if (isActive) notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        releasePlayer()
        currentTrackPath = null
        isActive = false
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
