package com.gamelaunch.frontend.domain.platform

import com.gamelaunch.frontend.domain.model.InstalledEmulator

/** What the emulator picker offers for one system: the [relevant] ones, and the [others] behind "Show all". */
data class EmulatorChoices(
    val relevant: List<InstalledEmulator>,
    val others: List<InstalledEmulator>
)

/**
 * Splits [all] known emulators into the ones that can play [platformId] and the rest.
 *
 * Relevant means the catalog lists it for the system. RetroArch additionally needs a known core,
 * because without one it opens but can't start the game. Installed emulators come first, each group
 * in the catalog's order of preference. [currentPackage] is always relevant, so a choice the player
 * already made stays visible even when it isn't listed for the system.
 *
 * A system the catalog knows no emulator for gets the full list, so the picker is never empty.
 */
fun PlatformCatalog.emulatorChoices(
    platformId: String,
    currentPackage: String?,
    all: List<InstalledEmulator>
): EmulatorChoices {
    val platform = byId[platformId]
    val hasCore = platform?.defaultCoreForRetroArch != null
    val retroArch = BuiltInEmulators.RETROARCH_PACKAGES
    // Same fallback as auto-detect: a system without a list of its own runs in RetroArch.
    val listed = (emulatorPriority[platformId] ?: retroArch.toList()) +
        listOfNotNull(platform?.defaultEmulatorPackage)
    val packages = listed.distinct().filter { it !in retroArch || hasCore }

    val byPackage = all.associateBy { it.packageName }
    val playable = packages.mapNotNull { byPackage[it] }
    if (playable.isEmpty()) return EmulatorChoices(relevant = all, others = emptyList())

    val current = currentPackage?.takeIf { it !in packages }?.let { byPackage[it] }
    val relevant = (listOfNotNull(current) + playable).sortedByDescending { it.isInstalled }
    val shown = relevant.map { it.packageName }.toSet()
    return EmulatorChoices(
        relevant = relevant,
        others = all.filter { it.packageName !in shown }.sortedByDescending { it.isInstalled }
    )
}
