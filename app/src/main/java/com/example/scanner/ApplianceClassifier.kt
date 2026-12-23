package com.example.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.example.data.ApplianceIcon
import com.example.data.PowerProfile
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
    val iconKey: String = ApplianceIcon.PLUG.key
)

data class VisualClassificationHit(
    val matchedLabel: String,
    val confidence: Float,
    val entry: ApplianceWattageEntry
)

/**
 * Pure-Kotlin front-panel text cue detector that complements visual classification by reading
 * markings printed on appliances (e.g., "COOK / WARM", "INDUCTION", "AIR FRYER", "SHOWER HEATER",
 * "VIDEOKE", "HEPA PURIFIER", "HOT / COLD", etc.) across all 24 Philippine household appliances.
 */
object FrontPanelApplianceMatcher {
    private data class CueRule(
        val keywords: List<String>,
        val name: String,
        val watts: Double,
        val iconKey: String,
        val isInverter: Boolean,
        val profile: PowerProfile,
        val defaultHours: Double,
        val prefersMinutes: Boolean = false
    )

    private val rules: List<CueRule> = listOf(
        CueRule(
            keywords = listOf("rice cooker", "cook / warm", "keep warm", "fuzzy logic", "jasmin", "congee"),
            name = "Rice Cooker",
            watts = 700.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.TwoStageThermal(),
            defaultHours = 1.0
        ),
        CueRule(
            keywords = listOf("shower heater", "water heater", "multipoint", "single point", "elcb", "eels", "instant heater"),
            name = "Instant Shower Water Heater",
            watts = 3500.0,
            iconKey = ApplianceIcon.DROPLETS.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 0.25,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("induction", "hot pot", "stir fry", "p-level"),
            name = "Induction Cooker",
            watts = 1800.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.ThermostatCycling(0.70),
            defaultHours = 1.0,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("air fryer", "airfryer", "rapid air", "fries", "crispy"),
            name = "Air Fryer",
            watts = 1400.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.ThermostatCycling(0.65),
            defaultHours = 0.5,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("microwave", "defrost", "reheat", "popcorn", "express cook"),
            name = "Microwave Oven",
            watts = 1100.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 0.25,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("range hood", "chimney hood", "exhaust hood", "cooker hood"),
            name = "Range Hood",
            watts = 150.0,
            iconKey = ApplianceIcon.FAN.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 1.0,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("gas range", "cooking range", "broil", "bake", "rotisserie", "la germania", "elba", "tecnogas"),
            name = "Gas Range with Electric Oven",
            watts = 1800.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.ThermostatCycling(0.65),
            defaultHours = 0.5,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("water dispenser", "hot & cold", "hot and cold", "child lock", "heating cooling"),
            name = "Hot & Cold Water Dispenser",
            watts = 550.0,
            iconKey = ApplianceIcon.DROPLETS.key,
            isInverter = false,
            profile = PowerProfile.ThermostatCycling(0.25),
            defaultHours = 24.0
        ),
        CueRule(
            keywords = listOf("electric kettle", "cordless kettle", "boil dry", "max 1.7l", "max 1.5l"),
            name = "Electric Kettle",
            watts = 1500.0,
            iconKey = ApplianceIcon.DROPLETS.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 0.25,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("blender", "ice crush", "pulse", "smoothie", "osterizer"),
            name = "Blender",
            watts = 450.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 0.15,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("toaster", "bagel", "oven toaster", "toast"),
            name = "Toaster / Oven Toaster",
            watts = 850.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.Steady(0.85),
            defaultHours = 0.25,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("coffee maker", "espresso", "brew", "cappuccino", "nespresso", "dolce gusto"),
            name = "Coffee Maker",
            watts = 900.0,
            iconKey = ApplianceIcon.UTENSILS.key,
            isInverter = false,
            profile = PowerProfile.Steady(0.85),
            defaultHours = 0.25,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("videoke", "karaoke", "platinum", "megapro", "magic sing", "mic vol", "echo"),
            name = "Videoke System",
            watts = 250.0,
            iconKey = ApplianceIcon.TV.key,
            isInverter = false,
            profile = PowerProfile.Steady(0.70),
            defaultHours = 2.0
        ),
        CueRule(
            keywords = listOf("air purifier", "hepa", "pm2.5", "ionizer", "filter reset", "levoit", "blueair"),
            name = "Air Purifier",
            watts = 45.0,
            iconKey = ApplianceIcon.WIND.key,
            isInverter = true,
            profile = PowerProfile.Steady(0.75),
            defaultHours = 12.0
        ),
        CueRule(
            keywords = listOf("clothes dryer", "tumble dry", "heat pump dryer", "delicates dry"),
            name = "Clothes Dryer",
            watts = 2200.0,
            iconKey = ApplianceIcon.SHIRT.key,
            isInverter = false,
            profile = PowerProfile.ThermostatCycling(0.75),
            defaultHours = 1.0
        ),
        CueRule(
            keywords = listOf("washing machine", "spin", "rinse", "soak", "tub clean", "fuzzy", "water level"),
            name = "Automatic Washing Machine",
            watts = 500.0,
            iconKey = ApplianceIcon.DROPLETS.key,
            isInverter = true,
            profile = PowerProfile.DirectEnergyPerCycle(0.45, 3.0),
            defaultHours = 1.0
        ),
        CueRule(
            keywords = listOf("hair dryer", "ionic", "cool shot", "diffuser"),
            name = "Hair Dryer",
            watts = 1600.0,
            iconKey = ApplianceIcon.WIND.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 0.25,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("vacuum", "cyclone", "dyson", "deerma", "suction", "wet & dry"),
            name = "Vacuum Cleaner",
            watts = 1200.0,
            iconKey = ApplianceIcon.PLUG.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 0.5,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("flat iron", "steam iron", "linen", "cotton", "silk", "anti-calc"),
            name = "Flat Iron (Plantsa)",
            watts = 1000.0,
            iconKey = ApplianceIcon.SHIRT.key,
            isInverter = false,
            profile = PowerProfile.ThermostatCycling(0.65),
            defaultHours = 0.5,
            prefersMinutes = true
        ),
        CueRule(
            keywords = listOf("wi-fi", "wifi", "pldt", "converge", "globe at home", "tp-link", "asus router", "5ghz", "wps", "pon", "los"),
            name = "Wi-Fi Router",
            watts = 12.0,
            iconKey = ApplianceIcon.PLUG.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 24.0
        ),
        CueRule(
            keywords = listOf("led bulb", "daylight", "warm white", "e27", "lumens", "firefly", "omni", "philips led"),
            name = "LED Light Bulb",
            watts = 9.0,
            iconKey = ApplianceIcon.LIGHTBULB.key,
            isInverter = false,
            profile = PowerProfile.Steady(1.0),
            defaultHours = 6.0
        ),
        CueRule(
            keywords = listOf("dual inverter", "cool", "dry", "swing", "eco mode", "carrier", "daikin", "kolin", "koppel", "tcl ac"),
            name = "Aircon (1.0HP Inverter)",
            watts = 800.0,
            iconKey = ApplianceIcon.WIND.key,
            isInverter = true,
            profile = PowerProfile.InverterAircon(),
            defaultHours = 8.0
        ),
        CueRule(
            keywords = listOf("no frost", "freezer", "fridge", "inverter linear", "condura", "fujidenzo"),
            name = "Refrigerator (Inverter)",
            watts = 120.0,
            iconKey = ApplianceIcon.SNOWFLAKE.key,
            isInverter = true,
            profile = PowerProfile.DirectEnergyPerCycle(0.85, 7.0),
            defaultHours = 24.0
        ),
        CueRule(
            keywords = listOf("smart tv", "google tv", "android tv", "webos", "4k uhd", "oled", "qled", "hisense", "devant"),
            name = "Smart TV (43\")",
            watts = 85.0,
            iconKey = ApplianceIcon.TV.key,
            isInverter = false,
            profile = PowerProfile.Steady(0.85),
            defaultHours = 4.0
        ),
        CueRule(
            keywords = listOf("asahi", "camel", "standard fan", "dowell", "union fan", "oscillate", "speed 1 2 3"),
            name = "Stand / Desk Fan",
            watts = 65.0,
            iconKey = ApplianceIcon.FAN.key,
            isInverter = false,
            profile = PowerProfile.Steady(0.85),
            defaultHours = 8.0
        )
    )

    fun matchText(ocrText: String): ScanConfirmationCandidate? {
        if (ocrText.isBlank()) return null
        val lower = ocrText.lowercase()
        for (rule in rules) {
            val matched = rule.keywords.firstOrNull { lower.contains(it) }
            if (matched != null) {
                return ScanConfirmationCandidate(
                    suggestedName = rule.name,
                    watts = rule.watts,
                    sourceType = ScanSourceType.VISUAL_ESTIMATE,
                    rawMatch = "Panel cue \"$matched\"",
                    iconKey = rule.iconKey,
                    supportsInverter = true,
                    isInverterDefault = rule.isInverter,
                    suggestedProfile = rule.profile,
                    defaultHoursPerDay = rule.defaultHours,
                    prefersMinutesInput = rule.prefersMinutes
                )
            }
        }
        return null
    }
}

class ApplianceClassifier(context: Context) {

    private val lookupMap: Map<String, ApplianceWattageEntry> = loadLookupMap(context)
    private val classifier: ImageClassifier? = initClassifier(context)

    val isReady: Boolean
        get() = classifier != null

    fun classify(imageProxy: ImageProxy): VisualClassificationHit? {
        if (classifier == null) return null
        return runCatching {
            val rawBitmap = imageProxy.toBitmap()
            val rotated = rotateBitmap(rawBitmap, imageProxy.imageInfo.rotationDegrees)
            if (rotated !== rawBitmap) rawBitmap.recycle()
            val hit = classifyBitmap(rotated)
            rotated.recycle()
            hit
        }.getOrNull()
    }

    fun classifyBitmap(sourceBitmap: Bitmap): VisualClassificationHit? {
        val activeClassifier = classifier ?: return null
        return runCatching {
            val cropped = centerCropSquare(sourceBitmap)
            val mpImage = BitmapImageBuilder(cropped).build()
            val result = activeClassifier.classify(mpImage)
            if (cropped !== sourceBitmap) cropped.recycle()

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
            label.contains(key) || (label.length >= 4 && key.contains(label))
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
                .setMaxResults(10)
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
        // Tuned lower (0.20) with maxResults=10 for real-world PH indoor lighting and angles
        private const val SCORE_THRESHOLD = 0.20f
    }
}
