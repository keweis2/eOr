package com.gamelaunch.frontend.ui.theme.grid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GlideMotionTest {
    private val frame = 1000f / 60f

    private fun GlideMotion.run(): List<Float> = buildList { while (!done) add(advance(frame)) }

    @Test fun aSinglePressLandsExactlyOnTheRow() {
        for (distance in listOf(268f, -268f, 3f)) {
            val moves = GlideMotion().apply { settle(distance) }.run()
            assertEquals(distance, moves.sum(), 0.01f)
            assertTrue("never moves backwards", moves.all { it * distance >= 0f })
        }
    }

    @Test fun holdingKeepsMovingAtASteadySpeed() {
        val row = 268f
        val motion = GlideMotion()
        var position = 0f
        var target = 0f
        var sinceStep = 0f
        val moves = mutableListOf<Float>()
        target += row
        motion.cruise(target - position, 75f)
        repeat(180) {
            sinceStep += frame
            if (sinceStep >= 75f) { // a held step, seen on the next frame
                sinceStep -= 75f
                target += row
                motion.cruise(target - position, 75f)
            }
            motion.advance(frame).let { position += it; moves += it }
        }
        val steady = moves.drop(30)
        val average = steady.average().toFloat()
        assertEquals(row / 75f * frame, average, 1f)
        assertTrue("no stops or jumps", steady.all { abs(it - average) < average * 0.25f })
        assertTrue("stays within two rows of the selection", target - position < row * 2)
    }

    @Test fun aShortFirstStepDoesNotRushTheScroll() {
        val short = GlideMotion().apply { cruise(268f, 40f) }
        val normal = GlideMotion().apply { cruise(268f, 75f) }
        assertEquals(normal.advance(frame), short.advance(frame), 0f)
    }

    @Test fun aLateStepWaitsOnTheRowAndThenCarriesOn() {
        val row = 268f
        val motion = GlideMotion()
        var position = 0f
        var target = 0f
        for (gap in listOf(75, 75, 75, 240, 75, 75)) {
            target += row
            motion.cruise(target - position, gap.toFloat())
            repeat(gap / 15) { position += motion.advance(15f) }
            assertTrue("never runs past the selection", position <= target + 0.01f)
        }
        assertTrue(motion.velocity > 0f)
    }

    @Test fun lettingGoEasesOutWithoutOvershooting() {
        for (left in listOf(60f, 268f, 400f)) {
            val motion = GlideMotion().apply { cruise(268f, 75f); advance(frame) }
            motion.settle(left)
            val moves = motion.run()
            assertEquals(left, moves.sum(), 0.01f)
            assertTrue(moves.all { it >= -0.01f })
            assertEquals(0f, motion.velocity, 0f)
        }
    }

    @Test fun turningAroundStartsFromRest() {
        val motion = GlideMotion().apply { cruise(268f, 75f); advance(frame) }
        motion.settle(-268f)
        assertEquals(-268f, motion.run().sum(), 0.01f)
    }
}
