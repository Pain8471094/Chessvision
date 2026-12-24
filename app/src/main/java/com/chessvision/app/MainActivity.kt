package com.chessvision.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.view.Gravity
import android.graphics.Typeface
import android.graphics.Color

class MainActivity : Activity() {
    private val captureRequest = 4102
    private lateinit var status: TextView
    private lateinit var fenInput: EditText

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

        content.addView(label("♟ ChessVision", 28f).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("Universal chess study assistant", 15f))
        content.addView(label("Use in analysis, practice, puzzles, or games where engine assistance is explicitly allowed."))
        content.addView(button("Request screen-capture permission") { requestCapture() })
        status = label("Screen capture: not started")
        content.addView(status)
        content.addView(label("Manual position analysis", 20f).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("Paste a FEN position to prepare it for the analysis engine."))
        fenInput = EditText(this).apply {
            hint = "Paste FEN here"
            minLines = 2
            gravity = Gravity.TOP
            setText("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        }
        content.addView(fenInput)
        content.addView(button("Validate FEN") { validateFen() })
        content.addView(label("Build status", 20f).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("This starter build includes the Android screen-capture consent flow and FEN input. Automatic board recognition, Stockfish integration, and floating arrows are the next implementation stages; they are not falsely presented as finished."))
        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequest) {
            status.text = if (resultCode == RESULT_OK && data != null)
                "Screen capture: permission granted for this session. Capture service is not yet connected."
            else "Screen capture: permission declined."
        }
    }

    private fun validateFen() {
        val fen = fenInput.text.toString().trim()
        val fields = fen.split(Regex("\\s+"))
        val valid = fields.size >= 4 &&
            fields[0].split("/").size == 8 &&
            fields[1] in listOf("w", "b")
        status.text = if (valid) "FEN format looks structurally valid. Engine analysis is not yet connected."
                      else "That does not look like a valid FEN. Check the 8 board ranks and side-to-move field."
    }
}
