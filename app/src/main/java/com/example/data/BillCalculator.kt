package com.example.data

import kotlin.math.abs

data class ApplianceBreakdown(
    val item: ApplianceItem,
    val dailyKwh: Double,
    val monthlyKwh: Double,
    val monthlyCost: Double,
    val shareFraction: Float,
    val drawTier: DrawTier
)

data class BillSummary(
    val totalDailyKwh: Double,
    val totalDailyCost: Double,
    val totalMonthlyKwh: Double,
    val totalMonthlyCost: Double,
    val breakdowns: List<ApplianceBreakdown>
)

data class MemberShareBreakdown(
    val member: HouseholdMember,
    val sharedPortionMonthly: Double,
    val personalMonthly: Double,
    val totalMonthly: Double,
    val dailyCost: Double,
    val personalAppliances: List<ApplianceBreakdown>
)

data class BillSplitSummary(
    val mode: BillSplitMode,
    val evenMemberCount: Int,
    val evenPerPersonMonthly: Double,
    val evenPerPersonDaily: Double,
    val sharedPoolMonthly: Double,
    val sharedApplianceCount: Int,
    val memberBreakdowns: List<MemberShareBreakdown>
)

data class MeterComparisonResult(
    val previousKwh: Double,
    val currentKwh: Double,
    val billingDays: Int,
    val actualKwh: Double,
    val actualBill: Double,
    val dailyAverageKwh: Double,
    val dailyAverageBill: Double,
    val projectedPeriodKwh: Double,
    val projectedPeriodBill: Double,
    val varianceKwh: Double,
    val variancePesos: Double,
    val variancePercent: Double,
    val status: VarianceStatus
)

object BillCalculator {

    private const val DAYS_PER_MONTH = 30.0
    private const val DAYS_PER_WEEK = 7.0
    private const val HIGH_DRAW_WATTS_THRESHOLD = 500.0
    private const val LOW_DRAW_WATTS_THRESHOLD = 25.0
    private const val MATCHED_VARIANCE_PERCENT = 10.0

    fun dailyKwh(item: ApplianceItem): Double {
        val safeWatts = item.watts.coerceAtLeast(0.0)
        val safeHours = item.hoursPerDay.coerceIn(0.0, 24.0)
        val safeQty = item.quantity.coerceAtLeast(0)
        val safeDuty = item.dutyCycle.coerceIn(0.1, 1.0)
        return (safeWatts * safeHours * safeQty * safeDuty) / 1000.0
    }

    fun monthlyKwh(item: ApplianceItem): Double {
        val safeDaysPerWeek = item.daysPerWeek.coerceIn(1, 7)
        return dailyKwh(item) * ((safeDaysPerWeek / DAYS_PER_WEEK) * DAYS_PER_MONTH)
    }

    fun monthlyCost(item: ApplianceItem, ratePerKwh: Double): Double {
        val safeRate = ratePerKwh.coerceAtLeast(0.0)
        return monthlyKwh(item) * safeRate
    }

    fun calculateSummary(
        appliances: List<ApplianceItem>,
        ratePerKwh: Double
    ): BillSummary {
        val safeRate = ratePerKwh.coerceAtLeast(0.0)
        val rawEntries = appliances.map { item ->
            val dKwh = dailyKwh(item)
            val mKwh = monthlyKwh(item)
            val mCost = mKwh * safeRate
            Triple(item, dKwh, mKwh to mCost)
        }

        val totalMonthlyKwh = rawEntries.sumOf { it.third.first }
        val totalMonthlyCost = rawEntries.sumOf { it.third.second }
        val totalDailyKwh = totalMonthlyKwh / DAYS_PER_MONTH
        val totalDailyCost = totalMonthlyCost / DAYS_PER_MONTH

        val breakdowns = rawEntries.map { (item, dKwh, monthlyPair) ->
            val (mKwh, mCost) = monthlyPair
            val share = if (totalMonthlyCost > 0.0) {
                (mCost / totalMonthlyCost).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            val effectiveWatts = item.watts * item.quantity * item.dutyCycle
            val tier = when {
                effectiveWatts >= HIGH_DRAW_WATTS_THRESHOLD || share >= 0.35f -> DrawTier.HIGH
                effectiveWatts <= LOW_DRAW_WATTS_THRESHOLD -> DrawTier.LOW
                else -> DrawTier.MODERATE
            }
            ApplianceBreakdown(
                item = item,
                dailyKwh = dKwh,
                monthlyKwh = mKwh,
                monthlyCost = mCost,
                shareFraction = share,
                drawTier = tier
            )
        }

        return BillSummary(
            totalDailyKwh = totalDailyKwh,
            totalDailyCost = totalDailyCost,
            totalMonthlyKwh = totalMonthlyKwh,
            totalMonthlyCost = totalMonthlyCost,
            breakdowns = breakdowns
        )
    }

    fun calculateSplit(
        summary: BillSummary,
        mode: BillSplitMode,
        evenMemberCount: Int,
        members: List<HouseholdMember>
    ): BillSplitSummary {
        val safeEvenCount = evenMemberCount.coerceAtLeast(1)
        val evenMonthly = summary.totalMonthlyCost / safeEvenCount
        val evenDaily = evenMonthly / DAYS_PER_MONTH

        val activeMembers = if (members.isEmpty()) {
            PersistedAppState.defaultMembers()
        } else {
            members
        }
        val validMemberIds = activeMembers.map { it.id }.toSet()

        val sharedBreakdowns = summary.breakdowns.filter {
            it.item.assignedMemberId == null || it.item.assignedMemberId !in validMemberIds
        }
        val sharedPoolMonthly = sharedBreakdowns.sumOf { it.monthlyCost }
        val sharedPerMember = sharedPoolMonthly / activeMembers.size

        val memberBreakdowns = activeMembers.map { member ->
            val personalList = summary.breakdowns.filter { it.item.assignedMemberId == member.id }
            val personalMonthly = personalList.sumOf { it.monthlyCost }
            val totalMonthly = sharedPerMember + personalMonthly
            MemberShareBreakdown(
                member = member,
                sharedPortionMonthly = sharedPerMember,
                personalMonthly = personalMonthly,
                totalMonthly = totalMonthly,
                dailyCost = totalMonthly / DAYS_PER_MONTH,
                personalAppliances = personalList
            )
        }

        return BillSplitSummary(
            mode = mode,
            evenMemberCount = safeEvenCount,
            evenPerPersonMonthly = evenMonthly,
            evenPerPersonDaily = evenDaily,
            sharedPoolMonthly = sharedPoolMonthly,
            sharedApplianceCount = sharedBreakdowns.size,
            memberBreakdowns = memberBreakdowns
        )
    }

    fun calculateMeterComparison(
        previousKwh: Double,
        currentKwh: Double,
        billingDays: Int,
        ratePerKwh: Double,
        estimatedMonthlyKwh: Double
    ): MeterComparisonResult? {
        if (currentKwh < previousKwh || billingDays <= 0 || ratePerKwh < 0.0) {
            return null
        }

        val actualKwh = currentKwh - previousKwh
        val actualBill = actualKwh * ratePerKwh
        val dailyAverageKwh = actualKwh / billingDays
        val dailyAverageBill = actualBill / billingDays

        val projectedPeriodKwh = estimatedMonthlyKwh * (billingDays / DAYS_PER_MONTH)
        val projectedPeriodBill = projectedPeriodKwh * ratePerKwh
        val varianceKwh = actualKwh - projectedPeriodKwh
        val variancePesos = actualBill - projectedPeriodBill

        val variancePercent = when {
            projectedPeriodKwh > 0.0 -> (varianceKwh / projectedPeriodKwh) * 100.0
            actualKwh > 0.0 -> 100.0
            else -> 0.0
        }

        val status = when {
            abs(variancePercent) <= MATCHED_VARIANCE_PERCENT -> VarianceStatus.MATCHED
            varianceKwh > 0.0 -> VarianceStatus.OVER
            else -> VarianceStatus.UNDER
        }

        return MeterComparisonResult(
            previousKwh = previousKwh,
            currentKwh = currentKwh,
            billingDays = billingDays,
            actualKwh = actualKwh,
            actualBill = actualBill,
            dailyAverageKwh = dailyAverageKwh,
            dailyAverageBill = dailyAverageBill,
            projectedPeriodKwh = projectedPeriodKwh,
            projectedPeriodBill = projectedPeriodBill,
            varianceKwh = varianceKwh,
            variancePesos = variancePesos,
            variancePercent = variancePercent,
            status = status
        )
    }
}
