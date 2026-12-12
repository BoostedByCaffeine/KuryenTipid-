package com.example.ai

import com.example.data.ApplianceItem
import com.example.data.BillCalculator
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.ui.KuryenTipidUiState
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.Locale
import java.util.UUID

data class SuggestedApplianceAction(
    val buttonLabel: String,
    val name: String,
    val watts: Double,
    val iconKey: String,
    val isInverter: Boolean,
    val powerProfile: PowerProfile,
    val defaultHoursPerDay: Double = 4.0,
    val prefersMinutesInput: Boolean = false
) {
    fun toApplianceItem(): ApplianceItem = ApplianceItem(
        id = "ai_${UUID.randomUUID().toString().take(8)}",
        name = name,
        watts = watts,
        quantity = 1,
        hoursPerDay = defaultHoursPerDay,
        daysPerWeek = 7,
        isInverter = isInverter,
        dutyCycle = 1.0,
        iconKey = iconKey,
        isEnabled = true,
        powerProfile = powerProfile,
        usagePattern = UsagePattern.DailyAverage(hoursPerDay = defaultHoursPerDay, daysPerWeek = 7),
        prefersMinutesInput = prefersMinutesInput
    )
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString().take(8),
    val isUser: Boolean,
    val text: String,
    val suggestedAction: SuggestedApplianceAction? = null,
    val isGreeting: Boolean = false
)

sealed class AiResult {
    data class Success(
        val text: String,
        val suggestedAction: SuggestedApplianceAction? = null
    ) : AiResult()

    data object MissingApiKey : AiResult()
    data object Offline : AiResult()
    data object RateLimited : AiResult()
    data class InvalidApiKey(val detail: String? = null) : AiResult()
    data class ServerUnavailable(val statusCode: Int) : AiResult()
    data class NetworkError(val detail: String? = null) : AiResult()
}

interface AiRepository {
    suspend fun sendMessage(
        apiKey: String,
        userMessage: String,
        householdContextJson: String,
        history: List<AiChatMessage>
    ): AiResult
}

object HouseholdContextBuilder {
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun buildJson(uiState: KuryenTipidUiState): String {
        val appliances = uiState.appliances
            .filter { it.isEnabled }
            .map { item ->
                mapOf(
                    "name" to item.name,
                    "watts" to round2(item.watts),
                    "qty" to item.quantity,
                    "hoursPerDay" to round2(item.resolvedUsagePattern().effectiveDailyAverage()),
                    "monthlyKwh" to round2(BillCalculator.monthlyKwh(item)),
                    "inverter" to item.isInverter
                )
            }
            .sortedByDescending { (it["monthlyKwh"] as Double) }
            .take(8)

        val meterVarianceMap: Map<String, Any?>? = when {
            uiState.meterComparison != null -> {
                val m = uiState.meterComparison
                mapOf(
                    "source" to "cumulative_dial",
                    "actualKwh" to round2(m.actualKwh),
                    "estimatedKwh" to round2(m.projectedPeriodKwh),
                    "varianceKwh" to round2(m.varianceKwh),
                    "variancePercent" to round2(m.variancePercent),
                    "status" to m.status.name
                )
            }
            uiState.monthlyComparison != null -> {
                val m = uiState.monthlyComparison
                mapOf(
                    "source" to "monthly_kwh",
                    "actualKwh" to round2(m.thisMonthKwh),
                    "estimatedKwh" to round2(m.projectedMonthlyKwh),
                    "varianceKwh" to round2(m.varianceVsListKwh),
                    "status" to m.status.name
                )
            }
            uiState.meterHistory.isNotEmpty() -> {
                val last = uiState.meterHistory.last()
                mapOf(
                    "source" to "latest_history",
                    "label" to last.label,
                    "actualKwh" to round2(last.actualKwh),
                    "estimatedKwh" to round2(last.estimatedKwh),
                    "varianceKwh" to round2(last.varianceKwh)
                )
            }
            else -> null
        }

        val payload = linkedMapOf<String, Any?>(
            "utilityName" to uiState.utilityName,
            "ratePerKwhPhp" to round2(uiState.billSummary.effectiveRatePerKwh),
            "estimatedMonthlyBillPhp" to round2(uiState.billSummary.totalMonthlyCost),
            "estimatedMonthlyKwh" to round2(uiState.billSummary.totalMonthlyKwh),
            "standbyLoadEnabled" to uiState.standbyLoadEnabled,
            "standbyMonthlyKwh" to round2(uiState.billSummary.standbyMonthlyKwh),
            "appliances" to appliances
        )
        if (meterVarianceMap != null) {
            payload["latestMeterVariance"] = meterVarianceMap
        }
        return mapAdapter.toJson(payload)
    }

    private fun round2(value: Double): Double =
        String.format(Locale.US, "%.2f", value).toDoubleOrNull() ?: value
}
