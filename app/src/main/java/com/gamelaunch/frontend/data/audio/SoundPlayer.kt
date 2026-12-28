package com.gamelaunch.frontend.data.audio

import javax.inject.Inject
import javax.inject.Singleton

/** Setup's feedback: a menu sound and a small buzz for each moment. */
@Singleton
class SoundPlayer @Inject constructor(
    private val sounds: UiSounds,
    private val haptics: Haptics
) {
    /** A small tick when advancing a step. */
    fun step() {
        sounds.play(UiSound.OPEN)
        haptics.buzz(0, 18)
    }

    /** A friendly acknowledgement — e.g. "found your games". */
    fun found() {
        sounds.play(UiSound.FAVORITE)
        haptics.buzz(0, 25)
    }

    /** The big finish. */
    fun celebrate() {
        sounds.play(UiSound.PLAY)
        haptics.buzz(0, 40, 60, 40, 70, 110)
    }
}
