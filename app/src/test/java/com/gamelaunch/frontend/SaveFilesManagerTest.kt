package com.gamelaunch.frontend

import android.app.Application
import android.content.Context
import com.gamelaunch.frontend.data.sync.BackupResult
import com.gamelaunch.frontend.data.sync.SaveFilesManager
import com.gamelaunch.frontend.data.sync.SyncthingController.SyncFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.File
import java.util.zip.ZipFile

@ConscryptMode(ConscryptMode.Mode.OFF)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class SaveFilesManagerTest {
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var manager: SaveFilesManager
    private lateinit var saves: File
    private lateinit var backups: File

    @Before fun setUp() {
        val filesDir = tmp.newFolder("files")
        val context = mock<Context> { on { this.filesDir } doReturn filesDir }
        manager = SaveFilesManager(context)
        saves = tmp.newFolder("storage")
        backups = File(filesDir, "sync_backups")
    }

    private fun folder(id: String) = SyncFolder("eor-$id", id, File(saves, id).apply { mkdirs() }.path)

    private fun SyncFolder.write(path: String, text: String) =
        File(this.path, path).apply { parentFile!!.mkdirs() }.writeText(text)

    private fun zipsOf(folder: SyncFolder) =
        backups.listFiles().orEmpty().filter { it.name.startsWith(folder.id) && it.extension == "zip" }

    private fun contentsOf(zip: File): Map<String, String> = ZipFile(zip).use { z ->
        z.entries().asSequence().associate { it.name to z.getInputStream(it).reader().readText() }
    }

    @Test fun `backs up a folder that only holds subfolders, as PSP saves do`() {
        val psp = folder("savedata")
        psp.write("ULUS10041/DATA.BIN", "one")
        psp.write("ULUS10041/PARAM.SFO", "two")
        psp.write("ULES00151/deep/DATA.BIN", "three")

        assertEquals(BackupResult(1, 0), manager.backupNewFolders(listOf(psp)))
        assertEquals(
            mapOf(
                "ULUS10041/DATA.BIN" to "one",
                "ULUS10041/PARAM.SFO" to "two",
                "ULES00151/deep/DATA.BIN" to "three"
            ),
            contentsOf(zipsOf(psp).single())
        )
    }

    @Test fun `each folder is backed up once, including one that appears later`() {
        val first = folder("retroarch").apply { write("a.srm", "a") }
        assertEquals(BackupResult(1, 0), manager.backupNewFolders(listOf(first)))
        assertNull(manager.backupNewFolders(listOf(first)))

        val later = folder("drastic").apply { write("b.dsv", "b") }
        assertEquals(BackupResult(1, 0), manager.backupNewFolders(listOf(first, later)))
        assertEquals(1, zipsOf(first).size)
        assertEquals(1, zipsOf(later).size)
    }

    @Test fun `after an update, picks up only the folders older versions skipped`() {
        val flat = folder("retroarch").apply { write("a.srm", "a") }
        val psp = folder("savedata").apply { write("ULUS10041/DATA.BIN", "one") }
        backups.mkdirs()
        File(backups, ".initial_done").createNewFile()
        File(backups, "${flat.id}-20260901-120000.zip").writeText("old backup")

        assertEquals(BackupResult(1, 0), manager.backupNewFolders(listOf(flat, psp)))
        assertEquals("old backup", zipsOf(flat).single().readText())
        assertEquals(1, zipsOf(psp).size)
    }

    @Test fun `an empty folder needs no backup, now or once synced saves arrive`() {
        val empty = folder("savedata")
        empty.write(".stfolder/syncthing-folder.txt", "marker")
        assertEquals(BackupResult(0, 0), manager.backupNewFolders(listOf(empty)))
        empty.write("ULUS10041/DATA.BIN", "from the other device")
        assertNull(manager.backupNewFolders(listOf(empty)))
        assertTrue(zipsOf(empty).isEmpty())
    }

    @Test fun `a failed backup leaves no zip and is retried`() {
        val psp = folder("savedata").apply { write("ULUS10041/DATA.BIN", "one") }
        val save = File(psp.path, "ULUS10041/DATA.BIN")
        save.setReadable(false)
        assertEquals(BackupResult(0, 1), manager.backupNewFolders(listOf(psp)))
        assertTrue(zipsOf(psp).isEmpty())

        save.setReadable(true)
        assertEquals(BackupResult(1, 0), manager.backupNewFolders(listOf(psp)))
        assertEquals("one", contentsOf(zipsOf(psp).single())["ULUS10041/DATA.BIN"])
    }
}
