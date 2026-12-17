package com.example.dynamicisland.ai

import android.content.Context
import android.util.Log
import com.example.dynamicisland.model.RobotGesture
import com.example.dynamicisland.model.RobotMood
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

data class RobotAiResponse(
    val mood: RobotMood,
    val gesture: RobotGesture,
    val compactSpeech: String,
    val reply: String
)

/**
 * Gemini-powered assistant brain for the Dynamic Island robot companion ("ROBIT"),
 * using Firebase AI Logic. Jalur utama memakai gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 * agar respons cepat, dengan failover otomatis ke gemini-4-hydrogen (ThinkingLevel.LOW)
 * bila jalur cepat gagal atau kehabisan waktu.
 */
object RobotAssistantAiClient {

    private const val TAG = "RobotAssistantAi"
    private const val PRIMARY_TIMEOUT_MS = 12_000L
    private const val FALLBACK_TIMEOUT_MS = 25_000L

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
        "deadline exceeded"
    )

    private val robotResponseSchema = Schema.obj(
        properties = mapOf(
            "mood" to Schema.enumeration(
                values = listOf("HAPPY", "WAVE", "SPEAKING", "LOVE", "ALERT", "SLEEPY", "WATCHING"),
                description = "Ekspresi wajah robot yang paling cocok dengan isi jawaban"
            ),
            "gesture" to Schema.enumeration(
                values = listOf(
                    "WAVE",
                    "PEACE",
                    "HEART_FINGER",
                    "SALUTE",
                    "THUMBS_UP",
                    "CHEER",
                    "THINK_CHIN",
                    "POINT_UP",
                    "IDLE"
                ),
                description = "Animasi gerakan tangan robot yang beragam dan paling sesuai dengan konteks respons"
            ),
            "compactSpeech" to Schema.string(
                description = "Ucapan sangat singkat maksimal 22 karakter dalam Bahasa Indonesia untuk tampil di pil Dynamic Island"
            ),
            "reply" to Schema.string(
                description = "Jawaban asisten pribadi yang ramah, hangat, dan membantu dalam Bahasa Indonesia (maksimal 2-3 kalimat ringkas)"
            )
        )
    )

    private val smartReplySchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(
                    description = "Opsi balasan chat singkat maksimal 42 karakter, natural dan sopan sesuai konteks pesan"
                ),
                description = "Tepat 3 opsi balasan cepat yang berbeda nada (ramah, singkat, informatif)"
            )
        )
    )

    private val assistantInstruction: Content = content {
        text(
            "Kamu adalah ROBIT, asisten robot mini interaktif yang tinggal di Robit Island di sekitar kamera depan HP pengguna. " +
                "Wajahmu ada di kiri kamera dan tanganmu muncul saat berinteraksi di kanan kamera dengan beragam ekspresi gestur (melambai, peace, finger-heart, jempol, sorak, hormat, menunjuk). " +
                "Berbicaralah dengan gaya ramah, cerdas, ekspresif, dan ringkas dalam Bahasa Indonesia."
        )
    }

    private val smartReplyInstruction: Content = content {
        text(
            "Kamu adalah ROBIT, penyusun balasan chat cepat di Robit Island. " +
                "Buat tepat 3 variasi balasan singkat dan natural (maksimal 42 karakter per opsi) yang langsung siap dikirim ke pengirim pesan. " +
                "Ikuti bahasa pesan masuk (utamakan Bahasa Indonesia kasual sopan jika pesan berbahasa Indonesia, atau Inggris jika pesan berbahasa Inggris)."
        )
    }

    private fun buildConfig(level: ThinkingLevel, schema: Schema = robotResponseSchema) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Model cepat jadi jalur utama supaya jawaban muncul < 2 detik.
    // Model "thinking" hanya dipakai sebagai cadangan kalau jalur cepat gagal.
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL, robotResponseSchema),
            systemInstruction = assistantInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW, robotResponseSchema),
            systemInstruction = assistantInstruction
        )
    }

    private val primarySmartReplyModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL, smartReplySchema),
            systemInstruction = smartReplyInstruction
        )
    }

    private val fallbackSmartReplyModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW, smartReplySchema),
            systemInstruction = smartReplyInstruction
        )
    }

    private val conversationHistory = mutableListOf<Content>()

    suspend fun askRobot(
        context: Context?,
        userPrompt: String,
        deviceContextSummary: String
    ): Result<RobotAiResponse> {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pertanyaan tidak boleh kosong."))
        }

        if (context != null && !ensureFirebaseAndAppCheck(context)) {
            return Result.failure(
                IllegalStateException(
                    "Layanan Firebase AI belum terkonfigurasi di build APK ini. Pastikan app/google-services.json tersedia saat kompilasi."
                )
            )
        }

        val fullPrompt = "Konteks perangkat saat ini: $deviceContextSummary\nPermintaan pengguna: $cleanPrompt"
        return try {
            val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
                val historySnapshot = synchronized(conversationHistory) {
                    conversationHistory.takeLast(6).toList()
                }
                val chat = model.startChat(history = historySnapshot)
                val buffer = StringBuilder()
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("ROBIT tidak menerima jawaban dari model."))
            }

            val parsed = parseRobotJson(rawJson)
            synchronized(conversationHistory) {
                conversationHistory.add(content("user") { text(cleanPrompt) })
                conversationHistory.add(content("model") { text(parsed.reply) })
                while (conversationHistory.size > 10) {
                    conversationHistory.removeAt(0)
                }
            }
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "ROBIT request timed out after fallback", e)
            Result.failure(IllegalStateException("ROBIT kehabisan waktu merespons. Silakan coba lagi.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ROBIT assistant failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSmartReplies(
        context: Context?,
        appName: String,
        sender: String,
        messageText: String
    ): Result<List<String>> {
        if (context != null && !ensureFirebaseAndAppCheck(context)) {
            return Result.failure(
                IllegalStateException("Firebase AI belum terkonfigurasi pada build ini.")
            )
        }
        val cleanMessage = messageText.trim()
        if (cleanMessage.isEmpty()) {
            return Result.failure(IllegalArgumentException("Isi pesan kosong."))
        }

        val prompt = buildString {
            append("Aplikasi: ${appName.ifBlank { "Chat" }}\n")
            append("Pengirim: ${sender.ifBlank { "Kontak" }}\n")
            append("Pesan masuk: $cleanMessage\n")
            append("Berikan tepat 3 saran balasan cepat siap kirim.")
        }

        return try {
            val rawJson = runWithFallback(primarySmartReplyModel, fallbackSmartReplyModel) { model ->
                val response = model.generateContent(prompt)
                response.text.orEmpty()
            }
            val json = JSONObject(rawJson)
            val arr = json.optJSONArray("replies")
            val parsed = mutableListOf<String>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim().take(48)
                    if (item.isNotEmpty() && !parsed.contains(item)) {
                        parsed.add(item)
                    }
                }
            }
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("Saran balasan kosong dari AI."))
            } else {
                Result.success(parsed.take(3))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Smart Reply generation failed", e)
            Result.failure(e)
        }
    }

    private fun parseRobotJson(jsonString: String): RobotAiResponse {
        val json = JSONObject(jsonString)
        val moodStr = json.optString("mood", "SPEAKING").uppercase()
        val gestureStr = json.optString("gesture", "WAVE").uppercase()
        val compact = json.optString("compactSpeech", "Siap membantu!")
            .trim()
            .take(24)
            .ifBlank { "Siap membantu!" }
        val reply = json.optString("reply", "Aku ROBIT, siap membantu!").trim()
            .ifBlank { "Aku ROBIT, siap membantu!" }

        val mood = RobotMood.entries.firstOrNull { it.name == moodStr } ?: RobotMood.SPEAKING
        val gesture = RobotGesture.entries.firstOrNull { it.name == gestureStr } ?: RobotGesture.WAVE
        return RobotAiResponse(
            mood = mood,
            gesture = gesture,
            compactSpeech = compact,
            reply = reply
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
