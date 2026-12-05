package com.fajarali.proyekduatombol

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.ClipData
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private data class ButtonScaleState(var pulseScale: Float = 1f, var pressScale: Float = 1f)

    private var musicPlayer: MediaPlayer? = null
    private var musicPrepared = false
    private var activityVisible = false
    private var musicStateReceiverRegistered = false
    private val musicStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != MusicPlaybackService.ACTION_STATE_CHANGED) return
            if (intent.getBooleanExtra(MusicPlaybackService.EXTRA_IS_PLAYING, false)) {
                musicPlayer?.let { if (musicPrepared && it.isPlaying) it.pause() }
            } else if (activityVisible) {
                startBackgroundMusicIfNeeded()
            }
        }
    }
    private var currentTrackIndex = -1
    private var musicDialog: AlertDialog? = null
    private val musicHandler = Handler(Looper.getMainLooper())
    private val musicFolder by lazy { File(filesDir, "music").apply { mkdirs() } }
    private val musicPrefs by lazy { getSharedPreferences("local_music_library", MODE_PRIVATE) }
    private val seekUpdater = object : Runnable {
        override fun run() {
            val player = MusicPlaybackService.player
            val seek = activeSeekBar
            activeVinylRecord?.setPlaying(MusicPlaybackService.isPlaying)
            if (player != null && MusicPlaybackService.isActive && seek != null) {
                try {
                    if (MusicPlaybackService.isPlaying) seek.progress = player.currentPosition
                    seek.max = player.duration.coerceAtLeast(1)
                } catch (_: Exception) { }
            }
            musicHandler.postDelayed(this, 500L)
        }
    }
    private var activeSeekBar: SeekBar? = null
    private var activeTrackLabel: TextView? = null
    private var activeVinylRecord: VinylRecordView? = null
    private var homeView: View? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraPreviewView: PreviewView? = null
    private var imageCapture: ImageCapture? = null
    private var cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
    private var isCameraPageVisible = false
    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showCameraScreen() else Toast.makeText(this, "Izin kamera diperlukan untuk mengambil foto.", Toast.LENGTH_LONG).show()
    }
    private val galleryPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) try {
            val target = File(cacheDir, "gallery_preview_" + System.currentTimeMillis() + ".jpg")
            contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            if (target.exists() && target.length() > 0L) showPhotoReview(target, false)
        } catch (_: Exception) { Toast.makeText(this, "Foto tidak dapat dibuka.", Toast.LENGTH_SHORT).show() }
    }

    private val historyPrefs by lazy {
        getSharedPreferences("mood_history_store", MODE_PRIVATE)
    }
    private val historyKey = "mood_choices"

    private fun roundedBackground(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private inner class MoodIconView(
        private val icon: IconKind,
        private val lineColor: Int
    ) : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = dp(1).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }


        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val side = minOf(width, height).toFloat()
            val scale = side / 48f
            val save = canvas.save()
            canvas.translate((width - side) / 2f, (height - side) / 2f)
            canvas.scale(scale, scale)
            if (icon == IconKind.CLOUD) drawCloud(canvas) else drawHeart(canvas)
            canvas.restoreToCount(save)
        }

        private fun drawCloud(canvas: Canvas) {
            val cloud = Path().apply {
                moveTo(10f, 31f)
                cubicTo(5f, 31f, 3f, 27f, 3f, 23f)
                cubicTo(3f, 18f, 7f, 15f, 12f, 16f)
                cubicTo(14f, 8f, 21f, 5f, 27f, 8f)
                cubicTo(31f, 10f, 33f, 13f, 33f, 17f)
                cubicTo(41f, 16f, 45f, 21f, 45f, 26f)
                cubicTo(45f, 30f, 42f, 33f, 37f, 33f)
                lineTo(11f, 33f)
                close()
            }
            canvas.drawPath(cloud, paint)

            val lightning = Path().apply {
                moveTo(27f, 17f)
                lineTo(19f, 27f)
                lineTo(25f, 27f)
                lineTo(21f, 36f)
                lineTo(32f, 23f)
                lineTo(26f, 23f)
                close()
            }
            canvas.drawPath(lightning, paint)
        }

        private fun drawHeart(canvas: Canvas) {
            val heart = Path().apply {
                moveTo(24f, 40f)
                cubicTo(20f, 36f, 6f, 26f, 6f, 16f)
                cubicTo(6f, 6f, 19f, 3f, 24f, 14f)
                cubicTo(29f, 3f, 42f, 6f, 42f, 16f)
                cubicTo(42f, 26f, 28f, 36f, 24f, 40f)
                close()
            }
            canvas.drawPath(heart, paint)

            val sparkle = Path().apply {
                moveTo(39f, 2f)
                lineTo(40.5f, 7f)
                lineTo(45f, 8.5f)
                lineTo(40.5f, 10f)
                lineTo(39f, 15f)
                lineTo(37.5f, 10f)
                lineTo(33f, 8.5f)
                lineTo(37.5f, 7f)
                close()
            }
            canvas.drawPath(sparkle, paint)
        }
    }

    private inner class ReasonIconView(private val tint: Int) : View(this@MainActivity) {
        private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val side = minOf(width, height).toFloat()
            val scale = side / 52f
            val save = canvas.save()
            canvas.translate((width - side) / 2f, (height - side) / 2f)
            canvas.scale(scale, scale)

            // Balon percakapan outline dengan ekor kecil.
            val bubble = Path().apply {
                moveTo(10f, 8f)
                cubicTo(10f, 5f, 13f, 3f, 16f, 3f)
                lineTo(39f, 3f)
                cubicTo(43f, 3f, 46f, 6f, 46f, 10f)
                lineTo(46f, 30f)
                cubicTo(46f, 34f, 43f, 37f, 39f, 37f)
                lineTo(25f, 37f)
                lineTo(14f, 46f)
                lineTo(16f, 36f)
                cubicTo(12f, 35f, 10f, 32f, 10f, 28f)
                close()
            }
            canvas.drawPath(bubble, outline)

            val heart = Path().apply {
                moveTo(28f, 29f)
                cubicTo(25f, 26f, 18f, 21f, 18f, 16f)
                cubicTo(18f, 11f, 25f, 10f, 28f, 16f)
                cubicTo(31f, 10f, 38f, 11f, 38f, 16f)
                cubicTo(38f, 21f, 31f, 26f, 28f, 29f)
                close()
            }
            canvas.drawPath(heart, outline)
            canvas.restoreToCount(save)
        }
    }

    private enum class NavKind { HOME, HISTORY, FAVORITE, MORE }

    private inner class NavIconView(
        private val kind: NavKind,
        private val tint: Int
    ) : View(this@MainActivity) {
        private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 0.9f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val s = minOf(width, height).toFloat() / 24f
            val save = canvas.save()
            canvas.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f)
            canvas.scale(s, s)
            when (kind) {
                NavKind.HOME -> {
                    val roof = Path().apply {
                        moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f)
                    }
                    canvas.drawPath(roof, iconPaint)
                    canvas.drawRoundRect(5f, 10f, 19f, 21f, 2f, 2f, iconPaint)
                    canvas.drawLine(10f, 21f, 10f, 15f, iconPaint)
                    canvas.drawLine(14f, 21f, 14f, 15f, iconPaint)
                }
                NavKind.HISTORY -> {
                    canvas.drawCircle(12f, 12f, 9f, iconPaint)
                    canvas.drawLine(12f, 6f, 12f, 12f, iconPaint)
                    canvas.drawLine(12f, 12f, 16f, 14f, iconPaint)
                }
                NavKind.FAVORITE -> {
                    val heart = Path().apply {
                        moveTo(12f, 21f)
                        cubicTo(10f, 19f, 3f, 14f, 3f, 9f)
                        cubicTo(3f, 3f, 10f, 2f, 12f, 8f)
                        cubicTo(14f, 2f, 21f, 3f, 21f, 9f)
                        cubicTo(21f, 14f, 14f, 19f, 12f, 21f)
                    }
                    canvas.drawPath(heart, iconPaint)
                }
                NavKind.MORE -> {
                    canvas.drawCircle(5f, 12f, 1.3f, iconPaint)
                    canvas.drawCircle(12f, 12f, 1.3f, iconPaint)
                    canvas.drawCircle(19f, 12f, 1.3f, iconPaint)
                }
            }
            canvas.restoreToCount(save)
        }
    }

    private inner class VinylRecordView(context: Context) : View(context) {
        private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 151, 211)
            style = Paint.Style.FILL
        }
        private val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = dp(1).toFloat()
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 224, 238)
            style = Paint.Style.FILL
        }
        private val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(177, 105, 157)
            style = Paint.Style.FILL
        }
        private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(221, 164, 197)
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            strokeCap = Paint.Cap.ROUND
        }
        private var rotation = 0f
        private val spinAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 7000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                rotation = it.animatedValue as Float
                invalidate()
            }
        }

        fun setPlaying(playing: Boolean) {
            if (playing) {
                if (spinAnimator.isPaused) spinAnimator.resume()
                else if (!spinAnimator.isStarted) spinAnimator.start()
            } else if (spinAnimator.isRunning) {
                spinAnimator.pause()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(dp(70).toFloat(), minOf(width, height) * 0.39f)

            // Kilauan kecil tetap diam agar piringan tampak berputar di dalam dekorasi.
            canvas.drawLine(cx - radius - dp(13), cy - dp(30), cx - radius - dp(13), cy - dp(18), sparklePaint)
            canvas.drawLine(cx - radius - dp(19), cy - dp(24), cx - radius - dp(7), cy - dp(24), sparklePaint)
            canvas.drawLine(cx + radius + dp(10), cy + dp(22), cx + radius + dp(10), cy + dp(34), sparklePaint)
            canvas.drawLine(cx + radius + dp(4), cy + dp(28), cx + radius + dp(16), cy + dp(28), sparklePaint)
            canvas.drawCircle(cx + radius + dp(9), cy - dp(34), dp(2).toFloat(), sparklePaint)

            val save = canvas.save()
            canvas.rotate(rotation, cx, cy)
            canvas.drawCircle(cx, cy, radius, discPaint)
            canvas.drawCircle(cx, cy, radius * 0.91f, groovePaint)
            canvas.drawCircle(cx, cy, radius * 0.76f, groovePaint)
            canvas.drawCircle(cx, cy, radius * 0.60f, groovePaint)
            canvas.drawCircle(cx, cy, radius * 0.43f, groovePaint)
            canvas.drawCircle(cx, cy, radius * 0.27f, labelPaint)
            canvas.drawCircle(cx, cy, dp(3).toFloat(), heartPaint)

            val heart = Path().apply {
                moveTo(cx, cy + dp(13))
                cubicTo(cx - dp(4), cy + dp(9), cx - dp(15), cy + dp(2), cx - dp(15), cy - dp(6))
                cubicTo(cx - dp(15), cy - dp(15), cx - dp(4), cy - dp(17), cx, cy - dp(8))
                cubicTo(cx + dp(4), cy - dp(17), cx + dp(15), cy - dp(15), cx + dp(15), cy - dp(6))
                cubicTo(cx + dp(15), cy + dp(2), cx + dp(4), cy + dp(9), cx, cy + dp(13))
                close()
            }
            canvas.drawPath(heart, heartPaint)
            canvas.restoreToCount(save)
        }

        override fun onDetachedFromWindow() {
            spinAnimator.cancel()
            super.onDetachedFromWindow()
        }
    }

    private enum class IconKind { CLOUD, HEART }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(248, 242, 236)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(20), dp(48), dp(20), dp(6))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(250, 239, 235),
                    Color.rgb(249, 246, 239),
                    Color.rgb(247, 229, 231)
                )
            )
        }

        // Tombol musik di pojok kanan atas.
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        val musicButton = TextView(this).apply {
            text = "♫"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(111, 72, 143))
            background = GradientDrawable().apply {
                setColor(Color.rgb(244, 232, 250))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(224, 202, 239))
            }
            isClickable = true
            isFocusable = true
            contentDescription = "Buka pemutar musik"
            setOnClickListener { showMusicPlayerDialog() }
        }
        topBar.addView(musicButton, LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(topBar, LinearLayout.LayoutParams(-1, dp(48)))

        fun showAppMenu() {
            val menuContent = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(255, 252, 250))
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), Color.rgb(232, 215, 239))
                }
            }
            val popup = PopupWindow(menuContent, dp(224), -2, true).apply {
                isOutsideTouchable = true
                elevation = dp(12).toFloat()
                setBackgroundDrawable(GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = dp(18).toFloat()
                })
            }
            val menuItems = listOf(
                "Tentang Aplikasi" to "Pilih Mood Bebep Hari Ini adalah aplikasi kecil untuk menyampaikan pilihan hati dengan cara yang manis dan menyenangkan.",
                "Cara Menggunakan" to "Pilih salah satu tombol: TIDAK SAYANG MAS atau SAYANG MAS. Aplikasi akan memberikan respons sesuai pilihanmu.",
                "Fitur Aplikasi" to "• Dua tombol pilihan dengan warna pastel\\n• Ikon awan dan hati\\n• Animasi lembut pada tombol\\n• Musik latar",
                "Informasi Versi" to "Pilih Mood Bebep Hari Ini\\nVersi #23\\nDibuat dengan ♥ untuk Bebep"
            )
            menuItems.forEachIndexed { index, item ->
                val row = TextView(this).apply {
                    text = item.first
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(Color.rgb(84, 32, 128))
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(13), dp(12), dp(13))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        popup.dismiss()
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle(item.first)
                            .setMessage(item.second)
                            .setPositiveButton("Tutup", null)
                            .show()
                    }
                }
                menuContent.addView(row, LinearLayout.LayoutParams(-1, -2))
                if (index < menuItems.lastIndex) {
                    val separator = View(this).apply {
                        setBackgroundColor(Color.rgb(239, 228, 240))
                    }
                    menuContent.addView(separator, LinearLayout.LayoutParams(-1, dp(1)))
                }
            }
            popup.showAtLocation(root, Gravity.TOP or Gravity.END, dp(20), dp(70))
        }
        val heading = ImageView(this).apply {
            val headingBitmap = assets.open("pilih_mood_bebep.png").use { input ->
                android.graphics.BitmapFactory.decodeStream(input)
            }
            setImageBitmap(headingBitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Pilih Mood Bebep Hari Ini"
            adjustViewBounds = true
            setBackgroundColor(Color.TRANSPARENT)
            visibility = View.VISIBLE
        }
        root.addView(heading, LinearLayout.LayoutParams(-1, dp(112)).apply {
            marginStart = dp(8)
            marginEnd = dp(8)
        })

        val subtitle = TextView(this).apply {
            text = "Dipilih Ya Sayang"
            textSize = 14f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            setTextColor(Color.rgb(91, 82, 82))
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(14), 0, dp(42))
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, -2))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        val buttonTypeface = Typeface.createFromAsset(assets, "fonts/Nunito-ExtraBold.ttf")

        fun makeChoice(
            label: String,
            color: Int,
            iconKind: IconKind,
            iconColor: Int
        ): LinearLayout {
            val button = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                clipChildren = false
                clipToPadding = false
                setPadding(dp(9), dp(10), dp(9), dp(10))
                val fillColors = if (iconKind == IconKind.CLOUD) {
                    intArrayOf(Color.rgb(255, 244, 248), Color.rgb(255, 224, 236))
                } else {
                    intArrayOf(Color.rgb(250, 245, 255), Color.rgb(232, 220, 249))
                }
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    fillColors
                ).apply {
                    cornerRadius = dp(48).toFloat()
                    setStroke(dp(2), Color.argb(190, Color.red(iconColor), Color.green(iconColor), Color.blue(iconColor)))
                }
                elevation = dp(10).toFloat()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    outlineAmbientShadowColor = Color.argb(105, Color.red(iconColor), Color.green(iconColor), Color.blue(iconColor))
                    outlineSpotShadowColor = Color.argb(145, Color.red(iconColor), Color.green(iconColor), Color.blue(iconColor))
                }
                tag = ButtonScaleState()
                isClickable = true
                isFocusable = true
                contentDescription = label.replace("\n", " ")
            }

            val iconView = MoodIconView(iconKind, iconColor)
            button.addView(iconView, LinearLayout.LayoutParams(dp(42), dp(42)))

            val labelView = TextView(this).apply {
                text = label
                textSize = if (label.contains("\n")) 14.5f else 16f
                typeface = buttonTypeface
                setTextColor(if (iconKind == IconKind.CLOUD) Color.rgb(191, 70, 119) else Color.rgb(126, 83, 170))
                gravity = Gravity.CENTER
                includeFontPadding = false
                setLineSpacing(dp(1).toFloat(), 1f)
                letterSpacing = 0.015f
                setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), Color.argb(85, 40, 25, 35))
            }
            button.addView(labelView, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(5)
            })

            val iconFloat = ValueAnimator.ofFloat(0f, -dp(3).toFloat()).apply {
                duration = 1350L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { animator ->
                    iconView.translationY = animator.animatedValue as Float
                }
                start()
            }

            var pressAnimator: ValueAnimator? = null
            button.setOnTouchListener { touchedView, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pressAnimator?.cancel()
                        pressAnimator = ValueAnimator.ofFloat(1f, 0.96f).apply {
                            duration = 95L
                            interpolator = AccelerateDecelerateInterpolator()
                            addUpdateListener { animator ->
                                val state = touchedView.tag as ButtonScaleState
                                state.pressScale = animator.animatedValue as Float
                                touchedView.scaleX = state.pulseScale * state.pressScale
                                touchedView.scaleY = state.pulseScale * state.pressScale
                            }
                            start()
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        pressAnimator?.cancel()
                        pressAnimator = ValueAnimator.ofFloat(0.96f, 1.035f, 1f).apply {
                            duration = 260L
                            interpolator = OvershootInterpolator(1.15f)
                            addUpdateListener { animator ->
                                val state = touchedView.tag as ButtonScaleState
                                state.pressScale = animator.animatedValue as Float
                                touchedView.scaleX = state.pulseScale * state.pressScale
                                touchedView.scaleY = state.pulseScale * state.pressScale
                            }
                            start()
                        }
                    }
                }
                false
            }
            button.setOnClickListener {
                pressAnimator?.cancel()
                pressAnimator = ValueAnimator.ofFloat(1f, 1.045f, 1f).apply {
                    duration = 320L
                    interpolator = OvershootInterpolator(1.25f)
                    addUpdateListener { animator ->
                        val state = button.tag as ButtonScaleState
                        state.pressScale = animator.animatedValue as Float
                        button.scaleX = state.pulseScale * state.pressScale
                        button.scaleY = state.pulseScale * state.pressScale
                    }
                    start()
                }
                showReasonDialog(
                    label.replace("\n", " "),
                    iconKind == IconKind.CLOUD
                )
            }
            return button
        }

        val left = makeChoice(
            "TIDAK SAYANG\nMAS",
            Color.rgb(215, 125, 151),
            IconKind.CLOUD,
            Color.rgb(255, 181, 207)
        )
        val right = makeChoice(
            "SAYANG MAS",
            Color.rgb(169, 139, 201),
            IconKind.HEART,
            Color.rgb(218, 190, 247)
        )

        buttons.addView(left, LinearLayout.LayoutParams(0, dp(148), 1f).apply {
            marginStart = dp(4)
            marginEnd = dp(6)
        })
        buttons.addView(right, LinearLayout.LayoutParams(0, dp(148), 1f).apply {
            marginStart = dp(6)
            marginEnd = dp(4)
        })
        root.addView(buttons, LinearLayout.LayoutParams(-1, -2))
        val cameraEntry = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(20), dp(11), dp(20), dp(11))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(247, 237, 252), Color.rgb(255, 239, 247))).apply {
                cornerRadius = dp(28).toFloat(); setStroke(dp(1), Color.rgb(226, 204, 237))
            }
            elevation = dp(3).toFloat(); isClickable = true; isFocusable = true
            contentDescription = "Buka kamera dan tambahkan momen"; setOnClickListener { requestCameraFeature() }
        }
        cameraEntry.addView(TextView(this).apply {
            text = "◎"; textSize = 27f; gravity = Gravity.CENTER; setTextColor(Color.rgb(151, 105, 190))
        }, LinearLayout.LayoutParams(dp(34), dp(34)))
        val cameraText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(8), 0, 0, 0)
            addView(TextView(this@MainActivity).apply {
                text = "Tambahkan Momen"; textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(Color.rgb(112, 75, 150))
            })
            addView(TextView(this@MainActivity).apply {
                text = "Abadikan suasana hari ini"; textSize = 10.5f; setTextColor(Color.rgb(158, 128, 169))
            })
        }
        cameraEntry.addView(cameraText)
        cameraEntry.addView(TextView(this).apply {
            text = "✦"; textSize = 16f; setTextColor(Color.rgb(206, 150, 194)); setPadding(dp(12), 0, 0, 0)
        })
        root.addView(cameraEntry, LinearLayout.LayoutParams(-1, dp(58)).apply {
            topMargin = dp(4); marginStart = dp(18); marginEnd = dp(18)
        })

        startPulseAnimation(left, 0L)
        startPulseAnimation(right, 350L)

        // Ruang fleksibel mendorong navigasi ke dasar layar di berbagai ukuran HP.
        root.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))

        // Navigasi bawah: Beranda, Riwayat, Favorit, dan Lainnya.
        val bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.argb(242, 255, 252, 250))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(235, 220, 239))
            }
            elevation = dp(5).toFloat()
            setPadding(dp(5), dp(8), dp(5), dp(8))
        }

        fun addNavItem(label: String, kind: NavKind, selected: Boolean = false, action: () -> Unit) {
            val tint = if (selected) Color.rgb(119, 75, 150) else Color.rgb(166, 148, 171)
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = label
                setPadding(dp(2), dp(2), dp(2), dp(2))
                setOnClickListener { action() }
            }
            item.addView(NavIconView(kind, tint), LinearLayout.LayoutParams(dp(24), dp(24)))
            val caption = TextView(this).apply {
                text = label
                textSize = 10.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(tint)
                setPadding(0, dp(3), 0, 0)
                includeFontPadding = false
            }
            item.addView(caption, LinearLayout.LayoutParams(-1, -2))
            bottomNav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }

        addNavItem("Beranda", NavKind.HOME, true) {
            AlertDialog.Builder(this)
                .setTitle("Beranda")
                .setMessage("Kamu sedang berada di halaman utama.")
                .setPositiveButton("Tutup", null)
                .show()
        }
        addNavItem("Riwayat", NavKind.HISTORY) {
            showMoodHistory()
        }
        addNavItem("Favorit", NavKind.FAVORITE) {
            AlertDialog.Builder(this)
                .setTitle("Favorit")
                .setMessage("Pilihan favorit yang kamu simpan nantinya akan tampil di sini.")
                .setPositiveButton("Mengerti", null)
                .show()
        }
        addNavItem("Lainnya", NavKind.MORE) { showAppMenu() }

        root.addView(bottomNav, LinearLayout.LayoutParams(-1, dp(68)))

        // Isi layar penuh; spacer berbobot menjaga bottom navigation tetap di bawah.
        homeView = root
        setContentView(root, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        prepareBackgroundMusic()
        musicHandler.post(seekUpdater)
    }


    private fun requestCameraFeature() {
        AlertDialog.Builder(this)
            .setTitle("Privasi foto")
            .setMessage("Foto hanya diambil saat kamu menekan tombol kamera. Foto disimpan di perangkat ini dan tidak diunggah ke server atau dikirim otomatis ke WhatsApp. Jika ingin mengirimkannya, kamu dapat memilih aplikasi tujuan sendiri melalui tombol Bagikan.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Lanjut ke Kamera") { _, _ -> ensureCameraPermission() }
            .show()
    }

        private fun ensureCameraPermission() {
        if (checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) showCameraScreen()
        else cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    private fun showCameraScreen() {
        isCameraPageVisible = true
        window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val page = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val preview = PreviewView(this).apply { scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
        cameraPreviewView = preview
        page.addView(preview, FrameLayout.LayoutParams(-1, -1))
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply { setColor(Color.argb(175, 43, 31, 54)); cornerRadius = dp(24).toFloat() }
        }
        top.addView(TextView(this).apply {
            text = "‹"; textSize = 34f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            contentDescription = "Kembali"; setOnClickListener { closeCameraScreen() }
        }, LinearLayout.LayoutParams(dp(42), dp(44)))
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(7), 0, 0, 0)
            addView(TextView(this@MainActivity).apply {
                text = "Abadikan Momen"; textSize = 15f; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(Color.WHITE)
            })
            addView(TextView(this@MainActivity).apply {
                text = "Kamera depan • bisa diganti"; textSize = 10f; setTextColor(Color.rgb(232, 218, 241))
            })
        }
        top.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(TextView(this).apply {
            text = "Privasi"; textSize = 11f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply { setColor(Color.argb(105, 255, 255, 255)); cornerRadius = dp(18).toFloat() }
            setOnClickListener { showCameraPrivacyControls() }
        })
        page.addView(top, FrameLayout.LayoutParams(-1, dp(62), Gravity.TOP).apply { setMargins(dp(14), dp(22), dp(14), 0) })
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(14), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.argb(225, 255, 248, 253)); cornerRadius = dp(28).toFloat(); setStroke(dp(1), Color.rgb(235, 211, 239))
            }
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun roundControl(symbol: String, description: String, action: () -> Unit) = TextView(this).apply {
            text = symbol; textSize = 25f; gravity = Gravity.CENTER; contentDescription = description; setTextColor(Color.rgb(128, 91, 159))
            background = GradientDrawable().apply { setColor(Color.rgb(239, 229, 248)); cornerRadius = dp(28).toFloat(); setStroke(dp(1), Color.rgb(220, 199, 234)) }
            isClickable = true; isFocusable = true; setOnClickListener { action() }
        }
        controls.addView(roundControl("▧", "Buka galeri") { galleryPicker.launch("image/*") },
            LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginEnd = dp(28) })
        controls.addView(TextView(this).apply {
            text = "●"; textSize = 45f; gravity = Gravity.CENTER; setTextColor(Color.rgb(220, 145, 185))
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(42).toFloat(); setStroke(dp(4), Color.rgb(226, 181, 211)) }
            contentDescription = "Ambil foto"; isClickable = true; isFocusable = true; setOnClickListener { captureCameraPhoto() }
        }, LinearLayout.LayoutParams(dp(76), dp(76)).apply { marginEnd = dp(28) })
        controls.addView(roundControl("↻", "Ganti kamera depan atau belakang") {
            cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            bindCameraUseCases()
        }, LinearLayout.LayoutParams(dp(50), dp(50)))
        bottom.addView(controls, LinearLayout.LayoutParams(-1, dp(80)))
        bottom.addView(TextView(this).apply {
            text = "Pengiriman WhatsApp admin belum dikonfigurasi."; textSize = 10f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(139, 111, 151)); setPadding(0, dp(7), 0, 0)
        })
        page.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(14), 0, dp(14), dp(18)) })
        setContentView(page); bindCameraUseCases()
    }

    private fun bindCameraUseCases() {
        val previewView = cameraPreviewView ?: return
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get(); cameraProvider = provider
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val captureUseCase = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                imageCapture = captureUseCase
                provider.unbindAll(); provider.bindToLifecycle(this, cameraSelector, preview, captureUseCase)
            } catch (_: Exception) { Toast.makeText(this, "Kamera tidak dapat dimulai. Periksa izin atau perangkat.", Toast.LENGTH_LONG).show() }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun captureCameraPhoto() {
        val capture = imageCapture ?: run { Toast.makeText(this, "Kamera sedang disiapkan.", Toast.LENGTH_SHORT).show(); return }
        val folder = File(filesDir, "mood_photos").apply { mkdirs() }
        val file = File(folder, "momen_" + System.currentTimeMillis() + ".jpg")
        capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) { showPhotoReview(file, true) }
                override fun onError(exception: ImageCaptureException) { Toast.makeText(this@MainActivity, "Foto gagal diambil. Silakan coba lagi.", Toast.LENGTH_LONG).show() }
            })
    }

    private fun showPhotoReview(file: File, capturedByCamera: Boolean) {
        val page = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
            setImageBitmap(android.graphics.BitmapFactory.decodeFile(file.absolutePath, options))
            contentDescription = "Pratinjau foto"
        }
        page.addView(image, FrameLayout.LayoutParams(-1, -1))
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(15), dp(18), dp(15))
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 255, 248, 253))
                cornerRadius = dp(25).toFloat()
            }
        }
        panel.addView(TextView(this).apply {
            text = if (capturedByCamera) "Momen tersimpan di perangkat ✦" else "Pratinjau foto galeri"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(112, 75, 150))
            gravity = Gravity.CENTER
        })
        panel.addView(TextView(this).apply {
            text = "Tidak ada unggahan otomatis. Pilih Bagikan jika ingin mengirim foto sendiri."
            textSize = 11f
            setTextColor(Color.rgb(143, 119, 151))
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(12))
        })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(TextView(this).apply {
            text = if (capturedByCamera) "Ambil Ulang" else "Kembali"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(125, 91, 151))
            background = GradientDrawable().apply {
                setColor(Color.rgb(239, 229, 248))
                cornerRadius = dp(20).toFloat()
            }
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { showCameraScreen() }
        }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(7) })
        actions.addView(TextView(this).apply {
            text = "Bagikan"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(166, 125, 193))
                cornerRadius = dp(20).toFloat()
            }
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener {
                try {
                    val uri = FileProvider.getUriForFile(
                        this@MainActivity,
                        "$packageName.fileprovider",
                        file
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newUri(contentResolver, "Foto momen", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Bagikan foto"))
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Foto belum dapat dibagikan.", Toast.LENGTH_SHORT).show()
                }
            }
        }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(7) })
        panel.addView(actions, LinearLayout.LayoutParams(-1, -2))
        page.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(14), 0, dp(14), dp(18))
        })
        setContentView(page)
    }

        private fun showCameraPrivacyControls() {
        AlertDialog.Builder(this)
            .setTitle("Privasi kamera")
            .setMessage("Kamera hanya aktif ketika halaman kamera dibuka. Foto diambil setelah tombol shutter ditekan dan disimpan secara lokal di ruang aplikasi pada perangkat ini. Aplikasi tidak mengunggah foto atau mengirimkannya otomatis ke WhatsApp. Pengiriman hanya terjadi jika kamu sendiri memilih aplikasi melalui tombol Bagikan.")
            .setPositiveButton("Mengerti", null)
            .show()
    }

        private fun closeCameraScreen() {
        cameraProvider?.unbindAll(); cameraProvider = null; imageCapture = null; cameraPreviewView = null; isCameraPageVisible = false
        window.statusBarColor = Color.rgb(248, 242, 236); window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        homeView?.let { setContentView(it) }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (isCameraPageVisible) closeCameraScreen() else super.onBackPressed()
    }

    private fun recordMoodChoice(choice: String, reason: String) {
        val entries = try {
            JSONArray(historyPrefs.getString(historyKey, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }

        val updated = JSONArray()
        updated.put(JSONObject().apply {
            put("choice", choice)
            put("reason", reason)
            put("timestamp", System.currentTimeMillis())
        })
        for (index in 0 until minOf(entries.length(), 49)) {
            updated.put(entries.getJSONObject(index))
        }
        historyPrefs.edit().putString(historyKey, updated.toString()).apply()
    }

    private fun showReasonDialog(choice: String, isLeftChoice: Boolean) {
        val accent = if (isLeftChoice) Color.rgb(222, 126, 164) else Color.rgb(157, 121, 197)
        val pale = if (isLeftChoice) Color.rgb(255, 241, 247) else Color.rgb(247, 241, 255)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(12), dp(22), dp(4))
        }

        panel.addView(ReasonIconView(accent), LinearLayout.LayoutParams(dp(58), dp(58)).apply {
            bottomMargin = dp(8)
        })

        val title = TextView(this).apply {
            text = if (isLeftChoice) "Kenapa hari ini tidak sayang mas?" else "Kenapa hari ini sayang mas?"
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(91, 67, 102))
            gravity = Gravity.CENTER
        }
        panel.addView(title, LinearLayout.LayoutParams(-1, -2))

        val subtitle = TextView(this).apply {
            text = "Ceritakan alasanmu di sini"
            textSize = 12f
            setTextColor(Color.rgb(143, 126, 148))
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(12))
        }
        panel.addView(subtitle, LinearLayout.LayoutParams(-1, -2))

        val reasonInput = EditText(this).apply {
            hint = "Tulis alasanmu..."
            textSize = 14f
            setTextColor(Color.rgb(83, 69, 88))
            setHintTextColor(Color.rgb(174, 158, 178))
            gravity = Gravity.TOP or Gravity.START
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            maxLines = 5
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(pale)
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), accent)
            }
        }
        panel.addView(reasonInput, LinearLayout.LayoutParams(-1, -2))

        val dialog = AlertDialog.Builder(this)
            .setView(panel)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Kirim alasan", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(accent)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.rgb(143, 126, 148))
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val reason = reasonInput.text.toString().trim()
                if (reason.isEmpty()) {
                    reasonInput.error = "Tulis alasanmu terlebih dahulu"
                    reasonInput.requestFocus()
                } else {
                    recordMoodChoice(choice, reason)
                    dialog.dismiss()
                    Toast.makeText(this, "Alasanmu berhasil disimpan 💗", Toast.LENGTH_SHORT).show()
                }
            }
        }
        dialog.show()
    }

    private fun showMoodHistory() {
        val entries = try {
            JSONArray(historyPrefs.getString(historyKey, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }

        if (entries.length() == 0) {
            AlertDialog.Builder(this)
                .setTitle("Riwayat Pilihan")
                .setMessage("Belum ada riwayat. Pilihanmu akan tersimpan otomatis setiap kali salah satu tombol utama ditekan.")
                .setPositiveButton("Mengerti", null)
                .show()
            return
        }

        val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
        val lines = (0 until entries.length()).mapNotNull { index ->
            try {
                val entry = entries.getJSONObject(index)
                val choice = entry.optString("choice", "Pilihan")
                val reason = entry.optString("reason", "").trim()
                val timestamp = entry.optLong("timestamp", 0L)
                val reasonLine = if (reason.isNotEmpty()) "\n  Alasan: $reason" else ""
                "• $choice$reasonLine\n  ${dateFormat.format(Date(timestamp))}"
            } catch (_: Exception) {
                null
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Riwayat Pilihan (${entries.length()})")
            .setMessage(lines.joinToString("\n\n"))
            .setNegativeButton("Hapus Riwayat") { _, _ ->
                showDeleteHistoryWhatsAppRequest()
            }
            .setPositiveButton("Tutup", null)
            .show()
    }


    // Prototype only: codes are embedded locally and can be extracted from the APK.
    private val prototypeDeleteCodes = setOf("00430626","00608870","01297716","02682098","03707024","03715443","05367025","06568185","07599840","08385601","11171748","12214002","13558271","13691212","13919575","14717918","15480975","16527753","17419678","17687280","18557449","19519423","20648123","20992680","21105446","23186282","23386148","24212118","24663722","26571449","27095135","27492989","28587684","28992505","31972029","32510868","34120418","34898041","35038318","36855353","37047527","37331029","39338156","39376614","40066157","40516756","42411954","43784954","46865727","47392074","47652591","47679575","50655846","51498984","52372250","52407173","54047397","54084337","54104602","55077651","56002505","56034701","57206069","57265287","58359620","59029039","59079026","60728609","60919145","61248078","61746136","62579809","64880054","65073628","65350413","66656643","67055929","67538679","69335276","72569270","73949911","74577783","76137255","78678210","78734559","78861234","81131272","82777295","82939044","83468823","85466896","86480280","89668256","91411422","92199684","93898002","97668732","98873932","99153135","99383590")
    private val deleteAuthPrefs by lazy {
        getSharedPreferences("history_delete_auth", MODE_PRIVATE)
    }

    private fun showDeleteHistoryWhatsAppRequest() {
        val requestId = (System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')
        deleteAuthPrefs.edit().putString("pending_request", requestId)
            .putLong("request_started", System.currentTimeMillis()).putInt("attempts", 0).apply()
        val message = "Permintaan penghapusan seluruh riwayat mood aplikasi Pilih Mood Bebep Hari Ini. Kode permintaan: $requestId. Mohon kirimkan kode konfirmasi penghapusan."
        val whatsappUrl = Uri.parse("https://wa.me/6285959765999?text=" + Uri.encode(message))
        AlertDialog.Builder(this).setTitle("Konfirmasi melalui WhatsApp")
            .setMessage("Kirim pesan permintaan ke admin melalui WhatsApp. Setelah admin membalas dengan kode penghapusan, kembali ke aplikasi dan masukkan kode tersebut. Kode berlaku 10 menit.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Buka WhatsApp") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, whatsappUrl))
                    showDeleteCodeDialog()
                } catch (_: Exception) {
                    AlertDialog.Builder(this).setMessage("WhatsApp atau browser tidak dapat dibuka.")
                        .setPositiveButton("Tutup", null).show()
                }
            }.show()
    }

    private fun showDeleteCodeDialog() {
        val requestId = deleteAuthPrefs.getString("pending_request", null) ?: return
        val started = deleteAuthPrefs.getLong("request_started", 0L)
        if (System.currentTimeMillis() - started > 10 * 60 * 1000L) {
            deleteAuthPrefs.edit().remove("pending_request").apply()
            AlertDialog.Builder(this).setMessage("Permintaan sudah kedaluwarsa. Silakan mulai lagi.")
                .setPositiveButton("Mengerti", null).show()
            return
        }
        val input = EditText(this).apply {
            hint = "Masukkan 8 digit kode"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(android.text.InputFilter.LengthFilter(8))
            setSingleLine(true)
        }
        val dialog = AlertDialog.Builder(this).setTitle("Kode penghapusan")
            .setMessage("Permintaan #$requestId\nMasukkan kode yang kamu terima dari admin WhatsApp.")
            .setView(input).setNegativeButton("Batal", null)
            .setPositiveButton("Verifikasi", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val code = input.text.toString().trim()
                val currentStarted = deleteAuthPrefs.getLong("request_started", 0L)
                if (System.currentTimeMillis() - currentStarted > 10 * 60 * 1000L) {
                    deleteAuthPrefs.edit().remove("pending_request").apply()
                    dialog.dismiss()
                    AlertDialog.Builder(this).setMessage("Kode kedaluwarsa. Buat permintaan WhatsApp baru.")
                        .setPositiveButton("Mengerti", null).show()
                    return@setOnClickListener
                }
                val used = (deleteAuthPrefs.getStringSet("used_codes", emptySet()) ?: emptySet()).toMutableSet()
                val attempts = deleteAuthPrefs.getInt("attempts", 0)
                if (attempts >= 5) {
                    deleteAuthPrefs.edit().remove("pending_request").apply()
                    dialog.dismiss()
                    AlertDialog.Builder(this).setMessage("Batas 5 percobaan tercapai. Buat permintaan WhatsApp baru.")
                        .setPositiveButton("Mengerti", null).show()
                } else if (code !in prototypeDeleteCodes || code in used) {
                    val next = attempts + 1
                    deleteAuthPrefs.edit().putInt("attempts", next).apply()
                    input.error = if (code in used) "Kode sudah pernah digunakan" else "Kode tidak valid"
                    if (next >= 5) {
                        deleteAuthPrefs.edit().remove("pending_request").apply()
                        dialog.dismiss()
                        AlertDialog.Builder(this).setMessage("Batas 5 percobaan tercapai. Buat permintaan WhatsApp baru.")
                            .setPositiveButton("Mengerti", null).show()
                    }
                } else {
                    val updatedUsed = used.toMutableSet().apply { add(code) }
                    deleteAuthPrefs.edit().putStringSet("used_codes", updatedUsed).remove("pending_request").apply()
                    historyPrefs.edit().remove(historyKey).apply()
                    dialog.dismiss()
                    AlertDialog.Builder(this).setTitle("Riwayat dihapus")
                        .setMessage("Seluruh riwayat pilihan mood berhasil dihapus. Kode ini tidak dapat digunakan kembali.")
                        .setPositiveButton("Selesai") { _, _ -> showMoodHistory() }.show()
                }
            }
        }
        dialog.show()
    }

    private fun startPulseAnimation(view: View, delay: Long) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800L
            startDelay = delay
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                val state = view.tag as ButtonScaleState
                val progress = animator.animatedValue as Float
                state.pulseScale = 1f + (0.035f * progress)
                view.scaleX = state.pulseScale * state.pressScale
                view.scaleY = state.pulseScale * state.pressScale
            }
            start()
        }
    }

    private fun localTracks(): List<File> =
        musicFolder.listFiles()?.filter { it.isFile && it.extension.lowercase(Locale.ROOT) in setOf("mp3", "m4a", "aac", "ogg", "wav", "flac") }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) } ?: emptyList()

    private fun showMusicPlayerDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
            background = roundedBackground(Color.rgb(255, 249, 253), dp(22).toFloat())
        }
        val heading = TextView(this).apply {
            text = "Pemutar Musik"
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(84, 50, 112))
            gravity = Gravity.CENTER
        }
        panel.addView(heading, LinearLayout.LayoutParams(-1, -2))
        val subheading = TextView(this).apply {
            text = "Musik dari koleksi di perangkat"
            textSize = 12f
            setTextColor(Color.rgb(137, 119, 143))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(12))
        }
        panel.addView(subheading, LinearLayout.LayoutParams(-1, -2))

        val vinylRecord = VinylRecordView(this).apply {
            contentDescription = "Piringan musik pastel berputar saat musik dimainkan"
            setPlaying(MusicPlaybackService.isPlaying)
        }
        activeVinylRecord = vinylRecord
        panel.addView(vinylRecord, LinearLayout.LayoutParams(-1, dp(164)).apply {
            topMargin = dp(2)
            bottomMargin = dp(4)
        })

        val nowPlaying = TextView(this).apply {
            text = currentTrackName() ?: "Belum ada lagu dipilih"
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(112, 75, 139))
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(8))
        }
        activeTrackLabel = nowPlaying
        panel.addView(nowPlaying, LinearLayout.LayoutParams(-1, -2))

        val seek = SeekBar(this).apply {
            max = MusicPlaybackService.player?.duration?.coerceAtLeast(1) ?: 1
            progress = MusicPlaybackService.player?.currentPosition ?: 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(137, 91, 169))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(137, 91, 169))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser && MusicPlaybackService.isActive) MusicPlaybackService.player?.seekTo(progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        activeSeekBar = seek
        panel.addView(seek, LinearLayout.LayoutParams(-1, -2))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun musicControl(symbol: String, description: String, primary: Boolean = false, action: () -> Unit): TextView =
            TextView(this).apply {
                text = symbol
                textSize = if (primary) 25f else 19f
                gravity = Gravity.CENTER
                contentDescription = description
                setTextColor(if (primary) Color.WHITE else Color.rgb(111, 75, 137))
                background = GradientDrawable().apply {
                    setColor(if (primary) Color.rgb(137, 87, 163) else Color.rgb(244, 235, 248))
                    cornerRadius = dp(28).toFloat()
                    if (!primary) setStroke(dp(1), Color.rgb(225, 210, 234))
                }
                isClickable = true
                isFocusable = true
                var pressAnimator: ValueAnimator? = null
                setOnTouchListener { touched, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            pressAnimator?.cancel()
                            pressAnimator = ValueAnimator.ofFloat(1f, 0.93f).apply {
                                duration = 90L
                                interpolator = AccelerateDecelerateInterpolator()
                                addUpdateListener {
                                    val scale = it.animatedValue as Float
                                    touched.scaleX = scale
                                    touched.scaleY = scale
                                }
                                start()
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            pressAnimator?.cancel()
                            pressAnimator = ValueAnimator.ofFloat(touched.scaleX, 1f).apply {
                                duration = 130L
                                interpolator = OvershootInterpolator(1.3f)
                                addUpdateListener {
                                    val scale = it.animatedValue as Float
                                    touched.scaleX = scale
                                    touched.scaleY = scale
                                }
                                start()
                            }
                        }
                    }
                    false
                }
                setOnClickListener { action() }
            }
        val previousButton = musicControl("⏮", "Lagu sebelumnya") { playAdjacentTrack(-1) }
        val playPauseButton = musicControl(
            if (MusicPlaybackService.isPlaying) "Ⅱ" else "▶",
            "Putar atau jeda", true
        ) { }
        playPauseButton.setOnClickListener {
            toggleMusicPlayback()
            playPauseButton.text = if (MusicPlaybackService.isPlaying) "▶" else "Ⅱ"
        }
        controls.addView(previousButton,
            LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) })
        controls.addView(playPauseButton,
            LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(10) })
        controls.addView(musicControl("⏭", "Lagu berikutnya") { playAdjacentTrack(1) },
            LinearLayout.LayoutParams(dp(44), dp(44)))
        panel.addView(controls, LinearLayout.LayoutParams(-1, -2))

        val addButton = Button(this).apply {
            text = "＋ Tambahkan musik dari HP"
            setTextColor(Color.rgb(255, 255, 255))
            background = roundedBackground(Color.rgb(130, 88, 158), dp(16).toFloat())
            setOnClickListener { openAudioPicker() }
        }
        panel.addView(addButton, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(8)
        })

        val appCatalogButton = Button(this).apply {
            text = "♫  Katalog Musik Aplikasi"
            setTextColor(Color.rgb(112, 72, 137))
            background = roundedBackground(Color.rgb(244, 232, 250), dp(16).toFloat())
            setOnClickListener { showAppMusicCatalogDialog() }
        }
        panel.addView(appCatalogButton, LinearLayout.LayoutParams(-1, dp(46)).apply {
            topMargin = dp(7)
        })

        val listTitle = TextView(this).apply {
            text = "Daftar musik"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(91, 67, 105))
            setPadding(0, dp(14), 0, dp(6))
        }
        panel.addView(listTitle)
        val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tracks = localTracks()
        if (tracks.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Belum ada lagu. Tambahkan file MP3 atau audio dari penyimpanan HP."
                textSize = 12f
                setTextColor(Color.rgb(137, 119, 143))
                setPadding(dp(8), dp(10), dp(8), dp(10))
            }
            listContainer.addView(empty)
        } else {
            tracks.forEachIndexed { index, file ->
                val trackRow = TextView(this).apply {
                    text = (if (index == currentTrackIndex) "♫  " else "♪  ") + file.nameWithoutExtension
                    textSize = 13f
                    setTextColor(Color.rgb(99, 70, 119))
                    setPadding(dp(10), dp(12), dp(10), dp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { playTrack(file) }
                }
                listContainer.addView(trackRow)
                if (index < tracks.lastIndex) {
                    listContainer.addView(View(this).apply {
                        setBackgroundColor(Color.rgb(239, 229, 242))
                    }, LinearLayout.LayoutParams(-1, dp(1)))
                }
            }
        }
        val scroll = ScrollView(this).apply {
            addView(listContainer)
        }
        panel.addView(scroll, LinearLayout.LayoutParams(-1, dp(150)))

        musicDialog = AlertDialog.Builder(this)
            .setView(panel)
            .setPositiveButton("Selesai", null)
            .create()
        musicDialog?.setOnDismissListener {
            activeSeekBar = null
            activeTrackLabel = null
            activeVinylRecord = null
        }
        musicDialog?.show()
    }

    private data class AppMusicTrack(val title: String, val artist: String, val fileName: String, val url: String)

    private val appMusicCatalogUrl =
        "https://raw.githubusercontent.com/fajarali28/ProyekDuaTombol/version-23-menu-dropdown/catalog/music_catalog.json"

    private fun showAppMusicCatalogDialog() {
        val loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            addView(TextView(this@MainActivity).apply {
                text = "Memuat katalog musik aplikasi..."
            })
        }
        val dialog = AlertDialog.Builder(this).setTitle("Musik dari Aplikasi")
            .setView(loading).setNegativeButton("Tutup", null).create()
        dialog.show()
        Thread {
            var tracks: List<AppMusicTrack> = emptyList()
            var error: String? = null
            try {
                val connection = URL(appMusicCatalogUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 12000
                connection.readTimeout = 12000
                try {
                    if (connection.responseCode !in 200..299) throw IllegalStateException("HTTP " + connection.responseCode)
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val array = JSONObject(body).optJSONArray("tracks") ?: JSONArray()
                    tracks = (0 until array.length()).mapNotNull { index ->
                        val item = array.optJSONObject(index) ?: return@mapNotNull null
                        val title = item.optString("title").trim()
                        val artist = item.optString("artist", "Musik Bebep").trim()
                        val fileName = item.optString("filename").trim()
                        val url = item.optString("url").trim()
                        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (title.isBlank() || !url.startsWith("https://") ||
                            !fileName.matches(Regex("[A-Za-z0-9._-]+")) ||
                            ext !in setOf("mp3", "m4a", "aac", "ogg", "wav")
                        ) null else AppMusicTrack(title, artist, fileName, url)
                    }
                } finally { connection.disconnect() }
            } catch (e: Exception) { error = e.message ?: "Katalog tidak dapat dimuat." }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val content = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(12), dp(18), dp(12))
                }
                if (error != null) {
                    content.addView(TextView(this).apply {
                        text = "Katalog belum dapat dimuat. Periksa koneksi internet.\\n\\n" + error
                        textSize = 13f
                    })
                } else if (tracks.isEmpty()) {
                    content.addView(TextView(this).apply {
                        text = "Belum ada lagu di katalog aplikasi. Lagu akan muncul setelah admin menambahkannya ke katalog online."
                        textSize = 13f
                    })
                } else {
                    tracks.forEach { track ->
                        val saved = File(musicFolder, track.fileName)
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(8), dp(10), dp(8), dp(10))
                        }
                        row.addView(TextView(this).apply {
                            text = track.title + "\\n" + track.artist
                            textSize = 14f
                            setTextColor(Color.rgb(91, 55, 115))
                        })
                        val action = Button(this).apply {
                            text = if (saved.exists() && saved.length() > 0L) "Putar offline" else "Unduh & putar"
                            setOnClickListener {
                                isEnabled = false
                                text = "Mengunduh..."
                                Thread {
                                    var failure: String? = null
                                    try {
                                        if (!saved.exists() || saved.length() == 0L) {
                                            val conn = URL(track.url).openConnection() as HttpURLConnection
                                            conn.connectTimeout = 15000
                                            conn.readTimeout = 30000
                                            try {
                                                if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP " + conn.responseCode)
                                                val temp = File(musicFolder, track.fileName + ".download")
                                                conn.inputStream.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
                                                if (!temp.exists() || temp.length() == 0L) throw IllegalStateException("File musik kosong.")
                                                if (saved.exists()) saved.delete()
                                                if (!temp.renameTo(saved)) { temp.copyTo(saved, overwrite = true); temp.delete() }
                                            } finally { conn.disconnect() }
                                        }
                                    } catch (e: Exception) { failure = e.message ?: "Unduhan gagal." }
                                    runOnUiThread {
                                        if (isFinishing || isDestroyed) return@runOnUiThread
                                        isEnabled = true
                                        if (failure == null && saved.exists()) {
                                            dialog.dismiss()
                                            playTrack(saved)
                                            showMusicPlayerDialog()
                                        } else {
                                            text = "Coba lagi"
                                            AlertDialog.Builder(this@MainActivity).setMessage("Lagu gagal diunduh: " + failure)
                                                .setPositiveButton("Oke", null).show()
                                        }
                                    }
                                }.start()
                            }
                        }
                        row.addView(action, LinearLayout.LayoutParams(-1, dp(42)))
                        content.addView(row)
                    }
                }
                loading.removeAllViews()
                loading.setPadding(dp(8), dp(8), dp(8), dp(8))
                loading.addView(ScrollView(this).apply { addView(content) })
            }
        }.start()
    }

    private fun openAudioPicker() {
        // ACTION_GET_CONTENT + chooser menampilkan aplikasi yang dapat menyediakan file audio,
        // termasuk file manager pihak ketiga yang mendukung intent ini (mis. ZArchiver).
        // File langsung disalin ke musicFolder di onActivityResult, jadi persistable URI tidak diperlukan.
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "audio/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(
            Intent.createChooser(intent, "Pilih musik menggunakan"),
            7402
        )
    }

    @Deprecated("Deprecated in Android API; retained for compatibility with the project's Activity structure")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 7402 || resultCode != RESULT_OK || data == null) return
        val selectedUris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) selectedUris.add(clip.getItemAt(index).uri)
        } ?: data.data?.let { selectedUris.add(it) }

        var imported = 0
        selectedUris.forEach { uri ->
            try {
                val displayName = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val column = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
                } ?: "Musik_${System.currentTimeMillis()}.mp3"
                val safeName = displayName.replace(Regex("[^A-Za-z0-9._ -]"), "_")
                val target = File(musicFolder, safeName)
                val uniqueTarget = if (target.exists()) File(musicFolder, "${System.currentTimeMillis()}_$safeName") else target
                contentResolver.openInputStream(uri)?.use { input ->
                    uniqueTarget.outputStream().use { output -> input.copyTo(output) }
                }
                if (uniqueTarget.exists() && uniqueTarget.length() > 0L) imported++
            } catch (_: Exception) { }
        }
        if (imported > 0) {
            showMusicPlayerDialog()
            AlertDialog.Builder(this)
                .setTitle("Musik ditambahkan")
                .setMessage("$imported file audio berhasil disalin ke koleksi aplikasi.")
                .setPositiveButton("Oke", null)
                .show()
        } else {
            AlertDialog.Builder(this)
                .setTitle("Belum berhasil")
                .setMessage("File audio tidak dapat diimpor. Coba pilih file MP3 atau audio lain yang didukung.")
                .setPositiveButton("Oke", null)
                .show()
        }
    }

    private fun serviceIntent(action: String, file: File? = null) {
        val intent = Intent(this, MusicPlaybackService::class.java).setAction(action)
        file?.let { intent.putExtra(MusicPlaybackService.EXTRA_PATH, it.absolutePath) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
    }

    private fun playTrack(file: File) {
        try {
            musicPlayer?.let { if (musicPrepared && it.isPlaying) it.pause() }
            currentTrackIndex = localTracks().indexOf(file)
            activeTrackLabel?.text = file.nameWithoutExtension
            serviceIntent(MusicPlaybackService.ACTION_PLAY, file)
            activeSeekBar?.progress = 0
        } catch (_: Exception) {
            AlertDialog.Builder(this)
                .setTitle("Tidak dapat memutar lagu")
                .setMessage("File audio mungkin tidak didukung oleh perangkat.")
                .setPositiveButton("Oke", null)
                .show()
        }
    }

    private fun toggleMusicPlayback() {
        if (!MusicPlaybackService.isActive) {
            localTracks().firstOrNull()?.let { playTrack(it) }
        } else {
            if (MusicPlaybackService.isPlaying) {
                serviceIntent(MusicPlaybackService.ACTION_TOGGLE)
            } else {
                musicPlayer?.let { if (musicPrepared && it.isPlaying) it.pause() }
                serviceIntent(MusicPlaybackService.ACTION_TOGGLE)
            }
        }
    }

    private fun playAdjacentTrack(direction: Int) {
        val tracks = localTracks()
        if (tracks.isEmpty()) return
        val currentPath = MusicPlaybackService.currentTrackPath
        val current = tracks.indexOfFirst { it.absolutePath == currentPath }
        val next = if (current < 0) 0 else (current + direction + tracks.size) % tracks.size
        playTrack(tracks[next])
    }

    private fun currentTrackName(): String? =
        MusicPlaybackService.currentTrackPath?.let { File(it).nameWithoutExtension }

    private fun prepareBackgroundMusic() {
        val trackUrl = "https://free-music.casper.tw/audio/bgm-000819.e68d982c.mp3?download=1"
        try {
            musicPlayer?.release()
            musicPrepared = false
            musicPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = true
                setVolume(0.72f, 0.72f)
                setDataSource(trackUrl)
                setOnPreparedListener { player ->
                    musicPrepared = true
                    if (activityVisible && !MusicPlaybackService.isActive) player.start()
                }
                setOnErrorListener { player, _, _ ->
                    musicPrepared = false
                    player.release()
                    if (musicPlayer === player) musicPlayer = null
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            musicPlayer?.release()
            musicPlayer = null
            musicPrepared = false
        }
    }

    private fun startBackgroundMusicIfNeeded() {
        if (!MusicPlaybackService.isPlaying && musicPrepared) {
            try { musicPlayer?.start() } catch (_: Exception) { }
        }
    }

    override fun onStart() {
        super.onStart()
        activityVisible = true
        if (!musicStateReceiverRegistered) {
            val filter = IntentFilter(MusicPlaybackService.ACTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(musicStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(musicStateReceiver, filter)
            }
            musicStateReceiverRegistered = true
        }
        startBackgroundMusicIfNeeded()
    }

    override fun onStop() {
        activityVisible = false
        if (musicStateReceiverRegistered) {
            unregisterReceiver(musicStateReceiver)
            musicStateReceiverRegistered = false
        }
        musicPlayer?.let { player ->
            if (musicPrepared && player.isPlaying) player.pause()
        }
        super.onStop()
    }

    override fun onDestroy() {
        musicHandler.removeCallbacks(seekUpdater)
        musicPlayer?.release()
        musicPlayer = null
        musicPrepared = false
        super.onDestroy()
    }
}
