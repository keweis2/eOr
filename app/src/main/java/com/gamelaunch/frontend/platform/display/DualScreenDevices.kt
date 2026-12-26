package com.gamelaunch.frontend.platform.display

import android.os.Build

/**
 * Maps a dual-screen handheld to how its two panels relate to Android's primary/secondary displays.
 *
 * Android exposes no API for a display's physical top/bottom position, and the target devices are
 * mirror images of each other, so we classify the known ones by [Build] identity. eOr always wants
 * the **interactive menu on the bottom panel** and **artwork on the top panel**.
 */
object DualScreenDevices {

    enum class Layout {
        /**
         * The bottom (menu) panel is already the primary display, so the Activity stays where it
         * launches and the artwork [android.app.Presentation] goes on the secondary (top) panel.
         * No Activity relaunch needed. This is the Anbernic RG DS, and the safe default.
         */
        ARTWORK_ON_SECONDARY,

        /**
         * The top panel is the primary display, so the bottom (menu) panel is the *secondary* one.
         * The interactive Activity must be relaunched onto the secondary display and the artwork
         * Presentation shown on the primary (top). This is the AYN Thor.
         */
        MENU_ON_SECONDARY;

        fun flipped(): Layout =
            if (this == ARTWORK_ON_SECONDARY) MENU_ON_SECONDARY else ARTWORK_ON_SECONDARY
    }

    /**
     * True for handhelds known to have a built-in second screen (AYN Thor, Anbernic RG DS). Used to
     * tell that panel apart from a real external display (HDMI / USB-C), which Android doesn't
     * distinguish in public API.
     */
    fun isKnownDualScreen(
        manufacturer: String = Build.MANUFACTURER,
        model: String = Build.MODEL,
        device: String = Build.DEVICE
    ): Boolean {
        val mf = manufacturer.lowercase()
        val m = model.lowercase()
        val d = device.lowercase()
        return mf.contains("ayn") || m.contains("thor") || d.contains("thor") ||
            mf.contains("anbernic") || m.contains("rg ds") || m.contains("rgds") ||
            d.contains("rgds") || d.contains("rg_ds")
    }

    /**
     * True when Android's primary display is the physically *top* panel: the AYN Thor, and the
     * Anbernic RG DDS (unlike the original RG DS, whose primary is the bottom panel). Unknown
     * devices assume a bottom primary, matching [layoutFor]'s default.
     */
    fun primaryIsTop(
        manufacturer: String = Build.MANUFACTURER,
        model: String = Build.MODEL,
        device: String = Build.DEVICE
    ): Boolean {
        val mf = manufacturer.lowercase()
        val m = model.lowercase()
        val d = device.lowercase()
        return mf.contains("ayn") || m.contains("thor") || d.contains("thor") || isRgDds(model, device)
    }

    /** The Anbernic RG DDS: top panel primary, like the AYN Thor (not the original RG DS). */
    fun isRgDds(model: String = Build.MODEL, device: String = Build.DEVICE): Boolean {
        val m = model.lowercase()
        val d = device.lowercase()
        return m.contains("rg_dds") || m.contains("rgdds") || m.contains("rg dds") || d.contains("rgdds")
    }

    /**
     * The RG DDS used to be classified like the RG DS, so its default put the menu on the top
     * panel and owners turned on "Swap screens" to fix it. Now that it defaults correctly, an
     * existing owner's swap flag means the opposite of what it did. Returns the swap value that
     * keeps their screens exactly where they were, or null to leave it alone (a fresh install,
     * which gets the corrected default).
     */
    fun migratedRgDdsSwap(existingUser: Boolean, swap: Boolean): Boolean? =
        if (existingUser) !swap else null

    /**
     * Whether the artwork panel (and its game fan) sits physically above the menu, given the
     * user's "Swap screens" setting. Controller up/down toward the fan follows this, not the swap
     * flag alone: on a top-primary device a swapped layout can still put the artwork on top.
     */
    fun artworkOnTop(
        swap: Boolean,
        manufacturer: String = Build.MANUFACTURER,
        model: String = Build.MODEL,
        device: String = Build.DEVICE
    ): Boolean {
        val layout = layoutFor(manufacturer, model, device).let { if (swap) it.flipped() else it }
        val artworkOnPrimary = layout == Layout.MENU_ON_SECONDARY
        return artworkOnPrimary == primaryIsTop(manufacturer, model, device)
    }

    /**
     * Classify the running device. Unknown devices default to [Layout.ARTWORK_ON_SECONDARY], which
     * never relaunches the Activity — the safe choice — and can be corrected with the manual
     * "Swap screens" setting (see [layoutFor]'s `swap` handling in DualScreenManager).
     */
    fun layoutFor(
        manufacturer: String = Build.MANUFACTURER,
        model: String = Build.MODEL,
        device: String = Build.DEVICE
    ): Layout {
        val mf = manufacturer.lowercase()
        val m = model.lowercase()
        val d = device.lowercase()
        return when {
            // AYN Thor — top screen is primary; the menu belongs on the secondary (bottom) panel.
            mf.contains("ayn") || m.contains("thor") || d.contains("thor") ->
                Layout.MENU_ON_SECONDARY

            // Anbernic RG DDS — top screen is primary, like the Thor. Checked before the RG DS
            // branch, which would otherwise match it by manufacturer.
            isRgDds(model, device) -> Layout.MENU_ON_SECONDARY

            // Anbernic RG DS — bottom (menu) is already primary; artwork goes on the secondary (top).
            mf.contains("anbernic") || m.contains("rg ds") || m.contains("rgds") ||
                d.contains("rgds") || d.contains("rg_ds") ->
                Layout.ARTWORK_ON_SECONDARY

            else -> Layout.ARTWORK_ON_SECONDARY
        }
    }
}
