package com.example.data

import androidx.annotation.DrawableRes
import com.example.R
import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonClass
import com.squareup.moshi.ToJson

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    fun next(): ThemeMode = when (this) {
        LIGHT -> DARK
        DARK -> SYSTEM
        SYSTEM -> LIGHT
    }
}

enum class BillSplitMode {
    EVEN,
    SHARED_AND_PERSONAL
}

enum class DrawTier {
    LOW,
    MODERATE,
    HIGH
}

enum class VarianceStatus {
    MATCHED,
    OVER,
    UNDER
}

enum class DiscountType {
    NONE,
    SENIOR_CITIZEN,
    LIFELINE_4PS
}

enum class MeterCheckMode {
    CUMULATIVE_DIAL,
    MONTHLY_COMPARISON
}

enum class ApplianceIcon(
    val key: String,
    val label: String,
    @DrawableRes val drawableRes: Int
) {
    FAN("ic_fan", "Fan", R.drawable.ic_fan),
    WIND("ic_wind", "Aircon", R.drawable.ic_wind),
    SNOWFLAKE("ic_snowflake", "Ref", R.drawable.ic_snowflake),
    UTENSILS("ic_utensils", "Cooker", R.drawable.ic_utensils),
    TV("ic_tv", "TV", R.drawable.ic_tv),
    LAPTOP("ic_laptop", "PC", R.drawable.ic_laptop),
    LIGHTBULB("ic_lightbulb", "Light", R.drawable.ic_lightbulb),
    SHIRT("ic_shirt", "Iron", R.drawable.ic_shirt),
    DROPLETS("ic_droplets", "Water", R.drawable.ic_droplets),
    PLUG("ic_plug", "Other", R.drawable.ic_plug);

    companion object {
        fun fromKey(key: String): ApplianceIcon =
            entries.firstOrNull { it.key == key } ?: PLUG
    }
}

sealed interface PowerProfile {
    /** Fans, LED bulbs, TVs, routers, laptops (steady draw with speed/load factor) */
    data class Steady(val loadFactor: Double = 1.0) : PowerProfile

    /** Non-inverter AC, non-inverter ref, flat iron, air fryer, oven */
    data class ThermostatCycling(val onRatio: Double = 0.72) : PowerProfile

    /** Inverter AC: initial cooling pull-down + throttled compressor maintenance */
    data class InverterAircon(
        val pullDownHours: Double = 0.75,
        val pullDownFactor: Double = 0.95,
        val maintenanceFactor: Double = 0.35
    ) : PowerProfile

    /** Rice cooker: active boiling cycle + cycling keep-warm phase */
    data class TwoStageThermal(
        val activeMinutesPerUse: Double = 25.0,
        val usesPerDay: Int = 2,
        val warmWatts: Int = 35,
        val warmHoursPerDay: Double = 2.0,
        val warmDutyRatio: Double = 0.55
    ) : PowerProfile

    /** Washing machines (kWh/load) or Inverter Refs & Water Dispensers (daily kWh) */
    data class DirectEnergyPerCycle(
        val kwhPerCycle: Double,
        val cyclesPerWeek: Double
    ) : PowerProfile
}

sealed interface UsagePattern {
    data class DailyAverage(
        val hoursPerDay: Double = 4.0,
        val daysPerWeek: Int = 7
    ) : UsagePattern

    data class WeekdayWeekend(
        val weekdayHours: Double = 2.0,
        val weekendHours: Double = 5.0
    ) : UsagePattern

    data class Custom7Day(
        val dailyHours: List<Double> = listOf(4.0, 4.0, 4.0, 4.0, 4.0, 4.0, 4.0)
    ) : UsagePattern

    fun weeklyHours(): Double = when (this) {
        is DailyAverage -> hoursPerDay.coerceIn(0.0, 24.0) * daysPerWeek.coerceIn(1, 7)
        is WeekdayWeekend -> weekdayHours.coerceIn(0.0, 24.0) * 5.0 + weekendHours.coerceIn(0.0, 24.0) * 2.0
        is Custom7Day -> dailyHours.take(7).sumOf { it.coerceIn(0.0, 24.0) }
    }

    fun effectiveDailyAverage(): Double = weeklyHours() / 7.0
}

@JsonClass(generateAdapter = true)
data class PowerProfileDto(
    val type: String = "steady",
    val loadFactor: Double = 1.0,
    val onRatio: Double = 0.72,
    val pullDownHours: Double = 0.75,
    val pullDownFactor: Double = 0.95,
    val maintenanceFactor: Double = 0.35,
    val activeMinutesPerUse: Double = 25.0,
    val usesPerDay: Int = 2,
    val warmWatts: Int = 35,
    val warmHoursPerDay: Double = 2.0,
    val warmDutyRatio: Double = 0.55,
    val kwhPerCycle: Double = 0.85,
    val cyclesPerWeek: Double = 7.0
)

class PowerProfileJsonAdapter {
    @ToJson
    fun toJson(profile: PowerProfile): PowerProfileDto = when (profile) {
        is PowerProfile.Steady -> PowerProfileDto(type = "steady", loadFactor = profile.loadFactor)
        is PowerProfile.ThermostatCycling -> PowerProfileDto(type = "thermostat", onRatio = profile.onRatio)
        is PowerProfile.InverterAircon -> PowerProfileDto(
            type = "inverter_ac",
            pullDownHours = profile.pullDownHours,
            pullDownFactor = profile.pullDownFactor,
            maintenanceFactor = profile.maintenanceFactor
        )
        is PowerProfile.TwoStageThermal -> PowerProfileDto(
            type = "two_stage_thermal",
            activeMinutesPerUse = profile.activeMinutesPerUse,
            usesPerDay = profile.usesPerDay,
            warmWatts = profile.warmWatts,
            warmHoursPerDay = profile.warmHoursPerDay,
            warmDutyRatio = profile.warmDutyRatio
        )
        is PowerProfile.DirectEnergyPerCycle -> PowerProfileDto(
            type = "direct_cycle",
            kwhPerCycle = profile.kwhPerCycle,
            cyclesPerWeek = profile.cyclesPerWeek
        )
    }

    @FromJson
    fun fromJson(dto: PowerProfileDto): PowerProfile = when (dto.type) {
        "thermostat" -> PowerProfile.ThermostatCycling(onRatio = dto.onRatio)
        "inverter_ac" -> PowerProfile.InverterAircon(
            pullDownHours = dto.pullDownHours,
            pullDownFactor = dto.pullDownFactor,
            maintenanceFactor = dto.maintenanceFactor
        )
        "two_stage_thermal" -> PowerProfile.TwoStageThermal(
            activeMinutesPerUse = dto.activeMinutesPerUse,
            usesPerDay = dto.usesPerDay,
            warmWatts = dto.warmWatts,
            warmHoursPerDay = dto.warmHoursPerDay,
            warmDutyRatio = dto.warmDutyRatio
        )
        "direct_cycle" -> PowerProfile.DirectEnergyPerCycle(
            kwhPerCycle = dto.kwhPerCycle,
            cyclesPerWeek = dto.cyclesPerWeek
        )
        else -> PowerProfile.Steady(loadFactor = dto.loadFactor)
    }
}

@JsonClass(generateAdapter = true)
data class UsagePatternDto(
    val type: String = "daily_average",
    val hoursPerDay: Double = 4.0,
    val daysPerWeek: Int = 7,
    val weekdayHours: Double = 2.0,
    val weekendHours: Double = 5.0,
    val dailyHours: List<Double> = listOf(4.0, 4.0, 4.0, 4.0, 4.0, 4.0, 4.0)
)

class UsagePatternJsonAdapter {
    @ToJson
    fun toJson(pattern: UsagePattern): UsagePatternDto = when (pattern) {
        is UsagePattern.DailyAverage -> UsagePatternDto(
            type = "daily_average",
            hoursPerDay = pattern.hoursPerDay,
            daysPerWeek = pattern.daysPerWeek
        )
        is UsagePattern.WeekdayWeekend -> UsagePatternDto(
            type = "weekday_weekend",
            weekdayHours = pattern.weekdayHours,
            weekendHours = pattern.weekendHours
        )
        is UsagePattern.Custom7Day -> UsagePatternDto(
            type = "custom_7_day",
            dailyHours = pattern.dailyHours.take(7).let { list ->
                if (list.size == 7) list else List(7) { idx -> list.getOrElse(idx) { 0.0 } }
            }
        )
    }

    @FromJson
    fun fromJson(dto: UsagePatternDto): UsagePattern = when (dto.type) {
        "weekday_weekend" -> UsagePattern.WeekdayWeekend(
            weekdayHours = dto.weekdayHours,
            weekendHours = dto.weekendHours
        )
        "custom_7_day" -> UsagePattern.Custom7Day(
            dailyHours = List(7) { idx -> dto.dailyHours.getOrElse(idx) { 0.0 } }
        )
        else -> UsagePattern.DailyAverage(
            hoursPerDay = dto.hoursPerDay,
            daysPerWeek = dto.daysPerWeek
        )
    }
}

@JsonClass(generateAdapter = true)
data class HouseholdMember(
    val id: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class ApplianceItem(
    val id: String,
    val name: String,
    val watts: Double,
    val quantity: Int = 1,
    val hoursPerDay: Double = 4.0,
    val daysPerWeek: Int = 7,
    val isInverter: Boolean = false,
    val dutyCycle: Double = 1.0,
    val iconKey: String = ApplianceIcon.PLUG.key,
    val assignedMemberId: String? = null,
    val isEnabled: Boolean = true,
    val powerProfile: PowerProfile? = null,
    val usagePattern: UsagePattern? = null,
    val prefersMinutesInput: Boolean = false
) {
    fun resolvedPowerProfile(): PowerProfile {
        if (powerProfile != null) return powerProfile
        return when {
            isInverter && iconKey == ApplianceIcon.WIND.key -> PowerProfile.InverterAircon()
            isInverter && dutyCycle < 0.99 -> PowerProfile.ThermostatCycling(onRatio = dutyCycle.coerceIn(0.2, 1.0))
            dutyCycle < 0.99 -> PowerProfile.ThermostatCycling(onRatio = dutyCycle.coerceIn(0.2, 1.0))
            else -> PowerProfile.Steady(loadFactor = 1.0)
        }
    }

    fun resolvedUsagePattern(): UsagePattern {
        return usagePattern ?: UsagePattern.DailyAverage(
            hoursPerDay = hoursPerDay.coerceIn(0.0, 24.0),
            daysPerWeek = daysPerWeek.coerceIn(1, 7)
        )
    }
}

data class AppliancePreset(
    val name: String,
    val defaultWatts: Double,
    val defaultHoursPerDay: Double,
    val defaultDutyCycle: Double,
    val isInverter: Boolean,
    val icon: ApplianceIcon,
    val powerProfile: PowerProfile,
    val prefersMinutesInput: Boolean = false
)

data class UtilityPreset(
    val id: String,
    val name: String,
    val estimatedRatePerKwh: Double,
    val supportsTieredPricing: Boolean = false
)

@JsonClass(generateAdapter = true)
data class MeterReadingState(
    val mode: MeterCheckMode = MeterCheckMode.CUMULATIVE_DIAL,
    val previousKwhText: String = "",
    val currentKwhText: String = "",
    val billingDays: Int = 30,
    val rolloverConfirmed: Boolean = false,
    val rolloverDialDigits: Int = 4,
    val lastMonthKwhText: String = "",
    val thisMonthKwhText: String = ""
)

@JsonClass(generateAdapter = true)
data class MeterHistoryEntry(
    val id: String,
    val recordedAtEpochMs: Long,
    val label: String,
    val actualKwh: Double,
    val actualBill: Double,
    val estimatedKwh: Double,
    val varianceKwh: Double
)

@JsonClass(generateAdapter = true)
data class PersistedAppState(
    val appliances: List<ApplianceItem>,
    val utilityPresetId: String,
    val utilityName: String,
    val ratePerKwh: Double,
    val splitMode: BillSplitMode = BillSplitMode.EVEN,
    val evenSplitCount: Int = 2,
    val members: List<HouseholdMember> = defaultMembers(),
    val meterReading: MeterReadingState = MeterReadingState(),
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val standbyLoadEnabled: Boolean = false,
    val customStandbyKwh: Double = 15.0,
    val discountType: DiscountType = DiscountType.NONE,
    val hasCompletedOnboarding: Boolean = false,
    val seenPowerBehaviorCoach: Boolean = false,
    val seenTrueRateCoach: Boolean = false,
    val meterHistory: List<MeterHistoryEntry> = emptyList()
) {
    companion object {
        fun defaultMembers(): List<HouseholdMember> = listOf(
            HouseholdMember(id = "member_1", name = "Member 1"),
            HouseholdMember(id = "member_2", name = "Member 2")
        )
    }
}
