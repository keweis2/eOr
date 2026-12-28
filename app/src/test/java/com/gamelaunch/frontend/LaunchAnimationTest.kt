package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.lockedmode.LockedModeRepository
import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.usecase.LaunchGameUseCase
import com.gamelaunch.frontend.launcher.EmulatorLauncher
import com.gamelaunch.frontend.ui.launch.LaunchAnimation
import com.gamelaunch.frontend.ui.launch.LaunchCover
import com.gamelaunch.frontend.ui.launch.LaunchCovers
import com.gamelaunch.frontend.ui.launch.growth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class LaunchAnimationTest {
    private val game = Game(id = 1, title = "Mario", romPath = "/mario.gb", romFilename = "mario.gb", platformId = "gb")

    private fun animation(enabled: Boolean = true, load: suspend () -> LaunchCover?) =
        LaunchAnimation(object : LaunchCovers(mock(), mock()) {
            override suspend fun load(game: Game) = load()
        }).also { it.enabled = enabled }

    private val cover: suspend () -> LaunchCover? = { LaunchCover(null, null) }

    private fun useCase(animation: LaunchAnimation, start: suspend () -> Result<Unit>): LaunchGameUseCase {
        val launcher = mock<EmulatorLauncher> { onBlocking { launch(any()) } doSuspendableAnswer { start() } }
        val locked = mock<LockedModeRepository> { onBlocking { isLocked() } doReturn false }
        return LaunchGameUseCase(launcher, mock<GameRepository>(), mock(), locked, mock(), mock(), mock(), animation)
    }

    /** When the game started, in milliseconds after Play was pressed. */
    private suspend fun TestScope.startTime(animation: LaunchAnimation): Long {
        var at = -1L
        useCase(animation) { at = currentTime; Result.success(Unit) }(game)
        return at
    }

    @Test fun `the game starts within 0_3 seconds, with the cover still up`() = runTest {
        val slowest = animation { delay(89); cover() }
        val at = startTime(slowest)
        assertTrue("started after $at ms", at in 200..300)
        assertNotNull(slowest.cover)
    }

    @Test fun `a cover that hangs, fails or is missing never holds up the game for long`() = runTest {
        listOf<suspend () -> LaunchCover?>({ awaitCancellation() }, { error("unreadable") }, { null }).forEach { load ->
            val before = currentTime
            val animation = animation(load = load)
            val at = startTime(animation)
            assertTrue("started after ${at - before} ms", at - before in 0..100)
            assertNull(animation.cover)
        }
    }

    @Test fun `nothing is added when the animation is off`() = runTest {
        val off = animation(enabled = false, load = cover)
        assertEquals(0L, startTime(off))
        assertNull(off.cover)
    }

    @Test fun `a failed launch takes the cover away`() = runTest {
        val animation = animation(load = cover)
        var shown = false
        val result = useCase(animation) { shown = animation.cover != null; Result.failure(Exception("no emulator")) }(game)
        assertTrue(shown && result.isFailure)
        assertNull(animation.cover)
    }

    @Test fun `a launch that is cancelled takes the cover away`() = runTest {
        val animation = animation(load = cover)
        val launching = CompletableDeferred<Unit>()
        val job = launch { useCase(animation) { launching.complete(Unit); awaitCancellation() }(game) }
        launching.await()
        assertNotNull(animation.cover)
        job.cancel(); job.join()
        assertNull(animation.cover)
    }

    @Test fun `the cover grows from small to exactly full size`() {
        assertTrue(growth(0f) < 0.5f)
        assertEquals(1f, growth(1f), 0.001f)
        assertTrue((0..100).all { growth(it / 100f) in 0.3f..1.06f })
    }
}
