package com.gamelaunch.frontend.domain.platform

import com.gamelaunch.frontend.domain.model.Platform

/**
 * The live platform/emulator catalog. Reads go through [catalog], which starts as the built-in data
 * below and is swapped for a merged downloaded catalog by CatalogRepository.
 */
object PlatformDefinitions {

    /** Systems compiled into the app — the floor a downloaded catalog can only add to. */
    val BUILT_IN_PLATFORMS: List<Platform> = listOf(
        Platform(
            id = "nes", displayName = "Nintendo NES", scraperSystemId = 3,
            extensions = listOf(".nes"),
            folderNames = listOf("NES", "nes", "Nintendo Entertainment System", "Famicom"),
            defaultCoreForRetroArch = "nestopia_libretro.so"
        ),
        Platform(
            id = "snes", displayName = "Super Nintendo", scraperSystemId = 4,
            extensions = listOf(".sfc", ".smc", ".snes", ".fig"),
            folderNames = listOf("SNES", "snes", "Super Nintendo", "Super Famicom", "SFC"),
            defaultCoreForRetroArch = "snes9x_libretro.so"
        ),
        Platform(
            id = "n64", displayName = "Nintendo 64", scraperSystemId = 14,
            extensions = listOf(".n64", ".z64", ".v64"),
            folderNames = listOf("N64", "n64", "Nintendo 64", "Nintendo64"),
            defaultCoreForRetroArch = "mupen64plus_next_libretro.so"
        ),
        Platform(
            id = "gb", displayName = "Game Boy", scraperSystemId = 9,
            extensions = listOf(".gb"),
            folderNames = listOf("GB", "gb", "GameBoy", "Game Boy", "Gameboy"),
            defaultCoreForRetroArch = "gambatte_libretro.so"
        ),
        Platform(
            id = "gbc", displayName = "Game Boy Color", scraperSystemId = 10,
            extensions = listOf(".gbc"),
            folderNames = listOf("GBC", "gbc", "GameBoy Color", "Game Boy Color"),
            defaultCoreForRetroArch = "gambatte_libretro.so"
        ),
        Platform(
            id = "gba", displayName = "Game Boy Advance", scraperSystemId = 12,
            extensions = listOf(".gba"),
            folderNames = listOf("GBA", "gba", "GameBoy Advance", "Game Boy Advance"),
            defaultCoreForRetroArch = "mgba_libretro.so"
        ),
        Platform(
            id = "nds", displayName = "Nintendo DS", scraperSystemId = 15,
            extensions = listOf(".nds"),
            folderNames = listOf("NDS", "nds", "Nintendo DS", "DS"),
            defaultEmulatorPackage = "com.dsemu.drastic",
            defaultCoreForRetroArch = "desmume2015_libretro.so"
        ),
        Platform(
            id = "ps1", displayName = "PlayStation", scraperSystemId = 57,
            extensions = listOf(".bin", ".cue", ".iso", ".pbp", ".chd", ".img", ".m3u"),
            folderNames = listOf("PS1", "ps1", "PSX", "psx", "PlayStation", "PS"),
            defaultEmulatorPackage = "com.github.stenzek.duckstation",
            defaultCoreForRetroArch = "pcsx_rearmed_libretro.so"
        ),
        Platform(
            id = "ps2", displayName = "PlayStation 2", scraperSystemId = 58,
            // CD games come as .bin with a .cue. PS2 emulators open the .bin and refuse the .cue, so
            // the .bin is the game here (see ScanRomsUseCase). Not in catalog.json on purpose:
            // older app versions would list BIOS files and still hide these games.
            extensions = listOf(".iso", ".chd", ".cso", ".bin"),
            folderNames = listOf("PS2", "ps2", "PlayStation 2", "PlayStation2"),
            defaultCoreForRetroArch = "pcsx2_libretro.so"
        ),
        Platform(
            id = "ps3", displayName = "PlayStation 3", scraperSystemId = 59,
            extensions = listOf(".iso", ".pkg", ".elf", ".bin"),
            folderNames = listOf("PS3", "ps3", "PlayStation 3", "PlayStation3"),
            defaultEmulatorPackage = "com.chuckstation.chuckstation3"
        ),
        Platform(
            id = "psp", displayName = "PSP", scraperSystemId = 61,
            extensions = listOf(".iso", ".cso", ".pbp"),
            folderNames = listOf("PSP", "psp"),
            defaultEmulatorPackage = "org.ppsspp.ppsspp",
            defaultCoreForRetroArch = "ppsspp_libretro.so"
        ),
        Platform(
            id = "dc", displayName = "Dreamcast", scraperSystemId = 23,
            extensions = listOf(".cdi", ".gdi", ".chd", ".cue", ".m3u"),
            folderNames = listOf("DC", "Dreamcast", "dreamcast", "Sega Dreamcast"),
            defaultEmulatorPackage = "com.flycast.emulator",
            defaultCoreForRetroArch = "flycast_libretro.so"
        ),
        Platform(
            id = "genesis", displayName = "Sega Genesis / Mega Drive", scraperSystemId = 1,
            extensions = listOf(".md", ".gen", ".smd", ".bin"),
            folderNames = listOf("Genesis", "MD", "MegaDrive", "Mega Drive", "genesis", "Sega Genesis"),
            defaultCoreForRetroArch = "genesis_plus_gx_libretro.so"
        ),
        Platform(
            id = "sms", displayName = "Sega Master System", scraperSystemId = 2,
            extensions = listOf(".sms"),
            folderNames = listOf("SMS", "sms", "mastersystem", "Master System", "Sega Master System"),
            defaultCoreForRetroArch = "genesis_plus_gx_libretro.so"
        ),
        Platform(
            id = "gg", displayName = "Game Gear", scraperSystemId = 21,
            extensions = listOf(".gg"),
            folderNames = listOf("GG", "GameGear", "Game Gear", "game gear"),
            defaultCoreForRetroArch = "genesis_plus_gx_libretro.so"
        ),
        Platform(
            id = "saturn", displayName = "Sega Saturn", scraperSystemId = 22,
            extensions = listOf(".cue", ".iso", ".chd", ".ccd", ".m3u"),
            folderNames = listOf("Saturn", "Sega Saturn", "saturn"),
            defaultCoreForRetroArch = "mednafen_saturn_libretro.so"
        ),
        Platform(
            id = "32x", displayName = "Sega 32X", scraperSystemId = 19,
            extensions = listOf(".32x"),
            folderNames = listOf("32X", "Sega 32X", "32x", "sega32x"),
            defaultCoreForRetroArch = "picodrive_libretro.so"
        ),
        Platform(
            id = "3ds", displayName = "Nintendo 3DS", scraperSystemId = 17,
            extensions = listOf(".3ds", ".cia", ".cci"),
            folderNames = listOf("3DS", "3ds", "n3ds", "Nintendo 3DS"),
            defaultCoreForRetroArch = "citra_libretro.so"
        ),
        Platform(
            id = "switch", displayName = "Nintendo Switch", scraperSystemId = 225,
            extensions = listOf(".nsp", ".xci"),
            folderNames = listOf("Switch", "switch", "Nintendo Switch"),
            defaultEmulatorPackage = "org.yuzu.yuzu_emu"
        ),
        Platform(
            id = "gc", displayName = "Nintendo GameCube", scraperSystemId = 13,
            extensions = listOf(".iso", ".rvz", ".gcm", ".gcz", ".ciso", ".nkit.iso"),
            folderNames = listOf("gc", "GC", "GameCube", "gamecube", "Nintendo GameCube", "ngc"),
            defaultEmulatorPackage = "org.dolphinemu.dolphinemu"
        ),
        Platform(
            id = "wii", displayName = "Nintendo Wii", scraperSystemId = 16,
            extensions = listOf(".iso", ".rvz", ".wbfs", ".wad", ".nkit.iso"),
            folderNames = listOf("wii", "Wii", "Nintendo Wii"),
            defaultEmulatorPackage = "org.dolphinemu.dolphinemu"
        ),
        Platform(
            id = "wiiu", displayName = "Nintendo Wii U", scraperSystemId = 18,
            extensions = listOf(".wux", ".wud", ".rpx", ".wua"),
            folderNames = listOf("wiiu", "WiiU", "Wii U", "Nintendo Wii U"),
            defaultEmulatorPackage = "info.cemu.cemu"
        ),
        Platform(
            id = "atari2600", displayName = "Atari 2600", scraperSystemId = 26,
            extensions = listOf(".a26", ".bin"),
            folderNames = listOf("Atari2600", "atari2600", "Atari 2600", "2600"),
            defaultCoreForRetroArch = "stella2014_libretro.so"
        ),
        Platform(
            id = "mame", displayName = "MAME / Arcade", scraperSystemId = 75,
            extensions = listOf(".zip", ".7z", ".chd"),
            folderNames = listOf("MAME", "mame", "Arcade", "arcade"),
            defaultCoreForRetroArch = "mame2003_plus_libretro.so"
        ),
        Platform(
            id = "fbneo", displayName = "FinalBurn Neo", scraperSystemId = 75,
            extensions = listOf(".zip", ".7z"),
            folderNames = listOf("fbneo", "FBNeo", "fba", "FBA", "FinalBurn Neo"),
            defaultCoreForRetroArch = "fbneo_libretro.so"
        ),
        Platform(
            id = "neogeo", displayName = "Neo Geo", scraperSystemId = 142,
            extensions = listOf(".zip", ".7z"),
            folderNames = listOf("neogeo", "NeoGeo", "Neo Geo"),
            defaultCoreForRetroArch = "fbneo_libretro.so"
        ),
        Platform(
            id = "cps1", displayName = "Capcom Play System 1", scraperSystemId = 6,
            extensions = listOf(".zip", ".7z"),
            folderNames = listOf("cps1", "CPS1", "Capcom Play System", "Capcom Play System 1"),
            defaultCoreForRetroArch = "fbneo_libretro.so"
        ),
        Platform(
            id = "cps2", displayName = "Capcom Play System 2", scraperSystemId = 7,
            extensions = listOf(".zip", ".7z"),
            folderNames = listOf("cps2", "CPS2", "Capcom Play System 2"),
            defaultCoreForRetroArch = "fbneo_libretro.so"
        ),
        Platform(
            id = "cps3", displayName = "Capcom Play System 3", scraperSystemId = 8,
            extensions = listOf(".zip", ".7z"),
            folderNames = listOf("cps3", "CPS3", "Capcom Play System 3"),
            defaultCoreForRetroArch = "fbneo_libretro.so"
        ),
        Platform(
            id = "ngp", displayName = "Neo Geo Pocket", scraperSystemId = 25,
            extensions = listOf(".ngp", ".ngc"),
            folderNames = listOf("ngp", "NGP", "ngpc", "Neo Geo Pocket"),
            defaultCoreForRetroArch = "mednafen_ngp_libretro.so"
        ),
        Platform(
            id = "pcengine", displayName = "PC Engine / TurboGrafx-16", scraperSystemId = 31,
            extensions = listOf(".pce", ".sgx", ".cue", ".chd", ".m3u"),
            folderNames = listOf("pcengine", "PCEngine", "tg16", "TG16", "TurboGrafx-16", "pce"),
            defaultCoreForRetroArch = "mednafen_pce_fast_libretro.so"
        ),
        Platform(
            id = "segacd", displayName = "Sega CD / Mega-CD", scraperSystemId = 20,
            extensions = listOf(".chd", ".cue", ".iso", ".m3u"),
            folderNames = listOf("segacd", "SegaCD", "Sega CD", "megacd", "MegaCD", "Mega CD"),
            defaultCoreForRetroArch = "genesis_plus_gx_libretro.so"
        ),
        Platform(
            id = "3do", displayName = "Panasonic 3DO", scraperSystemId = 29,
            extensions = listOf(".iso", ".chd", ".cue", ".bin", ".m3u"),
            folderNames = listOf("3do", "3DO", "Panasonic 3DO"),
            defaultCoreForRetroArch = "opera_libretro.so"
        ),
        Platform(
            id = "psvita", displayName = "PlayStation Vita", scraperSystemId = 62,
            extensions = listOf(".vpk"),
            folderNames = listOf("psvita", "PSVita", "PS Vita", "Vita"),
            defaultEmulatorPackage = "org.vita3k.emulator"
        ),
        Platform(
            id = "steam", displayName = "PC / Steam", scraperSystemId = 0,
            extensions = listOf(".lnk", ".url", ".exe"),
            folderNames = listOf("steam", "Steam", "pc", "PC", "Windows"),
            defaultEmulatorPackage = "app.gamenative"
        ),
        Platform(
            id = "xbox360", displayName = "Xbox 360", scraperSystemId = 33,
            extensions = listOf(".iso", ".xex", ".stfs"),
            folderNames = listOf("xbox360", "Xbox 360", "x360", "360"),
            defaultEmulatorPackage = "org.adars.xeo"
        ),
        Platform(
            id = "c64", displayName = "Commodore 64", scraperSystemId = 66,
            extensions = listOf(".d64", ".t64", ".crt", ".prg", ".g64", ".tap", ".nib", ".d81"),
            folderNames = listOf("c64", "C64", "Commodore 64", "commodore64", "Commodore64"),
            defaultCoreForRetroArch = "vice_x64_libretro.so"
        ),
        Platform(
            id = "pico8", displayName = "PICO-8", scraperSystemId = 234,
            // .p8 is the plain cart; .png covers the .p8.png cart image (only trusted inside a
            // pico8 folder — see PlatformDetector's ambiguous-extension guard).
            extensions = listOf(".p8", ".png"),
            folderNames = listOf("pico8", "PICO-8", "pico-8", "PICO8", "Pico-8"),
            defaultCoreForRetroArch = "fake08_libretro.so"
        ),
        Platform(
            id = "android", displayName = "Android Games", scraperSystemId = 0,
            extensions = listOf(".apk"),
            folderNames = listOf("android", "Android", "Android Games"),
            defaultEmulatorPackage = null
        )
    )

    // Must be declared after BUILT_IN_PLATFORMS: object properties initialise top to bottom.
    val BUILT_IN_CATALOG = PlatformCatalog(
        revision = 0,
        platforms = BUILT_IN_PLATFORMS,
        emulators = BuiltInEmulators.KNOWN_EMULATORS,
        emulatorPriority = BuiltInEmulators.PLATFORM_EMULATOR_PRIORITY,
        launchSpecs = BuiltInEmulators.LAUNCH_SPECS
    )

    @Volatile
    var catalog: PlatformCatalog = BUILT_IN_CATALOG
        private set

    /** Installs [overlay] on top of the built-in catalog. Takes effect for the next scan/launch. */
    fun install(overlay: PlatformCatalog) {
        catalog = BUILT_IN_CATALOG.mergedWith(overlay)
    }

    /** Back to built-in data only (tests, or a cached catalog that turned out unreadable). */
    fun reset() {
        catalog = BUILT_IN_CATALOG
    }

    val ALL: List<Platform> get() = catalog.platforms
    val byId: Map<String, Platform> get() = catalog.byId
    val byExtension: Map<String, Platform> get() = catalog.byExtension
    val byFolderName: Map<String, Platform> get() = catalog.byFolderName
}
