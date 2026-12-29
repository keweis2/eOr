package com.gamelaunch.frontend

import com.gamelaunch.frontend.ui.dualscreen.FloatPose
import com.gamelaunch.frontend.ui.dualscreen.floatPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TopScreenFloatTest {
    @Test fun `starts at rest`() = assertEquals(FloatPose.Rest, floatPose(0.0))

    @Test fun `never jumps between frames`() {
        var last = FloatPose.Rest
        for (frame in 1..60 * 60) {
            val pose = floatPose(frame / 60.0)
            assertTrue(abs(pose.turn - last.turn) < 0.5f)
            assertTrue(abs(pose.nod - last.nod) < 0.5f)
            assertTrue(abs(pose.lift - last.lift) < 0.05f)
            last = pose
        }
    }

    @Test fun `stays within its limits after an hour`() {
        for (step in 0..600) {
            val pose = floatPose(3600 + step / 10.0)
            assertTrue(abs(pose.turn) <= 20f && abs(pose.nod) <= 5f && abs(pose.lift) <= 1f)
        }
    }
}
