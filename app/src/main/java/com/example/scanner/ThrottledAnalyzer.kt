package com.example.scanner

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

/**
 * Throttles CameraX ImageAnalysis frames to 1 frame every [intervalMs] (default 500ms)
 * to keep thermal and battery overhead minimal on budget Android devices.
 */
class ThrottledAnalyzer(
    private val intervalMs: Long = 500L,
    private val onAnalyze: (ImageProxy) -> Unit
) : ImageAnalysis.Analyzer {

    private var lastProcessedTimestamp = 0L

    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastProcessedTimestamp >= intervalMs) {
            lastProcessedTimestamp = now
            onAnalyze(imageProxy)
        } else {
            imageProxy.close()
        }
    }
}
