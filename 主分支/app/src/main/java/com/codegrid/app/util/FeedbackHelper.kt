package com.codegrid.app.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 扫码反馈：提示音 + 震动。开关由设置页控制。
 */
class FeedbackHelper(context: Context) {

    private val appContext = context.applicationContext
    private val vibrator: Vibrator? = getVibrator(appContext)

    // ToneGenerator 初始化较慢，做成懒加载并复用。
    private val toneGenerator: ToneGenerator? by lazy {
        try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
        } catch (_: Exception) {
            null
        }
    }

    fun success(sound: Boolean, vibrate: Boolean) {
        if (sound) playTone(ToneGenerator.TONE_PROP_BEEP, 120)
        if (vibrate) vibrate(40L)
    }

    fun error(sound: Boolean, vibrate: Boolean) {
        if (sound) playTone(ToneGenerator.TONE_PROP_NACK, 250)
        if (vibrate) vibrate(longArrayOf(0, 80, 60, 80), -1)
    }

    /** 出库成功时更短的「滴」声。 */
    fun beep(sound: Boolean, vibrate: Boolean) {
        if (sound) playTone(ToneGenerator.TONE_PROP_BEEP2, 90)
        if (vibrate) vibrate(30L)
    }

    private fun playTone(tone: Int, durationMs: Int) {
        try {
            toneGenerator?.startTone(tone, durationMs)
        } catch (_: Exception) {
        }
    }

    private fun vibrate(durationMs: Long) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun vibrate(pattern: LongArray, repeat: Int) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, repeat))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, repeat)
            }
        } catch (_: Exception) {
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }
}
