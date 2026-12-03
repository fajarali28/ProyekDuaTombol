package com.fajarali.proyekduatombol

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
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
            text = "Pilih tombol yang sesuai dengan\nsuasana hatimu."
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
        }

        fun makeChoice(label: String, color: Int, message: String): TextView =
            TextView(this).apply {
                text = label
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(12), dp(10), dp(12))
                background = roundedBackground(color, dp(19).toFloat())
                elevation = dp(8).toFloat()
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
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

        setContentView(root)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
