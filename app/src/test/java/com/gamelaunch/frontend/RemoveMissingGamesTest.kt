package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.db.dao.GameDao
import com.gamelaunch.frontend.data.db.dao.RomPathPlatform
import com.gamelaunch.frontend.data.repository.GameRepositoryImpl
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class RemoveMissingGamesTest {
    private val dao = mock<GameDao>()
    private val repository = GameRepositoryImpl(dao)

    private suspend fun removed(library: List<RomPathPlatform>, keep: List<String>): List<List<String>> {
        whenever(dao.getNonAndroidRomPlatforms()).thenReturn(library)
        whenever(dao.deleteGamesByRomPath(any())).thenReturn(0)
        repository.deleteGamesNotInPaths(keep)
        return argumentCaptor<List<String>>().apply { verify(dao, atLeastOnce()).deleteGamesByRomPath(capture()) }.allValues
    }

    @Test fun `a deleted PC shortcut goes, a store game stays`() = runTest {
        val library = listOf(
            RomPathPlatform("/roms/pc/Gone.lnk", "steam"),
            RomPathPlatform("/roms/pc/Here.lnk", "steam"),
            RomPathPlatform("steam:620", "steam"),
        )
        assertEquals(listOf(listOf("/roms/pc/Gone.lnk")), removed(library, listOf("/roms/pc/Here.lnk")))
    }

    @Test fun `a big library is removed in groups older Android versions accept`() = runTest {
        val library = List(2_500) { RomPathPlatform("/roms/snes/$it.sfc", "snes") }
        val groups = removed(library, emptyList())
        assertTrue(groups.all { it.size <= 999 })
        assertEquals(library.map { it.romPath }, groups.flatten())
    }
}
