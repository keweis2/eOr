package com.gamelaunch.frontend.domain.platform

import com.gamelaunch.frontend.domain.model.KnownEmulator
import com.gamelaunch.frontend.domain.model.LaunchSpec
import com.gamelaunch.frontend.domain.model.RomUriMode

/**
 * Emulator data compiled into the app. This is the offline fallback for [PlatformCatalog] — a
 * downloaded catalog merges on top of it (see [PlatformCatalog.mergedWith]) but never removes it.
 */
object BuiltInEmulators {

    // Both RetroArch variants — com.retroarch.aarch64 ships on Retroid Pocket devices.
    val RETROARCH_PACKAGES = setOf("com.retroarch.aarch64", "org.libretro.retroarch")

    val KNOWN_EMULATORS: List<KnownEmulator> = listOf(
        // RetroArch variants
        KnownEmulator("com.retroarch.aarch64",              "RetroArch (AArch64)"),          // Retroid Pocket build
        KnownEmulator("org.libretro.retroarch",             "RetroArch"),
        // PS1 / PS2 / PS3 / PSP / Vita
        KnownEmulator("com.github.stenzek.duckstation",     "DuckStation (PS1)"),
        KnownEmulator("xyz.aethersx2.android",              "NetherSX2 / AetherSX2 (PS2)"),  // shared package id
        KnownEmulator("xyz.trizle.nethersx2",               "NetherSX2 (PS2)"),
        KnownEmulator("net.play.ptmk.ps2",                  "AetherSX2 (PS2)"),
        KnownEmulator("com.armsx2",                         "ARMSX2 (PS2)"),
        KnownEmulator("com.chuckstation.chuckstation3",     "ChuckStation3 (PS3)"),
        KnownEmulator("org.ppsspp.ppssppgold",              "PPSSPP Gold (PSP)"),
        KnownEmulator("org.ppsspp.ppsspp",                  "PPSSPP (PSP)"),
        KnownEmulator("org.vita3k.emulator",                "Vita3K (PS Vita)"),
        // N64
        KnownEmulator("org.mupen64plusae.v3.fzurita.pro",   "Mupen64Plus FZ Pro (N64)"),    // Retroid Pocket build
        KnownEmulator("org.mupen64plusae.v3.fzurita",       "Mupen64Plus FZ (N64)"),
        // GameCube / Wii / Wii U
        KnownEmulator("org.dolphinemu.dolphinemu",          "Dolphin (GC/Wii)"),
        KnownEmulator("info.cemu.cemu",                     "Cemu (Wii U)"),                 // lowercase pkg name
        // NDS / 3DS
        KnownEmulator("me.magnum.melonds",                  "melonDS (NDS)"),
        KnownEmulator("com.dsemu.drastic",                  "DraStic (NDS)"),
        KnownEmulator("org.azahar_emu.azahar",              "Azahar (3DS)"),
        KnownEmulator("org.citra.emu",                      "Citra (3DS)"),                  // Retroid Pocket build
        KnownEmulator("com.weihuoya.citra",                 "Citra MMJ (3DS)"),
        KnownEmulator("org.citra_emu.citra",                "Citra (3DS)"),
        // Switch
        KnownEmulator("dev.eden.eden_emulator",             "Eden (Switch)"),                // Retroid Pocket build
        KnownEmulator("dev.eden.emulator",                  "Eden (Switch)"),
        KnownEmulator("org.sudachi.sudachi_emu",            "Sudachi (Switch)"),             // Retroid Pocket build
        KnownEmulator("org.yuzu.yuzu_emu",                  "Yuzu (Switch)"),
        // Dreamcast / Saturn
        KnownEmulator("io.recompiled.redream",              "Redream (Dreamcast)"),
        KnownEmulator("com.reicast.emulator",               "Reicast (Dreamcast)"),
        KnownEmulator("com.flycast.emulator",               "Flycast (Dreamcast)"),
        KnownEmulator("org.devmiyax.yabasanshioro2.pro",   "Yaba Sanshiro 2 Pro (Saturn)"), // Retroid Pocket build
        KnownEmulator("org.devmiyax.yabasanshioro2",       "Yaba Sanshiro 2 (Saturn)"),
        // Classic handhelds / SNES
        KnownEmulator("com.explusalpha.GbaEmu",             "GBA.emu (GBA)"),
        KnownEmulator("com.explusalpha.GbcEmu",             "GBC.emu (GBC/GB)"),
        KnownEmulator("com.explusalpha.Snes9xEmu",          "Snes9x EX+ (SNES)"),
        // PC / Steam launchers
        KnownEmulator("com.valvesoftware.steamlink",         "Steam Link"),
        KnownEmulator("app.gamenative",                     "GameNative"),
        KnownEmulator("com.droiddeck.launcher",             "DroidDeck"),
        KnownEmulator("com.saber.gamehub",                  "GameHub"),
        // Other
        KnownEmulator("ru.playsoftware.j2meloader",         "J2ME Loader"),
        KnownEmulator("org.adars.xeo",                      "Xeo (Xbox 360)"),
        // Also in the Obtainium Emulation Pack (github.com/RJNY/Obtainium-Emulation-Pack)
        KnownEmulator("com.nanodata.armsx", "ARMSX1 (PS1)"),
        KnownEmulator("com.armsx2.nightly", "ARMSX2 Nightly (PS2)"),
        KnownEmulator("xyz.aethersx2.tturnip", "NetherSX2-Turnip (PS2)"),
        KnownEmulator("aenu.aps3e", "aPS3e (PS3)"),
        KnownEmulator("com.armsx3", "ARMSX3 (PS3)"),
        KnownEmulator("net.rpcsx", "RPCSX (PS3)"),
        KnownEmulator("com.joeysretro.joey64", "Joey64 (N64)"),
        KnownEmulator("io.github.gopher64.gopher64", "Gopher64 (N64)"),
        KnownEmulator("com.joeyos.dolphinemu", "DolphinCS (GC/Wii)"),
        KnownEmulator("org.dolphinemu.mmjr", "Dolphin MMJR2 (GC/Wii)"),
        KnownEmulator("info.cemu.cemu.watermelonu", "WatermelonU (Wii U)"),
        KnownEmulator("me.magnum.melondualds", "WatermelonDS (NDS)"),
        KnownEmulator("me.magnum.melonds.nightly", "melonDS Nightly (NDS)"),
        KnownEmulator("com.seedlessds.app", "SeedlessDS (NDS)"),
        KnownEmulator("io.github.rfandango.azahar", "Azahar RF (3DS)"),
        KnownEmulator("dev.eden.eden_nightly", "Eden Nightly (Switch)"),
        KnownEmulator("dev.igawa6.edenduo", "Eden Duo (Switch)"),
        KnownEmulator("org.citron.citron_emu", "Citron Neo (Switch)"),
        KnownEmulator("dev.lemon.lemon_emulator", "Lemon (Switch)"),
        KnownEmulator("dev.nxnative.android.peanuts", "Peanuts Native (Switch)"),
        KnownEmulator("com.rfandango.haku_x", "hakuX (Xbox)"),
        KnownEmulator("com.izzy2lost.x1box", "X1 BOX (Xbox)"),
        KnownEmulator("xendroid.compose", "XenDroid (Xbox 360)"),
        KnownEmulator("emu.x360mobile.com", "X360 Mobile (Xbox 360)"),
        KnownEmulator("io.wip.pico8", "PICO-8 Android"),
        KnownEmulator("org.scummvm.scummvm", "ScummVM"),
        KnownEmulator("io.github.itsretropup.boomdroid", "BoomDroid (Doom and more)"),
        KnownEmulator("io.navivani.swiff", "Swiff (Flash)"),
        KnownEmulator("org.tvp.kirikiri2_yuri_debloated_10309", "Kirikiroid2 (visual novels)"),
        KnownEmulator("gamehub.lite", "GameHub Lite"),
        KnownEmulator("app.gameplay", "Gameplay"),
        KnownEmulator("com.winlator", "Winlator"),
        KnownEmulator("com.winlator.cmod", "Winlator CMod"),
        KnownEmulator("com.winlator.ludashi", "Winlator-Ludashi"),
        KnownEmulator("org.force9.starboard", "Starboard (PortMaster)"),
        // Frontends & Launchers
        KnownEmulator("org.es_de.frontend",                 "ES-DE (Frontend)"),
        KnownEmulator("com.magneticchen.daijishou",         "Daijishō (Frontend)"),
        KnownEmulator("org.pegasus_frontend.pegasus",       "Pegasus (Frontend)"),
        KnownEmulator("org.pegasus_frontend.Pegasus",       "Pegasus (Frontend)"),
        KnownEmulator("com.digdroid.alman.dig",             "Dig (Frontend)"),
        KnownEmulator("com.retrogamer.resetcollection",     "Reset Collection (Frontend)"),
        KnownEmulator("com.unbrokensoftware.launchbox",     "LaunchBox (Frontend)"),
        KnownEmulator("com.lucasfeis.beacon",               "Beacon (Frontend)"),
        KnownEmulator("com.k2.consolelauncher",             "Console Launcher (Frontend)")
    )

    // Ordered preference list per platform — first installed entry wins during auto-detect.
    // Each list puts the Retroid Pocket-specific variant first, then the standard variant, then
    // RetroArch as the universal fallback (also as two variants).
    val PLATFORM_EMULATOR_PRIORITY: Map<String, List<String>> = mapOf(
        "nes"       to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "snes"      to listOf("com.explusalpha.Snes9xEmu", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "n64"       to listOf("org.mupen64plusae.v3.fzurita.pro", "org.mupen64plusae.v3.fzurita", "com.joeysretro.joey64", "io.github.gopher64.gopher64", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "gb"        to listOf("com.explusalpha.GbcEmu", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "gbc"       to listOf("com.explusalpha.GbcEmu", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "gba"       to listOf("com.explusalpha.GbaEmu", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "nds"       to listOf("com.dsemu.drastic", "me.magnum.melonds", "me.magnum.melondualds", "me.magnum.melonds.nightly", "com.seedlessds.app", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "3ds"       to listOf("org.azahar_emu.azahar", "org.citra.emu", "com.weihuoya.citra", "org.citra_emu.citra", "io.github.rfandango.azahar", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "switch"    to listOf("dev.eden.eden_emulator", "dev.eden.emulator", "org.sudachi.sudachi_emu", "org.yuzu.yuzu_emu", "dev.eden.eden_nightly", "dev.igawa6.edenduo", "org.citron.citron_emu", "dev.lemon.lemon_emulator", "dev.nxnative.android.peanuts"),
        "ps1"       to listOf("com.github.stenzek.duckstation", "com.nanodata.armsx", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "ps2"       to listOf("xyz.aethersx2.android", "xyz.trizle.nethersx2", "net.play.ptmk.ps2", "com.armsx2", "com.armsx2.nightly", "xyz.aethersx2.tturnip", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "ps3"       to listOf("com.chuckstation.chuckstation3", "aenu.aps3e", "com.armsx3", "net.rpcsx"),
        "psp"       to listOf("org.ppsspp.ppssppgold", "org.ppsspp.ppsspp", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "dc"        to listOf("io.recompiled.redream", "com.flycast.emulator", "com.reicast.emulator", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "genesis"   to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "sms"       to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "gg"        to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "saturn"    to listOf("org.devmiyax.yabasanshioro2.pro", "org.devmiyax.yabasanshioro2", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "32x"       to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "atari2600" to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "mame"      to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "fbneo"     to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "neogeo"    to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "ngp"       to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "pcengine"  to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "segacd"    to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "3do"       to listOf("com.retroarch.aarch64", "org.libretro.retroarch"),
        "gc"        to listOf("org.dolphinemu.dolphinemu", "com.joeyos.dolphinemu", "org.dolphinemu.mmjr", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "wii"       to listOf("org.dolphinemu.dolphinemu", "com.joeyos.dolphinemu", "org.dolphinemu.mmjr", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "wiiu"      to listOf("info.cemu.cemu", "info.cemu.cemu.watermelonu", "com.retroarch.aarch64", "org.libretro.retroarch"),
        "psvita"    to listOf("org.vita3k.emulator"),
        "steam"     to listOf("app.gamenative", "com.droiddeck.launcher", "com.saber.gamehub", "com.valvesoftware.steamlink", "gamehub.lite", "app.gameplay", "com.winlator", "com.winlator.cmod", "com.winlator.ludashi"),
        "xbox360"   to listOf("org.adars.xeo", "xendroid.compose", "emu.x360mobile.com")
    )

    /** Verified launch recipes (all checked on a Retroid Pocket 4 unless noted). */
    val LAUNCH_SPECS: Map<String, LaunchSpec> = mapOf(
        // From here to the PS1 entry: taken from ES-DE's Android find rules and the emulators' own
        // manifests. Only WatermelonDS was launched on a device. When an emulator refuses one, eOr opens its game list.
        "com.nanodata.armsx" to LaunchSpec(
            "com.armsx2.Main"
        ),
        "com.armsx2.nightly" to LaunchSpec(
            "com.armsx2.MainActivity", mimeType = "application/octet-stream"
        ),
        "xyz.aethersx2.tturnip" to LaunchSpec(
            "xyz.aethersx2.android.EmulationActivity", romExtraKey = "bootPath", action = LaunchSpec.ACTION_MAIN
        ),
        "aenu.aps3e" to LaunchSpec(
            "aenu.aps3e.EmulatorActivity", romExtraKey = "iso_uri", action = "aenu.intent.action.APS3E", romUriMode = RomUriMode.CONTENT
        ),
        "com.armsx3" to LaunchSpec(
            "com.armsx2.Main", romExtraKey = "path", action = LaunchSpec.ACTION_NONE
        ),
        "com.joeysretro.joey64" to LaunchSpec(
            "com.joeysretro.joey64.MainActivity", mimeType = "application/octet-stream", romUriMode = RomUriMode.CONTENT
        ),
        "io.github.gopher64.gopher64" to LaunchSpec(
            "io.github.gopher64.gopher64.SlintActivity", mimeType = "application/octet-stream", romUriMode = RomUriMode.CONTENT
        ),
        "com.joeyos.dolphinemu" to LaunchSpec(
            "org.dolphinemu.dolphinemu.ui.main.MainActivity", romExtraKey = "AutoStartFile", action = LaunchSpec.ACTION_MAIN
        ),
        "org.dolphinemu.mmjr" to LaunchSpec(
            "org.dolphinemu.dolphinemu.ui.main.MainActivity", romExtraKey = "AutoStartFile", action = LaunchSpec.ACTION_MAIN
        ),
        "info.cemu.cemu.watermelonu" to LaunchSpec(
            "info.cemu.cemu.emulation.EmulationActivity", mimeType = "application/octet-stream", romUriMode = RomUriMode.CONTENT
        ),
        "me.magnum.melondualds" to LaunchSpec(
            "me.magnum.melonds.ui.emulator.EmulatorActivity", romExtraKey = "uri", action = "me.magnum.melondualds.LAUNCH_ROM", romUriMode = RomUriMode.CONTENT
        ),
        "me.magnum.melonds.nightly" to LaunchSpec(
            "me.magnum.melonds.ui.emulator.EmulatorActivity", romExtraKey = "uri", action = "me.magnum.melonds.nightly.LAUNCH_ROM", romUriMode = RomUriMode.CONTENT
        ),
        "com.seedlessds.app" to LaunchSpec(
            "com.seedlessds.app.LaunchGame", romExtraKey = "rom_path", action = LaunchSpec.ACTION_NONE
        ),
        "io.github.rfandango.azahar" to LaunchSpec(
            "org.citra.citra_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "dev.eden.eden_nightly" to LaunchSpec(
            "org.yuzu.yuzu_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "dev.igawa6.edenduo" to LaunchSpec(
            "org.yuzu.yuzu_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "org.citron.citron_emu" to LaunchSpec(
            "org.citron.citron_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "dev.lemon.lemon_emulator" to LaunchSpec(
            "dev.lemon.lemon_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "dev.nxnative.android.peanuts" to LaunchSpec(
            "dev.nxnative.android.peanuts.Launch"
        ),
        "com.rfandango.haku_x" to LaunchSpec(
            "com.rfandango.haku_x.LauncherActivity", romUriMode = RomUriMode.CONTENT
        ),
        "com.izzy2lost.x1box" to LaunchSpec(
            "com.izzy2lost.x1box.LauncherActivity", romUriMode = RomUriMode.CONTENT
        ),
        "xendroid.compose" to LaunchSpec(
            "xendroid.compose.EmulatorHostActivity", action = LaunchSpec.ACTION_NONE, romUriMode = RomUriMode.CONTENT
        ),
        "io.wip.pico8" to LaunchSpec(
            "com.godot.game.GodotAppLauncher", action = LaunchSpec.ACTION_NONE, romUriMode = RomUriMode.CONTENT
        ),
        // PS1 — DuckStation reads the ROM from a "bootPath" extra, not VIEW data.
        "com.github.stenzek.duckstation" to
            LaunchSpec("com.github.stenzek.duckstation.EmulationActivity",
                       romExtraKey = "bootPath", action = LaunchSpec.ACTION_MAIN),
        // PS2 — NetherSX2 / AetherSX2 share DuckStation's launch convention (same author).
        "xyz.aethersx2.android" to
            LaunchSpec("xyz.aethersx2.android.EmulationActivity",
                       romExtraKey = "bootPath", action = LaunchSpec.ACTION_MAIN),
        "xyz.trizle.nethersx2" to
            LaunchSpec("xyz.aethersx2.android.EmulationActivity",
                       romExtraKey = "bootPath", action = LaunchSpec.ACTION_MAIN),
        "net.play.ptmk.ps2" to
            LaunchSpec("xyz.aethersx2.android.EmulationActivity",
                       romExtraKey = "bootPath", action = LaunchSpec.ACTION_MAIN),
        // PS2 — ARMSX2 reads getData(). Its intent filters need a MIME type, so an untyped VIEW intent
        // only opens its game list. Verified with ARMSX2 3.0.6 on the Anbernic RG DDS.
        "com.armsx2" to
            LaunchSpec("com.armsx2.MainActivity", mimeType = "application/octet-stream"),
        // PS3 — ChuckStation 3 NativeActivity shim
        "com.chuckstation.chuckstation3" to
            LaunchSpec("com.chuckstation.chuckstation3.MainActivity"),
        // GameCube / Wii — Dolphin boots a game when MainActivity gets an "AutoStartFile" path
        // extra. It must NOT be an ACTION_VIEW intent (its MainActivity rejects VIEW), otherwise
        // it just opens the game-list menu and sits on a loading screen.
        "org.dolphinemu.dolphinemu" to
            LaunchSpec("org.dolphinemu.dolphinemu.ui.main.MainActivity",
                       romExtraKey = "AutoStartFile", action = LaunchSpec.ACTION_MAIN),
        // PSP — PPSSPP reads getData().
        "org.ppsspp.ppsspp"     to LaunchSpec("org.ppsspp.ppsspp.PpssppActivity"),
        "org.ppsspp.ppssppgold" to LaunchSpec("org.ppsspp.ppsspp.PpssppActivity"),
        // NDS — DraStic boots a game when its DraSticActivity receives a "GAMEPATH" string extra; it
        // then forwards to DraSticEmuActivity. Verified on the Anbernic RG DS build (r2.5.2.2a). This
        // is the standard package for both the Play Store and Anbernic builds.
        "com.dsemu.drastic" to
            LaunchSpec("com.dsemu.drastic.DraSticActivity",
                       romExtraKey = "GAMEPATH", action = LaunchSpec.ACTION_MAIN),
        // NDS — melonDS's EmulatorActivity crashes (ConcurrentModificationException) when launched
        // cold from outside, and the warm-then-launch workaround is blocked by Android's
        // background-activity-start policy. Open its ROM list instead so it never crashes; the
        // user taps the game there. (DraStic or a RetroArch DS core give true direct-boot.)
        "me.magnum.melonds" to LaunchSpec("me.magnum.melonds.ui.romlist.RomListActivity"),
        // N64 — Mupen64Plus FZ splash screen forwards to GameActivity.
        "org.mupen64plusae.v3.fzurita"     to LaunchSpec("paulscode.android.mupen64plusae.SplashActivity"),
        "org.mupen64plusae.v3.fzurita.pro" to LaunchSpec("paulscode.android.mupen64plusae.SplashActivity"),
        // Dreamcast — Redream only accepts a file:// scheme.
        "io.recompiled.redream" to LaunchSpec("io.recompiled.redream.MainActivity"),
        // Saturn — Yaba Sanshiro game activity reads getData().
        "org.devmiyax.yabasanshioro2"     to LaunchSpec("org.uoyabause.android.Yabause"),
        "org.devmiyax.yabasanshioro2.pro" to LaunchSpec("org.uoyabause.android.Yabause"),
        // Azahar's exported emulation activity accepts ACTION_VIEW content URIs.
        "org.azahar_emu.azahar" to LaunchSpec(
            "org.citra.citra_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        // 3DS — Citra (MMJ) reads the ROM from a "GamePath" extra.
        "org.citra.emu" to LaunchSpec("org.citra.emu.ui.EmulationActivity",
                                      romExtraKey = "GamePath", action = LaunchSpec.ACTION_MAIN),
        // Switch — Yuzu-derived emulators expose an EmulationActivity that reads getData().
        // Eden needs a FileProvider content URI and temporary read permission for eOr's ROM file.
        "dev.eden.eden_emulator"  to LaunchSpec(
            "org.yuzu.yuzu_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "dev.eden.emulator"       to LaunchSpec(
            "org.yuzu.yuzu_emu.activities.EmulationActivity", romUriMode = RomUriMode.CONTENT
        ),
        "org.yuzu.yuzu_emu"       to LaunchSpec("org.yuzu.yuzu_emu.activities.EmulationActivity"),
        "org.sudachi.sudachi_emu" to LaunchSpec("org.sudachi.sudachi_emu.activities.EmulationActivity"),
        // Xbox 360 — Xeo accepts VIEW intent with scheme="file" and mimeType="application/octet-stream"
        "org.adars.xeo"           to LaunchSpec(
            activity = "org.adars.xeo.ui.MainActivity",
            action = LaunchSpec.ACTION_VIEW,
            mimeType = "application/octet-stream"
        ),
    )
}
