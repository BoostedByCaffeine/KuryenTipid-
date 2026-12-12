package com.example.data

import androidx.annotation.DrawableRes
import com.example.R
import com.squareup.moshi.JsonClass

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
    val assignedMemberId: String? = null
)

data class AppliancePreset(
    val name: String,
    val defaultWatts: Double,
    val defaultHoursPerDay: Double,
    val defaultDutyCycle: Double,
    val isInverter: Boolean,
    val icon: ApplianceIcon
)

data class UtilityPreset(
    val id: String,
    val name: String,
    val estimatedRatePerKwh: Double
)

@JsonClass(generateAdapter = true)
data class MeterReadingState(
    val previousKwhText: String = "",
    val currentKwhText: String = "",
    val billingDays: Int = 30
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
    val themeMode: ThemeMode = ThemeMode.LIGHT
) {
    companion object {
        fun defaultMembers(): List<HouseholdMember> = listOf(
            HouseholdMember(id = "member_1", name = "Member 1"),
            HouseholdMember(id = "member_2", name = "Member 2")
        )
    }
}
