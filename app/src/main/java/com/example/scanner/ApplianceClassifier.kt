package com.example.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageclassifier.ImageClassifier
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlin.math.min

@JsonClass(generateAdapter = true)
data class ApplianceWattageEntry(
    val displayName: String,
    val defaultWatts: Double,
    val minWatts: Double,
    val maxWatts: Double,
    val supportsInverter: Boolean,
    val inverterMultiplier: Double,
    val iconKey: String = "ic_plug"
)

data class VisualClassificationHit(
    val matchedLabel: String,
    val confidence: Float,
    val entry: ApplianceWattageEntry
)

class ApplianceClassifier(context: Context) {

    private val lookupMap: Map<String, ApplianceWattageEntry> = loadLookupMap(context)
    private val classifier: ImageClassifier? = initClassifier(context)

    val isReady: Boolean
        get() = classifier != null

    fun classify(imageProxy: ImageProxy): VisualClassificationHit? {
        val activeClassifier = classifier ?: return null
        return runCatching {
            val rawBitmap = imageProxy.toBitmap()
            val rotated = rotateBitmap(rawBitmap, imageProxy.imageInfo.rotationDegrees)
            if (rotated !== rawBitmap) rawBitmap.recycle()
            val cropped = centerCropSquare(rotated)
            if (cropped !== rotated) rotated.recycle()

            val mpImage = BitmapImageBuilder(cropped).build()
            val result = activeClassifier.classify(mpImage)
            cropped.recycle()

            val categories = result.classificationResult()
                .classifications()
                .firstOrNull()
                ?.categories()
                .orEmpty()

            for (category in categories) {
                if (category.score() < SCORE_THRESHOLD) continue
                val label = (category.categoryName() ?: "").lowercase().trim()
                val matchedEntry = findLookupEntry(label)
                if (matchedEntry != null) {
                    return@runCatching VisualClassificationHit(
                        matchedLabel = label,
                        confidence = category.score(),
                        entry = matchedEntry
                    )
                }
            }
            null
        }.getOrNull()
    }

    fun close() {
        runCatching { classifier?.close() }
    }

    private fun findLookupEntry(label: String): ApplianceWattageEntry? {
        lookupMap[label]?.let { return it }
        return lookupMap.entries.firstOrNull { (key, _) ->
            label.contains(key) || key.contains(label)
        }?.value
    }

    private fun initClassifier(context: Context): ImageClassifier? {
        return runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET_PATH)
                .build()
            val options = ImageClassifier.ImageClassifierOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setMaxResults(5)
                .setScoreThreshold(SCORE_THRESHOLD)
                .build()
            ImageClassifier.createFromOptions(context, options)
        }.getOrNull()
    }

    private fun loadLookupMap(context: Context): Map<String, ApplianceWattageEntry> {
        return runCatching {
            val json = context.assets.open(LOOKUP_ASSET_PATH).bufferedReader().use { it.readText() }
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val mapType = Types.newParameterizedType(
                Map::class.java,
                String::class.java,
                ApplianceWattageEntry::class.java
            )
            val adapter = moshi.adapter<Map<String, ApplianceWattageEntry>>(mapType)
            adapter.fromJson(json).orEmpty()
        }.getOrDefault(emptyMap())
    }

    private fun rotateBitmap(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun centerCropSquare(bitmap: Bitmap): Bitmap {
        val side = min(bitmap.width, bitmap.height)
        val x = (bitmap.width - side) / 2
        val y = (bitmap.height - side) / 2
        return Bitmap.createBitmap(bitmap, x, y, side, side)
    }

    companion object {
        private const val MODEL_ASSET_PATH = "models/efficientnet_lite0.tflite"
        private const val LOOKUP_ASSET_PATH = "appliance_wattage_map.json"
        private const val SCORE_THRESHOLD = 0.45f
    }
}
