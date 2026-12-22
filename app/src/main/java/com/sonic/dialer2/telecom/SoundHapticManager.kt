package com.sonic.dialer2.telecom

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sonic.dialer2.data.SoundHapticSpec
import com.sonic.dialer2.data.VibrationPatternKind

/**
 * Genuine Android ToneGenerator + Vibrator + RingtoneManager picker helper.
 * Respects system ringer mode and never modifies global system settings without user consent.
 */
class SoundHapticManager(private val context: Context) {

    private var toneGenerator: ToneGenerator? = null

    fun playKeyTone(digit: String, spec: SoundHapticSpec) {
        if (!spec.keypadSoundEnabled) return
        val tone = when (digit) {
            "0" -> ToneGenerator.TONE_DTMF_0
            "1" -> ToneGenerator.TONE_DTMF_1
            "2" -> ToneGenerator.TONE_DTMF_2
            "3" -> ToneGenerator.TONE_DTMF_3
            "4" -> ToneGenerator.TONE_DTMF_4
            "5" -> ToneGenerator.TONE_DTMF_5
            "6" -> ToneGenerator.TONE_DTMF_6
            "7" -> ToneGenerator.TONE_DTMF_7
            "8" -> ToneGenerator.TONE_DTMF_8
            "9" -> ToneGenerator.TONE_DTMF_9
            "*" -> ToneGenerator.TONE_DTMF_S
            "#" -> ToneGenerator.TONE_DTMF_P
            else -> return
        }
        runCatching {
            val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_DTMF, 65).also { toneGenerator = it }
            tg.startTone(tone, 80)
        }
    }

    fun playButtonClick(spec: SoundHapticSpec) {
        if (!spec.buttonSoundEnabled) return
        runCatching {
            val am = context.getSystemService(AudioManager::class.java)
            am?.playSoundEffect(AudioManager.FX_KEY_CLICK)
        }
    }

    fun triggerHaptic(spec: SoundHapticSpec) {
        if (!spec.vibrationEnabled) return
        val amp = (spec.hapticIntensity.coerceIn(0.1f, 1f) * 255f).toInt().coerceIn(1, 255)
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            } ?: return

            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (spec.vibrationPattern) {
                    VibrationPatternKind.CRISP -> VibrationEffect.createOneShot(18L, amp)
                    VibrationPatternKind.SOFT -> VibrationEffect.createOneShot(32L, (amp * 0.55f).toInt().coerceAtLeast(1))
                    VibrationPatternKind.DOUBLE -> VibrationEffect.createWaveform(longArrayOf(0, 18, 45, 22), intArrayOf(0, amp, 0, amp), -1)
                    VibrationPatternKind.PULSE -> VibrationEffect.createWaveform(longArrayOf(0, 26, 40, 26, 40, 26), intArrayOf(0, amp, 0, (amp * 0.7f).toInt().coerceAtLeast(1), 0, amp), -1)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(20L)
            }
        }
    }

    fun buildRingtonePickerIntent(currentUri: String?, isNotification: Boolean): Intent {
        val type = if (isNotification) RingtoneManager.TYPE_NOTIFICATION else RingtoneManager.TYPE_RINGTONE
        return Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, if (isNotification) "Choose Notification Sound" else "Choose Call Ringtone")
            if (!currentUri.isNullOrBlank()) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(currentUri))
            }
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
