package com.example.scanner

import com.example.data.ApplianceIcon
import com.example.data.PowerProfile
import kotlin.math.abs
import kotlin.math.round

enum class ScanMode {
    SPEC_LABEL,
    APPLIANCE,
    MODEL_NUMBER
}

enum class ScanSourceType {
    RATING_PLATE,
    DOE_QR,
    VISUAL_ESTIMATE,
    MODEL_LOOKUP,
    GUIDED_ESTIMATE,
    QUICK_PICK
}

data class ParsedWattage(
    val watts: Double,
    val source: String, // "EXACT_W", "EXACT_KW", or "CALCULATED_VA"
    val rawMatch: String
)

data class DoeQrResult(
    val suggestedName: String?,
    val watts: Double?,
    val monthlyKwh: Double?,
    val rawPayload: String
)

data class ScanConfirmationCandidate(
    val suggestedName: String,
    val watts: Double,
    val sourceType: ScanSourceType,
    val rawMatch: String,
    val iconKey: String = ApplianceIcon.PLUG.key,
    val supportsInverter: Boolean = true,
    val isInverterDefault: Boolean = false,
    val suggestedProfile: PowerProfile = PowerProfile.Steady(1.0),
    val defaultHoursPerDay: Double = 4.0,
    val prefersMinutesInput: Boolean = false
)

object WattageParser {
    private val wattRegex = Regex("""(\d{1,4}(?:,\d{3})*(?:\.\d+)?)\s*(?:W|WATTS?)\b""", RegexOption.IGNORE_CASE)
    private val kwRegex = Regex("""(\d+(?:\.\d+)?)\s*KW\b""", RegexOption.IGNORE_CASE)
    private val voltRegex = Regex("""(1[0-2]\d|2[2-4]\d)\s*(?:-\s*\d{3})?\s*V\b""", RegexOption.IGNORE_CASE)
    private val ampRegex = Regex("""(\d{1,2}(?:\.\d{1,2})?)\s*A\b""", RegexOption.IGNORE_CASE)
    private val kwhRegex = Regex("""(\d{1,4}(?:\.\d+)?)\s*KWH\b""", RegexOption.IGNORE_CASE)

    fun extract(ocrText: String): ParsedWattage? {
        wattRegex.findAll(ocrText).forEach { match ->
            val value = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (value != null && value in 1.0..15000.0) {
                return ParsedWattage(value, "EXACT_W", match.value.trim())
            }
        }
        kwRegex.find(ocrText)?.let { match ->
            val kw = match.groupValues[1].toDoubleOrNull()
            if (kw != null && kw in 0.1..15.0) {
                return ParsedWattage(kw * 1000.0, "EXACT_KW", match.value.trim())
            }
        }
        val volts = voltRegex.find(ocrText)?.groupValues?.get(1)?.toDoubleOrNull()
        val amps = ampRegex.find(ocrText)?.groupValues?.get(1)?.toDoubleOrNull()
        if (volts != null && amps != null && amps in 0.05..60.0) {
            return ParsedWattage(
                watts = round(volts * amps * 0.85),
                source = "CALCULATED_VA",
                rawMatch = "${volts.toInt()}V x ${amps}A"
            )
        }
        return null
    }

    fun parseDoeQr(rawValue: String): DoeQrResult? {
        val text = rawValue.trim()
        if (text.isEmpty()) return null

        val lower = text.lowercase()
        val parsedWatt = extract(text)?.watts
        val parsedKwh = kwhRegex.find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        val looksLikeDoe = lower.contains("doe") || lower.contains("pelp") ||
            lower.contains("energy") || parsedWatt != null || parsedKwh != null

        if (!looksLikeDoe) return null

        val suggestedName = when {
            lower.contains("aircon") || lower.contains("air condition") || lower.contains("rac") -> "Aircon (1.0HP Inverter)"
            lower.contains("ref") || lower.contains("fridge") -> "Refrigerator (Inverter)"
            lower.contains("tv") || lower.contains("television") -> "Smart TV (43\")"
            lower.contains("fan") -> "Stand / Desk Fan"
            lower.contains("wash") -> "Washing Machine"
            lower.contains("lamp") || lower.contains("led") || lower.contains("bulb") -> "LED Light Bulb"
            else -> "DOE Rated Appliance"
        }

        return DoeQrResult(
            suggestedName = suggestedName,
            watts = parsedWatt,
            monthlyKwh = parsedKwh,
            rawPayload = text.take(80)
        )
    }

    fun inferIconAndProfile(name: String, watts: Double, inverter: Boolean): Pair<String, PowerProfile> {
        val lower = name.lowercase()
        return when {
            lower.contains("aircon") || lower.contains("ac") -> {
                ApplianceIcon.WIND.key to if (inverter) {
                    PowerProfile.InverterAircon()
                } else {
                    PowerProfile.ThermostatCycling(0.72)
                }
            }
            lower.contains("ref") || lower.contains("fridge") -> {
                ApplianceIcon.SNOWFLAKE.key to if (inverter) {
                    PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.85, cyclesPerWeek = 7.0)
                } else {
                    PowerProfile.ThermostatCycling(0.55)
                }
            }
            lower.contains("rice") -> {
                ApplianceIcon.UTENSILS.key to PowerProfile.TwoStageThermal()
            }
            lower.contains("fan") -> {
                ApplianceIcon.FAN.key to PowerProfile.Steady(loadFactor = if (inverter) 0.65 else 0.85)
            }
            lower.contains("wash") -> {
                ApplianceIcon.DROPLETS.key to PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.45, cyclesPerWeek = 3.0)
            }
            lower.contains("iron") || lower.contains("plantsa") -> {
                ApplianceIcon.SHIRT.key to PowerProfile.ThermostatCycling(0.65)
            }
            lower.contains("tv") || lower.contains("television") -> {
                ApplianceIcon.TV.key to PowerProfile.Steady(0.85)
            }
            lower.contains("laptop") || lower.contains("pc") || lower.contains("computer") -> {
                ApplianceIcon.LAPTOP.key to PowerProfile.Steady(0.70)
            }
            lower.contains("bulb") || lower.contains("lamp") || lower.contains("led") -> {
                ApplianceIcon.LIGHTBULB.key to PowerProfile.Steady(1.0)
            }
            else -> {
                ApplianceIcon.PLUG.key to if (inverter || watts >= 800.0) {
                    PowerProfile.ThermostatCycling(0.70)
                } else {
                    PowerProfile.Steady(1.0)
                }
            }
        }
    }
}

/**
 * Requires 2 consecutive matching readings to prevent OCR/classifier flicker before locking.
 */
class ScannerStabilizer(private val requiredMatches: Int = 2) {
    private var lastKey: String? = null
    private var lastWatts: Double? = null
    private var consecutiveCount: Int = 0

    fun submit(key: String, watts: Double): Pair<Boolean, Int> {
        val sameKey = lastKey == key
        val sameWatts = lastWatts != null && abs(lastWatts!! - watts) <= 1.0
        if (sameKey && sameWatts) {
            consecutiveCount += 1
        } else {
            lastKey = key
            lastWatts = watts
            consecutiveCount = 1
        }
        return (consecutiveCount >= requiredMatches) to consecutiveCount
    }

    fun reset() {
        lastKey = null
        lastWatts = null
        consecutiveCount = 0
    }
}
