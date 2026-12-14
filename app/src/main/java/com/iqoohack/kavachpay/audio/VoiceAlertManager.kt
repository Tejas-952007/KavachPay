package com.iqoohack.kavachpay.audio

import android.content.Context
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.iqoohack.kavachpay.domain.AppLanguage
import com.iqoohack.kavachpay.domain.RiskLevel
import com.iqoohack.kavachpay.domain.RiskResult
import java.util.Locale

class VoiceAlertManager(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
    }

    fun playAlert(result: RiskResult, language: AppLanguage, chimeOnly: Boolean = false) {
        vibrateForRisk(result.level)

        val resName = if (chimeOnly) {
            when (result.level) {
                RiskLevel.HIGH -> "sfx_danger"
                RiskLevel.CAUTION -> "sfx_caution"
                RiskLevel.SAFE -> "sfx_safe"
            }
        } else {
            val category = when {
                result.level == RiskLevel.HIGH -> "danger"
                result.isHighNewPayeeTxn -> "high_txn"
                result.level == RiskLevel.CAUTION -> "caution"
                else -> "safe"
            }
            "alert_${category}_${language.code}"
        }

        val resId = context.resources.getIdentifier(resName, "raw", context.packageName)

        if (resId != 0) {
            stopCurrentAudio()
            mediaPlayer = MediaPlayer.create(context, resId)?.apply {
                setOnCompletionListener { mp ->
                    mp.release()
                    if (mediaPlayer === mp) mediaPlayer = null
                }
                start()
            }
            return
        }

        if (!chimeOnly && ttsReady) {
            val locale = when (language) {
                AppLanguage.MARATHI -> Locale("mr", "IN")
                AppLanguage.HINDI -> Locale("hi", "IN")
                AppLanguage.TAMIL -> Locale("ta", "IN")
                AppLanguage.ENGLISH -> Locale("en", "IN")
            }
            tts?.language = locale
            val fallbackText = result.signals.firstOrNull()?.reasonFor(language) ?: "QR check complete."
            tts?.speak(fallbackText, TextToSpeech.QUEUE_FLUSH, null, "kavach_alert")
        }
    }

    private fun vibrateForRisk(level: RiskLevel) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        val pattern = when (level) {
            RiskLevel.HIGH -> longArrayOf(0, 180, 80, 180, 80, 280)
            RiskLevel.CAUTION -> longArrayOf(0, 140, 80, 140)
            RiskLevel.SAFE -> longArrayOf(0, 60)
        }
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    fun stopCurrentAudio() {
        mediaPlayer?.let {
            if (it.isPlaying) it.stop()
            it.release()
        }
        mediaPlayer = null
    }

    fun release() {
        stopCurrentAudio()
        tts?.shutdown()
        tts = null
    }
}
