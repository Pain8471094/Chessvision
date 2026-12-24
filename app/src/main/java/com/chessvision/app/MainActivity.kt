package com.chessvision.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.graphics.Typeface
import android.graphics.Color
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val captureRequest = 4102
    private lateinit var status: TextView
    private lateinit var fenInput: EditText
    private var receiverRegistered = false

    private val captureReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ScreenCaptureService.ACTION_FRAME -> {
                    val width = intent.getIntExtra("width", 0)
                    val height = intent.getIntExtra("height", 0)
                    val frames = intent.getLongExtra("frames", 0L)
                    status.text = "Live capture running • ${width}×${height} • frames: $frames\nBoard/piece recognition is the next module."
                }
                ScreenCaptureService.ACTION_STOPPED -> {
                    status.text = "Screen capture stopped."
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (18 * resources.displayMetrics.density).toInt()
        fun label(text: String, size: Float = 16f): TextView =
            TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(Color.rgb(25, 38, 33))
                setPadding(0, pad / 2, 0, pad / 2)
            }
        fun button(text: String, action: () -> Unit) =
            Button(this).apply { this.text = text; setOnClickListener { action() } }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.rgb(245, 247, 246))
        }

        content.addView(label("♟ ChessVision 2.0", 28f).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("Live screen capture foundation", 16f))
        content.addView(label("Use engine assistance only for analysis, practice, puzzles, or games where it is explicitly permitted."))

        content.addView(button("Start live screen capture") { requestCapture() })
        content.addView(button("Stop screen capture") {
            startService(Intent(this, ScreenCaptureService::class.java).setAction(ScreenCaptureService.ACTION_STOP))
        })

        status = label("Screen capture: not started")
        content.addView(status)

        content.addView(label("Manual position analysis", 20f).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("Paste a FEN position. Full chess-position validation and Stockfish analysis will be added in later stages."))
        fenInput = EditText(this).apply {
            hint = "Paste FEN here"
            minLines = 2
            gravity = Gravity.TOP
            setText("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        }
        content.addView(fenInput)
        content.addView(button("Check FEN structure") { validateFen() })

        content.addView(label("Current build status", 20f).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("Implemented in this update: user-approved MediaProjection capture, foreground service, frame acquisition and live frame counters. Not implemented yet: automatic board localization, piece classification, FEN generation from pixels, Stockfish, and overlay arrows."))

        setContentView(ScrollView(this).apply { addView(content) })
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(ScreenCaptureService.ACTION_FRAME)
            addAction(ScreenCaptureService.ACTION_STOPPED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(captureReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(captureReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onStop() {
        if (receiverRegistered) {
            unregisterReceiver(captureReceiver)
            receiverRegistered = false
        }
        super.onStop()
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequest) {
            if (resultCode == RESULT_OK && data != null) {
                val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_START
                    putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent)
                else startService(serviceIntent)
                status.text = "Starting approved screen capture…"
            } else {
                status.text = "Screen capture permission declined."
            }
        }
    }

    private fun validateFen() {
        val fields = fenInput.text.toString().trim().split(Regex("\\s+"))
        val ranks = fields.firstOrNull()?.split("/") ?: emptyList()
        val valid = fields.size >= 4 &&
            ranks.size == 8 &&
            ranks.all { rank -> rank.isNotEmpty() && rank.all { it in "12345678pnbrqkPNBRQK" } } &&
            fields[1] in listOf("w", "b")
        status.text = if (valid) {
            "FEN structure looks plausible. Legal-position validation and engine analysis are not connected yet."
        } else {
            "Invalid FEN structure. Check the 8 ranks and side-to-move field."
        }
    }
}
