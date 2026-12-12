package com.example.scanner

import android.content.Context
import com.example.data.PowerProfile

data class ModelLookupEntry(
    val brand: String,
    val prefix: String,
    val name: String,
    val watts: Double,
    val iconKey: String,
    val isInverter: Boolean = false,
    val profileType: String = "STEADY_FULL",
    val defaultHours: Double = 4.0,
    val prefersMinutes: Boolean = false
)

object ModelNumberLookup {
    @Volatile
    private var cachedEntries: List<ModelLookupEntry>? = null

    fun loadEntries(context: Context): List<ModelLookupEntry> {
        cachedEntries?.let { return it }
        val loaded = runCatching {
            context.assets.open("ph_model_wattage_lookup.json").bufferedReader().use { it.readText() }
        }.mapCatching { text ->
            parseJson(text)
        }.getOrElse { defaultFallbackEntries }
        cachedEntries = if (loaded.isNotEmpty()) loaded else defaultFallbackEntries
        return cachedEntries!!
    }

    /**
     * Pure-Kotlin parser for the flat array of objects in `ph_model_wattage_lookup.json`.
     * Works identically on Android devices and pure JVM unit tests without extra serialization plugins.
     */
    fun parseJson(rawJson: String): List<ModelLookupEntry> {
        val objectRegex = Regex("""\{[^{}]*\}""")
        val results = mutableListOf<ModelLookupEntry>()
        objectRegex.findAll(rawJson).forEach { match ->
            val block = match.value
            val brand = extractString(block, "brand") ?: return@forEach
            val prefix = extractString(block, "prefix") ?: return@forEach
            val name = extractString(block, "name") ?: return@forEach
            val watts = extractNumber(block, "watts") ?: return@forEach
            val iconKey = extractString(block, "iconKey") ?: "plug"
            val isInverter = extractBoolean(block, "isInverter") ?: false
            val profileType = extractString(block, "profileType") ?: "STEADY_FULL"
            val defaultHours = extractNumber(block, "defaultHours") ?: 4.0
            val prefersMinutes = extractBoolean(block, "prefersMinutes") ?: false
            results.add(
                ModelLookupEntry(
                    brand = brand,
                    prefix = prefix,
                    name = name,
                    watts = watts,
                    iconKey = iconKey,
                    isInverter = isInverter,
                    profileType = profileType,
                    defaultHours = defaultHours,
                    prefersMinutes = prefersMinutes
                )
            )
        }
        return results
    }

    private fun extractString(block: String, key: String): String? {
        val regex = Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
        return regex.find(block)?.groupValues?.get(1)?.replace("\\\"", "\"")
    }

    private fun extractNumber(block: String, key: String): Double? {
        val regex = Regex(""""$key"\s*:\s*(-?\d+(?:\.\d+)?)""")
        return regex.find(block)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractBoolean(block: String, key: String): Boolean? {
        val regex = Regex(""""$key"\s*:\s*(true|false)""")
        return regex.find(block)?.groupValues?.get(1)?.toBooleanStrictOrNull()
    }

    /**
     * Scans OCR text for a matching Philippine appliance brand + model prefix (or distinctive
     * model prefix alone) and returns a [ScanConfirmationCandidate] tagged as [ScanSourceType.MODEL_LOOKUP].
     */
    fun lookupInText(
        ocrText: String,
        entries: List<ModelLookupEntry> = cachedEntries ?: defaultFallbackEntries
    ): ScanConfirmationCandidate? {
        if (ocrText.isBlank()) return null
        val normalized = ocrText.uppercase()
        val compact = normalized.replace(Regex("""[\s_]+"""), "")

        // First pass: brand + model prefix both present (highest confidence)
        entries.firstOrNull { entry ->
            val brandHit = normalized.contains(entry.brand.uppercase())
            val prefixHit = matchesPrefix(normalized, compact, entry.prefix)
            brandHit && prefixHit
        }?.let { return it.toCandidate("${it.brand} ${it.prefix}*") }

        // Second pass: distinctive prefix (length >= 4 without hyphens) even if brand logo was stylized
        entries.firstOrNull { entry ->
            val cleanPrefix = entry.prefix.replace("-", "")
            cleanPrefix.length >= 4 && matchesPrefix(normalized, compact, entry.prefix)
        }?.let { return it.toCandidate("${it.brand} ${it.prefix}*") }

        return null
    }

    private fun matchesPrefix(normalized: String, compact: String, prefix: String): Boolean {
        val upperPrefix = prefix.uppercase()
        val compactPrefix = upperPrefix.replace("-", "")
        val wordBoundary = Regex("""(?:^|[^A-Z0-9])${Regex.escape(upperPrefix)}[A-Z0-9]{1,8}""")
        return wordBoundary.containsMatchIn(normalized) ||
            (compactPrefix.length >= 4 && compact.contains(compactPrefix))
    }

    private fun ModelLookupEntry.toCandidate(rawMatch: String): ScanConfirmationCandidate {
        return ScanConfirmationCandidate(
            suggestedName = name,
            watts = watts,
            sourceType = ScanSourceType.MODEL_LOOKUP,
            rawMatch = rawMatch,
            iconKey = iconKey,
            supportsInverter = true,
            isInverterDefault = isInverter,
            suggestedProfile = mapProfile(profileType),
            defaultHoursPerDay = defaultHours,
            prefersMinutesInput = prefersMinutes
        )
    }

    private fun mapProfile(profileType: String): PowerProfile = when (profileType) {
        "INVERTER_AC" -> PowerProfile.InverterAircon()
        "THERMOSTAT_72" -> PowerProfile.ThermostatCycling(0.72)
        "THERMOSTAT_65" -> PowerProfile.ThermostatCycling(0.65)
        "TWO_STAGE_THERMAL" -> PowerProfile.TwoStageThermal()
        "DIRECT_REF" -> PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.85, cyclesPerWeek = 7.0)
        "DIRECT_WASH" -> PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.45, cyclesPerWeek = 3.0)
        "STEADY_FAN" -> PowerProfile.Steady(0.85)
        "STEADY_DC_FAN" -> PowerProfile.Steady(0.65)
        "STEADY_TV" -> PowerProfile.Steady(0.85)
        else -> PowerProfile.Steady(1.0)
    }

    internal val defaultFallbackEntries: List<ModelLookupEntry> = listOf(
        ModelLookupEntry("Asahi", "PF-", "Asahi Stand / Desk Fan", 60.0, "fan", false, "STEADY_FAN", 10.0),
        ModelLookupEntry("Hanabishi", "HHRC-", "Hanabishi Rice Cooker", 700.0, "utensils", false, "TWO_STAGE_THERMAL", 1.0),
        ModelLookupEntry("Midea", "MSAB", "Midea Split Inverter AC (1.0HP)", 820.0, "wind", true, "INVERTER_AC", 8.0),
        ModelLookupEntry("Panasonic", "CS-XU", "Panasonic Split Inverter AC (1.0–1.5HP)", 850.0, "wind", true, "INVERTER_AC", 8.0),
        ModelLookupEntry("Panasonic", "DH-3", "Panasonic Shower Water Heater", 3500.0, "droplets", false, "STEADY_FULL", 0.25, true),
        ModelLookupEntry("Carrier", "FP-53GCV", "Carrier Aura / XPower Inverter AC", 880.0, "wind", true, "INVERTER_AC", 8.0),
        ModelLookupEntry("Condura", "WCONZ", "Condura Window Inverter AC", 870.0, "wind", true, "INVERTER_AC", 8.0),
        ModelLookupEntry("LG", "GN-B", "LG Smart Inverter Refrigerator", 110.0, "snowflake", true, "DIRECT_REF", 24.0)
    )
}
