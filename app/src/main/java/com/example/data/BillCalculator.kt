package com.example.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class ApplianceBreakdown(
    val item: ApplianceItem,
    val dailyKwh: Double,
    val monthlyKwh: Double,
    val monthlyCost: Double,
    val shareFraction: Float,
    val drawTier: DrawTier,
    val isHighDraw: Boolean
)

data class BillSummary(
    val totalDailyKwh: Double,
    val totalDailyCost: Double,
    val totalMonthlyKwh: Double,
    val applianceMonthlyKwh: Double,
    val standbyMonthlyKwh: Double,
    val effectiveRatePerKwh: Double,
    val meralcoTierStepDelta: Double,
    val grossMonthlyCost: Double,
    val discountPercent: Double,
    val discountAmount: Double,
    val discountEligible: Boolean,
    val totalMonthlyCost: Double,
    val roundedMonthlyCost: Double,
    val estimateLowCost: Double,
    val estimateHighCost: Double,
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
    val status: VarianceStatus,
    val usedRollover: Boolean = false,
    val rolloverDialMax: Double? = null
)

data class MonthlyKwhComparisonResult(
    val lastMonthKwh: Double,
    val thisMonthKwh: Double,
    val lastMonthBill: Double,
    val thisMonthBill: Double,
    val deltaKwh: Double,
    val deltaPesos: Double,
    val percentChange: Double,
    val projectedMonthlyKwh: Double,
    val projectedMonthlyBill: Double,
    val varianceVsListKwh: Double,
    val varianceVsListPesos: Double,
    val status: VarianceStatus
)

object BillCalculator {

    const val DAYS_PER_MONTH = 30.0
    const val DAYS_PER_WEEK = 7.0
    const val STANDBY_PHANTOM_KWH_PER_MONTH = 15.0
    const val ESTIMATE_RANGE_VARIANCE = 0.12
    private const val MATCHED_VARIANCE_PERCENT = 10.0

    fun singleDayKwh(item: ApplianceItem, hoursForDay: Double): Double {
        val safeWatts = item.watts.coerceAtLeast(0.0)
        val safeHours = hoursForDay.coerceIn(0.0, 24.0)
        val safeQty = item.quantity.coerceAtLeast(0)
        if (safeQty == 0) return 0.0

        return when (val profile = item.resolvedPowerProfile()) {
            is PowerProfile.Steady -> {
                val factor = profile.loadFactor.coerceIn(0.1, 1.0)
                (safeWatts * factor * safeHours * safeQty) / 1000.0
            }
            is PowerProfile.ThermostatCycling -> {
                val onRatio = profile.onRatio.coerceIn(0.1, 1.0)
                (safeWatts * onRatio * safeHours * safeQty) / 1000.0
            }
            is PowerProfile.InverterAircon -> {
                if (safeHours <= 0.0) return 0.0
                val pullHours = min(safeHours, profile.pullDownHours.coerceIn(0.0, 4.0))
                val steadyHours = max(0.0, safeHours - pullHours)
                val pullFactor = profile.pullDownFactor.coerceIn(0.1, 1.0)
                val maintFactor = profile.maintenanceFactor.coerceIn(0.1, 1.0)
                (safeWatts * safeQty * (pullHours * pullFactor + steadyHours * maintFactor)) / 1000.0
            }
            is PowerProfile.TwoStageThermal -> {
                if (safeHours <= 0.0) return 0.0
                val activeHours = (profile.activeMinutesPerUse.coerceAtLeast(0.0) / 60.0) *
                    profile.usesPerDay.coerceAtLeast(0)
                val activeKwh = (safeWatts * activeHours) / 1000.0
                val warmKwh = (profile.warmWatts.coerceAtLeast(0) *
                    profile.warmDutyRatio.coerceIn(0.0, 1.0) *
                    profile.warmHoursPerDay.coerceIn(0.0, 24.0)) / 1000.0
                (activeKwh + warmKwh) * safeQty
            }
            is PowerProfile.DirectEnergyPerCycle -> {
                (profile.kwhPerCycle.coerceAtLeast(0.0) * profile.cyclesPerWeek.coerceAtLeast(0.0) / DAYS_PER_WEEK) * safeQty
            }
        }
    }

    fun monthlyKwh(item: ApplianceItem): Double {
        val safeQty = item.quantity.coerceAtLeast(0)
        if (safeQty == 0) return 0.0

        val profile = item.resolvedPowerProfile()
        if (profile is PowerProfile.DirectEnergyPerCycle) {
            return profile.kwhPerCycle.coerceAtLeast(0.0) *
                profile.cyclesPerWeek.coerceAtLeast(0.0) *
                (DAYS_PER_MONTH / DAYS_PER_WEEK) *
                safeQty
        }

        val weeklyKwh = when (val pattern = item.resolvedUsagePattern()) {
            is UsagePattern.DailyAverage -> {
                val safeDays = pattern.daysPerWeek.coerceIn(1, 7)
                singleDayKwh(item, pattern.hoursPerDay) * safeDays
            }
            is UsagePattern.WeekdayWeekend -> {
                val wdKwh = singleDayKwh(item, pattern.weekdayHours) * 5.0
                val weKwh = singleDayKwh(item, pattern.weekendHours) * 2.0
                wdKwh + weKwh
            }
            is UsagePattern.Custom7Day -> {
                pattern.dailyHours.take(7).sumOf { dayHours ->
                    if (dayHours > 0.0) singleDayKwh(item, dayHours) else 0.0
                }
            }
        }

        return weeklyKwh * (DAYS_PER_MONTH / DAYS_PER_WEEK)
    }

    fun dailyKwh(item: ApplianceItem): Double = monthlyKwh(item) / DAYS_PER_MONTH

    fun meralcoTierStepDelta(totalMonthlyKwh: Double): Double = when {
        totalMonthlyKwh > 400.0 -> 1.19
        totalMonthlyKwh > 300.0 -> 0.62
        totalMonthlyKwh > 200.0 -> 0.31
        else -> 0.0
    }

    fun effectiveRatePerKwh(
        baseRatePerKwh: Double,
        utilityPresetId: String,
        totalMonthlyKwh: Double
    ): Pair<Double, Double> {
        val safeBase = baseRatePerKwh.coerceAtLeast(0.0)
        if (utilityPresetId == AppliancePresets.MERALCO_UTILITY_ID) {
            val delta = meralcoTierStepDelta(totalMonthlyKwh)
            return (safeBase + delta) to delta
        }
        return safeBase to 0.0
    }

    fun discountRate(discountType: DiscountType, totalMonthlyKwh: Double): Pair<Double, Boolean> {
        if (totalMonthlyKwh <= 0.0) return 0.0 to false
        return when (discountType) {
            DiscountType.NONE -> 0.0 to false
            DiscountType.SENIOR_CITIZEN -> {
                if (totalMonthlyKwh <= 100.0) 0.05 to true else 0.0 to false
            }
            DiscountType.LIFELINE_4PS -> when {
                totalMonthlyKwh <= 50.0 -> 1.00 to true
                totalMonthlyKwh <= 70.0 -> 0.35 to true
                totalMonthlyKwh <= 100.0 -> 0.20 to true
                else -> 0.0 to false
            }
        }
    }

    fun monthlyCost(item: ApplianceItem, ratePerKwh: Double): Double {
        return monthlyKwh(item) * ratePerKwh.coerceAtLeast(0.0)
    }

    fun calculateSummary(
        appliances: List<ApplianceItem>,
        ratePerKwh: Double,
        utilityPresetId: String = AppliancePresets.DEFAULT_UTILITY_ID,
        standbyLoadEnabled: Boolean = false,
        discountType: DiscountType = DiscountType.NONE,
        standbyKwhOverride: Double = STANDBY_PHANTOM_KWH_PER_MONTH
    ): BillSummary {
        val rawKwhByItem = appliances.map { item ->
            val mKwh = monthlyKwh(item)
            val dKwh = mKwh / DAYS_PER_MONTH
            Triple(item, dKwh, mKwh)
        }

        val applianceMonthlyKwh = rawKwhByItem
            .filter { it.first.isEnabled }
            .sumOf { it.third }
        val standbyMonthlyKwh = if (standbyLoadEnabled) standbyKwhOverride.coerceIn(0.0, 200.0) else 0.0
        val totalMonthlyKwh = applianceMonthlyKwh + standbyMonthlyKwh

        val (effectiveRate, tierDelta) = effectiveRatePerKwh(
            baseRatePerKwh = ratePerKwh,
            utilityPresetId = utilityPresetId,
            totalMonthlyKwh = totalMonthlyKwh
        )

        val grossMonthlyCost = totalMonthlyKwh * effectiveRate
        val (discountPct, discountEligible) = discountRate(discountType, totalMonthlyKwh)
        val discountAmount = grossMonthlyCost * discountPct
        val netMonthlyCost = (grossMonthlyCost - discountAmount).coerceAtLeast(0.0)

        val totalDailyKwh = totalMonthlyKwh / DAYS_PER_MONTH
        val totalDailyCost = netMonthlyCost / DAYS_PER_MONTH

        val activeApplianceCostTotal = rawKwhByItem
            .filter { it.first.isEnabled }
            .sumOf { it.third * effectiveRate }

        val breakdowns = rawKwhByItem.map { (item, dKwh, mKwh) ->
            val mCost = mKwh * effectiveRate
            val share = if (item.isEnabled && activeApplianceCostTotal > 0.0) {
                (mCost / activeApplianceCostTotal).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            // Calibrated High-Draw rule: never flags low-wattage fans
            val isHighDraw = item.isEnabled && (mKwh >= 40.0 || (item.watts >= 700.0 && mKwh >= 20.0))
            val tier = when {
                isHighDraw -> DrawTier.HIGH
                item.isEnabled && mKwh <= 10.0 && item.watts <= 30.0 -> DrawTier.LOW
                else -> DrawTier.MODERATE
            }
            ApplianceBreakdown(
                item = item,
                dailyKwh = dKwh,
                monthlyKwh = mKwh,
                monthlyCost = mCost,
                shareFraction = share,
                drawTier = tier,
                isHighDraw = isHighDraw
            )
        }

        val roundedMonthly = netMonthlyCost.roundToInt().toDouble()
        val lowRange = (netMonthlyCost * (1.0 - ESTIMATE_RANGE_VARIANCE)).roundToInt().toDouble()
        val highRange = (netMonthlyCost * (1.0 + ESTIMATE_RANGE_VARIANCE)).roundToInt().toDouble()

        return BillSummary(
            totalDailyKwh = totalDailyKwh,
            totalDailyCost = totalDailyCost,
            totalMonthlyKwh = totalMonthlyKwh,
            applianceMonthlyKwh = applianceMonthlyKwh,
            standbyMonthlyKwh = standbyMonthlyKwh,
            effectiveRatePerKwh = effectiveRate,
            meralcoTierStepDelta = tierDelta,
            grossMonthlyCost = grossMonthlyCost,
            discountPercent = discountPct,
            discountAmount = discountAmount,
            discountEligible = discountEligible,
            totalMonthlyCost = netMonthlyCost,
            roundedMonthlyCost = roundedMonthly,
            estimateLowCost = lowRange,
            estimateHighCost = highRange,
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

        val enabledBreakdowns = summary.breakdowns.filter { it.item.isEnabled }
        val discountScale = if (summary.grossMonthlyCost > 0.0) {
            summary.totalMonthlyCost / summary.grossMonthlyCost
        } else {
            1.0
        }
        val standbyScaledCost = (summary.standbyMonthlyKwh * summary.effectiveRatePerKwh) * discountScale

        val sharedBreakdowns = enabledBreakdowns.filter {
            it.item.assignedMemberId == null || it.item.assignedMemberId !in validMemberIds
        }
        val sharedPoolMonthly = sharedBreakdowns.sumOf { it.monthlyCost * discountScale } + standbyScaledCost
        val sharedPerMember = sharedPoolMonthly / activeMembers.size

        val memberBreakdowns = activeMembers.map { member ->
            val personalList = enabledBreakdowns.filter { it.item.assignedMemberId == member.id }
            val personalMonthly = personalList.sumOf { it.monthlyCost * discountScale }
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
        estimatedMonthlyKwh: Double,
        allowRollover: Boolean = false,
        rolloverDialDigits: Int = 4
    ): MeterComparisonResult? {
        if (billingDays <= 0 || ratePerKwh < 0.0 || previousKwh < 0.0 || currentKwh < 0.0) {
            return null
        }

        val usedRollover: Boolean
        val dialMax: Double?
        val actualKwh: Double

        if (currentKwh >= previousKwh) {
            usedRollover = false
            dialMax = null
            actualKwh = currentKwh - previousKwh
        } else {
            if (!allowRollover) return null
            val inferredDigits = max(
                rolloverDialDigits.coerceIn(4, 6),
                previousKwh.toLong().toString().length.coerceIn(4, 6)
            )
            val modulus = 10.0.pow(inferredDigits.toDouble())
            usedRollover = true
            dialMax = modulus
            actualKwh = (modulus - previousKwh) + currentKwh
        }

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
            status = status,
            usedRollover = usedRollover,
            rolloverDialMax = dialMax
        )
    }

    fun calculateMonthlyComparison(
        lastMonthKwh: Double,
        thisMonthKwh: Double,
        ratePerKwh: Double,
        estimatedMonthlyKwh: Double
    ): MonthlyKwhComparisonResult? {
        if (lastMonthKwh < 0.0 || thisMonthKwh < 0.0 || ratePerKwh < 0.0) return null

        val lastBill = lastMonthKwh * ratePerKwh
        val thisBill = thisMonthKwh * ratePerKwh
        val deltaKwh = thisMonthKwh - lastMonthKwh
        val deltaPesos = thisBill - lastBill
        val percentChange = when {
            lastMonthKwh > 0.0 -> (deltaKwh / lastMonthKwh) * 100.0
            thisMonthKwh > 0.0 -> 100.0
            else -> 0.0
        }

        val projectedBill = estimatedMonthlyKwh * ratePerKwh
        val varianceVsListKwh = thisMonthKwh - estimatedMonthlyKwh
        val varianceVsListPesos = thisBill - projectedBill
        val status = when {
            abs(percentChange) <= 2.0 -> VarianceStatus.MATCHED
            deltaKwh > 0.0 -> VarianceStatus.OVER
            else -> VarianceStatus.UNDER
        }

        return MonthlyKwhComparisonResult(
            lastMonthKwh = lastMonthKwh,
            thisMonthKwh = thisMonthKwh,
            lastMonthBill = lastBill,
            thisMonthBill = thisBill,
            deltaKwh = deltaKwh,
            deltaPesos = deltaPesos,
            percentChange = percentChange,
            projectedMonthlyKwh = estimatedMonthlyKwh,
            projectedMonthlyBill = projectedBill,
            varianceVsListKwh = varianceVsListKwh,
            varianceVsListPesos = varianceVsListPesos,
            status = status
        )
    }
}
