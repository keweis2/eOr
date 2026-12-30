package com.gamelaunch.frontend

import android.content.Context
import android.content.res.AssetManager
import com.gamelaunch.frontend.domain.platform.ArcadeNameResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.io.File

/** Reads the name table that eOr ships. */
class ArcadeNameResolverTest {
    private val assetFolder = File("src/main/assets")
    private val assets: AssetManager = mock {
        on { open(any()) } doAnswer { File(assetFolder, it.getArgument<String>(0)).inputStream() }
    }
    private val context: Context = mock { on { assets } doReturn this@ArcadeNameResolverTest.assets }
    private val resolver = ArcadeNameResolver(context)

    @Test fun `knows the arcade short names`() {
        assertEquals("Action Fighter", resolver.resolve("fbneo", "afighter.zip"))
        assertEquals("After Burner II", resolver.resolve("mame", "ABURNER2.ZIP"))
        assertNull(resolver.resolve("mame", "notagame.zip"))
        assertNull(resolver.resolve("snes", "afighter.zip"))
    }

    /** The Android build drops ".gz" from an asset's name, so the app can't find it on a device. */
    @Test fun `no asset is gzipped`() {
        assertEquals(emptyList<File>(), assetFolder.walk().filter { it.extension == "gz" }.toList())
    }
}
