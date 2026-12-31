package com.gamelaunch.frontend

import com.gamelaunch.frontend.image.storageRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StorageRootTest {
    @Test fun `finds the card or shared storage a file is on`() {
        assertEquals("/storage/1CE5-2B42", storageRoot("/storage/1CE5-2B42/eor_media/boxart/1.jpg"))
        assertEquals("/storage/emulated/0", storageRoot("/storage/emulated/0/ES-DE/1.png"))
    }

    @Test fun `leaves out files that are always there and web addresses`() {
        assertNull(storageRoot("/data/user/0/com.gamelaunch.frontend/files/media/boxart/1.jpg"))
        assertNull(storageRoot("https://example.com/storage/1.png"))
        assertNull(storageRoot(""))
    }
}
