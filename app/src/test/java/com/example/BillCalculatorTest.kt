package com.example

import com.example.data.ApplianceItem
import com.example.data.BillCalculator
import com.example.data.BillSplitMode
import com.example.data.DrawTier
import com.example.data.HouseholdMember
import com.example.data.VarianceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BillCalculatorTest {

    @Test
    fun dailyAndMonthlyFormula_matchesStandardSpecification() {
        val fan = ApplianceItem(
            id = "fan_1",
            name = "Stand Fan",
            watts = 65.0,
            quantity = 2,
            hoursPerDay = 8.0,
            daysPerWeek = 7,
            isInverter = false,
            dutyCycle = 1.0
        )

        val dailyKwh = BillCalculator.dailyKwh(fan)
        val monthlyKwh = BillCalculator.monthlyKwh(fan)
        val monthlyCost = BillCalculator.monthlyCost(fan, ratePerKwh = 12.40)

        assertEquals(1.04, dailyKwh, 0.0001)
        assertEquals(31.2, monthlyKwh, 0.0001)
        assertEquals(386.88, monthlyCost, 0.01)
    }

    @Test
    fun inverterDutyCycleAndPartialWeek_scalesAccurately() {
        val inverterAc = ApplianceItem(
            id = "ac_1",
            name = "Aircon 1.0HP Inverter",
            watts = 800.0,
            quantity = 1,
            hoursPerDay = 8.0,
            daysPerWeek = 5,
            isInverter = true,
            dutyCycle = 0.65
        )

        val expectedDaily = (800.0 * 8.0 * 1 * 0.65) / 1000.0 // 4.16 kWh
        val expectedMonthly = expectedDaily * (5.0 / 7.0 * 30.0)
        val expectedCost = expectedMonthly * 12.40

        assertEquals(expectedDaily, BillCalculator.dailyKwh(inverterAc), 0.0001)
        assertEquals(expectedMonthly, BillCalculator.monthlyKwh(inverterAc), 0.0001)
        assertEquals(expectedCost, BillCalculator.monthlyCost(inverterAc, 12.40), 0.01)
    }

    @Test
    fun billSummary_shareFractionsSumToOneAndAssignDrawTiers() {
        val items = listOf(
            ApplianceItem(id = "a", name = "Aircon", watts = 1000.0, hoursPerDay = 8.0),
            ApplianceItem(id = "b", name = "Router", watts = 12.0, hoursPerDay = 24.0)
        )

        val summary = BillCalculator.calculateSummary(items, ratePerKwh = 12.0)
        val totalShare = summary.breakdowns.sumOf { it.shareFraction.toDouble() }

        assertEquals(1.0, totalShare, 0.001)
        assertEquals(DrawTier.HIGH, summary.breakdowns[0].drawTier)
        assertEquals(DrawTier.LOW, summary.breakdowns[1].drawTier)
    }

    @Test
    fun sharedAndPersonalSplit_memberTotalsSumExactlyToMonthlyBill() {
        val alice = HouseholdMember(id = "alice", name = "Alice")
        val bob = HouseholdMember(id = "bob", name = "Bob")

        val appliances = listOf(
            ApplianceItem(id = "ref", name = "Ref", watts = 120.0, hoursPerDay = 24.0, dutyCycle = 0.5, assignedMemberId = null),
            ApplianceItem(id = "ac", name = "Room AC", watts = 800.0, hoursPerDay = 6.0, dutyCycle = 0.65, assignedMemberId = "alice"),
            ApplianceItem(id = "pc", name = "Gaming PC", watts = 300.0, hoursPerDay = 4.0, dutyCycle = 1.0, assignedMemberId = "bob")
        )

        val summary = BillCalculator.calculateSummary(appliances, ratePerKwh = 12.40)
        val split = BillCalculator.calculateSplit(
            summary = summary,
            mode = BillSplitMode.SHARED_AND_PERSONAL,
            evenMemberCount = 2,
            members = listOf(alice, bob)
        )

        val summedMemberTotals = split.memberBreakdowns.sumOf { it.totalMonthly }
        assertEquals(summary.totalMonthlyCost, summedMemberTotals, 0.01)
        assertEquals(1, split.sharedApplianceCount)

        val aliceShare = split.memberBreakdowns.first { it.member.id == "alice" }
        val bobShare = split.memberBreakdowns.first { it.member.id == "bob" }
        assertEquals(aliceShare.sharedPortionMonthly, bobShare.sharedPortionMonthly, 0.001)
        assert(aliceShare.totalMonthly > bobShare.totalMonthly)
    }

    @Test
    fun meterReadingComparison_computesOverUnderMatchedAndRejectsInvertedReadings() {
        assertNull(
            BillCalculator.calculateMeterComparison(
                previousKwh = 500.0,
                currentKwh = 490.0,
                billingDays = 30,
                ratePerKwh = 12.40,
                estimatedMonthlyKwh = 120.0
            )
        )

        val over = BillCalculator.calculateMeterComparison(
            previousKwh = 1000.0,
            currentKwh = 1150.0,
            billingDays = 30,
            ratePerKwh = 12.40,
            estimatedMonthlyKwh = 100.0
        )
        assertNotNull(over)
        assertEquals(150.0, over!!.actualKwh, 0.001)
        assertEquals(1860.0, over.actualBill, 0.01)
        assertEquals(50.0, over.varianceKwh, 0.001)
        assertEquals(VarianceStatus.OVER, over.status)

        val matched = BillCalculator.calculateMeterComparison(
            previousKwh = 1000.0,
            currentKwh = 1105.0,
            billingDays = 30,
            ratePerKwh = 12.40,
            estimatedMonthlyKwh = 100.0
        )
        assertNotNull(matched)
        assertEquals(VarianceStatus.MATCHED, matched!!.status)
    }
}
