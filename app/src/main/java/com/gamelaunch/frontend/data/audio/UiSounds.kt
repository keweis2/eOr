package com.gamelaunch.frontend.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import android.view.KeyEvent
import com.gamelaunch.frontend.BuildConfig
import com.gamelaunch.frontend.R
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class UiSound(val res: Int) {
    MOVE(R.raw.ui_move), OPEN(R.raw.ui_open), BACK(R.raw.ui_back),
    FAVORITE(R.raw.ui_favorite), PLAY(R.raw.ui_play)
}

/** The sound a button makes on a page that reacts to it; null for buttons without one. */
fun uiSoundFor(keyCode: Int): UiSound? = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> UiSound.MOVE
    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_BUTTON_START -> UiSound.OPEN
    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> UiSound.BACK
    else -> null
}

/**
 * eOr's menu sounds: short marimba notes made for eOr (res/raw/ui_*.wav). They follow the media
 * volume and never pause other audio. Off when the player turned them off in Settings.
 */
@Singleton
class UiSounds @Inject constructor(
    @ApplicationContext private val context: Context,
    settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Silent until the setting has been read, so someone who turned sounds off never hears one.
    private var enabled = false
    private var pendingOpen: Job? = null
    private var playStream = 0

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val ids = UiSound.entries.associateWith { pool.load(context, it.res, 1) }

    init {
        scope.launch { settingsRepository.menuSounds.collect { enabled = it } }
    }

    fun play(sound: UiSound) {
        scope.launch {
            pendingOpen?.cancel()
            // A also starts games: wait a moment so PLAY can replace OPEN instead of overlapping it.
            if (sound == UiSound.OPEN) pendingOpen = launch { delay(OPEN_DELAY_MS); start(sound) }
            else start(sound)
        }
    }

    /** The game didn't start after all: cut its tune short; the message that opens gets its own sound. */
    fun launchFailed() {
        scope.launch {
            pool.stop(playStream)
            play(UiSound.OPEN)
        }
    }

    /** A button press the page reacted to. Held buttons sound once, so fast scrolling stays quiet. */
    fun onKey(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) uiSoundFor(event.keyCode)?.let(::play)
    }

    private fun start(sound: UiSound) {
        if (!enabled) return
        val stream = ids[sound]?.let { pool.play(it, VOLUME, VOLUME, 1, 0, 1f) } ?: return
        if (sound == UiSound.PLAY) playStream = stream
        if (BuildConfig.DEBUG) Log.d("UiSounds", "$sound stream=$stream")
    }

    private companion object {
        const val OPEN_DELAY_MS = 50L

        /** For the whole set, so the sounds keep their balance. About 3 dB below the recordings. */
        const val VOLUME = 0.7f
    }
}
