package com.gamelaunch.frontend

import com.gamelaunch.frontend.platform.display.DualScreenDevices
import com.gamelaunch.frontend.platform.display.DualScreenDevices.Layout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        // RG DDS: top primary, so swapping the menu onto the bottom panel puts the fan on top.
        assertTrue(DualScreenDevices.artworkOnTop(swap = true, "Anbernic", "RG_DDS", "pineapple"))
        assertFalse(DualScreenDevices.artworkOnTop(swap = false, "Anbernic", "RG_DDS", "pineapple"))
        // Unknown devices keep the old behaviour: up unless swapped.
        assertTrue(DualScreenDevices.artworkOnTop(swap = false, "Acme", "Phone", "phone"))
        assertFalse(DualScreenDevices.artworkOnTop(swap = true, "Acme", "Phone", "phone"))
    }
}
