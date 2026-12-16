package com.example.dynamicisland.ai

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.IslandCommand
import java.util.Locale

/**
 * Translucent speech-capture bridge activity launched when tapping ROBIT's Mic button
 * in the floating overlay or settings dashboard. Uses the system speech recognizer
 * intent so the app avoids background microphone FGS crashes and broad permissions.
 */
class RobitVoiceCaptureActivity : ComponentActivity() {

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                RobotCompanionCoordinator.init(this)
                RobotCompanionCoordinator.askRobot(spoken)
                IslandStateBus.sendOverlayCommand(IslandCommand.OpenRobotAssistant)
            }
        }
        finish()
        overridePendingTransition(0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("id", "ID").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Tanyakan sesuatu ke ROBIT…")
        }
        try {
            speechLauncher.launch(speechIntent)
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Pengenalan suara sistem tidak tersedia di perangkat ini.",
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, RobitVoiceCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            context.startActivity(intent)
        }
    }
}
