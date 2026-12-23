package com.example.ai

import android.util.Base64
import com.example.scanner.ScanConfirmationCandidate
import com.example.scanner.ScanMode
import com.example.scanner.ScanSourceType
import com.example.scanner.WattageParser
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class VisionScanResult {
    data class Success(val candidate: ScanConfirmationCandidate) : VisionScanResult()
    data object MissingApiKey : VisionScanResult()
    data object Offline : VisionScanResult()
    data object RateLimited : VisionScanResult()
    data class Error(val message: String) : VisionScanResult()
}

/**
 * Strict two-layer domain guardrail keeping KuryenTipid AI focused strictly on electricity,
 * appliance wattages, energy efficiency, electric meters, and Philippine utility bills.
 */
object AiGuardrail {
    const val REFUSAL_MESSAGE =
        "I'm KuryenTipid's electricity assistant, so I can't write code or answer off-topic requests. Ask me about appliance wattages, lowering your Philippine electric bill, meter readings, or inverter savings instead!"

    private val codingIntentPatterns = listOf(
        Regex("""\b(write|generate|create|give me|make|build|fix|debug|refactor|explain)\b.{0,30}\b(code|script|program|function|class|algorithm|snippet|app|website|bot|query|regex)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(python|kotlin|java|javascript|typescript|html|css|sql|c\+\+|c#|golang|rust|swift|php|ruby|bash|shell script|react|jetpack compose|android studio|dockerfile|json parser|fibonacci|bubble sort|hello world|leetcode)\b""", RegexOption.IGNORE_CASE),
        Regex("""```(?!appliance_json)""", RegexOption.IGNORE_CASE),
        Regex("""\b(def\s+\w+\(|fun\s+\w+\(|public\s+static\s+void|console\.log|import\s+java\.|SELECT\s+\*\s+FROM)\b""", RegexOption.IGNORE_CASE)
    )

    private val offTopicPatterns = listOf(
        Regex("""\b(write|compose)\b.{0,24}\b(essay|poem|story|song|lyrics|letter|resume|cover letter|speech)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(solve for x|quadratic equation|derivative of|integral of|math homework|physics homework|chemistry homework|history essay)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(tell me a joke|horoscope|zodiac|workout plan|diet plan|cooking recipe|recipe for|movie recommendation|dating advice|politics|election)\b""", RegexOption.IGNORE_CASE)
    )

    private val energyDomainKeywords = listOf(
        "watt", "watts", "kwh", "kilowatt", "electric", "electricity", "kuryente", "tipid",
        "bill", "meralco", "casureco", "veco", "aleco", "davao light", "utility", "rate",
        "meter", "dial", "standby", "phantom", "lifeline", "4ps", "senior", "discount",
        "inverter", "compressor", "appliance", "aircon", "air-con", "ac ", "fan", "ref",
        "fridge", "refrigerator", "rice cooker", "induction", "gas range", "oven", "range hood",
        "microwave", "air fryer", "kettle", "dispenser", "blender", "toaster", "coffee",
        "tv", "videoke", "karaoke", "router", "wi-fi", "wifi", "washing", "washer", "dryer",
        "iron", "plantsa", "vacuum", "purifier", "heater", "shower", "hair dryer", "bulb",
        "led", "fluorescent", "lamp", "charger", "voltage", "amp", "amps", "circuit",
        "breaker", "solar", "power", "energy", "peso", "split", "roommate", "true rate"
    )

    private val disallowedCodeBlockRegex = Regex(
        """```(?!(?:appliance_json|json)\s*\{\s*"name")[\s\S]*?```""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns [REFUSAL_MESSAGE] if the prompt should be strictly refused before calling the API,
     * or `null` if the prompt is allowed.
     */
    fun checkPrompt(userMessage: String): String? {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty()) return null

        // Never allow source-code requests even if they casually mention electricity
        if (codingIntentPatterns.any { it.containsMatchIn(trimmed) }) {
            return REFUSAL_MESSAGE
        }

        val lower = trimmed.lowercase(Locale.US)
        val hasEnergyContext = energyDomainKeywords.any { lower.contains(it) }
        if (!hasEnergyContext && offTopicPatterns.any { it.containsMatchIn(trimmed) }) {
            return REFUSAL_MESSAGE
        }

        return null
    }

    /**
     * Post-response sanitizer guaranteeing no programming source-code fences leak through.
     */
    fun sanitizeResponse(rawReply: String): String {
        if (disallowedCodeBlockRegex.containsMatchIn(rawReply)) {
            return REFUSAL_MESSAGE
        }
        return rawReply
    }
}

/**
 * Direct coroutine-based REST client for `gemini-4-hydrogen` via the Gemini Developer API.
 * Uses Android's built-in [HttpURLConnection] with zero Firebase or extra HTTP library dependencies.
 */
class GeminiHydrogenClient(
    private val endpointBaseUrl: String = DEFAULT_ENDPOINT_BASE_URL,
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 25_000
) : AiRepository {

    override suspend fun sendMessage(
        apiKey: String,
        userMessage: String,
        householdContextJson: String,
        history: List<AiChatMessage>
    ): AiResult {
        // Layer 1: Zero-token client-side guardrail
        AiGuardrail.checkPrompt(userMessage)?.let { refusal ->
            return AiResult.Success(text = refusal, suggestedAction = null)
        }

        val activeKey = apiKey.trim()
        if (activeKey.isEmpty()) {
            return AiResult.MissingApiKey
        }

        val requestJson = buildRequestJson(
            userMessage = userMessage,
            householdContextJson = householdContextJson,
            history = history
        )

        return postJson(activeKey, requestJson) { statusCode, responseBody ->
            if (statusCode in 200..299) {
                parseSuccessResponse(responseBody)
            } else {
                mapHttpError(statusCode, responseBody)
            }
        }
    }

    /**
     * Optional multimodal Gemini Vision analysis for hard-to-classify appliances or glossy/tiny spec labels.
     */
    suspend fun analyzeApplianceImage(
        apiKey: String,
        jpegBytes: ByteArray,
        scanMode: ScanMode
    ): VisionScanResult {
        val activeKey = apiKey.trim()
        if (activeKey.isEmpty()) return VisionScanResult.MissingApiKey
        if (jpegBytes.isEmpty()) return VisionScanResult.Error("Captured photo was empty.")

        val base64Jpeg = encodeBase64(jpegBytes)
        val requestJson = buildVisionRequestJson(base64Jpeg, scanMode)

        return when (
            val result = postJson(activeKey, requestJson) { statusCode, responseBody ->
                if (statusCode in 200..299) {
                    parseSuccessResponse(responseBody, bypassCodeGuard = true)
                } else {
                    mapHttpError(statusCode, responseBody)
                }
            }
        ) {
            is AiResult.Success -> {
                val candidate = parseVisionCandidate(result.text, scanMode)
                if (candidate != null) {
                    VisionScanResult.Success(candidate)
                } else {
                    VisionScanResult.Error("Couldn't clearly identify the appliance or wattage. Try zooming closer or adding more light.")
                }
            }
            AiResult.MissingApiKey -> VisionScanResult.MissingApiKey
            AiResult.Offline -> VisionScanResult.Offline
            AiResult.RateLimited -> VisionScanResult.RateLimited
            is AiResult.InvalidApiKey -> VisionScanResult.Error("API key was rejected by Gemini. Update it in Ask AI → API Key Settings.")
            is AiResult.ServerUnavailable -> VisionScanResult.Error("Gemini Vision is temporarily unavailable (HTTP ${result.statusCode}).")
            is AiResult.NetworkError -> VisionScanResult.Error(result.detail ?: "Vision request failed. Please try again.")
        }
    }

    private suspend fun postJson(
        activeKey: String,
        requestJson: String,
        handleResponse: (Int, String) -> AiResult
    ): AiResult {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val encodedKey = URLEncoder.encode(activeKey, Charsets.UTF_8.name())
                val url = URL("$endpointBaseUrl?key=$encodedKey")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    doInput = true
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }

                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(requestJson)
                    writer.flush()
                }

                val statusCode = connection.responseCode
                val responseBody = runCatching {
                    val stream = if (statusCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }.getOrDefault("")

                handleResponse(statusCode, responseBody)
            } catch (_: UnknownHostException) {
                AiResult.Offline
            } catch (e: IOException) {
                val msg = e.message?.lowercase(Locale.US).orEmpty()
                if (msg.contains("unable to resolve host") || msg.contains("network is unreachable")) {
                    AiResult.Offline
                } else {
                    AiResult.NetworkError(e.message)
                }
            } catch (e: Exception) {
                AiResult.NetworkError(e.message)
            } finally {
                connection?.disconnect()
            }
        }
    }

    companion object {
        const val MODEL_ID = "gemini-4-hydrogen"
        const val DEFAULT_ENDPOINT_BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_ID:generateContent"

        private val moshi: Moshi = Moshi.Builder().build()
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )

        private val actionBlockRegex = Regex(
            """```(?:appliance_json|json)\s*(\{[\s\S]*?\})\s*```""",
            RegexOption.IGNORE_CASE
        )

        private val bareJsonObjectRegex = Regex("""\{[\s\S]*\}""")

        private fun encodeBase64(bytes: ByteArray): String {
            return runCatching {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            }.getOrElse {
                java.util.Base64.getEncoder().encodeToString(bytes)
            }
        }

        fun buildSystemInstructionText(householdContextJson: String): String {
            return """
                You are KuryenTipid's dedicated Philippine residential electricity assistant.
                
                STRICT DOMAIN GUARDRAILS (NON-NEGOTIABLE):
                - You ONLY answer questions about home electricity consumption, appliance wattages, Philippine utility bills (MERALCO, CASURECO, VECO, ALECO, Davao Light), electric meters, energy-saving habits, inverter physics, standby loads, and Senior/Lifeline discounts.
                - NEVER write, generate, debug, or explain source code, scripts, HTML/CSS/SQL, programming tasks, homework, essays, poems, recipes, or any topic unrelated to home electricity.
                - If the user asks for code or anything off-topic, politely refuse in 1-2 sentences and redirect them to electricity or appliance questions. Never output any code blocks except the optional `appliance_json` metadata tag below.
                
                STYLE:
                - Keep replies concise (under 120 words), practical, friendly, and use ₱ (Philippine Peso) where helpful.
                
                Current user household snapshot (JSON):
                $householdContextJson
                
                If—and only if—the user asks about estimating or adding a specific appliance wattage, append ONE compact JSON block at the very end of your reply in this exact format so the app can show a one-tap Add Appliance button:
                ```appliance_json
                {"name":"Ceiling Fan (52\" AC)","watts":70,"hoursPerDay":10,"isInverter":false,"prefersMinutes":false}
                ```
                Only include the appliance_json block when recommending a specific appliance to add.
            """.trimIndent()
        }

        /**
         * Builds the `gemini-4-hydrogen` text chat request JSON.
         * Includes `maxOutputTokens: 512` and `thinkingConfig.thinkingLevel = "low"`,
         * and strictly OMITS `temperature`, `topP`, and `topK`.
         */
        fun buildRequestJson(
            userMessage: String,
            householdContextJson: String,
            history: List<AiChatMessage>,
            maxHistoryTurns: Int = 8
        ): String {
            val contents = mutableListOf<Map<String, Any>>()

            val recentHistory = history
                .filterNot { it.isGreeting }
                .takeLast(maxHistoryTurns)

            recentHistory.forEach { msg ->
                if (msg.text.isNotBlank()) {
                    contents.add(
                        mapOf(
                            "role" to if (msg.isUser) "user" else "model",
                            "parts" to listOf(mapOf("text" to msg.text))
                        )
                    )
                }
            }

            val lastTurn = recentHistory.lastOrNull()
            val alreadyIncluded = lastTurn != null && lastTurn.isUser && lastTurn.text == userMessage
            if (!alreadyIncluded) {
                contents.add(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to userMessage))
                    )
                )
            }

            val root = linkedMapOf<String, Any>(
                "systemInstruction" to mapOf(
                    "parts" to listOf(
                        mapOf("text" to buildSystemInstructionText(householdContextJson))
                    )
                ),
                "contents" to contents,
                "generationConfig" to linkedMapOf<String, Any>(
                    "maxOutputTokens" to 512,
                    "thinkingConfig" to mapOf(
                        "thinkingLevel" to "low"
                    )
                )
            )
            return mapAdapter.toJson(root)
        }

        /**
         * Builds a multimodal `gemini-4-hydrogen` vision request JSON for appliance / spec-label recognition.
         * Includes `maxOutputTokens: 512` and `thinkingConfig.thinkingLevel = "low"`, omitting `temperature`/`topP`/`topK`.
         */
        fun buildVisionRequestJson(
            base64Jpeg: String,
            scanMode: ScanMode
        ): String {
            val modePrompt = when (scanMode) {
                ScanMode.SPEC_LABEL -> """
                    Read the appliance spec sticker / rating plate in this photo.
                    Extract the exact primary rated power in Watts (W) — convert kW to W or compute V × A if only V and A are shown.
                    Also identify the appliance type if visible.
                """.trimIndent()
                ScanMode.MODEL_NUMBER -> """
                    Read the brand and model number in this photo and estimate the accurate Philippine 220V-230V rated wattage in Watts.
                """.trimIndent()
                ScanMode.APPLIANCE -> """
                    Identify the Philippine household appliance shown in this photo (such as Rice cooker, Refrigerator, Gas range with oven, Induction cooker, Range hood, Microwave oven, Air fryer, Electric kettle, Hot and cold water dispenser, Blender, Toaster, Coffee maker, Smart TV, Air-conditioning unit, Electric fan, Videoke system, Wi-Fi router, Automatic washing machine, Clothes dryer, Flat iron, Vacuum cleaner, Air purifier, Instant shower water heater, Hair dryer, or LED light bulb) and provide its realistic Philippine 220V-230V wattage in Watts.
                """.trimIndent()
            }

            val systemPrompt = """
                You are KuryenTipid's appliance vision analyzer.
                Respond ONLY with a single valid JSON object (no extra commentary) using this exact schema:
                {"name":"Rice Cooker","watts":700,"isInverter":false,"hoursPerDay":1.0,"prefersMinutes":false,"note":"Identified 1.8L rice cooker"}
                If no appliance or spec label is visible, respond with: {"error":"not_found"}
            """.trimIndent()

            val root = linkedMapOf<String, Any>(
                "systemInstruction" to mapOf(
                    "parts" to listOf(mapOf("text" to systemPrompt))
                ),
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(
                            mapOf("text" to modePrompt),
                            mapOf(
                                "inlineData" to mapOf(
                                    "mimeType" to "image/jpeg",
                                    "data" to base64Jpeg
                                )
                            )
                        )
                    )
                ),
                "generationConfig" to linkedMapOf<String, Any>(
                    "maxOutputTokens" to 512,
                    "thinkingConfig" to mapOf(
                        "thinkingLevel" to "low"
                    )
                )
            )
            return mapAdapter.toJson(root)
        }

        fun parseSuccessResponse(
            responseBody: String,
            bypassCodeGuard: Boolean = false
        ): AiResult {
            val root = runCatching { mapAdapter.fromJson(responseBody) }.getOrNull()
                ?: return AiResult.NetworkError("Empty or invalid response from Gemini.")

            @Suppress("UNCHECKED_CAST")
            val candidates = root["candidates"] as? List<Map<String, Any?>>
            val firstCandidate = candidates?.firstOrNull()
            @Suppress("UNCHECKED_CAST")
            val content = firstCandidate?.get("content") as? Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            val parts = content?.get("parts") as? List<Map<String, Any?>>

            val rawText = parts
                ?.mapNotNull { part ->
                    val isThought = part["thought"] as? Boolean == true
                    if (isThought) null else part["text"] as? String
                }
                ?.joinToString(separator = "\n")
                ?.trim()
                .orEmpty()

            if (rawText.isBlank()) {
                return AiResult.NetworkError("Gemini returned an empty reply. Please try rephrasing.")
            }

            if (!bypassCodeGuard) {
                val guarded = AiGuardrail.sanitizeResponse(rawText)
                if (guarded == AiGuardrail.REFUSAL_MESSAGE && rawText != AiGuardrail.REFUSAL_MESSAGE) {
                    return AiResult.Success(text = guarded, suggestedAction = null)
                }
            }

            val (cleanText, suggestedAction) = extractSuggestedAction(rawText)
            return AiResult.Success(
                text = cleanText.ifBlank { rawText },
                suggestedAction = suggestedAction
            )
        }

        fun parseVisionCandidate(
            rawReply: String,
            scanMode: ScanMode
        ): ScanConfirmationCandidate? {
            val jsonString = actionBlockRegex.find(rawReply)?.groupValues?.get(1)
                ?: bareJsonObjectRegex.find(rawReply)?.value
                ?: return null

            val parsed = runCatching { mapAdapter.fromJson(jsonString) }.getOrNull() ?: return null
            if (parsed["error"] != null) return null

            val name = (parsed["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val watts = (parsed["watts"] as? Number)?.toDouble()?.takeIf { it in 1.0..15000.0 } ?: return null
            val isInverter = parsed["isInverter"] as? Boolean ?: false
            val hoursPerDay = ((parsed["hoursPerDay"] as? Number)?.toDouble() ?: 4.0).coerceIn(0.1, 24.0)
            val prefersMinutes = parsed["prefersMinutes"] as? Boolean ?: (hoursPerDay < 1.0)
            val note = (parsed["note"] as? String)?.trim().orEmpty().ifEmpty {
                if (scanMode == ScanMode.SPEC_LABEL) "Read from label via AI Vision" else "Identified via AI Vision"
            }

            val (iconKey, profile) = WattageParser.inferIconAndProfile(name, watts, isInverter)
            return ScanConfirmationCandidate(
                suggestedName = name,
                watts = watts,
                sourceType = ScanSourceType.GEMINI_VISION,
                rawMatch = note,
                iconKey = iconKey,
                supportsInverter = true,
                isInverterDefault = isInverter,
                suggestedProfile = profile,
                defaultHoursPerDay = hoursPerDay,
                prefersMinutesInput = prefersMinutes
            )
        }

        fun extractSuggestedAction(rawReply: String): Pair<String, SuggestedApplianceAction?> {
            val match = actionBlockRegex.find(rawReply) ?: return rawReply.trim() to null
            val jsonPayload = match.groupValues[1]
            val parsedMap = runCatching { mapAdapter.fromJson(jsonPayload) }.getOrNull()
                ?: return rawReply.trim() to null

            val name = (parsedMap["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: return rawReply.trim() to null
            val watts = (parsedMap["watts"] as? Number)?.toDouble()?.takeIf { it in 1.0..15000.0 }
                ?: return rawReply.trim() to null
            val hoursPerDay = ((parsedMap["hoursPerDay"] as? Number)?.toDouble() ?: 4.0)
                .coerceIn(0.1, 24.0)
            val isInverter = parsedMap["isInverter"] as? Boolean ?: false
            val prefersMinutes = parsedMap["prefersMinutes"] as? Boolean
                ?: (hoursPerDay < 1.0)

            val (iconKey, profile) = WattageParser.inferIconAndProfile(name, watts, isInverter)
            val wattsDisplay = if (watts % 1.0 == 0.0) "${watts.toInt()}W" else "${String.format(Locale.US, "%.1f", watts)}W"
            val action = SuggestedApplianceAction(
                buttonLabel = "Add $wattsDisplay $name",
                name = name,
                watts = watts,
                iconKey = iconKey,
                isInverter = isInverter,
                powerProfile = profile,
                defaultHoursPerDay = hoursPerDay,
                prefersMinutesInput = prefersMinutes
            )

            val strippedText = rawReply.replace(match.value, "").trim()
            return strippedText to action
        }

        fun mapHttpError(statusCode: Int, responseBody: String): AiResult {
            val lower = responseBody.lowercase(Locale.US)
            return when {
                statusCode == 429 -> AiResult.RateLimited
                statusCode in 500..599 -> AiResult.ServerUnavailable(statusCode)
                statusCode == 401 || statusCode == 403 -> AiResult.InvalidApiKey("Invalid or unauthorized API key.")
                statusCode == 400 && (lower.contains("api key") || lower.contains("api_key")) ->
                    AiResult.InvalidApiKey("API key not recognized by Gemini.")
                else -> AiResult.NetworkError("Gemini request failed (HTTP $statusCode).")
            }
        }
    }
}
