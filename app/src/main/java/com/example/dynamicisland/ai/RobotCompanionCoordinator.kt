package com.example.dynamicisland.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.RobotGesture
import com.example.dynamicisland.model.RobotMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/**
 * Coordinates the interactive Robit Island AI companion ("ROBIT") across both
 * the floating overlay service and the Compose settings dashboard:
 * - Expressive face/hand responses
 * - Gemini AI Smart Replies for notifications
 * - Optional Text-To-Speech voice output
 */
object RobotCompanionCoordinator {

    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var appContext: Context? = null
    private var askJob: Job? = null
    private var smartReplyJob: Job? = null
    private var speechLingerJob: Job? = null
    private var greetCount = 0

    @Volatile
    private var textToSpeech: TextToSpeech? = null
    @Volatile
    private var ttsReady: Boolean = false
    @Volatile
    private var pendingTtsLine: String? = null

    fun init(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContext = appCtx
        ensureFirebaseAndAppCheck(appCtx)
        ensureTtsInitialized(appCtx)
    }

    fun patRobot() {
        val nextCount = IslandStateBus.robotState.value.petCount + 1
        val messages = listOf(
            "Hehe geli! Aku ROBIT, siap mantau & bantu kamu kapan saja.",
            "Makasih udah elus! Semangat terus aktivitasnya ya!",
            "Yeay! Energi ROBIT penuh 100% buat nemenin kamu!",
            "Halo bos! Ada yang mau ditanyain atau dibantu ROBIT?"
        )
        val patGestures = listOf(
            RobotGesture.HEART_FINGER,
            RobotGesture.CHEER,
            RobotGesture.PEACE,
            RobotGesture.THUMBS_UP
        )
        val shortLines = listOf(
            "Hehe makasih ♥",
            "Semangat ya!",
            "Peace bos ✌️",
            "ROBIT 100%!"
        )
        val idx = nextCount % messages.size
        IslandStateBus.updateRobotState { current ->
            current.copy(
                mood = if (idx == 0) RobotMood.LOVE else RobotMood.HAPPY,
                gesture = patGestures[idx],
                compactSpeech = shortLines[idx],
                isSpeaking = true,
                fullReply = messages[idx],
                aiError = null,
                petCount = nextCount
            )
        }
        speakIfEnabled(messages[idx])
        scheduleCompactSpeechReset(4500L)
    }

    fun triggerLocalGreeting() {
        greetCount++
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val battery = IslandStateBus.batteryState.value
        val greeting = when (hour) {
            in 4..10 -> "Selamat pagi!"
            in 11..14 -> "Selamat siang!"
            in 15..18 -> "Selamat sore!"
            else -> "Selamat malam!"
        }
        val greetGestures = listOf(
            RobotGesture.WAVE,
            RobotGesture.SALUTE,
            RobotGesture.PEACE
        )
        val media = IslandStateBus.activeMedia.value
        val detail = buildString {
            append("$greeting Aku ROBIT. Baterai saat ini ${battery.level}%")
            if (battery.isCharging) append(" (sedang mengisi)")
            append(". ")
            if (media != null && media.isPlaying) {
                append("Lagi asyik dengar ${media.title} ya!")
            } else {
                append("Ketuk atau ketik pertanyaan apa saja ke ROBIT.")
            }
        }
        IslandStateBus.updateRobotState { current ->
            current.copy(
                mood = RobotMood.WAVE,
                gesture = greetGestures[greetCount % greetGestures.size],
                compactSpeech = greeting,
                isSpeaking = true,
                fullReply = detail,
                aiError = null
            )
        }
        speakIfEnabled(detail)
        scheduleCompactSpeechReset(4500L)
    }

    fun notifyPomodoroReminder(finishedPhase: com.example.dynamicisland.model.PomodoroPhase, cycle: Int) {
        val (mood, gesture, compact, full) = when (finishedPhase) {
            com.example.dynamicisland.model.PomodoroPhase.FOCUS -> QuadValues(
                RobotMood.HAPPY,
                RobotGesture.CHEER,
                "Waktunya istirahat!",
                "Sesi fokus $cycle selesai! Regangkan bahu, istirahatkan mata sejenak, dan minum air putih ya."
            )
            com.example.dynamicisland.model.PomodoroPhase.SHORT_BREAK,
            com.example.dynamicisland.model.PomodoroPhase.LONG_BREAK -> QuadValues(
                RobotMood.WAVE,
                RobotGesture.THUMBS_UP,
                "Siap fokus lagi?",
                "Istirahat cukup! ROBIT siap menemanimu kembali ke sesi fokus berikutnya."
            )
            com.example.dynamicisland.model.PomodoroPhase.NONE -> QuadValues(
                RobotMood.ALERT,
                RobotGesture.POINT_UP,
                "Timer selesai!",
                "Waktu hitung mundur sudah habis! ROBIT siap menerima instruksi berikutnya."
            )
        }
        IslandStateBus.updateRobotState { current ->
            current.copy(
                mood = mood,
                gesture = gesture,
                compactSpeech = compact,
                isSpeaking = true,
                fullReply = full,
                aiError = null
            )
        }
        speakIfEnabled(full)
        scheduleCompactSpeechReset(6500L)
    }

    fun notifyBatteryThresholdAlert(isLow: Boolean, levelPercent: Int) {
        val (mood, gesture, compact, full) = if (isLow) {
            QuadValues(
                RobotMood.ALERT,
                RobotGesture.POINT_UP,
                "Baterai $levelPercent%!",
                "Perhatian! Daya baterai tinggal $levelPercent%. Yuk colokkan pengisi daya atau aktifkan hemat baterai."
            )
        } else {
            QuadValues(
                RobotMood.HAPPY,
                RobotGesture.THUMBS_UP,
                "Baterai Penuh!",
                "Baterai sudah penuh $levelPercent%! Kamu bisa mencabut charger agar sel baterai tetap awet."
            )
        }
        IslandStateBus.updateRobotState { current ->
            current.copy(
                mood = mood,
                gesture = gesture,
                compactSpeech = compact,
                isSpeaking = true,
                fullReply = full,
                aiError = null
            )
        }
        speakIfEnabled(full)
        scheduleCompactSpeechReset(6000L)
    }

    private data class QuadValues(
        val mood: RobotMood,
        val gesture: RobotGesture,
        val compact: String,
        val full: String
    )

    fun askRobot(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        askJob?.cancel()
        speechLingerJob?.cancel()

        appContext?.let {
            ensureFirebaseAndAppCheck(it)
            ensureTtsInitialized(it)
        }

        IslandStateBus.updateRobotState { current ->
            current.copy(
                mood = RobotMood.THINKING,
                gesture = RobotGesture.THINK_CHIN,
                compactSpeech = "ROBIT mikir…",
                isSpeaking = true,
                lastUserPrompt = clean,
                isAiThinking = true,
                aiError = null
            )
        }

        val deviceContext = buildDeviceContextSummary()
        askJob = coordinatorScope.launch {
            try {
                val result = RobotAssistantAiClient.askRobot(appContext, clean, deviceContext)
                result.onSuccess { ai ->
                    IslandStateBus.updateRobotState { current ->
                        current.copy(
                            mood = ai.mood,
                            gesture = if (ai.gesture == RobotGesture.IDLE) RobotGesture.POINT_UP else ai.gesture,
                            compactSpeech = ai.compactSpeech,
                            isSpeaking = true,
                            fullReply = ai.reply,
                            isAiThinking = false,
                            aiError = null
                        )
                    }
                    speakIfEnabled(ai.reply)
                    scheduleCompactSpeechReset(6000L)
                }.onFailure { err ->
                    val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Gagal menghubungi ROBIT AI."
                    IslandStateBus.updateRobotState { current ->
                        current.copy(
                            mood = RobotMood.ALERT,
                            gesture = RobotGesture.IDLE,
                            compactSpeech = "Koneksi gagal",
                            isSpeaking = false,
                            isAiThinking = false,
                            aiError = errMsg
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun requestSmartRepliesForNotification(notification: IslandNotification) {
        if (notification.isGeneratingAiReplies) return
        val key = notification.key
        appContext?.let { ensureFirebaseAndAppCheck(it) }

        smartReplyJob?.cancel()
        IslandStateBus.updateNotificationSmartReplies(
            notificationKey = key,
            replies = notification.aiReplies,
            isGenerating = true,
            error = null
        )

        smartReplyJob = coordinatorScope.launch {
            try {
                val result = RobotAssistantAiClient.generateSmartReplies(
                    context = appContext,
                    appName = notification.appName,
                    sender = notification.title,
                    messageText = notification.text
                )
                result.onSuccess { suggestions ->
                    IslandStateBus.updateNotificationSmartReplies(
                        notificationKey = key,
                        replies = suggestions,
                        isGenerating = false,
                        error = null
                    )
                }.onFailure { err ->
                    IslandStateBus.updateNotificationSmartReplies(
                        notificationKey = key,
                        replies = emptyList(),
                        isGenerating = false,
                        error = err.localizedMessage ?: "Gagal membuat saran AI."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun stopSpeakingVoice() {
        pendingTtsLine = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
            // Safe cleanup when TTS is detached.
        }
    }

    private fun ensureTtsInitialized(context: Context) {
        if (textToSpeech != null) return
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    val engine = textToSpeech
                    val idLocale = Locale("id", "ID")
                    val langResult = engine?.setLanguage(idLocale)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine?.language = Locale.getDefault()
                    }
                    pendingTtsLine?.let { queued ->
                        pendingTtsLine = null
                        engine?.speak(queued, TextToSpeech.QUEUE_FLUSH, null, "robit_reply")
                    }
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    private fun speakIfEnabled(text: String) {
        val ctx = appContext ?: return
        val enabled = IslandPreferencesRepository.getInstance(ctx).settings.value.robitVoiceEnabled
        if (!enabled) return
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        ensureTtsInitialized(ctx)
        if (ttsReady) {
            try {
                textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "robit_reply")
            } catch (_: Exception) {
                // Ignore audio focus edge cases.
            }
        } else {
            pendingTtsLine = cleanText
        }
    }

    fun scheduleCompactSpeechReset(delayMs: Long = 4500L) {
        speechLingerJob?.cancel()
        speechLingerJob = coordinatorScope.launch {
            delay(delayMs)
            IslandStateBus.updateRobotState { current ->
                if (current.isAiThinking) {
                    current
                } else {
                    current.copy(
                        isSpeaking = false,
                        mood = if (current.mood == RobotMood.SPEAKING ||
                            current.mood == RobotMood.LOVE ||
                            current.mood == RobotMood.WAVE ||
                            current.mood == RobotMood.HAPPY
                        ) {
                            RobotMood.WATCHING
                        } else {
                            current.mood
                        },
                        // Always tuck hand away after an interaction ends
                        gesture = RobotGesture.IDLE
                    )
                }
            }
        }
    }

    private fun buildDeviceContextSummary(): String {
        val battery = IslandStateBus.batteryState.value
        val media = IslandStateBus.activeMedia.value
        val timer = IslandStateBus.timerState.value
        val nav = IslandStateBus.activeNavigation.value
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return buildString {
            append(String.format("Jam lokal %02d:%02d, ", hour, minute))
            append("baterai ${battery.level}% (${if (battery.isCharging) "mengisi: ${battery.chargeSource}" else "tidak mengisi"}), ")
            if (media != null) {
                append("media: ${media.title} oleh ${media.artist} (${if (media.isPlaying) "diputar" else "dijeda"}), ")
            } else {
                append("tidak ada musik diputar, ")
            }
            if (nav.isActive) {
                append("navigasi aktif: ${nav.instruction} (${nav.distanceOrEta}), ")
            }
            if (timer.isActive) {
                append("timer aktif ${timer.label} sisa ${timer.formattedRemaining}.")
            } else {
                append("tidak ada timer berjalan.")
            }
        }
    }
}
