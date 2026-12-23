package com.example.data

object AppliancePresets {

    const val DEFAULT_UTILITY_ID = "casureco_1"
    const val MERALCO_UTILITY_ID = "meralco"

    // Late-2026 Philippine residential utility rate estimates (₱/kWh)
    val utilityPresets: List<UtilityPreset> = listOf(
        UtilityPreset(id = "casureco_1", name = "CASURECO I", estimatedRatePerKwh = 12.50),
        UtilityPreset(id = "casureco_2", name = "CASURECO II", estimatedRatePerKwh = 13.44),
        UtilityPreset(id = "casureco_3", name = "CASURECO III", estimatedRatePerKwh = 13.20),
        UtilityPreset(id = "casureco_4", name = "CASURECO IV", estimatedRatePerKwh = 13.60),
        UtilityPreset(
            id = MERALCO_UTILITY_ID,
            name = "MERALCO",
            estimatedRatePerKwh = 15.55,
            supportsTieredPricing = true
        ),
        UtilityPreset(id = "veco", name = "VECO", estimatedRatePerKwh = 13.10),
        UtilityPreset(id = "aleco", name = "ALECO", estimatedRatePerKwh = 13.80),
        UtilityPreset(id = "davao_light", name = "Davao Light", estimatedRatePerKwh = 10.80),
        UtilityPreset(id = "custom", name = "Custom", estimatedRatePerKwh = 12.50)
    )

    val defaultUtility: UtilityPreset =
        utilityPresets.first { it.id == DEFAULT_UTILITY_ID }

    // Calibrated against DOE PELP labels and Meralco Power Lab residential tests — complete 24+ PH appliance catalog
    val applianceCatalog: List<AppliancePreset> = listOf(
        AppliancePreset(
            name = "Stand / Desk Fan",
            defaultWatts = 65.0,
            defaultHoursPerDay = 8.0,
            defaultDutyCycle = 0.85,
            isInverter = false,
            icon = ApplianceIcon.FAN,
            powerProfile = PowerProfile.Steady(loadFactor = 0.85)
        ),
        AppliancePreset(
            name = "Aircon (1.0HP Inverter)",
            defaultWatts = 800.0,
            defaultHoursPerDay = 8.0,
            defaultDutyCycle = 0.45,
            isInverter = true,
            icon = ApplianceIcon.WIND,
            powerProfile = PowerProfile.InverterAircon(
                pullDownHours = 0.75,
                pullDownFactor = 0.95,
                maintenanceFactor = 0.35
            )
        ),
        AppliancePreset(
            name = "Aircon (1.0HP Non-Inverter)",
            defaultWatts = 1000.0,
            defaultHoursPerDay = 8.0,
            defaultDutyCycle = 0.72,
            isInverter = false,
            icon = ApplianceIcon.WIND,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.72)
        ),
        AppliancePreset(
            name = "Refrigerator (Inverter)",
            defaultWatts = 120.0,
            defaultHoursPerDay = 24.0,
            defaultDutyCycle = 0.35,
            isInverter = true,
            icon = ApplianceIcon.SNOWFLAKE,
            powerProfile = PowerProfile.DirectEnergyPerCycle(
                kwhPerCycle = 0.85,
                cyclesPerWeek = 7.0
            )
        ),
        AppliancePreset(
            name = "Rice Cooker",
            defaultWatts = 700.0,
            defaultHoursPerDay = 1.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.TwoStageThermal(
                activeMinutesPerUse = 25.0,
                usesPerDay = 2,
                warmWatts = 35,
                warmHoursPerDay = 2.0,
                warmDutyRatio = 0.55
            )
        ),
        AppliancePreset(
            name = "Induction Cooker",
            defaultWatts = 1800.0,
            defaultHoursPerDay = 1.0,
            defaultDutyCycle = 0.70,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.70),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Gas Range with Electric Oven",
            defaultWatts = 1800.0,
            defaultHoursPerDay = 0.5,
            defaultDutyCycle = 0.65,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.65),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Range Hood",
            defaultWatts = 150.0,
            defaultHoursPerDay = 1.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.FAN,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Microwave Oven",
            defaultWatts = 1100.0,
            defaultHoursPerDay = 0.25,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Air Fryer",
            defaultWatts = 1400.0,
            defaultHoursPerDay = 0.5,
            defaultDutyCycle = 0.65,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.65),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Electric Kettle",
            defaultWatts = 1500.0,
            defaultHoursPerDay = 0.25,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.DROPLETS,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Hot & Cold Water Dispenser",
            defaultWatts = 550.0,
            defaultHoursPerDay = 24.0,
            defaultDutyCycle = 0.25,
            isInverter = false,
            icon = ApplianceIcon.DROPLETS,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.25)
        ),
        AppliancePreset(
            name = "Blender",
            defaultWatts = 450.0,
            defaultHoursPerDay = 0.15,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Toaster / Oven Toaster",
            defaultWatts = 850.0,
            defaultHoursPerDay = 0.25,
            defaultDutyCycle = 0.85,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.Steady(loadFactor = 0.85),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Coffee Maker",
            defaultWatts = 900.0,
            defaultHoursPerDay = 0.25,
            defaultDutyCycle = 0.85,
            isInverter = false,
            icon = ApplianceIcon.UTENSILS,
            powerProfile = PowerProfile.Steady(loadFactor = 0.85),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Smart TV (43\")",
            defaultWatts = 85.0,
            defaultHoursPerDay = 4.0,
            defaultDutyCycle = 0.85,
            isInverter = false,
            icon = ApplianceIcon.TV,
            powerProfile = PowerProfile.Steady(loadFactor = 0.85)
        ),
        AppliancePreset(
            name = "Videoke System",
            defaultWatts = 250.0,
            defaultHoursPerDay = 2.0,
            defaultDutyCycle = 0.70,
            isInverter = false,
            icon = ApplianceIcon.TV,
            powerProfile = PowerProfile.Steady(loadFactor = 0.70)
        ),
        AppliancePreset(
            name = "Wi-Fi Router",
            defaultWatts = 12.0,
            defaultHoursPerDay = 24.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.PLUG,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0)
        ),
        AppliancePreset(
            name = "Automatic Washing Machine",
            defaultWatts = 500.0,
            defaultHoursPerDay = 1.0,
            defaultDutyCycle = 1.0,
            isInverter = true,
            icon = ApplianceIcon.DROPLETS,
            powerProfile = PowerProfile.DirectEnergyPerCycle(
                kwhPerCycle = 0.45,
                cyclesPerWeek = 3.0
            )
        ),
        AppliancePreset(
            name = "Clothes Dryer",
            defaultWatts = 2200.0,
            defaultHoursPerDay = 1.0,
            defaultDutyCycle = 0.75,
            isInverter = false,
            icon = ApplianceIcon.SHIRT,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.75)
        ),
        AppliancePreset(
            name = "Flat Iron (Plantsa)",
            defaultWatts = 1000.0,
            defaultHoursPerDay = 0.5,
            defaultDutyCycle = 0.65,
            isInverter = false,
            icon = ApplianceIcon.SHIRT,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.65),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Vacuum Cleaner",
            defaultWatts = 1200.0,
            defaultHoursPerDay = 0.5,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.PLUG,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Air Purifier",
            defaultWatts = 45.0,
            defaultHoursPerDay = 12.0,
            defaultDutyCycle = 0.75,
            isInverter = true,
            icon = ApplianceIcon.WIND,
            powerProfile = PowerProfile.Steady(loadFactor = 0.75)
        ),
        AppliancePreset(
            name = "Instant Shower Water Heater",
            defaultWatts = 3500.0,
            defaultHoursPerDay = 0.25,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.DROPLETS,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "Hair Dryer",
            defaultWatts = 1600.0,
            defaultHoursPerDay = 0.25,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.WIND,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            prefersMinutesInput = true
        ),
        AppliancePreset(
            name = "LED Light Bulb",
            defaultWatts = 9.0,
            defaultHoursPerDay = 6.0,
            defaultDutyCycle = 1.0,
            isInverter = false,
            icon = ApplianceIcon.LIGHTBULB,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0)
        ),
        AppliancePreset(
            name = "Laptop + Charger",
            defaultWatts = 65.0,
            defaultHoursPerDay = 6.0,
            defaultDutyCycle = 0.60,
            isInverter = false,
            icon = ApplianceIcon.LAPTOP,
            powerProfile = PowerProfile.Steady(loadFactor = 0.60)
        ),
        AppliancePreset(
            name = "Desktop PC + Monitor",
            defaultWatts = 250.0,
            defaultHoursPerDay = 5.0,
            defaultDutyCycle = 0.75,
            isInverter = false,
            icon = ApplianceIcon.LAPTOP,
            powerProfile = PowerProfile.Steady(loadFactor = 0.75)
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
            dutyCycle = 0.85,
            iconKey = ApplianceIcon.FAN.key,
            isEnabled = true,
            powerProfile = PowerProfile.Steady(loadFactor = 0.85),
            usagePattern = UsagePattern.DailyAverage(hoursPerDay = 8.0, daysPerWeek = 7)
        ),
        ApplianceItem(
            id = "starter_ref",
            name = "Refrigerator (Inverter)",
            watts = 120.0,
            quantity = 1,
            hoursPerDay = 24.0,
            daysPerWeek = 7,
            isInverter = true,
            dutyCycle = 0.35,
            iconKey = ApplianceIcon.SNOWFLAKE.key,
            isEnabled = true,
            powerProfile = PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.85, cyclesPerWeek = 7.0),
            usagePattern = UsagePattern.DailyAverage(hoursPerDay = 24.0, daysPerWeek = 7)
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
            iconKey = ApplianceIcon.UTENSILS.key,
            isEnabled = true,
            powerProfile = PowerProfile.TwoStageThermal(
                activeMinutesPerUse = 25.0,
                usesPerDay = 2,
                warmWatts = 35,
                warmHoursPerDay = 2.0,
                warmDutyRatio = 0.55
            ),
            usagePattern = UsagePattern.DailyAverage(hoursPerDay = 1.0, daysPerWeek = 7)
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
            iconKey = ApplianceIcon.LIGHTBULB.key,
            isEnabled = true,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            usagePattern = UsagePattern.DailyAverage(hoursPerDay = 6.0, daysPerWeek = 7)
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
            iconKey = ApplianceIcon.PLUG.key,
            isEnabled = true,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0),
            usagePattern = UsagePattern.DailyAverage(hoursPerDay = 24.0, daysPerWeek = 7)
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
        meterReading = MeterReadingState(),
        themeMode = ThemeMode.LIGHT,
        standbyLoadEnabled = false,
        discountType = DiscountType.NONE
    )
}
