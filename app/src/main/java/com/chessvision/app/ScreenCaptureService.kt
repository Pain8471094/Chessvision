 package com.chessvision.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager

import org.opencv.android.OpenCVLoader

class ScreenCaptureService : Service() {

    companion object {
        const val ACTION_START =
            "com.chessvision.app.action.START_CAPTURE"

        const val ACTION_STOP =
            "com.chessvision.app.action.STOP_CAPTURE"

        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private const val CHANNEL_ID = "chessvision_capture"
        private const val NOTIFICATION_ID = 2401
        private const val TAG = "ChessVision"
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null

    private var projectionCallback: MediaProjection.Callback? = null

    private var frameCount = 0L
    private var lastDetectionTime = 0L

    private var openCvReady = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_STOP -> {
                stopCapture()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {

                if (projection != null) {
                    return START_NOT_STICKY
                }

                try {
                    startAsForeground()

                    val resultCode =
                        intent.getIntExtra(EXTRA_RESULT_CODE, 0)

                    val resultData = getResultData(intent)

                    if (resultCode != -1 || resultData == null) {
                        stopCapture()
                        stopSelf()
                        return START_NOT_STICKY
                    }

                    startCapture(resultCode, resultData)

                } catch (e: Exception) {

                    Log.e(TAG, "Capture startup failed", e)

                    stopCapture()
                    stopSelf()
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun startAsForeground() {

        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= 29) {

            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )

        } else {

            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }
    }

    private fun getResultData(intent: Intent): Intent? {

        return if (Build.VERSION.SDK_INT >= 33) {

            intent.getParcelableExtra(
                EXTRA_RESULT_DATA,
                Intent::class.java
            )

        } else {

            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
    }

    private fun startCapture(
        resultCode: Int,
        resultData: Intent
    ) {

        val manager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                    as MediaProjectionManager

        projection = manager.getMediaProjection(
            resultCode,
            resultData
        )

        val metrics = DisplayMetrics()

        @Suppress("DEPRECATION")
        (
            getSystemService(Context.WINDOW_SERVICE)
                    as WindowManager
        ).defaultDisplay.getRealMetrics(metrics)

        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi

        workerThread =
            HandlerThread("ChessVisionCapture").also {
                it.start()
            }

        workerHandler = Handler(workerThread!!.looper)

        imageReader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            2
        )

        imageReader!!.setOnImageAvailableListener(
            { reader ->

                var image: Image? = null

                try {

                    image = reader.acquireLatestImage()

                    if (image != null) {

                        frameCount++

                        processFrame(image)
                    }

                } catch (e: Exception) {

                    Log.e(TAG, "Frame acquisition failed", e)

                } finally {

                    image?.close()
                }

            },
            workerHandler
        )

        projectionCallback =
            object : MediaProjection.Callback() {

                override fun onStop() {

                    Log.d(TAG, "MediaProjection stopped")

                    stopCapture()
                    stopSelf()
                }
            }

        projection!!.registerCallback(
            projectionCallback!!,
            workerHandler
        )

        virtualDisplay = projection!!.createVirtualDisplay(
            "ChessVisionScreen",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            workerHandler
        )

        if (virtualDisplay == null) {

            Log.e(TAG, "VirtualDisplay creation failed")

            stopCapture()
            stopSelf()

        } else {

            Log.d(TAG, "Screen capture started successfully")
        }
    }

    // ==========================================
    // OPENCV INITIALIZATION AND FRAME PROCESSING
    // ==========================================

    private fun processFrame(image: Image) {

        try {

            // Initialize OpenCV once

            if (!openCvReady) {

                openCvReady = OpenCVLoader.initLocal()

                if (!openCvReady) {

                    Log.e(TAG, "OpenCV initialization failed")
                    return
                }

                Log.d(TAG, "OpenCV initialized successfully")
            }

            // Process at most twice per second

            val currentTime = System.currentTimeMillis()

            if (currentTime - lastDetectionTime < 500) {
                return
            }

            lastDetectionTime = currentTime

            // Get image plane

            val plane = image.planes[
