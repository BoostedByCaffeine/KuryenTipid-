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
    GEMINI_VISION,
    QUICK_PICK
}

data class ParsedWattage(
    val watts: Double,
    val source: String, // "EXACT_W", "EXACT_KW", "CALCULATED_AC_VA", or "CALCULATED_DC_VA"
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
    // Matches explicit wattage patterns including "700W", "1,200 W", "700W/230V", "230V~60Hz 65W", "Power: 1500W"
    private val wattRegex = Regex(
        """(?<![A-Z0-9])(\d{1,4}(?:,\d{3})*(?:\.\d{1,2})?)\s*(?:W|WATTS?)(?![A-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val kwRegex = Regex(
        """(?<![A-Z0-9])(\d+(?:\.\d{1,3})?)\s*KW(?![A-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    // AC mains voltages: 100-240V, 110V, 220V, 230V, 220-240V~
    private val acVoltRegex = Regex(
        """(?<![A-Z0-9])(1[0-2]\d|2[2-4]\d)\s*(?:[-–~/]\s*\d{3})?\s*V(?:AC|~|\b)""",
        RegexOption.IGNORE_CASE
    )
    // DC adapter voltages: 5V, 9V, 12V, 15V, 19V, 19.5V, 20V, 24V, 36V, 48V
    private val dcVoltRegex = Regex(
        """(?<![A-Z0-9])(\d{1,2}(?:\.\d)?)\s*V(?:DC|===|=|\b)""",
        RegexOption.IGNORE_CASE
    )
    private val ampRegex = Regex(
        """(?<![A-Z0-9])(\d{1,2}(?:\.\d{1,2})?)\s*(?:A|AMP|AMPS)(?![A-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val milliAmpRegex = Regex(
        """(?<![A-Z0-9])(\d{3,4})\s*MA(?![A-Z0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val kwhRegex = Regex("""(\d{1,4}(?:\.\d+)?)\s*KWH\b""", RegexOption.IGNORE_CASE)

    // Fixes common ML Kit OCR misreads inside numeric power tokens (e.g. "7OOW" -> "700W", "1500VV" -> "1500W")
    private val noisyWattTokenRegex = Regex(
        """(?<![A-Z0-9])([0-9OoIlS]{1,4}(?:[.,][0-9OoIl]{1,2})?)\s*(?:VV|W|WATTS?)(?![A-Z0-9])""",
        RegexOption.IGNORE_CASE
    )

    private val primaryLineHints = listOf(
        "rated power", "power input", "rated input", "power consumption", "wattage",
        "cooking", "cook", "heating", "max", "power", "input", "cooling"
    )
    private val secondaryLineHints = listOf(
        "keep warm", "warm", "standby", "lamp", "light", "idle", "defrost", "minimum", "min"
    )

    fun normalizeOcrNoise(rawText: String): String {
        val cleaned = rawText
            .replace('—', '-')
            .replace('–', '-')
            .replace("Watts", "W", ignoreCase = true)
            .replace("Watt", "W", ignoreCase = true)
            .replace(Regex("""(\d)\s*VV\b""", RegexOption.IGNORE_CASE), "$1W")

        return noisyWattTokenRegex.replace(cleaned) { match ->
            val rawNum = match.groupValues[1]
            // Only rewrite if at least one real digit is present so normal words like "LOW" stay untouched
            if (!rawNum.any { it.isDigit() }) {
                match.value
            } else {
                val fixedNum = rawNum
                    .replace('O', '0')
                    .replace('o', '0')
                    .replace('I', '1')
                    .replace('l', '1')
                    .replace('S', '5')
                "${fixedNum}W"
            }
        }
    }

    fun extract(ocrText: String): ParsedWattage? {
        if (ocrText.isBlank()) return null
        val normalized = normalizeOcrNoise(ocrText)
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // 1. Collect all exact Watt candidates with line-context priority scores
        data class ScoredCandidate(val parsed: ParsedWattage, val score: Int)
        val candidates = mutableListOf<ScoredCandidate>()

        lines.forEach { line ->
            val lower = line.lowercase()
            val linePriority = when {
                primaryLineHints.any { lower.contains(it) } && !secondaryLineHints.any { lower.contains(it) } -> 30
                secondaryLineHints.any { lower.contains(it) } -> -15
                else -> 10
            }

            wattRegex.findAll(line).forEach { match ->
                val value = match.groupValues[1].replace(",", "").toDoubleOrNull()
                if (value != null && value in 1.0..15000.0) {
                    // Higher wattages on multi-stage stickers (e.g., 700W Cook vs 35W Warm) get a gentle tie-breaker
                    val magnitudeBonus = if (value >= 50.0) 5 else 0
                    candidates.add(
                        ScoredCandidate(
                            parsed = ParsedWattage(value, "EXACT_W", match.value.trim()),
                            score = linePriority + magnitudeBonus
                        )
                    )
                }
            }

            kwRegex.findAll(line).forEach { match ->
                val kw = match.groupValues[1].toDoubleOrNull()
                if (kw != null && kw in 0.05..15.0) {
                    candidates.add(
                        ScoredCandidate(
                            parsed = ParsedWattage(round(kw * 1000.0), "EXACT_KW", match.value.trim()),
                            score = linePriority + 8
                        )
                    )
                }
            }
        }

        if (candidates.isNotEmpty()) {
            return candidates
                .sortedWith(compareByDescending<ScoredCandidate> { it.score }.thenByDescending { it.parsed.watts })
                .first()
                .parsed
        }

        // 2. Fallback: AC Volts × Amps (× 0.85 typical power factor)
        val acVolts = acVoltRegex.find(normalized)?.groupValues?.get(1)?.toDoubleOrNull()
        val amps = ampRegex.find(normalized)?.groupValues?.get(1)?.toDoubleOrNull()
            ?: milliAmpRegex.find(normalized)?.groupValues?.get(1)?.toDoubleOrNull()?.div(1000.0)

        if (acVolts != null && amps != null && amps in 0.05..60.0) {
            return ParsedWattage(
                watts = round(acVolts * amps * 0.85).coerceAtLeast(1.0),
                source = "CALCULATED_VA",
                rawMatch = "${acVolts.toInt()}V x ${amps}A"
            )
        }

        // 3. Fallback: DC adapter Volts × Amps (e.g., Wi-Fi Router 12V 1.5A, Laptop 19V 3.42A)
        val dcVolts = dcVoltRegex.find(normalized)?.groupValues?.get(1)?.toDoubleOrNull()
        if (dcVolts != null && dcVolts in 3.0..48.0 && amps != null && amps in 0.1..15.0) {
            return ParsedWattage(
                watts = round(dcVolts * amps).coerceAtLeast(1.0),
                source = "CALCULATED_DC_VA",
                rawMatch = "${dcVolts}V DC x ${amps}A"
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
            lower.contains("wash") -> "Automatic Washing Machine"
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
            lower.contains("aircon") || lower.contains("air-condition") || lower.contains("ac ") || lower.endsWith(" ac") -> {
                ApplianceIcon.WIND.key to if (inverter) {
                    PowerProfile.InverterAircon()
                } else {
                    PowerProfile.ThermostatCycling(0.72)
                }
            }
            lower.contains("purifier") -> {
                ApplianceIcon.WIND.key to PowerProfile.Steady(0.75)
            }
            lower.contains("hair dryer") || lower.contains("blower") -> {
                ApplianceIcon.WIND.key to PowerProfile.Steady(1.0)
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
            lower.contains("induction") || lower.contains("air fryer") || lower.contains("gas range") || lower.contains("oven") -> {
                ApplianceIcon.UTENSILS.key to PowerProfile.ThermostatCycling(0.68)
            }
            lower.contains("microwave") || lower.contains("blender") || lower.contains("toaster") || lower.contains("coffee") -> {
                ApplianceIcon.UTENSILS.key to PowerProfile.Steady(0.95)
            }
            lower.contains("range hood") || lower.contains("exhaust") || lower.contains("fan") -> {
                ApplianceIcon.FAN.key to PowerProfile.Steady(loadFactor = if (inverter) 0.65 else 0.85)
            }
            lower.contains("water dispenser") || lower.contains("dispenser") -> {
                ApplianceIcon.DROPLETS.key to PowerProfile.ThermostatCycling(0.25)
            }
            lower.contains("shower") || lower.contains("water heater") || lower.contains("kettle") -> {
                ApplianceIcon.DROPLETS.key to PowerProfile.Steady(1.0)
            }
            lower.contains("wash") -> {
                ApplianceIcon.DROPLETS.key to PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.45, cyclesPerWeek = 3.0)
            }
            lower.contains("clothes dryer") || lower.contains("dryer") -> {
                ApplianceIcon.SHIRT.key to PowerProfile.ThermostatCycling(0.75)
            }
            lower.contains("iron") || lower.contains("plantsa") -> {
                ApplianceIcon.SHIRT.key to PowerProfile.ThermostatCycling(0.65)
            }
            lower.contains("tv") || lower.contains("television") || lower.contains("videoke") || lower.contains("karaoke") -> {
                ApplianceIcon.TV.key to PowerProfile.Steady(0.80)
            }
            lower.contains("laptop") || lower.contains("pc") || lower.contains("computer") -> {
                ApplianceIcon.LAPTOP.key to PowerProfile.Steady(0.70)
            }
            lower.contains("bulb") || lower.contains("lamp") || lower.contains("led") || lower.contains("fluorescent") -> {
                ApplianceIcon.LIGHTBULB.key to PowerProfile.Steady(1.0)
            }
            lower.contains("vacuum") || lower.contains("router") || lower.contains("wi-fi") || lower.contains("wifi") -> {
                ApplianceIcon.PLUG.key to PowerProfile.Steady(1.0)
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
