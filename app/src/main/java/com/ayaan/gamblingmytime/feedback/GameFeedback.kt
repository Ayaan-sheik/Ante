package com.ayaan.gamblingmytime.feedback

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Small haptics + tone helper for the casino games — no bundled audio assets needed, everything
 * is synthesized via [Vibrator]/[VibrationEffect] and [ToneGenerator]. Every call is gated by
 * [enabled] (wired to `SettingsStore.soundHapticsEnabled`) so the caller doesn't need an `if`.
 * All calls are fire-and-forget and swallow failures (some emulators/devices lack a vibrator or
 * refuse ToneGenerator briefly under contention) — feedback is polish, never load-bearing.
 */
object GameFeedback {

    /** Short double-buzz + a cheerful high tone. */
    fun win(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibratePattern(context, longArrayOf(0, 60, 80, 60))
        playTone(ToneGenerator.TONE_PROP_ACK, 150)
    }

    /** One long buzz + a low tone. */
    fun loss(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibratePattern(context, longArrayOf(0, 350))
        playTone(ToneGenerator.TONE_PROP_NACK, 250)
    }

    /** Heavy triple-buzz + descending tones — the "you're done" sting. */
    fun bust(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibratePattern(context, longArrayOf(0, 200, 100, 200, 100, 300))
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 200)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching {
                    tg.startTone(ToneGenerator.TONE_CDMA_LOW_L, 200)
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                        { runCatching { tg.release() } },
                        300
                    )
                }
            }, 250)
        }
    }

    /** Tiny tick for card deals/flips/spins. */
    fun tick(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibratePattern(context, longArrayOf(0, 20))
        playTone(ToneGenerator.TONE_PROP_BEEP, 40)
    }

    private fun vibratePattern(context: Context, pattern: LongArray) {
        runCatching {
            val vibrator = vibratorFrom(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }

    private fun vibratorFrom(context: Context): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun playTone(tone: Int, durationMs: Int) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tg.startTone(tone, durationMs)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                { runCatching { tg.release() } },
                durationMs + 50L
            )
        }
    }
}
