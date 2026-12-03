package com.fajarali.proyekduatombol

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(245, 247, 250))
        }

        val heading = TextView(this).apply {
            text = "Proyek Dua Tombol"
            textSize = 26f
            setTextColor(Color.rgb(25, 35, 50))
            gravity = Gravity.CENTER
        }
        root.addView(heading, LinearLayout.LayoutParams(-1, -2))

        val subtitle = TextView(this).apply {
            text = "Pilih salah satu tombol untuk memulai"
            textSize = 15f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 36)
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, -2))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        fun makeButton(label: String, color: Int): Button =
            Button(this).apply {
                text = label
                textSize = 17f
                setTextColor(Color.WHITE)
                setBackgroundTintList(android.content.res.ColorStateList.valueOf(color))
                setOnClickListener {
                    Toast.makeText(this@MainActivity, "Tombol $label ditekan", Toast.LENGTH_SHORT).show()
                }
            }

        val left = makeButton("← KIRI", Color.rgb(37, 99, 235))
        val right = makeButton("KANAN →", Color.rgb(22, 163, 74))
        buttons.addView(left, LinearLayout.LayoutParams(0, 64, 1f).apply {
            marginStart = 6
            marginEnd = 6
        })
        buttons.addView(right, LinearLayout.LayoutParams(0, 64, 1f).apply {
            marginStart = 6
            marginEnd = 6
        })
        root.addView(buttons, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }
}
