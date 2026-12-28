package com.gamelaunch.frontend.data.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Small buzzes for the moments that matter. Silent when the player turned vibration off in eOr or
 * touch vibration off in Android, and on devices without a motor.
 */
@Singleton
class Haptics @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) {
    @Suppress("DEPRECATION")
    private val vibrator by lazy { context.getSystemService(Vibrator::class.java) }

    /** Starting a game: one firm bump. */
    suspend fun play() = buzzIfOn(0, 35)

    /** Adding a favorite: a quick heartbeat. Removing one: a single light tick. */
    suspend fun favorite(added: Boolean) = if (added) buzzIfOn(0, 18, 70, 28) else buzzIfOn(0, 12)

    private suspend fun buzzIfOn(vararg pattern: Long) {
        val on = runCatching { settingsRepository.vibration.first() }.getOrDefault(false)
        if (on) buzz(*pattern)
    }

    /** [pattern] alternates wait and buzz times in milliseconds, starting with a wait. */
    @Suppress("DEPRECATION")
    fun buzz(vararg pattern: Long) {
        runCatching {
            val touchVibration =
                Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
            val v = vibrator?.takeIf { touchVibration && it.hasVibrator() } ?: return
            // VibrationEffect is Android 8+; older versions use the legacy call.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else v.vibrate(pattern, -1)
        }
    }
}
