package com.gamelaunch.frontend.domain.usecase

import java.io.File

internal object ArcadeBiosClassifier {
    /**
     * Arcade emulators load some games together with a second archive that holds the arcade
     * board's own system files, such as neogeo.zip. It has to sit next to the games, but it isn't
     * one itself.
     *
     * Arcade archives must carry their exact set name to work, and a set name belongs to one
     * thing only, so an exact match can't hide a game with a similar name.
     */
    fun isBios(file: File, platformId: String?): Boolean =
        platformId in ARCADE_PLATFORM_IDS &&
            file.extension.lowercase() in ARCHIVE_EXTENSIONS &&
            file.nameWithoutExtension.lowercase() in BIOS_SETS

    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")

    private val ARCADE_PLATFORM_IDS = setOf(
        "mame", "fbneo", "neogeo", "cps1", "cps2", "cps3", "naomi", "naomi2", "atomiswave"
    )

    // Sets that MAME, MAME 2003-Plus, FinalBurn Neo or Flycast themselves mark as a BIOS or as
    // internal chip code. A set missing here is still listed, which is safer than hiding a game.
    private val BIOS_SETS = setOf(
        // SNK, IGS, Kaneko, Data East, NMK, Konami
        "neogeo", "hng64", "pgm", "skns", "decocass", "nmk004", "bubsys", "konamigx", "konamigv", "sys573", "kviper",
        // Sega and Sammy
        "stvbios", "megatech", "megaplay", "naomi", "naomi2", "naomigd", "hod2bios", "f355dlx", "f355bios",
        "airlbios", "awbios", "segasp", "hikaru", "chihiro", "triforce", "lindbios",
        // PlayStation-based boards
        "cpzn1", "cpzn2", "coh1000c", "coh3002c", "coh1000t", "coh1002t", "coh3002t",
        "acpsx", "psarc95", "taitofx1", "tps",
        // Namco, Taito, Atari, Midway, Yamaha and other chips
        "namcoc69", "namcoc70", "namcoc74", "namcoc75", "namcoc76", "cchip", "atarisy1", "midssio", "ym2608",
        // Nintendo and others
        "playch10", "nss", "sfcbox", "aleck64", "cvs", "isgsm", "crysbios", "maxaflex", "ar_bios", "alg_bios",
        "macsbios", "mac2bios"
    )
}
