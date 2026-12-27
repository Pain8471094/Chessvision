package com.chessvision.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.graphics.Color
import android.graphics.Typeface

class MainActivity : Activity() {
    private val captureRequest = 4102
    private lateinit var status: TextView
    private lateinit var fenInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (18 * resources.displayMetrics.density).toInt()
        fun label(text: String, size: Float = 16f) = TextView(this).apply {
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

        content.addView(label("♟ ChessVision", 28f).apply {
            typeface = Typeface.DEFAULT_BOLD
        })
        content.addView(label("Chess study assistant — use only where engine help is permitted."))
        content.addView(button("Start screen capture") { requestCapture() })
        content.addView(button("Stop screen capture") {
            startService(Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_STOP
            })
            status.text = "Screen capture: stop requested."
        })
        status = label("Screen capture: not started")
        content.addView(status)

        content.addView(label("Manual position analysis", 20f).apply {
            typeface = Typeface.DEFAULT_BOLD
        })
        content.addView(label("Paste a FEN position. Stockfish is not connected yet."))
        fenInput = EditText(this).apply {
            hint = "Paste FEN here"
            minLines = 2
            gravity = Gravity.TOP
            setText("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        }
        content.addView(fenInput)
        content.addView(button("Validate FEN") { validateFen() })

        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        status.text = "Screen capture: waiting for Android permission..."
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Deprecated API retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != captureRequest) return

        if (resultCode == RESULT_OK && data != null) {
            status.text = "Screen capture: permission approved. Starting capture service..."
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                status.text = "Screen capture: start request sent. Check the ongoing ChessVision notification."
            } catch (e: Exception) {
                status.text = "Could not start capture service: ${e.javaClass.simpleName}: ${e.message}"
            }
        } else {
            status.text = "Screen capture: permission declined."
        }
    }

    private fun validateFen() {
        val fields = fenInput.text.toString().trim().split(Regex("\\s+"))
        val valid = fields.size >= 4 &&
            fields[0].split("/").size == 8 &&
            fields[1] in listOf("w", "b")
        status.text = if (valid) {
            "FEN structure looks valid. Stockfish is not connected yet."
        } else {
            "Invalid FEN structure. Check the 8 ranks and side-to-move field."
        }
    }
}
