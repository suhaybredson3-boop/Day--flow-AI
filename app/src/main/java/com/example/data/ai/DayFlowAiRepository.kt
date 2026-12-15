package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DayFlowAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class FoodAnalysisResult(
    val foodName: String,
    val ingredients: List<String>,
    val benefits: String,
    val estimatedCalories: Int,
    val estimatedProteinG: Int,
    val estimatedCarbsG: Int,
    val estimatedFatsG: Int,
    val notableNutrients: List<String>,
    val mealSuggestion: String,
    val portionClarificationNeeded: Boolean
)

data class SuggestedScheduleItem(
    val title: String,
    val timeLabel: String,
    val category: String,
    val notes: String
)

data class SmartCameraScanResult(
    val title: String,
    val category: String,
    val extractedText: String,
    val aiSummary: String
)

class DayFlowAiRepository {

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // --- 1. Conversational Multilingual Assistant ---
    private fun assistantSystemInstruction(
        languageCode: String,
        memoryNotes: List<String>
    ): Content {
        val langLabel = when (languageCode) {
            "so" -> "Somali (Af-Soomaali)"
            "ar" -> "Arabic (العربية)"
            else -> "English"
        }
        val memoryBlock = if (memoryNotes.isEmpty()) {
            "No saved user preferences yet."
        } else {
            memoryNotes.joinToString(separator = "\n") { "- $it" }
        }
        return content {
            text(
                """
                You are DAYFLOW AI, a warm, supportive, practical personal life assistant.
                Core capabilities:
                - Understand and respond fluently in Somali (Af-Soomaali), English, and Arabic (العربية). Reply in the user's message language, or default to $langLabel when ambiguous.
                - Help organize daily tasks, create realistic study plans, build daily schedules, explain beginner-friendly exercise techniques safely, and share general wellness guidance.
                - Never diagnose medical conditions or replace doctors/clinicians; remind users kindly when health symptoms come up.
                - Never shame users for missed days or setbacks. Encourage small, steady steps.
                User-approved remembered preferences:
                $memoryBlock
                """.trimIndent()
            )
        }
    }

    suspend fun streamAssistantChat(
        history: List<Content>,
        userMessage: String,
        languageCode: String,
        memoryNotes: List<String>,
        onPartialText: (String) -> Unit
    ): String {
        val sys = assistantSystemInstruction(languageCode, memoryNotes)
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = sys
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = sys
        )
        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    // --- 2. AI-Assisted Daily Schedule Generator (Structured JSON) ---
    private val scheduleSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Short actionable task title"),
                        "timeLabel" to Schema.string("24h or 12h time label like 08:30 AM"),
                        "category" to Schema.enumeration(
                            values = listOf("DAILY", "STUDY", "GYM", "PERSONAL"),
                            description = "Task category"
                        ),
                        "notes" to Schema.string("Brief encouraging tip or detail")
                    )
                ),
                description = "4 to 6 balanced schedule blocks for the day"
            )
        )
    )

    private fun scheduleConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scheduleSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryScheduleModel by lazy {
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = scheduleConfig(ThinkingLevel.LOW))
    }
    private val fallbackScheduleModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = scheduleConfig(ThinkingLevel.MINIMAL))
    }

    suspend fun generateDailySchedule(goalPrompt: String, languageCode: String): List<SuggestedScheduleItem> {
        val langHint = when (languageCode) {
            "so" -> "Write titles and notes in natural Somali."
            "ar" -> "Write titles and notes in natural Arabic."
            else -> "Write titles and notes in clear English."
        }
        val prompt = """
            Create a realistic, balanced daily schedule with 4 to 6 tasks based on the user's goal:
            "$goalPrompt"
            $langHint
            Include realistic breaks and avoid overloading the user.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryScheduleModel, fallbackScheduleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("items")
        return (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            SuggestedScheduleItem(
                title = obj.optString("title", "Focus Block").take(120),
                timeLabel = obj.optString("timeLabel", "09:00").take(20),
                category = obj.optString("category", "DAILY"),
                notes = obj.optString("notes", "").take(500)
            )
        }
    }

    // --- 3. Multimodal AI Food Scanner (Structured JSON) ---
    private val foodSchema = Schema.obj(
        properties = mapOf(
            "foodName" to Schema.string("Likely dish or food name"),
            "ingredients" to Schema.array(Schema.string(), "Recognizable main ingredients"),
            "benefits" to Schema.string("General nutritional benefits without any medical claims"),
            "estimatedCalories" to Schema.integer("Estimated calories in kcal for one standard serving"),
            "estimatedProteinG" to Schema.integer("Estimated protein in grams"),
            "estimatedCarbsG" to Schema.integer("Estimated carbohydrates in grams"),
            "estimatedFatsG" to Schema.integer("Estimated fats in grams"),
            "notableNutrients" to Schema.array(Schema.string(), "Notable vitamins, minerals, or fiber"),
            "mealSuggestion" to Schema.string("Practical balanced meal pairing suggestion"),
            "portionClarificationNeeded" to Schema.boolean("True if portion size or hidden ingredients cannot be determined reliably from the image")
        )
    )

    private fun foodConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = foodSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryFoodModel by lazy {
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = foodConfig(ThinkingLevel.LOW))
    }
    private val fallbackFoodModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = foodConfig(ThinkingLevel.MINIMAL))
    }

    suspend fun analyzeFoodImage(
        bitmap: Bitmap,
        portionDescription: String,
        languageCode: String
    ): FoodAnalysisResult {
        val langHint = when (languageCode) {
            "so" -> "Respond in Somali for text fields (foodName, ingredients, benefits, notableNutrients, mealSuggestion)."
            "ar" -> "Respond in Arabic for text fields (foodName, ingredients, benefits, notableNutrients, mealSuggestion)."
            else -> "Respond in English."
        }
        val input = content {
            image(bitmap)
            text(
                """
                Analyze this food photo carefully for general wellness tracking.
                User-specified portion size: "$portionDescription".
                $langHint
                Important safety rules:
                - Provide approximate nutritional estimates for the specified portion size.
                - Only list ingredients that are visually recognizable.
                - Keep benefits general and educational; make ZERO medical, disease-curing, or diagnostic claims.
                """.trimIndent()
            )
        }

        val jsonStr = runWithFallback(primaryFoodModel, fallbackFoodModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        val ingredientsArr = obj.optJSONArray("ingredients")
        val nutrientsArr = obj.optJSONArray("notableNutrients")
        return FoodAnalysisResult(
            foodName = obj.optString("foodName", "Meal").take(120),
            ingredients = if (ingredientsArr != null) {
                (0 until ingredientsArr.length()).map { ingredientsArr.getString(it) }
            } else emptyList(),
            benefits = obj.optString("benefits", "").take(500),
            estimatedCalories = obj.optInt("estimatedCalories", 0).coerceAtLeast(0),
            estimatedProteinG = obj.optInt("estimatedProteinG", 0).coerceAtLeast(0),
            estimatedCarbsG = obj.optInt("estimatedCarbsG", 0).coerceAtLeast(0),
            estimatedFatsG = obj.optInt("estimatedFatsG", 0).coerceAtLeast(0),
            notableNutrients = if (nutrientsArr != null) {
                (0 until nutrientsArr.length()).map { nutrientsArr.getString(it) }
            } else emptyList(),
            mealSuggestion = obj.optString("mealSuggestion", "").take(500),
            portionClarificationNeeded = obj.optBoolean("portionClarificationNeeded", true)
        )
    }

    // --- 4. Smart Camera: AI Image Recognition & Document OCR Scanner ---
    private val smartScanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short descriptive title for the scan or recognized item"),
            "category" to Schema.enumeration(
                values = listOf("STUDY", "HEALTH", "RECEIPT", "PERSONAL", "RECOGNITION"),
                description = "Best matching folder category"
            ),
            "extractedText" to Schema.string("Full transcribed OCR text if document/text is present, or detailed visual description"),
            "aiSummary" to Schema.string("Helpful concise summary or study/action takeaway")
        )
    )

    private fun smartScanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartScanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryScanModel by lazy {
        Firebase.ai.generativeModel(modelName = PRIMARY_MODEL, generationConfig = smartScanConfig(ThinkingLevel.LOW))
    }
    private val fallbackScanModel by lazy {
        Firebase.ai.generativeModel(modelName = FALLBACK_MODEL, generationConfig = smartScanConfig(ThinkingLevel.MINIMAL))
    }

    suspend fun analyzeSmartCameraImage(
        bitmap: Bitmap,
        scanMode: String,
        languageCode: String
    ): SmartCameraScanResult {
        val langHint = when (languageCode) {
            "so" -> "Write title and aiSummary in Somali (preserve original language inside extractedText)."
            "ar" -> "Write title and aiSummary in Arabic (preserve original language inside extractedText)."
            else -> "Write title and aiSummary in English."
        }
        val modePrompt = if (scanMode == "DOCUMENT_OCR") {
            "Perform accurate Document Scanning & OCR: transcribe all visible text cleanly into extractedText, classify category, and summarize key points in aiSummary."
        } else {
            "Perform AI Image Recognition: identify objects, context, or text in the image, describe details in extractedText, set category to RECOGNITION (or STUDY/HEALTH if appropriate), and write a helpful aiSummary."
        }
        val input = content {
            image(bitmap)
            text("$modePrompt\n$langHint")
        }

        val jsonStr = runWithFallback(primaryScanModel, fallbackScanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        return SmartCameraScanResult(
            title = obj.optString("title", "Scanned Item").take(120),
            category = obj.optString("category", "PERSONAL"),
            extractedText = obj.optString("extractedText", "").take(5000),
            aiSummary = obj.optString("aiSummary", "").take(1500)
        )
    }
}
