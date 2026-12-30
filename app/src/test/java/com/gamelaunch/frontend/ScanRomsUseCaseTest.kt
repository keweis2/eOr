package com.gamelaunch.frontend

import com.gamelaunch.frontend.domain.model.Game
import com.gamelaunch.frontend.domain.model.Platform
import com.gamelaunch.frontend.domain.platform.ArcadeNameResolver
import com.gamelaunch.frontend.domain.platform.PlatformCatalog
import com.gamelaunch.frontend.domain.platform.PlatformDefinitions
import com.gamelaunch.frontend.domain.platform.PlatformDetector
import com.gamelaunch.frontend.domain.repository.GameRepository
import com.gamelaunch.frontend.domain.repository.MediaRepository
import com.gamelaunch.frontend.domain.repository.SettingsRepository
import com.gamelaunch.frontend.domain.usecase.ImportEmbeddedArtworkUseCase
import com.gamelaunch.frontend.domain.usecase.ProdKeysLocator
import com.gamelaunch.frontend.domain.usecase.ScanRomsUseCase
import com.gamelaunch.frontend.domain.usecase.ThreeDsArtworkExtractor
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import java.io.File
import java.io.RandomAccessFile

class ScanRomsUseCaseTest {

    @get:Rule val tmpFolder = TemporaryFolder()

    private val gameRepository: GameRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private val importEmbeddedArtwork: ImportEmbeddedArtworkUseCase = mock()
    private val prodKeysLocator: ProdKeysLocator = mock()
    private val arcadeNameResolver: ArcadeNameResolver = mock()
    private val platformDetector = PlatformDetector()
    private lateinit var useCase: ScanRomsUseCase

    @Before fun setup() {
        whenever(settingsRepository.excludedPaths).thenReturn(flowOf(emptySet()))
        whenever(gameRepository.getGamesByPlatform("3ds")).thenReturn(flowOf(emptyList()))
        useCase = ScanRomsUseCase(
            gameRepository, platformDetector, settingsRepository, importEmbeddedArtwork, prodKeysLocator,
            arcadeNameResolver
        )
    }

    @Test fun `emits error progress for missing root folder`() = runTest {
        val results = useCase("/nonexistent/path").toList()
        assertEquals(1, results.size)
        assertTrue(results[0].currentFile.startsWith("Root folder not found"))
    }

    @Test fun `refreshes the prod keys cache at the start of a scan`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        File(nesDir, "mario.nes").createNewFile()
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        verify(prodKeysLocator).invalidate()
    }

    @Test fun `known game follows its path to a newly recognised system`() = runTest {
        val sgbDir = tmpFolder.newFolder("sgb")
        val rom = File(sgbDir, "moon.gb").also { it.createNewFile() }
        // Before the catalog knew "sgb", this path was detected (and stored) as Game Boy.
        val stored = Game(id = 7, title = "moon", romPath = rom.absolutePath, romFilename = rom.name, platformId = "gb")
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.getGameByRomPath(rom.absolutePath)).thenReturn(stored)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)
        PlatformDefinitions.install(
            PlatformCatalog(
                revision = 2,
                platforms = listOf(
                    Platform(id = "sgb", displayName = "Super Game Boy", scraperSystemId = 127,
                        extensions = listOf(".gb"), folderNames = listOf("sgb"), detectByExtension = false)
                ),
                emulators = emptyList(), emulatorPriority = emptyMap(), launchSpecs = emptyMap()
            )
        )
        try {
            useCase(tmpFolder.root.absolutePath).toList()
            verify(gameRepository).updatePlatform(7, "sgb")
        } finally {
            PlatformDefinitions.reset()
        }
    }

    @Test fun `known game on an unchanged system is left alone`() = runTest {
        val rom = File(tmpFolder.newFolder("NES"), "mario.nes").also { it.createNewFile() }
        val stored = Game(id = 3, title = "mario", romPath = rom.absolutePath, romFilename = rom.name, platformId = "nes")
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.getGameByRomPath(rom.absolutePath)).thenReturn(stored)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        verify(gameRepository, never()).updatePlatform(any(), any())
    }

    @Test fun `detects nes roms in NES subfolder`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        File(nesDir, "mario.nes").createNewFile()
        File(nesDir, "zelda.nes").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L, 2L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()
        assertEquals(2, final.added)
        assertEquals(2, final.total)
    }

    @Test fun `new rom is ignored until its upload quiet period has elapsed`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        val uploading = File(nesDir, "uploading.nes").also { it.createNewFile() }
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(emptyMap())

        assertEquals(false, useCase.hasLibraryChanges(tmpFolder.root.absolutePath, 10_000L))

        assertTrue(uploading.setLastModified(System.currentTimeMillis() - 11_000L))
        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.absolutePath, 10_000L))
    }

    @Test fun `detects a rom deleted from disk`() = runTest {
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(
            mapOf(File(tmpFolder.root, "NES/deleted.nes").absolutePath to "nes")
        )

        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.absolutePath))
    }

    @Test fun `missing rom root never looks like a library deletion`() = runTest {
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(mapOf("/sdcard/NES/game.nes" to "nes"))

        assertEquals(false, useCase.hasLibraryChanges(File(tmpFolder.root, "unmounted").absolutePath))
    }

    @Test fun `unchanged rom path set does not trigger a scan`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        val game = File(nesDir, "game.nes").also { it.createNewFile() }
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(mapOf(game.absolutePath to "nes"))

        assertEquals(false, useCase.hasLibraryChanges(tmpFolder.root.absolutePath))
    }

    @Test fun `a known rom that now belongs to another system triggers a scan`() = runTest {
        val game = File(tmpFolder.newFolder("NES"), "game.nes").also { it.createNewFile() }
        // Same path set, but the library has it on a different system than detection now says.
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(mapOf(game.absolutePath to "gb"))

        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.absolutePath))
    }

    @Test fun `steam library entries do not count as rom library changes`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        val game = File(nesDir, "game.nes").also { it.createNewFile() }
        // A Steam game shares the games table but has a synthetic "steam:<source>:<appid>" rom_path
        // that never appears in the folder walk. It must be ignored by the ROM-folder change probe;
        // otherwise every foreground tick sees a phantom change and re-runs the full scan forever.
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(
            mapOf(game.absolutePath to "nes", "steam:STEAM:440" to "steam")
        )

        assertEquals(false, useCase.hasLibraryChanges(tmpFolder.root.absolutePath))
    }

    @Test fun `retries embedded artwork for an existing settled NSP with no box art`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        val file = File(switchDir, "Existing.nsp").also {
            it.writeBytes(byteArrayOf(1, 2, 3))
            it.setLastModified(System.currentTimeMillis() - 11_000L)
        }
        val game = Game(
            id = 9L,
            title = "Existing",
            romPath = file.absolutePath,
            romFilename = file.name,
            platformId = "switch"
        )
        whenever(gameRepository.getGamesNeedingScrape(false, true, false, false, false))
            .thenReturn(listOf(game))
        whenever(importEmbeddedArtwork.supports(game, file)).thenReturn(true)

        useCase.retryMissingEmbeddedArtwork(tmpFolder.root.absolutePath, 10_000L)

        verify(importEmbeddedArtwork).invoke(game, file)
        verify(prodKeysLocator).invalidate()
    }

    @Test fun `backfills banners for known 3DS games that already have covers`() = runTest {
        val file = File(tmpFolder.newFolder("3ds"), "Game.cci").apply { writeBytes(byteArrayOf(1)) }
        val game = Game(id = 3, title = "Game", platformId = "3ds", romPath = file.path, romFilename = file.name)
        whenever(gameRepository.getGamesNeedingScrape(false, true, false, false, false)).thenReturn(emptyList())
        whenever(gameRepository.getGamesByPlatform("3ds")).thenReturn(flowOf(listOf(game)))
        whenever(importEmbeddedArtwork.supports(game, file)).thenReturn(true)

        useCase.retryMissingEmbeddedArtwork(tmpFolder.root.path)
        useCase.retryMissingEmbeddedArtwork(tmpFolder.root.path)

        verify(importEmbeddedArtwork).invoke(game, file)
    }

    @Test fun `does not repeatedly retry an unchanged NSP with missing artwork`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        val file = File(switchDir, "Missing.nsp").also { it.writeBytes(byteArrayOf(1)) }
        val game = Game(
            id = 10L,
            title = "Missing",
            romPath = file.absolutePath,
            romFilename = file.name,
            platformId = "switch"
        )
        whenever(gameRepository.getGamesNeedingScrape(false, true, false, false, false))
            .thenReturn(listOf(game))
        whenever(importEmbeddedArtwork.supports(game, file)).thenReturn(true)

        useCase.retryMissingEmbeddedArtwork(tmpFolder.root.absolutePath)
        useCase.retryMissingEmbeddedArtwork(tmpFolder.root.absolutePath)

        verify(importEmbeddedArtwork).invoke(game, file)
    }

    @Test fun `backfills existing 3DS artwork without reinserting or hashing the game`() = runTest {
        val file = File(tmpFolder.newFolder("3ds"), "Existing.cci").apply {
            writeBytes(byteArrayOf(1))
            setLastModified(System.currentTimeMillis() - 11_000L)
        }
        val game = Game(id = 15, title = "Existing", romPath = file.absolutePath,
            romFilename = file.name, platformId = "3ds")
        val media: MediaRepository = mock()
        val decoder: ThreeDsArtworkExtractor = mock()
        val png = byteArrayOf(1, 2, 3)
        whenever(decoder.extract(file)).thenReturn(png)
        whenever(gameRepository.getGamesNeedingScrape(false, true, false, false, false))
            .thenReturn(listOf(game))
        val scanner = ScanRomsUseCase(gameRepository, platformDetector, settingsRepository,
            ImportEmbeddedArtworkUseCase(media, mock(), decoder, mock()), prodKeysLocator, arcadeNameResolver)

        scanner.retryMissingEmbeddedArtwork(tmpFolder.root.absolutePath, 10_000L)

        verify(media).saveEmbeddedBoxArt(game.id, png)
        verify(gameRepository, never()).insertGame(any())
    }

    @Test fun `detects zipped roms inside a system folder`() = runTest {
        val snesDir = tmpFolder.newFolder("SNES")
        File(snesDir, "Super Mario World.zip").createNewFile()
        File(snesDir, "Chrono Trigger.7z").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L, 2L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()
        assertEquals(2, final.added)
        assertEquals(2, final.total)
    }

    @Test fun `skips paths the user excluded`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        val keep = File(nesDir, "keep.nes").also { it.createNewFile() }
        val removed = File(nesDir, "removed.nes").also { it.createNewFile() }
        whenever(settingsRepository.excludedPaths).thenReturn(flowOf(setOf(removed.absolutePath)))

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()
        assertEquals(1, final.total) // only keep.nes counted; excluded file skipped
    }

    @Test fun `skips txt and xml files`() = runTest {
        val dir = tmpFolder.newFolder("SNES")
        File(dir, "game.sfc").createNewFile()
        File(dir, "readme.txt").createNewFile()
        File(dir, "gamelist.xml").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()
        assertEquals(1, final.total) // only .sfc counted
    }

    @Test fun `skips firmware files inside a platform folder`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        File(switchDir, "game.nsp").createNewFile()
        val firmwareDir = File(switchDir, "firmwares").also { it.mkdir() }
        File(firmwareDir, "Firmware.zip").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()

        assertEquals(1, final.total)
        assertEquals(1, final.added)
    }

    @Test fun `Switch scans exclude loose firmware archives and prune their existing rows`() = runTest {
        val dir = tmpFolder.newFolder("switch")
        val game = File(dir, "Some Game.nsp").also { it.createNewFile() }
        val zippedGame = File(dir, "Another Game.zip").also { it.createNewFile() }
        val firmware = File(dir, "Firmware 20.0.1.zip").also { it.createNewFile() }
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(
            listOf(game, zippedGame, firmware).associate { it.path to "switch" })
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(1)

        // A library scanned by an older version notices the change by itself and drops the row.
        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.path))
        assertEquals(2, useCase(tmpFolder.root.path).toList().last().total)
        val paths = argumentCaptor<List<String>>()
        verify(gameRepository).deleteGamesNotInPaths(paths.capture())
        assertEquals(setOf(game.path, zippedGame.path), paths.firstValue.toSet())
        assertTrue(firmware.exists())

        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(
            listOf(game, zippedGame).associate { it.path to "switch" })
        assertEquals(false, useCase.hasLibraryChanges(tmpFolder.root.path))
    }

    @Test fun `firmware names only matter in the Switch folder`() = runTest {
        File(tmpFolder.newFolder("SNES"), "Firmware 20.0.1.zip").createNewFile()
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)
        assertEquals(1, useCase(tmpFolder.root.path).toList().last().total)
    }

    @Test fun `3DS scans exclude renamed updates and DLC and prune their existing rows`() = runTest {
        val dir = tmpFolder.newFolder("3ds")
        val base = cia(dir, "Game.cia", 0x0004000000123400L)
        val update = cia(dir, "Something.cia", 0x0004000e00123400L)
        val dlc = cia(dir, "Other.cia", 0x0004008c00123400L)
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(
            listOf(base, update, dlc).associate { it.path to "3ds" })
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(2)

        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.path))
        val result = useCase(tmpFolder.root.path).toList().last()
        assertEquals(1, result.total)
        verify(gameRepository).deleteGamesNotInPaths(listOf(base.path))
        assertTrue(update.exists())
        assertTrue(dlc.exists())

        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(mapOf(base.path to "3ds"))
        assertEquals(false, useCase.hasLibraryChanges(tmpFolder.root.path))
    }

    @Test fun `3DS unknown files and base games with misleading filenames remain visible`() = runTest {
        val dir = tmpFolder.newFolder("3ds")
        cia(dir, "Game Update DLC.cia", 0x0004000000123400L)
        File(dir, "Truncated.cia").writeBytes(byteArrayOf(1, 2))
        whenever(gameRepository.insertGame(any())).thenReturn(1L, 2L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)
        assertEquals(2, useCase(tmpFolder.root.path).toList().last().total)
    }

    private fun cia(dir: File, name: String, titleId: Long): File {
        val bytes = java.nio.ByteBuffer.allocate(0x2400)
        bytes.order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(0, 0x2020).putInt(16, 0x1e4)
        bytes.order(java.nio.ByteOrder.BIG_ENDIAN).putInt(0x2040, 0x10004)
            .putLong(0x2040 + 0x140 + 0x4c, titleId)
        return File(dir, name).apply { writeBytes(bytes.array()) }
    }

    @Test fun `arcade scans exclude BIOS sets and prune their existing rows`() = runTest {
        val dir = tmpFolder.newFolder("neogeo")
        val game = File(dir, "mslug.zip").also { it.createNewFile() }
        val bios = File(dir, "neogeo.zip").also { it.createNewFile() }
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(
            listOf(game, bios).associate { it.path to "neogeo" })
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(1)

        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.path))
        assertEquals(1, useCase(tmpFolder.root.path).toList().last().total)
        verify(gameRepository).deleteGamesNotInPaths(listOf(game.path))
        assertTrue(bios.exists())

        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn(mapOf(game.path to "neogeo"))
        assertEquals(false, useCase.hasLibraryChanges(tmpFolder.root.path))
    }

    @Test fun `scans leave out files emulators keep next to the games and prune their existing rows`() = runTest {
        fun rom(path: String) = File(tmpFolder.root, path).apply { parentFile!!.mkdirs(); writeText("x") }
        val games = listOf(
            rom("ps2/Area 51 (USA).iso"),
            rom("ps2/SpyHunter (USA).zip"),
            rom("ps3/Skate 3/PS3_GAME/USRDIR/EBOOT.BIN")
        ).map { it.absolutePath }.toSet()
        val others = listOf(
            rom("ps2/resources/patches.zip"),
            rom("ps2/memcard-backups/mcd001.ps2/1797651458356-session.zip"),
            rom("n3ds/gpu_drivers/turnip.zip"),
            rom("ps3/Skate 3/PS3_GAME/USRDIR/data/AssetList.bin"),
            rom("n3ds/Empty.cci").apply { writeText(""); setLastModified(System.currentTimeMillis() - 3_600_000) }
        ).map { it.absolutePath }
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(others.size)
        // The library was scanned by an older version that listed them.
        whenever(gameRepository.getNonAndroidRomPlatforms()).thenReturn((games + others).associateWith { "ps2" })

        assertTrue(useCase.hasLibraryChanges(tmpFolder.root.absolutePath))
        useCase(tmpFolder.root.absolutePath).toList()

        val kept = argumentCaptor<List<String>>()
        verify(gameRepository).deleteGamesNotInPaths(kept.capture())
        assertEquals(games, kept.firstValue.toSet())
    }

    @Test fun `PS2 games stored as cue and bin are listed once, as the bin`() = runTest {
        fun disc(path: String, megabytes: Long = 50) = File(tmpFolder.root, path).apply {
            parentFile!!.mkdirs()
            RandomAccessFile(this, "rw").use { it.setLength(megabytes * 1024 * 1024) }
        }
        fun cue(path: String, vararg tracks: String) = File(tmpFolder.root, path)
            .writeText(tracks.joinToString("\n") { "FILE \"$it\" BINARY\n  TRACK 01 MODE2/2352" })

        val games = setOf(
            disc("ps2/Crazy Taxi (USA)/Crazy Taxi (USA).bin"),
            disc("ps2/Music Game (Track 1).bin"),
            disc("ps2/No Cue.bin")
        ).map { it.absolutePath }.toSet()
        cue("ps2/Crazy Taxi (USA)/Crazy Taxi (USA).cue", "Crazy Taxi (USA).bin")
        disc("ps2/Music Game (Track 2).bin")
        cue("ps2/Music Game.cue", "Music Game (Track 1).bin", "Music Game (Track 2).bin")
        disc("ps2/scph39001.bin", megabytes = 4)
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        val kept = argumentCaptor<List<String>>()
        verify(gameRepository).deleteGamesNotInPaths(kept.capture())
        assertEquals(games, kept.firstValue.toSet())
    }

    @Test fun `skips Switch update NSPs but keeps the base package`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        val base = File(switchDir, "Base Game [v0].nsp").also { it.createNewFile() }
        File(switchDir, "Patch Package [AAAAAAAAAAAAA800].nsp").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val gameCaptor = argumentCaptor<Game>()
        val pathsCaptor = argumentCaptor<List<String>>()
        verify(gameRepository).insertGame(gameCaptor.capture())
        verify(gameRepository).deleteGamesNotInPaths(pathsCaptor.capture())

        assertEquals(1, results.last().total)
        assertEquals(1, results.last().added)
        assertEquals(base.absolutePath, gameCaptor.firstValue.romPath)
        assertEquals(listOf(base.absolutePath), pathsCaptor.firstValue)
    }

    @Test fun `keeps untagged Switch NSPs when update status is unknown`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        val gameFile = File(switchDir, "Unknown Game.nsp").also { it.createNewFile() }

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()
        val gameCaptor = argumentCaptor<Game>()
        verify(gameRepository).insertGame(gameCaptor.capture())

        assertEquals(gameFile.absolutePath, gameCaptor.firstValue.romPath)
    }

    @Test fun `imports embedded artwork with returned id for a newly inserted game`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        val gameFile = File(switchDir, "Game.nsp").also { it.createNewFile() }
        whenever(gameRepository.insertGame(any())).thenReturn(42L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        val gameCaptor = argumentCaptor<Game>()
        verify(importEmbeddedArtwork).invoke(gameCaptor.capture(), org.mockito.kotlin.eq(gameFile))
        assertEquals(42L, gameCaptor.firstValue.id)
        verify(gameRepository, never()).getGameByRomPath(any())
    }

    @Test fun `resolves an existing game by rom path before importing embedded artwork`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        val gameFile = File(switchDir, "Existing.nsp").also { it.createNewFile() }
        val persisted = Game(
            id = 24L,
            title = "Existing",
            romPath = gameFile.absolutePath,
            romFilename = gameFile.name,
            platformId = "switch"
        )
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.getGameByRomPath(gameFile.absolutePath)).thenReturn(persisted)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()

        verify(importEmbeddedArtwork).invoke(persisted, gameFile)
        assertEquals(0, results.last().added)
    }

    @Test fun `skips Switch DLC NSPs labelled without brackets`() = runTest {
        val switchDir = tmpFolder.newFolder("switch")
        File(switchDir, "Base Game [v0].nsp").createNewFile()
        File(switchDir, "Base Game - Extra DLC [v0].nsp").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val gameCaptor = argumentCaptor<Game>()
        verify(gameRepository).insertGame(gameCaptor.capture())

        assertEquals(1, results.last().total)
        assertEquals("Base Game [v0].nsp", gameCaptor.firstValue.romFilename)
    }

    @Test fun `keeps non Switch games whose filename contains DLC`() = runTest {
        val nesDir = tmpFolder.newFolder("NES")
        val gameFile = File(nesDir, "Example DLC.nes").also { it.createNewFile() }

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()
        val gameCaptor = argumentCaptor<Game>()
        verify(gameRepository).insertGame(gameCaptor.capture())

        assertEquals(gameFile.absolutePath, gameCaptor.firstValue.romPath)
    }

    /** The scan must not read ROM contents — hashing is deferred to scrape time (RomHasher). */
    @Test fun `scan stores games without hashing them`() = runTest {
        val snesDir = tmpFolder.newFolder("SNES")
        File(snesDir, "game.sfc").writeBytes(ByteArray(1024) { 7 })

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        val gameCaptor = argumentCaptor<Game>()
        verify(gameRepository).insertGame(gameCaptor.capture())
        assertNull(gameCaptor.firstValue.md5)
    }

    @Test fun `detects ps1 cue file and filters out bin files referenced by cue`() = runTest {
        val ps1Dir = tmpFolder.newFolder("PS1")
        val cueFile = File(ps1Dir, "game.cue")
        cueFile.writeText("""
            FILE "game (Track 1).bin" BINARY
            FILE "game (Track 2).bin" BINARY
        """.trimIndent())

        File(ps1Dir, "game (Track 1).bin").createNewFile()
        File(ps1Dir, "game (Track 2).bin").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()

        // Only the .cue file should be counted and added, the .bin files are filtered out
        assertEquals(1, final.total)
        assertEquals(1, final.added)
    }

    @Test fun `detects ps1 m3u file and filters out cue and bin files referenced by m3u and cue`() = runTest {
        val ps1Dir = tmpFolder.newFolder("PS1")

        val m3uFile = File(ps1Dir, "game.m3u")
        m3uFile.writeText("""
            game (Disc 1).cue
            game (Disc 2).cue
        """.trimIndent())

        val cue1 = File(ps1Dir, "game (Disc 1).cue")
        cue1.writeText("FILE \"game (Disc 1) (Track 1).bin\" BINARY")
        File(ps1Dir, "game (Disc 1) (Track 1).bin").createNewFile()

        val cue2 = File(ps1Dir, "game (Disc 2).cue")
        cue2.writeText("FILE \"game (Disc 2) (Track 1).bin\" BINARY")
        File(ps1Dir, "game (Disc 2) (Track 1).bin").createNewFile()

        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        val results = useCase(tmpFolder.root.absolutePath).toList()
        val final = results.last()

        // Only the .m3u file should be counted and added, cues and bins are filtered out
        assertEquals(1, final.total)
        assertEquals(1, final.added)
    }

    @Test fun `uses resolved arcade title for an fbneo romset short name`() = runTest {
        val fbneoDir = tmpFolder.newFolder("fbneo")
        val romFile = File(fbneoDir, "afighter.zip").also { it.createNewFile() }
        whenever(arcadeNameResolver.resolve("fbneo", "afighter.zip")).thenReturn("Action Fighter")
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        val gameCaptor = argumentCaptor<Game>()
        verify(gameRepository).insertGame(gameCaptor.capture())
        assertEquals("Action Fighter", gameCaptor.firstValue.title)
        assertEquals(romFile.absolutePath, gameCaptor.firstValue.romPath)
    }

    @Test fun `backfills arcade title on an existing untouched romset entry`() = runTest {
        val fbneoDir = tmpFolder.newFolder("fbneo")
        val romFile = File(fbneoDir, "afighter.zip").also { it.createNewFile() }
        val existing = Game(
            id = 7L, title = "afighter", romPath = romFile.absolutePath,
            romFilename = "afighter.zip", platformId = "fbneo", isScraped = false
        )
        whenever(arcadeNameResolver.resolve("fbneo", "afighter.zip")).thenReturn("Action Fighter")
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.getGameByRomPath(romFile.absolutePath)).thenReturn(existing)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        verify(gameRepository).renameGame(7L, "Action Fighter")
    }

    @Test fun `arcade games that still show their short name get their title, also after a scrape`() = runTest {
        fun game(id: Long, title: String, file: String, scraped: Boolean) = Game(
            id = id, title = title, romPath = "/r/$file", romFilename = file, platformId = "mame", isScraped = scraped
        )
        whenever(gameRepository.getGamesByPlatform(any(), any())).thenReturn(flowOf(emptyList()))
        whenever(gameRepository.getGamesByPlatform("mame")).thenReturn(
            flowOf(
                listOf(
                    game(1, "afighter", "afighter.zip", scraped = false),
                    game(2, "aburner2", "aburner2.zip", scraped = true),
                    game(3, "Altered Beast (scraped)", "altbeast.zip", scraped = true),
                    game(4, "005", "005.zip", scraped = true),
                    game(5, "unknown", "unknown.zip", scraped = true)
                )
            )
        )
        mapOf(
            "afighter.zip" to "Action Fighter", "aburner2.zip" to "After Burner II",
            "altbeast.zip" to "Altered Beast", "005.zip" to "005"
        ).forEach { (file, name) -> whenever(arcadeNameResolver.resolve("mame", file)).thenReturn(name) }

        useCase.nameGamesShownByFileName()

        verify(gameRepository).renameGame(1, "Action Fighter")
        verify(gameRepository).renameGame(2, "After Burner II")
        verify(gameRepository, times(2)).renameGame(any(), any())
    }

    @Test fun `unpacked PS3 games are named after the game, also when already listed`() = runTest {
        fun eboot(name: String) = File(tmpFolder.root, "ps3/$name/PS3_GAME/USRDIR/EBOOT.BIN")
            .also { it.parentFile!!.mkdirs(); it.writeText("x") }
        val new = eboot("Skate 3 (USA)")
        val listed = eboot("Flower (Europe)")
        fun stored(id: Long, title: String) = Game(
            id = id, title = title, romPath = listed.absolutePath, romFilename = "EBOOT.BIN", platformId = "ps3"
        )
        whenever(gameRepository.insertGame(any())).thenAnswer {
            if (it.getArgument<Game>(0).romPath == new.absolutePath) 1L else -1L
        }
        whenever(gameRepository.getGameByRomPath(listed.absolutePath)).thenReturn(stored(2, "EBOOT"))
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        val games = argumentCaptor<Game>()
        verify(gameRepository, times(2)).insertGame(games.capture())
        assertEquals("Skate 3", games.allValues.first { it.romPath == new.absolutePath }.title)
        verify(gameRepository).renameGame(2, "Flower")

        // Without a rescan: at launch, and only while the file name still shows.
        whenever(gameRepository.getGamesByPlatform(any(), any())).thenReturn(flowOf(emptyList()))
        whenever(gameRepository.getGamesByPlatform("ps3")).thenReturn(flowOf(listOf(stored(3, "EBOOT"), stored(4, "My name"))))
        useCase.nameGamesShownByFileName()
        verify(gameRepository).renameGame(3, "Flower")
        verify(gameRepository, never()).renameGame(org.mockito.kotlin.eq(4L), any())
    }

    @Test fun `does not rename a scraped arcade entry`() = runTest {
        val fbneoDir = tmpFolder.newFolder("fbneo")
        val romFile = File(fbneoDir, "afighter.zip").also { it.createNewFile() }
        val existing = Game(
            id = 7L, title = "Action Fighter (Deluxe scrape)", romPath = romFile.absolutePath,
            romFilename = "afighter.zip", platformId = "fbneo", isScraped = true
        )
        whenever(arcadeNameResolver.resolve("fbneo", "afighter.zip")).thenReturn("Action Fighter")
        whenever(gameRepository.insertGame(any())).thenReturn(-1L)
        whenever(gameRepository.getGameByRomPath(romFile.absolutePath)).thenReturn(existing)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        verify(gameRepository, never()).renameGame(any(), any())
    }

    @Test fun `falls back to cleaned filename when arcade name is unknown`() = runTest {
        val fbneoDir = tmpFolder.newFolder("fbneo")
        File(fbneoDir, "mystery (rev 1).zip").also { it.createNewFile() }
        whenever(arcadeNameResolver.resolve(any(), any())).thenReturn(null)
        whenever(gameRepository.insertGame(any())).thenReturn(1L)
        whenever(gameRepository.deleteGamesNotInPaths(any())).thenReturn(0)

        useCase(tmpFolder.root.absolutePath).toList()

        val gameCaptor = argumentCaptor<Game>()
        verify(gameRepository).insertGame(gameCaptor.capture())
        assertEquals("mystery", gameCaptor.firstValue.title)
    }
}
