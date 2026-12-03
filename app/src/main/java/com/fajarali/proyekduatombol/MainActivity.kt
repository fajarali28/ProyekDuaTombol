package com.fajarali.proyekduatombol

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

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
            text = "Pilih Mood Bebep\nHari Ini"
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
            // Allow the pulsing buttons and their shadows to extend beyond their layout bounds.
            clipChildren = false
            clipToPadding = false
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        fun makeChoice(label: String, color: Int, message: String): TextView =
            TextView(this).apply {
                text = label
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(12), dp(10), dp(12))
                background = roundedBackground(color, dp(26).toFloat())
                elevation = dp(8).toFloat()
                tag = ButtonScaleState()
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
                var pressAnimator: ValueAnimator? = null
                setOnTouchListener { touchedView, event ->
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
            }

        val left = makeChoice(
            "TIDAK SAYANG\nMAS",
            Color.rgb(215, 125, 151),
            "Kamu memilih: TIDAK SAYANG MAS"
        )
        val right = makeChoice(
            "SAYANG MAS",
            Color.rgb(169, 139, 201),
            "Kamu memilih: SAYANG MAS"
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
                // Each button keeps its own pulse and press scale independently.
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
                // Raise the music level so it is clearly audible as soon as playback starts.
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
            // Music is optional; the screen remains usable if the network is unavailable.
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

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
