package com.chessvision.app

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc

data class BoardBounds(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

object BoardDetector {

    fun detect(bitmap: Bitmap): BoardBounds? {

        val src = Mat()
        val gray = Mat()
        val blurred = Mat()
        val edges = Mat()
        val hierarchy = Mat()

        try {
            // Convert screenshot into OpenCV Mat
            Utils.bitmapToMat(bitmap, src)

            // Convert to grayscale
            Imgproc.cvtColor(
                src,
                gray,
                Imgproc.COLOR_RGBA2GRAY
            )

            // Reduce noise
            Imgproc.GaussianBlur(
                gray,
                blurred,
                Size(5.0, 5.0),
                0.0
            )

            // Detect edges
            Imgproc.Canny(
                blurred,
                edges,
                50.0,
                150.0
            )

            // Find contours
            val contours = ArrayList<MatOfPoint>()

            Imgproc.findContours(
                edges,
                contours,
                hierarchy,
                Imgproc.RETR_LIST,
                Imgproc.CHAIN_APPROX_SIMPLE
            )

            var bestBoard: BoardBounds? = null
            var largestArea = 0.0

            for (contour in contours) {

                val curve = MatOfPoint2f(*contour.toArray())
                val approx = MatOfPoint2f()

                val perimeter = Imgproc.arcLength(
                    curve,
                    true
                )

                Imgproc.approxPolyDP(
                    curve,
                    approx,
                    0.02 * perimeter,
                    true
                )

                if (approx.total() == 4L) {

                    val points = MatOfPoint(*approx.toArray())

                    if (Imgproc.isContourConvex(points)) {

                        val rect = Imgproc.boundingRect(points)
                        val area = rect.width.toDouble() * rect.height

                        val ratio = rect.width.toDouble() /
                                rect.height.toDouble()

                        val screenArea =
                            bitmap.width.toDouble() * bitmap.height

                        val validSize =
                            area > screenArea * 0.05 &&
                            area < screenArea * 0.85

                        val squareShape =
                            ratio in 0.75..1.25

                        if (validSize &&
                            squareShape &&
                            area > largestArea
                        ) {
                            largestArea = area

                            bestBoard = BoardBounds(
                                rect.x,
                                rect.y,
                                rect.width,
                                rect.height
                            )
                        }
                    }

                    points.release()
                }

                curve.release()
                approx.release()
                contour.release()
            }

            return bestBoard

        } catch (e: Exception) {
            return null

        } finally {
            src.release()
            gray.release()
            blurred.release()
            edges.release()
            hierarchy.release()
        }
    }
}
