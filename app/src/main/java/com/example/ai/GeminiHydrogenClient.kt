package com.example.ai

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
        val activeKey = apiKey.trim()
        if (activeKey.isEmpty()) {
            return AiResult.MissingApiKey
        }

        val requestJson = buildRequestJson(
            userMessage = userMessage,
            householdContextJson = householdContextJson,
            history = history
        )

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

                if (statusCode in 200..299) {
                    parseSuccessResponse(responseBody)
                } else {
                    mapHttpError(statusCode, responseBody)
                }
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

        fun buildSystemInstructionText(householdContextJson: String): String {
            return """
                You are KuryenTipid's concise Philippine residential electricity assistant.
                Give practical, accurate advice for Philippine households (MERALCO, CASURECO, VECO, Davao Light, DOE labels, 220V–230V appliances, inverter cycling, standby load, and Lifeline/Senior discounts).
                Keep replies under 120 words, plain and friendly, using ₱ (Philippine Peso) where helpful.
                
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
         * Builds the `gemini-4-hydrogen` request JSON.
         * Explicitly includes `maxOutputTokens: 512` and `thinkingConfig.thinkingLevel = "low"`,
         * and intentionally OMITS `temperature`, `topP`, and `topK` so Hydrogen accepts the payload.
         */
        fun buildRequestJson(
            userMessage: String,
            householdContextJson: String,
            history: List<AiChatMessage>,
            maxHistoryTurns: Int = 8
        ): String {
            val contents = mutableListOf<Map<String, Any>>()

            // Include recent prior conversation turns (skipping initial greeting bubble)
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

            // Ensure the latest user message is the final turn if not already appended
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

        fun parseSuccessResponse(responseBody: String): AiResult {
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
                    // Ignore internal thought parts if present
                    val isThought = part["thought"] as? Boolean == true
                    if (isThought) null else part["text"] as? String
                }
                ?.joinToString(separator = "\n")
                ?.trim()
                .orEmpty()

            if (rawText.isBlank()) {
                return AiResult.NetworkError("Gemini returned an empty reply. Please try rephrasing.")
            }

            val (cleanText, suggestedAction) = extractSuggestedAction(rawText)
            return AiResult.Success(
                text = cleanText.ifBlank { rawText },
                suggestedAction = suggestedAction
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
