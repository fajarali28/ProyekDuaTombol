package com.fajarali.proyekduatombol

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private data class ButtonScaleState(var pulseScale: Float = 1f, var pressScale: Float = 1f)

    private var musicPlayer: MediaPlayer? = null
    private var musicPrepared = false
    private var activityVisible = false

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
            strokeWidth = dp(2).toFloat()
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
            canvas.drawCircle(18f, 23f, 1.1f, paint)
            canvas.drawCircle(30f, 23f, 1.1f, paint)
            val smile = Path().apply {
                moveTo(20f, 27f)
                cubicTo(22f, 30f, 26f, 30f, 28f, 27f)
            }
            canvas.drawPath(smile, paint)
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
            setPadding(dp(20), dp(48), dp(20), dp(28))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(250, 239, 235),
                    Color.rgb(249, 246, 239),
                    Color.rgb(247, 229, 231)
                )
            )
        }

        val heading = TextView(this).apply {
            text = "Pilih Mood Bebep\\nHari Ini"
            textSize = 30f
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setTextColor(Color.rgb(55, 43, 48))
            gravity = Gravity.CENTER
            setLineSpacing(dp(1).toFloat(), 1f)
        }
        root.addView(heading, LinearLayout.LayoutParams(-1, -2))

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
                background = roundedBackground(color, dp(26).toFloat())
                elevation = dp(8).toFloat()
                tag = ButtonScaleState()
                isClickable = true
                isFocusable = true
                contentDescription = label.replace("\\n", " ")
            }

            val iconView = MoodIconView(iconKind, iconColor)
            button.addView(iconView, LinearLayout.LayoutParams(dp(42), dp(42)))

            val labelView = TextView(this).apply {
                text = label
                textSize = if (label.contains("\\n")) 14.5f else 16f
                // Rounded Android system typeface fallback with extra-bold emphasis.
                // This keeps the UI self-contained on devices without a bundled Nunito font.
                typeface = Typeface.create("sans-serif-rounded", Typeface.BOLD)
                paint.isFakeBoldText = true
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                includeFontPadding = false
                setLineSpacing(dp(1).toFloat(), 1f)
                letterSpacing = 0.015f
            }
            button.addView(labelView, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(5)
            })

            var pressAnimator: ValueAnimator? = null
            button.setOnTouchListener { touchedView, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pressAnimator?.cancel()
                        pressAnimator = ValueAnimator.ofFloat(1f, 1.10f).apply {
                            duration = 120L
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
                        pressAnimator = ValueAnimator.ofFloat(1.10f, 1f).apply {
                            duration = 140L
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
                }
                false
            }
            return button
        }

        val left = makeChoice(
            "TIDAK SAYANG\\nMAS",
            Color.rgb(215, 125, 151),
            IconKind.CLOUD,
            Color.rgb(255, 224, 235)
        )
        val right = makeChoice(
            "SAYANG MAS",
            Color.rgb(169, 139, 201),
            IconKind.HEART,
            Color.rgb(245, 232, 255)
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

        setContentView(root)
        prepareBackgroundMusic()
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
                state.pulseScale = 1f + (0.055f * progress)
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
                setVolume(0.75f, 0.75f)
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
