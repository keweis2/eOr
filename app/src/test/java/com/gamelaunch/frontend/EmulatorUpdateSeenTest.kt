package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.model.EmulatorUpdate
import com.gamelaunch.frontend.domain.model.hasUnseen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorUpdateSeenTest {
    private fun update(pkg: String, version: String) = EmulatorUpdate(pkg, pkg, "1.0", version, "")
    private val updates = listOf(update("a", "2.0"), update("b", "3.0"))

    @Test fun `the banner shows for a new release and not again once seen`() {
        assertTrue(updates.hasUnseen { null })
        val seen = mapOf("a" to "2.0", "b" to "3.0")
        assertFalse(updates.hasUnseen(seen::get))
        assertTrue(listOf(update("a", "2.1"), update("b", "3.0")).hasUnseen(seen::get))
    }

    @Test fun `updating one emulator doesn't bring the banner back for the other`() {
        assertFalse(listOf(update("b", "3.0")).hasUnseen(mapOf("a" to "2.0", "b" to "3.0")::get))
        assertFalse(emptyList<EmulatorUpdate>().hasUnseen { null })
    }
}
