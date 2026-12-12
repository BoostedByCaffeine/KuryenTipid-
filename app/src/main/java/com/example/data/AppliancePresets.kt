package com.example.data

object AppliancePresets {

    const val DEFAULT_UTILITY_ID = "casureco_1"

    val utilityPresets: List<UtilityPreset> = listOf(
        UtilityPreset(id = "casureco_1", name = "CASURECO I", estimatedRatePerKwh = 12.40),
        UtilityPreset(id = "casureco_2", name = "CASURECO II", estimatedRatePerKwh = 12.15),
        UtilityPreset(id = "casureco_3", name = "CASURECO III", estimatedRatePerKwh = 12.55),
        UtilityPreset(id = "casureco_4", name = "CASURECO IV", estimatedRatePerKwh = 12.80),
        UtilityPreset(id = "meralco", name = "MERALCO", estimatedRatePerKwh = 11.90),
        UtilityPreset(id = "veco", name = "VECO", estimatedRatePerKwh = 12.05),
        UtilityPreset(id = "davao_light", name = "Davao Light", estimatedRatePerKwh = 10.50),
        UtilityPreset(id = "custom", name = "Custom", estimatedRatePerKwh = 12.00)
    )

    val defaultUtility: UtilityPreset =
        utilityPresets.first { it.id == DEFAULT_UTILITY_ID }

    val applianceCatalog: List<AppliancePreset> = listOf(
        AppliancePreset(
            name = "Stand / Desk Fan",
            defaultWatts = 65.0,
            defaultHoursPerDay = 8.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.FAN
        ),
        AppliancePreset(
            name = "Aircon (1.0HP Inverter)",
            defaultWatts = 800.0,
            defaultHoursPerDay = 8.0,
            defaultDutyCycle = 0.65,
            isInverter = true,
            icon = ApplianceIcon.WIND
        ),
        AppliancePreset(
            name = "Aircon (1.0HP Non-Inverter)",
            defaultWatts = 1000.0,
            defaultHoursPerDay = 8.0,
            defaultDutyCycle = 0.85,
            isInverter = false,
            icon = ApplianceIcon.WIND
        ),
        AppliancePreset(
            name = "Refrigerator (Inverter)",
            defaultWatts = 120.0,
            defaultHoursPerDay = 24.0,
            defaultDutyCycle = 0.50,
            isInverter = true,
            icon = ApplianceIcon.SNOWFLAKE
        ),
        AppliancePreset(
            name = "Rice Cooker",
            defaultWatts = 700.0,
            defaultHoursPerDay = 1.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS
        ),
        AppliancePreset(
            name = "LED Light Bulb",
            defaultWatts = 9.0,
            defaultHoursPerDay = 6.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.LIGHTBULB
        ),
        AppliancePreset(
            name = "Laptop + Charger",
            defaultWatts = 65.0,
            defaultHoursPerDay = 6.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.LAPTOP
        ),
        AppliancePreset(
            name = "Desktop PC + Monitor",
            defaultWatts = 250.0,
            defaultHoursPerDay = 5.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.LAPTOP
        ),
        AppliancePreset(
            name = "Smart TV (43\")",
            defaultWatts = 85.0,
            defaultHoursPerDay = 4.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.TV
        ),
        AppliancePreset(
            name = "Flat Iron (Plantsa)",
            defaultWatts = 1000.0,
            defaultHoursPerDay = 0.5,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.SHIRT
        ),
        AppliancePreset(
            name = "Wi-Fi Router",
            defaultWatts = 12.0,
            defaultHoursPerDay = 24.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.PLUG
        )
    )

    fun starterHousehold(): List<ApplianceItem> = listOf(
        ApplianceItem(
            id = "starter_fan",
            name = "Stand / Desk Fan",
            watts = 65.0,
            quantity = 2,
            hoursPerDay = 8.0,
            daysPerWeek = 7,
            isInverter = false,
            dutyCycle = 1.0,
            iconKey = ApplianceIcon.FAN.key
        ),
        ApplianceItem(
            id = "starter_ref",
            name = "Refrigerator (Inverter)",
            watts = 120.0,
            quantity = 1,
            hoursPerDay = 24.0,
            daysPerWeek = 7,
            isInverter = true,
            dutyCycle = 0.50,
            iconKey = ApplianceIcon.SNOWFLAKE.key
        ),
        ApplianceItem(
            id = "starter_rice_cooker",
            name = "Rice Cooker",
            watts = 700.0,
            quantity = 1,
            hoursPerDay = 1.0,
            daysPerWeek = 7,
            isInverter = false,
            dutyCycle = 1.0,
            iconKey = ApplianceIcon.UTENSILS.key
        ),
        ApplianceItem(
            id = "starter_led",
            name = "LED Light Bulb",
            watts = 9.0,
            quantity = 4,
            hoursPerDay = 6.0,
            daysPerWeek = 7,
            isInverter = false,
            dutyCycle = 1.0,
            iconKey = ApplianceIcon.LIGHTBULB.key
        ),
        ApplianceItem(
            id = "starter_router",
            name = "Wi-Fi Router",
            watts = 12.0,
            quantity = 1,
            hoursPerDay = 24.0,
            daysPerWeek = 7,
            isInverter = false,
            dutyCycle = 1.0,
            iconKey = ApplianceIcon.PLUG.key
        )
    )

    fun defaultPersistedState(): PersistedAppState = PersistedAppState(
        appliances = starterHousehold(),
        utilityPresetId = defaultUtility.id,
        utilityName = defaultUtility.name,
        ratePerKwh = defaultUtility.estimatedRatePerKwh,
        splitMode = BillSplitMode.EVEN,
        evenSplitCount = 2,
        members = PersistedAppState.defaultMembers(),
        meterReading = MeterReadingState(
            previousKwhText = "",
            currentKwhText = "",
            billingDays = 30
        ),
        themeMode = ThemeMode.LIGHT
    )
}
