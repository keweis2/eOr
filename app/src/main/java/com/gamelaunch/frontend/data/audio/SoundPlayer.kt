package com.gamelaunch.frontend.data.audio

import android.media.AudioManager
import android.media.ToneGenerator
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight onboarding sound + haptics. Uses the system ToneGenerator (STREAM_MUSIC, so it's
 * silent when the device is muted) and [Haptics] — no bundled audio assets required. Swap in
 * res/raw SoundPool clips later if you want richer SFX.
 */
@Singleton
class SoundPlayer @Inject constructor(
    private val haptics: Haptics
) {
    private val tone by lazy {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 70) }.getOrNull()
    }

    /** A small tick when advancing a step. */
    fun step() {
        runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 60) }
        haptics.buzz(0, 18)
    }

    /** A friendly acknowledgement — e.g. "found your games". */
    fun found() {
        runCatching { tone?.startTone(ToneGenerator.TONE_PROP_ACK, 160) }
        haptics.buzz(0, 25)
    }

    /** The big finish. */
    fun celebrate() {
        runCatching { tone?.startTone(ToneGenerator.TONE_PROP_ACK, 250) }
        haptics.buzz(0, 40, 60, 40, 70, 110)
    }
}
