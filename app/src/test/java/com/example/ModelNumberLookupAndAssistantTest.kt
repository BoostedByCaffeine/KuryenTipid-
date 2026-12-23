package com.example

import com.example.ai.AiChatMessage
import com.example.ai.AiGuardrail
import com.example.ai.AiResult
import com.example.ai.GeminiHydrogenClient
import com.example.ai.HouseholdContextBuilder
import com.example.ai.OfflineFaqCatalog
import com.example.data.AppliancePresets
import com.example.data.BillCalculator
import com.example.data.MeterComparisonResult
import com.example.data.VarianceStatus
import com.example.scanner.FrontPanelApplianceMatcher
import com.example.scanner.ModelNumberLookup
import com.example.scanner.ScanMode
import com.example.scanner.ScanSourceType
import com.example.scanner.WattageParser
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
    fun wattageParserHandlesOcrNoiseMultiLinePriorityAndDcAdapters() {
        // Common OCR glitches on metallic spec stickers
        val noisyRiceCooker = WattageParser.extract("RATED POWER: 7OOW\n230V~ 60Hz")
        assertNotNull(noisyRiceCooker)
        assertEquals(700.0, noisyRiceCooker!!.watts, 0.01)

        val noisyKettle = WattageParser.extract("Input Power 1500VV 220V")
        assertNotNull(noisyKettle)
        assertEquals(1500.0, noisyKettle!!.watts, 0.01)

        // Multi-line label: Cook / Rated Power prioritized over Keep Warm / Standby
        val twoStageLabel = WattageParser.extract("Standby: 2W\nKeep Warm: 35W\nRated Cooking Power: 700W")
        assertNotNull(twoStageLabel)
        assertEquals(700.0, twoStageLabel!!.watts, 0.01)

        // Comma-formatted wattage
        val showerLabel = WattageParser.extract("RATED INPUT: 3,500 W 230V~")
        assertNotNull(showerLabel)
        assertEquals(3500.0, showerLabel!!.watts, 0.01)

        // DC power adapter (e.g. Wi-Fi router 12V 2.5A = 30W)
        val routerAdapter = WattageParser.extract("OUTPUT: 12V === 2.5A")
        assertNotNull(routerAdapter)
        assertEquals(30.0, routerAdapter!!.watts, 0.1)
    }

    @Test
    fun frontPanelMatcherRecognizesKeyPhilippineAppliances() {
        val riceCooker = FrontPanelApplianceMatcher.matchText("COOK / WARM KEEP WARM")
        assertNotNull(riceCooker)
        assertEquals("Rice Cooker", riceCooker!!.suggestedName)

        val showerHeater = FrontPanelApplianceMatcher.matchText("INSTANT SHOWER HEATER ELCB")
        assertNotNull(showerHeater)
        assertEquals(3500.0, showerHeater!!.watts, 0.01)
        assertTrue(showerHeater.prefersMinutesInput)

        val airFryer = FrontPanelApplianceMatcher.matchText("DIGITAL AIR FRYER RAPID AIR")
        assertNotNull(airFryer)
        assertEquals("Air Fryer", airFryer!!.suggestedName)

        val videoke = FrontPanelApplianceMatcher.matchText("PLATINUM VIDEOKE MIC VOL ECHO")
        assertNotNull(videoke)
        assertEquals("Videoke System", videoke!!.suggestedName)

        val dispenser = FrontPanelApplianceMatcher.matchText("WATER DISPENSER HOT & COLD")
        assertNotNull(dispenser)
        assertEquals("Hot & Cold Water Dispenser", dispenser!!.suggestedName)

        val purifier = FrontPanelApplianceMatcher.matchText("HEPA AIR PURIFIER PM2.5")
        assertNotNull(purifier)
        assertEquals("Air Purifier", purifier!!.suggestedName)

        val bulb = FrontPanelApplianceMatcher.matchText("FIREFLY LED BULB DAYLIGHT E27")
        assertNotNull(bulb)
        assertEquals("LED Light Bulb", bulb!!.suggestedName)

        // Ensure all 24+ PH appliances exist in the catalog
        assertTrue(AppliancePresets.applianceCatalog.size >= 24)
    }

    @Test
    fun aiGuardrailStrictlyBlocksCodeAndOffTopicAndAllowsEnergyPrompts() = runBlocking {
        // Strict refusal on code prompts (zero tokens spent even with blank key)
        assertNotNull(AiGuardrail.checkPrompt("Write a Python script to scrape websites"))
        assertNotNull(AiGuardrail.checkPrompt("Generate Kotlin code for a Compose button"))
        assertNotNull(AiGuardrail.checkPrompt("Give me an HTML CSS landing page"))
        assertNotNull(AiGuardrail.checkPrompt("Write a poem about summer love"))

        // Allowed electricity & Philippine utility prompts
        assertNull(AiGuardrail.checkPrompt("How many watts does an instant shower water heater use?"))
        assertNull(AiGuardrail.checkPrompt("Why is my MERALCO bill ₱4,500 this month?"))
        assertNull(AiGuardrail.checkPrompt("How much can an inverter aircon save?"))

        // Client returns immediate guardrail refusal before checking API key
        val client = GeminiHydrogenClient()
        val blockedResult = client.sendMessage(
            apiKey = "   ",
            userMessage = "Write a Python function for fibonacci",
            householdContextJson = "{}",
            history = emptyList()
        )
        assertTrue(blockedResult is AiResult.Success)
        assertEquals(AiGuardrail.REFUSAL_MESSAGE, (blockedResult as AiResult.Success).text)

        // Post-response sanitizer blocks leaked code blocks
        val leakedCode = "Here you go:\n```python\nprint('hi')\n```"
        assertEquals(AiGuardrail.REFUSAL_MESSAGE, AiGuardrail.sanitizeResponse(leakedCode))
    }

    @Test
    fun hydrogenVisionRequestAndResponseParsingFollowHydrogenConstraints() {
        val visionJson = GeminiHydrogenClient.buildVisionRequestJson(
            base64Jpeg = "AAAA",
            scanMode = ScanMode.APPLIANCE
        )
        assertTrue(visionJson.contains("\"inlineData\""))
        assertTrue(visionJson.contains("\"mimeType\":\"image/jpeg\""))
        assertTrue(visionJson.contains("\"maxOutputTokens\":512"))
        assertTrue(visionJson.contains("\"thinkingLevel\":\"low\""))
        assertFalse(visionJson.contains("temperature"))
        assertFalse(visionJson.contains("topP"))
        assertFalse(visionJson.contains("topK"))

        val candidate = GeminiHydrogenClient.parseVisionCandidate(
            rawReply = """{"name":"Rice Cooker","watts":700,"isInverter":false,"hoursPerDay":1.0,"prefersMinutes":false,"note":"1.8L rice cooker"}""",
            scanMode = ScanMode.APPLIANCE
        )
        assertNotNull(candidate)
        assertEquals("Rice Cooker", candidate!!.suggestedName)
        assertEquals(700.0, candidate.watts, 0.01)
        assertEquals(ScanSourceType.GEMINI_VISION, candidate.sourceType)

        val notFound = GeminiHydrogenClient.parseVisionCandidate(
            rawReply = """{"error":"not_found"}""",
            scanMode = ScanMode.SPEC_LABEL
        )
        assertNull(notFound)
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
        val action = success.suggestedAction
        assertNotNull(action)
        assertEquals("Shower Water Heater", action!!.name)
        assertEquals(3500.0, action.watts, 0.01)
        assertTrue(action.prefersMinutesInput)
    }

    @Test
    fun hydrogenErrorMappingAndBlankKeyGuard() = runBlocking {
        val client = GeminiHydrogenClient()
        val missingKey = client.sendMessage(
            apiKey = "   ",
            userMessage = "How many watts is a stand fan?",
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
