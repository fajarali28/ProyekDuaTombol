package com.fajarali.proyekduatombol

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private data class ButtonScaleState(var pulseScale: Float = 1f, var pressScale: Float = 1f)

    private var musicPlayer: MediaPlayer? = null
    private var musicPrepared = false
    private var activityVisible = false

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

        // Ruang atas dipertahankan agar komposisi judul versi #23 tetap lega.
        root.addView(View(this), LinearLayout.LayoutParams(-1, dp(48)))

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
                recordMoodChoice(label.replace("\n", " "))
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
        setContentView(root, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        prepareBackgroundMusic()
    }

    private fun recordMoodChoice(choice: String) {
        val entries = try {
            JSONArray(historyPrefs.getString(historyKey, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }

        val updated = JSONArray()
        updated.put(JSONObject().apply {
            put("choice", choice)
            put("timestamp", System.currentTimeMillis())
        })
        for (index in 0 until minOf(entries.length(), 49)) {
            updated.put(entries.getJSONObject(index))
        }
        historyPrefs.edit().putString(historyKey, updated.toString()).apply()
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
                val timestamp = entry.optLong("timestamp", 0L)
                "• $choice\n  ${dateFormat.format(Date(timestamp))}"
            } catch (_: Exception) {
                null
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Riwayat Pilihan (${entries.length()})")
            .setMessage(lines.joinToString("\n\n"))
            .setNegativeButton("Hapus Riwayat") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("Hapus semua riwayat?")
                    .setMessage("Data riwayat yang tersimpan di HP ini akan dihapus.")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Hapus") { _, _ ->
                        historyPrefs.edit().remove(historyKey).apply()
                        showMoodHistory()
                    }
                    .show()
            }
            .setPositiveButton("Tutup", null)
            .show()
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

    private fun prepareBackgroundMusic() {
        val trackUrl =
            "https://free-music.casper.tw/audio/bgm-000819.e68d982c.mp3?download=1"

        try {
            musicPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setVolume(1.0f, 1.0f)
                setDataSource(trackUrl)
                setOnPreparedListener { player ->
                    musicPrepared = true
                    player.isLooping = true
                    if (activityVisible) player.start()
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

    override fun onStart() {
        super.onStart()
        activityVisible = true
        if (musicPrepared) musicPlayer?.start()
    }

    override fun onStop() {
        activityVisible = false
        if (musicPrepared) {
            musicPlayer?.let { player ->
                if (player.isPlaying) player.pause()
            }
        }
        super.onStop()
    }

    override fun onDestroy() {
        musicPlayer?.release()
        musicPlayer = null
        musicPrepared = false
        super.onDestroy()
    }
}
