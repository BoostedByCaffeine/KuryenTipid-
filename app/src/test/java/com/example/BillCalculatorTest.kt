package com.example

import com.example.data.ApplianceItem
import com.example.data.AppliancePresets
import com.example.data.BillCalculator
import com.example.data.BillSplitMode
import com.example.data.DiscountType
import com.example.data.DrawTier
import com.example.data.HouseholdMember
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.data.VarianceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillCalculatorTest {

    @Test
    fun steadyProfile_matchesStandardFormula() {
        val fan = ApplianceItem(
            id = "fan_1",
            name = "Stand Fan",
            watts = 65.0,
            quantity = 2,
            hoursPerDay = 8.0,
            daysPerWeek = 7,
            isInverter = false,
            dutyCycle = 1.0,
            powerProfile = PowerProfile.Steady(loadFactor = 1.0)
        )

        val dailyKwh = BillCalculator.dailyKwh(fan)
        val monthlyKwh = BillCalculator.monthlyKwh(fan)
        val monthlyCost = BillCalculator.monthlyCost(fan, ratePerKwh = 12.50)

        assertEquals(1.04, dailyKwh, 0.0001)
        assertEquals(31.2, monthlyKwh, 0.0001)
        assertEquals(390.0, monthlyCost, 0.01)
    }

    @Test
    fun thermostatCyclingProfile_scalesByOnRatio() {
        val iron = ApplianceItem(
            id = "iron_1",
            name = "Electric Iron",
            watts = 1000.0,
            quantity = 1,
            hoursPerDay = 1.0,
            daysPerWeek = 7,
            powerProfile = PowerProfile.ThermostatCycling(onRatio = 0.65)
        )

        assertEquals(0.65, BillCalculator.dailyKwh(iron), 0.0001)
        assertEquals(19.5, BillCalculator.monthlyKwh(iron), 0.0001)
    }

    @Test
    fun inverterAirconProfile_computesPullDownAndMaintenancePhases() {
        val ac = ApplianceItem(
            id = "ac_inv",
            name = "Aircon 1.0HP Inverter",
            watts = 800.0,
            quantity = 1,
            hoursPerDay = 8.0,
            daysPerWeek = 7,
            isInverter = true,
            powerProfile = PowerProfile.InverterAircon(
                pullDownHours = 1.5,
                pullDownFactor = 0.90,
                maintenanceFactor = 0.35
            )
        )

        // (1.5 * 0.90 + 6.5 * 0.35) * 800 / 1000 = (1.35 + 2.275) * 0.8 = 2.90 kWh/day
        assertEquals(2.90, BillCalculator.singleDayKwh(ac, 8.0), 0.0001)
        assertEquals(87.0, BillCalculator.monthlyKwh(ac), 0.001)
    }

    @Test
    fun twoStageThermalProfile_computesActiveCookAndKeepWarm() {
        val riceCooker = ApplianceItem(
            id = "rice_1",
            name = "Rice Cooker",
            watts = 700.0,
            quantity = 1,
            hoursPerDay = 2.0,
            daysPerWeek = 7,
            powerProfile = PowerProfile.TwoStageThermal(
                activeMinutesPerUse = 30.0,
                usesPerDay = 2,
                warmWatts = 40,
                warmHoursPerDay = 2.0,
                warmDutyRatio = 0.50
            )
        )

        // Active: 700W * 1.0h / 1000 = 0.70 kWh; Warm: 40W * 0.5 * 2.0h / 1000 = 0.04 kWh
        assertEquals(0.74, BillCalculator.singleDayKwh(riceCooker, 2.0), 0.0001)
        assertEquals(22.2, BillCalculator.monthlyKwh(riceCooker), 0.001)
    }

    @Test
    fun directEnergyPerCycleProfile_computesWeeklyCyclesNormalizedTo30Days() {
        val washer = ApplianceItem(
            id = "wash_1",
            name = "Washing Machine",
            watts = 500.0,
            quantity = 1,
            hoursPerDay = 1.0,
            daysPerWeek = 3,
            powerProfile = PowerProfile.DirectEnergyPerCycle(kwhPerCycle = 0.45, cyclesPerWeek = 3.0)
        )

        val expectedMonthly = 0.45 * 3.0 * (30.0 / 7.0)
        assertEquals(expectedMonthly, BillCalculator.monthlyKwh(washer), 0.0001)
    }

    @Test
    fun usagePatterns_weekdayWeekendAndCustom7DayCalculateAccurately() {
        val wfhAc = ApplianceItem(
            id = "ac_wd",
            name = "Room AC",
            watts = 1000.0,
            powerProfile = PowerProfile.Steady(1.0),
            usagePattern = UsagePattern.WeekdayWeekend(weekdayHours = 4.0, weekendHours = 10.0)
        )
        // Weekly = 5*4 + 2*10 = 40 kWh -> Monthly = 40 * 30/7
        assertEquals(40.0 * (30.0 / 7.0), BillCalculator.monthlyKwh(wfhAc), 0.0001)

        val custom7 = ApplianceItem(
            id = "custom_7",
            name = "Gaming PC",
            watts = 500.0,
            powerProfile = PowerProfile.Steady(1.0),
            usagePattern = UsagePattern.Custom7Day(listOf(2.0, 2.0, 2.0, 2.0, 2.0, 6.0, 6.0))
        )
        // Weekly hours = 22h -> 11 kWh/week -> Monthly = 11 * 30/7
        assertEquals(11.0 * (30.0 / 7.0), BillCalculator.monthlyKwh(custom7), 0.0001)
    }

    @Test
    fun calibratedHighDraw_neverFlagsLowWattageFans() {
        val fans = ApplianceItem(
            id = "fans",
            name = "Stand Fan",
            watts = 65.0,
            quantity = 2,
            hoursPerDay = 8.0,
            powerProfile = PowerProfile.Steady(0.85)
        )
        val aircon = ApplianceItem(
            id = "ac",
            name = "Aircon",
            watts = 1000.0,
            hoursPerDay = 8.0,
            powerProfile = PowerProfile.Steady(1.0)
        )
        val router = ApplianceItem(
            id = "router",
            name = "Wi-Fi Router",
            watts = 12.0,
            hoursPerDay = 24.0,
            powerProfile = PowerProfile.Steady(1.0)
        )

        val summary = BillCalculator.calculateSummary(listOf(fans, aircon, router), ratePerKwh = 12.50)
        val fanRow = summary.breakdowns.first { it.item.id == "fans" }
        val acRow = summary.breakdowns.first { it.item.id == "ac" }
        val routerRow = summary.breakdowns.first { it.item.id == "router" }

        assertFalse(fanRow.isHighDraw)
        assertTrue(acRow.isHighDraw)
        assertEquals(DrawTier.HIGH, acRow.drawTier)
        assertEquals(DrawTier.LOW, routerRow.drawTier)
    }

    @Test
    fun disabledAppliances_areExcludedFromTotalsAndSplit() {
        val activeFan = ApplianceItem(id = "fan", name = "Fan", watts = 65.0, hoursPerDay = 10.0, isEnabled = true, powerProfile = PowerProfile.Steady(1.0))
        val disabledAc = ApplianceItem(id = "ac", name = "Aircon", watts = 1000.0, hoursPerDay = 8.0, isEnabled = false, powerProfile = PowerProfile.Steady(1.0))

        val summary = BillCalculator.calculateSummary(listOf(activeFan, disabledAc), ratePerKwh = 12.50)

        assertEquals(19.5, summary.totalMonthlyKwh, 0.001)
        assertEquals(1f, summary.breakdowns.first { it.item.id == "fan" }.shareFraction, 0.001f)
        assertEquals(0f, summary.breakdowns.first { it.item.id == "ac" }.shareFraction, 0.001f)
    }

    @Test
    fun meralcoTierStepDeltas_applyAt201_301_And401Kwh() {
        assertEquals(0.0, BillCalculator.meralcoTierStepDelta(200.0), 0.001)
        assertEquals(0.31, BillCalculator.meralcoTierStepDelta(201.0), 0.001)
        assertEquals(0.62, BillCalculator.meralcoTierStepDelta(301.0), 0.001)
        assertEquals(1.19, BillCalculator.meralcoTierStepDelta(401.0), 0.001)

        val heavyLoad = listOf(
            ApplianceItem(id = "ac", name = "Heavy AC", watts = 2000.0, hoursPerDay = 7.0, powerProfile = PowerProfile.Steady(1.0))
        ) // 420 kWh/mo
        val meralcoSummary = BillCalculator.calculateSummary(
            appliances = heavyLoad,
            ratePerKwh = 15.55,
            utilityPresetId = AppliancePresets.MERALCO_UTILITY_ID
        )
        assertEquals(1.19, meralcoSummary.meralcoTierStepDelta, 0.001)
        assertEquals(16.74, meralcoSummary.effectiveRatePerKwh, 0.001)
    }

    @Test
    fun standbyLoadAndDiscounts_applyCorrectlyWith100KwhCap() {
        val lightHome = listOf(
            ApplianceItem(id = "bulb", name = "LED", watts = 100.0, hoursPerDay = 10.0, powerProfile = PowerProfile.Steady(1.0))
        ) // 30 kWh/mo

        val withStandbyAndSenior = BillCalculator.calculateSummary(
            appliances = lightHome,
            ratePerKwh = 12.0,
            standbyLoadEnabled = true,
            discountType = DiscountType.SENIOR_CITIZEN
        )
        // 30 + 15 standby = 45 kWh <= 100 kWh -> 5% off
        assertEquals(45.0, withStandbyAndSenior.totalMonthlyKwh, 0.001)
        assertTrue(withStandbyAndSenior.discountEligible)
        assertEquals(0.05, withStandbyAndSenior.discountPercent, 0.0001)
        assertEquals(45.0 * 12.0 * 0.95, withStandbyAndSenior.totalMonthlyCost, 0.01)

        val lifeline50 = BillCalculator.calculateSummary(
            appliances = lightHome,
            ratePerKwh = 12.0,
            discountType = DiscountType.LIFELINE_4PS
        )
        assertTrue(lifeline50.discountEligible)
        assertEquals(1.0, lifeline50.discountPercent, 0.0001)
        assertEquals(0.0, lifeline50.totalMonthlyCost, 0.01)

        val over100Home = listOf(
            ApplianceItem(id = "ac", name = "AC", watts = 500.0, hoursPerDay = 10.0, powerProfile = PowerProfile.Steady(1.0))
        ) // 150 kWh/mo -> ineligible for both Senior & Lifeline
        val ineligible = BillCalculator.calculateSummary(
            appliances = over100Home,
            ratePerKwh = 12.0,
            discountType = DiscountType.SENIOR_CITIZEN
        )
        assertFalse(ineligible.discountEligible)
        assertEquals(0.0, ineligible.discountAmount, 0.001)
    }

    @Test
    fun sharedAndPersonalSplit_memberTotalsSumExactlyToNetMonthlyBill() {
        val alice = HouseholdMember(id = "alice", name = "Alice")
        val bob = HouseholdMember(id = "bob", name = "Bob")

        val appliances = listOf(
            ApplianceItem(id = "ref", name = "Ref", watts = 120.0, hoursPerDay = 24.0, powerProfile = PowerProfile.ThermostatCycling(0.5), assignedMemberId = null),
            ApplianceItem(id = "ac", name = "Room AC", watts = 800.0, hoursPerDay = 6.0, powerProfile = PowerProfile.InverterAircon(), assignedMemberId = "alice"),
            ApplianceItem(id = "pc", name = "Gaming PC", watts = 300.0, hoursPerDay = 4.0, powerProfile = PowerProfile.Steady(1.0), assignedMemberId = "bob")
        )

        val summary = BillCalculator.calculateSummary(
            appliances = appliances,
            ratePerKwh = 12.50,
            standbyLoadEnabled = true
        )
        val split = BillCalculator.calculateSplit(
            summary = summary,
            mode = BillSplitMode.SHARED_AND_PERSONAL,
            evenMemberCount = 2,
            members = listOf(alice, bob)
        )

        val summedMemberTotals = split.memberBreakdowns.sumOf { it.totalMonthly }
        assertEquals(summary.totalMonthlyCost, summedMemberTotals, 0.01)
        assertEquals(1, split.sharedApplianceCount)
    }

    @Test
    fun meterReadingComparison_supportsRolloverAndRejectsUnconfirmedLowerDial() {
        // Without rollover confirmation, lower dial returns null
        assertNull(
            BillCalculator.calculateMeterComparison(
                previousKwh = 9995.0,
                currentKwh = 45.0,
                billingDays = 30,
                ratePerKwh = 12.50,
                estimatedMonthlyKwh = 50.0,
                allowRollover = false
            )
        )

        // With rollover confirmation on 4-digit dial: (10000 - 9995) + 45 = 50 kWh
        val rolledOver = BillCalculator.calculateMeterComparison(
            previousKwh = 9995.0,
            currentKwh = 45.0,
            billingDays = 30,
            ratePerKwh = 12.50,
            estimatedMonthlyKwh = 50.0,
            allowRollover = true,
            rolloverDialDigits = 4
        )
        assertNotNull(rolledOver)
        assertTrue(rolledOver!!.usedRollover)
        assertEquals(50.0, rolledOver.actualKwh, 0.001)
        assertEquals(625.0, rolledOver.actualBill, 0.01)
        assertEquals(VarianceStatus.MATCHED, rolledOver.status)
    }

    @Test
    fun monthlyKwhComparison_supportsDecreasesAndPercentDelta() {
        val decrease = BillCalculator.calculateMonthlyComparison(
            lastMonthKwh = 180.0,
            thisMonthKwh = 140.0,
            ratePerKwh = 12.50,
            estimatedMonthlyKwh = 150.0
        )
        assertNotNull(decrease)
        assertEquals(-40.0, decrease!!.deltaKwh, 0.001)
        assertEquals(-500.0, decrease.deltaPesos, 0.01)
        assertEquals(-22.222, decrease.percentChange, 0.01)
        assertEquals(VarianceStatus.UNDER, decrease.status)
    }
}
