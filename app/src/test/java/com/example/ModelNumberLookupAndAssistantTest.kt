package com.example

import com.example.ai.AiChatMessage
import com.example.ai.AiResult
import com.example.ai.GeminiHydrogenClient
import com.example.ai.HouseholdContextBuilder
import com.example.ai.OfflineFaqCatalog
import com.example.data.AppliancePresets
import com.example.data.BillCalculator
import com.example.data.MeterComparisonResult
import com.example.data.VarianceStatus
import com.example.scanner.ModelNumberLookup
import com.example.scanner.ScanSourceType
import com.example.ui.KuryenTipidUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelNumberLookupAndAssistantTest {

    @Test
    fun modelNumberLookupMatchesBrandAndPrefix() {
        val asahiHit = ModelNumberLookup.lookupInText("ASAHI ELECTRIC FAN MODEL: PF-621 230V")
        assertNotNull(asahiHit)
        assertEquals(ScanSourceType.MODEL_LOOKUP, asahiHit!!.sourceType)
        assertEquals(60.0, asahiHit.watts, 0.01)

        val panasonicHeater = ModelNumberLookup.lookupInText("Panasonic Instant Water Heater DH-3JL2")
        assertNotNull(panasonicHeater)
        assertEquals(3500.0, panasonicHeater!!.watts, 0.01)
        assertTrue(panasonicHeater.prefersMinutesInput)

        val carrierAc = ModelNumberLookup.lookupInText("CARRIER FP-53GCVBE010-303 INVERTER")
        assertNotNull(carrierAc)
        assertEquals(880.0, carrierAc!!.watts, 0.01)
        assertTrue(carrierAc.isInverterDefault)
    }

    @Test
    fun modelNumberLookupReturnsNullForUnrelatedText() {
        val hit = ModelNumberLookup.lookupInText("KEEP DRY THIS SIDE UP MADE IN PH")
        assertNull(hit)
    }

    @Test
    fun customStandbyCalibrationOverridesDefaultFifteenKwh() {
        val summary = BillCalculator.calculateSummary(
            appliances = AppliancePresets.starterHousehold(),
            ratePerKwh = 12.50,
            utilityPresetId = AppliancePresets.DEFAULT_UTILITY_ID,
            standbyLoadEnabled = true,
            standbyKwhOverride = 32.5
        )
        assertEquals(32.5, summary.standbyMonthlyKwh, 0.01)
    }

    @Test
    fun hydrogenRequestPayloadIncludesThinkingLowMeterVarianceAndOmitsSamplingParams() {
        val uiState = KuryenTipidUiState(
            standbyLoadEnabled = true,
            meterComparison = MeterComparisonResult(
                previousKwh = 1000.0,
                currentKwh = 1220.0,
                billingDays = 30,
                actualKwh = 220.0,
                actualBill = 2750.0,
                dailyAverageKwh = 7.33,
                dailyAverageBill = 91.67,
                projectedPeriodKwh = 190.0,
                projectedPeriodBill = 2375.0,
                varianceKwh = 30.0,
                variancePesos = 375.0,
                variancePercent = 15.8,
                status = VarianceStatus.OVER
            )
        )
        val contextJson = HouseholdContextBuilder.buildJson(uiState)
        assertTrue(contextJson.contains("latestMeterVariance"))
        assertTrue(contextJson.contains("standbyLoadEnabled"))

        val history = listOf(
            AiChatMessage(isUser = false, text = "Welcome!", isGreeting = true),
            AiChatMessage(isUser = true, text = "How much is a ceiling fan?"),
            AiChatMessage(isUser = false, text = "Around 70W for standard AC fans.")
        )
        val payload = GeminiHydrogenClient.buildRequestJson(
            userMessage = "What about DC inverter fans?",
            householdContextJson = contextJson,
            history = history
        )

        assertTrue(payload.contains("\"maxOutputTokens\":512"))
        assertTrue(payload.contains("\"thinkingLevel\":\"low\""))
        assertTrue(payload.contains("systemInstruction"))
        assertTrue(payload.contains("How much is a ceiling fan?"))
        assertTrue(payload.contains("What about DC inverter fans?"))
        assertFalse(payload.contains("Welcome!"))

        // Critical Hydrogen requirement: omit temperature, topP, topK
        assertFalse(payload.contains("temperature"))
        assertFalse(payload.contains("topP"))
        assertFalse(payload.contains("topK"))
    }

    @Test
    fun hydrogenResponseExtractsActionableApplianceCardAndStripsJsonBlock() {
        val rawResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Internal reasoning hidden from user" },
                      {
                        "text": "A single-point instant shower heater uses roughly 3,500W, or ~₱330/mo for 15 minutes a day.\n```appliance_json\n{\"name\":\"Shower Water Heater\",\"watts\":3500,\"hoursPerDay\":0.25,\"isInverter\":false,\"prefersMinutes\":true}\n```"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val result = GeminiHydrogenClient.parseSuccessResponse(rawResponse)
        assertTrue(result is AiResult.Success)
        val success = result as AiResult.Success
        assertFalse(success.text.contains("Internal reasoning"))
        assertFalse(success.text.contains("appliance_json"))
        assertTrue(success.text.contains("3,500W"))
        assertNotNull(success.suggestedAction)
        assertEquals("Shower Water Heater", success.suggestedAction!!.name)
        assertEquals(3500.0, success.suggestedAction!!.watts, 0.01)
        assertTrue(success.suggestedAction!!.prefersMinutesInput)
    }

    @Test
    fun hydrogenErrorMappingAndBlankKeyGuard() = runBlocking {
        val client = GeminiHydrogenClient()
        val missingKey = client.sendMessage(
            apiKey = "   ",
            userMessage = "Hello",
            householdContextJson = "{}",
            history = emptyList()
        )
        assertTrue(missingKey is AiResult.MissingApiKey)
        assertTrue(GeminiHydrogenClient.mapHttpError(429, "Too Many Requests") is AiResult.RateLimited)
        assertTrue(GeminiHydrogenClient.mapHttpError(503, "Unavailable") is AiResult.ServerUnavailable)
        assertTrue(GeminiHydrogenClient.mapHttpError(401, "Unauthorized") is AiResult.InvalidApiKey)
    }

    @Test
    fun offlineFaqSearchFindsLifelineAndTrueRateEntries() {
        val lifelineResults = OfflineFaqCatalog.search("4Ps")
        assertTrue(lifelineResults.any { it.id == "lifeline_senior" })

        val trueRateResults = OfflineFaqCatalog.search("VAT")
        assertTrue(trueRateResults.any { it.id == "true_rate_helper" })
    }
}
