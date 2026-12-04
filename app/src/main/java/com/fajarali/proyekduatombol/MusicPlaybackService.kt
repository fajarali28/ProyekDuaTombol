package com.fajarali.proyekduatombol

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
import android.content.Intent
import android.media.AudioAttributes
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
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

    // Artwork pastel khusus agar kartu media mengikuti identitas visual aplikasi.
    private val notificationArtwork: Bitmap by lazy { createNotificationArtwork() }

    private fun createNotificationArtwork(): Bitmap {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                Color.rgb(255, 226, 237), Color.rgb(225, 211, 246),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 92f, 92f, background)

        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 17f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val cloud = Path().apply {
            moveTo(112f, 292f)
            cubicTo(76f, 292f, 58f, 263f, 58f, 230f)
            cubicTo(58f, 190f, 91f, 165f, 130f, 174f)
            cubicTo(145f, 111f, 204f, 82f, 260f, 106f)
            cubicTo(294f, 120f, 313f, 150f, 313f, 181f)
            cubicTo(372f, 174f, 415f, 208f, 415f, 252f)
            cubicTo(415f, 284f, 390f, 307f, 350f, 307f)
            lineTo(116f, 307f)
        }
        canvas.drawPath(cloud, cloudPaint)

        val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 19f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val bolt = Path().apply {
            moveTo(264f, 190f)
            lineTo(210f, 270f)
            lineTo(255f, 270f)
            lineTo(226f, 344f)
            lineTo(310f, 239f)
            lineTo(265f, 239f)
            close()
        }
        canvas.drawPath(bolt, boltPaint)
        return bitmap
    }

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
        val artwork = createNotificationArtwork()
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
            .setContentText("♫  Musik latar • Pilih Mood Bebep")
            .setSubText("Bebep Music")
            .setLargeIcon(artwork)
            .setColor(Color.rgb(215, 125, 151))
            .setColorized(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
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

    private fun createNotificationArtwork(): Bitmap {
        val size = 256
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                Color.rgb(255, 224, 236),
                Color.rgb(226, 211, 246),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 42f, 42f, backgroundPaint)

        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 11f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val cloud = Path().apply {
            moveTo(55f, 151f)
            cubicTo(35f, 151f, 28f, 132f, 31f, 115f)
            cubicTo(34f, 95f, 52f, 84f, 72f, 89f)
            cubicTo(82f, 57f, 111f, 48f, 135f, 61f)
            cubicTo(150f, 69f, 159f, 84f, 158f, 101f)
            cubicTo(187f, 96f, 207f, 113f, 207f, 135f)
            cubicTo(207f, 153f, 193f, 165f, 174f, 165f)
            lineTo(57f, 165f)
        }
        canvas.drawPath(cloud, cloudPaint)

        val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val bolt = Path().apply {
            moveTo(133f, 105f)
            lineTo(101f, 147f)
            lineTo(125f, 147f)
            lineTo(112f, 190f)
            lineTo(158f, 133f)
            lineTo(132f, 133f)
            close()
        }
        canvas.drawPath(bolt, boltPaint)

        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 250, 253)
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(194f, 49f, 194f, 68f, sparklePaint)
        canvas.drawLine(185f, 58f, 203f, 58f, sparklePaint)
        return bitmap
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
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, createNotificationArtwork())
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, createNotificationArtwork())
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
