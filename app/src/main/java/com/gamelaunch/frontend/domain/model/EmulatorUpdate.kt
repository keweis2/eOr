package com.gamelaunch.frontend.domain.model

/** A newer published release than the installed build of an emulator eOr can natively check. */
data class EmulatorUpdate(
    val packageName: String,
    val displayName: String,
    val installedVersion: String?,
    val latestVersion: String,
    val sourceUrl: String
)

/** Whether any of these is a release the banner hasn't shown yet; [seen] maps package to version. */
fun List<EmulatorUpdate>.hasUnseen(seen: (packageName: String) -> String?): Boolean =
    any { seen(it.packageName) != it.latestVersion }
