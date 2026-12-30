package io.github.vimlinuz.kyro

import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View

// Some devices acknowledge CLOCK_TICK without driving the motor.
@Suppress("DEPRECATION")
internal class GestureHaptics(
    private val view: View,
) {
    private val motor by lazy { view.context.getSystemService(Vibrator::class.java) }
    private val missingTick by lazy {
        Build.VERSION.SDK_INT >= 30 &&
            motor?.areEffectsSupported(VibrationEffect.EFFECT_TICK)?.firstOrNull() == Vibrator.VIBRATION_EFFECT_SUPPORT_NO
    }
    private val pulse by lazy { VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE) }
    private var lastPulse = 0L

    fun tick() {
        if (!view.isHapticFeedbackEnabled || !view.isAttachedToWindow) return
        if (!missingTick && view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)) return
        val now = SystemClock.uptimeMillis()
        if (now - lastPulse < 48) return
        if (Settings.System.getInt(view.context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0) == 0) return
        val vibrator = motor ?: return
        lastPulse = now
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(pulse, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            vibrator.vibrate(pulse, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
        }
    }
}
