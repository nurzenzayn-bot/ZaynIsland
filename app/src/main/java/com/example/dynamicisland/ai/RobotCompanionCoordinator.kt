package com.example.dynamicisland.ai

import android.content.Context
import com.example.dynamicisland.data.IslandStateBus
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

/**
 * Coordinates the interactive Dynamic Island robot companion ("Nova") across both
 * the floating overlay service and the Compose settings dashboard.
 * Keeps the robot hand tucked away (IDLE) when passive and shows varied expressive
 * hand animations strictly during active interactions.
 */
object RobotCompanionCoordinator {

    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var appContext: Context? = null
    private var askJob: Job? = null
    private var speechLingerJob: Job? = null
    private var greetCount = 0

    fun init(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContext = appCtx
        ensureFirebaseAndAppCheck(appCtx)
    }

    fun patRobot() {
        val nextCount = IslandStateBus.robotState.value.petCount + 1
        val messages = listOf(
            "Hehe geli! Aku selalu mantau & siap bantu kamu.",
            "Makasih udah elus! Semangat terus aktivitasnya ya!",
            "Yeay! Energi robotku penuh 100% buat nemenin kamu!",
            "Halo bos! Ada yang mau ditanyain atau dibantu?"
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
            "Mantap 100%!"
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
            append("$greeting Baterai saat ini ${battery.level}%")
            if (battery.isCharging) append(" (sedang mengisi)")
            append(". ")
            if (media != null && media.isPlaying) {
                append("Lagi asyik dengar ${media.title} ya!")
            } else {
                append("Ketuk atau ketik pertanyaan apa saja ke aku.")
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
        scheduleCompactSpeechReset(4500L)
    }

    fun askRobot(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        askJob?.cancel()
        speechLingerJob?.cancel()

        appContext?.let { ensureFirebaseAndAppCheck(it) }

        IslandStateBus.updateRobotState { current ->
            current.copy(
                mood = RobotMood.THINKING,
                gesture = RobotGesture.THINK_CHIN,
                compactSpeech = "Bentar mikir…",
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
                    scheduleCompactSpeechReset(6000L)
                }.onFailure { err ->
                    val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Gagal menghubungi asisten AI."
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
            if (timer.isActive) {
                append("timer aktif ${timer.label} sisa ${timer.formattedRemaining}.")
            } else {
                append("tidak ada timer berjalan.")
            }
        }
    }
}
