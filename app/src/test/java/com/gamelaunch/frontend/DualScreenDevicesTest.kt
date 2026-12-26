package com.gamelaunch.frontend

import com.gamelaunch.frontend.platform.display.DualScreenDevices
import com.gamelaunch.frontend.platform.display.DualScreenDevices.Layout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DualScreenDevicesTest {

    @Test fun `AYN Thor puts the menu on the secondary display`() {
        assertEquals(
            Layout.MENU_ON_SECONDARY,
            DualScreenDevices.layoutFor(manufacturer = "AYN", model = "Thor", device = "thor")
        )
    }

    @Test fun `Anbernic RG DS puts artwork on the secondary display`() {
        assertEquals(
            Layout.ARTWORK_ON_SECONDARY,
            DualScreenDevices.layoutFor(manufacturer = "Anbernic", model = "RG DS", device = "rgds")
        )
    }

    @Test fun `unknown device defaults to artwork-on-secondary (never relaunches)`() {
        assertEquals(
            Layout.ARTWORK_ON_SECONDARY,
            DualScreenDevices.layoutFor(manufacturer = "Google", model = "Pixel 8", device = "shiba")
        )
    }

    @Test fun `flipped inverts the layout`() {
        assertEquals(Layout.MENU_ON_SECONDARY, Layout.ARTWORK_ON_SECONDARY.flipped())
        assertEquals(Layout.ARTWORK_ON_SECONDARY, Layout.MENU_ON_SECONDARY.flipped())
    }

    @Test fun `fan direction follows where the artwork panel physically is`() {
        // Original RG DS: bottom primary, artwork on the secondary (top) panel.
        assertTrue(DualScreenDevices.artworkOnTop(swap = false, "Anbernic", "RG DS", "rgds"))
        assertFalse(DualScreenDevices.artworkOnTop(swap = true, "Anbernic", "RG DS", "rgds"))
        // AYN Thor: top primary, artwork placed on the primary (top) panel.
        assertTrue(DualScreenDevices.artworkOnTop(swap = false, "AYN", "Thor", "thor"))
        assertFalse(DualScreenDevices.artworkOnTop(swap = true, "AYN", "Thor", "thor"))
        // RG DDS: top primary like the Thor, so its default puts the fan on top.
        assertTrue(DualScreenDevices.artworkOnTop(swap = false, "Anbernic", "RG_DDS", "pineapple"))
        assertFalse(DualScreenDevices.artworkOnTop(swap = true, "Anbernic", "RG_DDS", "pineapple"))
        // Unknown devices keep the old behaviour: up unless swapped.
        assertTrue(DualScreenDevices.artworkOnTop(swap = false, "Acme", "Phone", "phone"))
        assertFalse(DualScreenDevices.artworkOnTop(swap = true, "Acme", "Phone", "phone"))
    }

    @Test fun `RG DDS puts the menu on the secondary display, unlike the RG DS`() {
        assertEquals(Layout.MENU_ON_SECONDARY, DualScreenDevices.layoutFor("Anbernic", "RG_DDS", "pineapple"))
        assertTrue(DualScreenDevices.isRgDds("RG_DDS", "pineapple"))
        assertFalse(DualScreenDevices.isRgDds("RG DS", "rgds"))
        assertEquals(Layout.ARTWORK_ON_SECONDARY, DualScreenDevices.layoutFor("Anbernic", "RG DS", "rgds"))
    }

    @Test fun `RG DDS migration keeps an existing owner's screens where they were`() {
        // Swap was on to get the menu on the bottom; the corrected default already does that.
        assertEquals(false, DualScreenDevices.migratedRgDdsSwap(existingUser = true, swap = true))
        // Never swapped (menu on top): flip so it stays on top after the update.
        assertEquals(true, DualScreenDevices.migratedRgDdsSwap(existingUser = true, swap = false))
        // Fresh installs keep the corrected default.
        assertNull(DualScreenDevices.migratedRgDdsSwap(existingUser = false, swap = false))
    }

    @Test fun `RG DDS physical layout is the same before and after the migration`() {
        // Old classification (RG DS layout) with the owner's old swap vs the new one with the migrated swap.
        listOf(true, false).forEach { oldSwap ->
            val before = Layout.ARTWORK_ON_SECONDARY.let { if (oldSwap) it.flipped() else it }
            val newSwap = DualScreenDevices.migratedRgDdsSwap(existingUser = true, swap = oldSwap)!!
            val after = DualScreenDevices.layoutFor("Anbernic", "RG_DDS", "pineapple").let { if (newSwap) it.flipped() else it }
            assertEquals(before, after)
        }
    }
}
