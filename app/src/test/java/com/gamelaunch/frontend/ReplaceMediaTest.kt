package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.db.dao.GameMediaDao
import com.gamelaunch.frontend.data.db.entity.GameMediaEntity
import com.gamelaunch.frontend.data.preferences.AppDataStore
import com.gamelaunch.frontend.data.repository.MediaRepositoryImpl
import com.gamelaunch.frontend.domain.model.GameMedia
import com.gamelaunch.frontend.domain.model.isGameIcon
import com.gamelaunch.frontend.domain.repository.MediaUploadType
import android.graphics.Bitmap
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.File

/** Which files a download or a replace may touch, checked against real files. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class ReplaceMediaTest {
    @get:Rule val temp = TemporaryFolder()

    private val server = MockWebServer()
    private var row: GameMediaEntity? = null
    private val dao: GameMediaDao = mock()
    private lateinit var own: File
    private lateinit var repository: MediaRepositoryImpl

    private val newPicture = ByteArray(2000) { (it * 7).toByte() }

    @Before fun setUp() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when (request.path) {
                "/new.png" -> MockResponse().setBody(Buffer().write(newPicture))
                "/none" -> MockResponse().setBody("NOMEDIA")
                "/page" -> MockResponse().setBody("<!DOCTYPE html>" + "x".repeat(4000))
                else -> MockResponse().setResponseCode(404)
            }
        }
        server.start()
        whenever(dao.getMediaForGame(12)).thenAnswer { row }
        whenever(dao.upsertMedia(any())).thenAnswer { row = it.getArgument(0); Unit }
        whenever(dao.updateBoxArtLocalPath(any(), any())).thenAnswer { row = row?.copy(boxArtLocalPath = it.getArgument(1)); Unit }
        own = temp.newFolder("card", "eor_media")
        val store: AppDataStore = mock { on { mediaStoragePath } doReturn flowOf(own.parent!!) }
        repository = MediaRepositoryImpl(RuntimeEnvironment.getApplication(), dao, store, OkHttpClient())
    }

    @After fun tearDown() = server.shutdown()

    private fun url(path: String) = server.url(path).toString()

    private fun file(path: String, content: ByteArray = "old".toByteArray()) =
        File(temp.root, path).apply { parentFile!!.mkdirs(); writeBytes(content) }

    private fun picture(path: String, width: Int, height: Int) = file(path).apply {
        outputStream().use { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `a picture left by an earlier install is not used for another game`() = runTest {
        val otherGame = file("card/eor_media/boxart/12.jpg")
        row = GameMediaEntity(gameId = 12)

        val path = repository.downloadAndCacheBoxArt(12, url("/new.png"))!!

        assertArrayEquals(newPicture, File(path).readBytes())
        assertEquals(path, row!!.boxArtLocalPath)
        assertEquals("old", otherGame.readText())
    }

    @Test fun `replacing swaps in the new picture and deletes eOr's old one`() = runTest {
        val old = file("card/eor_media/boxart/12.jpg")
        row = GameMediaEntity(id = 5, gameId = 12, boxArtLocalPath = old.path, boxArtRemoteUrl = "https://old", videoLocalPath = "/v.mp4")

        repository.replaceMedia(GameMedia(gameId = 12, boxArtRemoteUrl = url("/new.png")))

        assertArrayEquals(newPicture, File(row!!.boxArtLocalPath!!).readBytes())
        assertEquals(url("/new.png"), row!!.boxArtRemoteUrl)
        assertEquals(5L, row!!.id)
        assertEquals("/v.mp4", row!!.videoLocalPath)
        assertFalse(old.exists())
    }

    @Test fun `the old picture stays when the new one doesn't arrive`() = runTest {
        for (bad in listOf("/missing", "/none", "/page")) {
            val old = file("card/eor_media/boxart/12.jpg")
            val before = GameMediaEntity(gameId = 12, boxArtLocalPath = old.path, boxArtRemoteUrl = "https://old", screenshotRemoteUrl = "https://shot")
            row = before

            repository.replaceMedia(GameMedia(gameId = 12, boxArtRemoteUrl = url(bad), screenshotRemoteUrl = url(bad)))

            assertEquals(bad, before, row)
            assertTrue(bad, old.exists())
            assertEquals(bad, listOf("12.jpg"), old.parentFile!!.list()!!.toList())
        }
    }

    @Test fun `replacing never touches an ES-DE file`() = runTest {
        val esde = file("ES-DE/downloaded_media/n3ds/covers/Game.png")
        val sameName = file("ES-DE/downloaded_media/n3ds/covers/12.png")
        for (cover in listOf(esde, sameName)) {
            row = GameMediaEntity(gameId = 12, boxArtLocalPath = cover.path)
            repository.replaceMedia(GameMedia(gameId = 12, boxArtRemoteUrl = url("/new.png")))
            assertNotEquals(cover.path, row!!.boxArtLocalPath)
            assertEquals("old", cover.readText())
        }
    }

    @Test fun `uploads are recognised as added by hand`() = runTest {
        val png = picture("cover.png", 300, 400).readBytes()
        repository.saveUploadedMedia(12, MediaUploadType.BOX_ART, png)
        repository.saveUploadedMedia(12, MediaUploadType.WHEEL, png)
        row = row!!.copy(boxArtRemoteUrl = "https://old") // from a scrape before the upload
        assertEquals(setOf(MediaUploadType.BOX_ART, MediaUploadType.WHEEL), repository.addedByHand(12))
    }

    @Test fun `files from before this version are told apart`() = runTest {
        suspend fun byHand(media: GameMediaEntity): Boolean { row = media; return repository.addedByHand(12).isNotEmpty() }
        val media = GameMediaEntity(gameId = 12)
        val jpg = picture("card/eor_media/boxart/12.jpg", 300, 400).path

        assertFalse("scraped", byHand(media.copy(boxArtLocalPath = jpg, boxArtRemoteUrl = "https://x")))
        assertTrue("uploaded", byHand(media.copy(boxArtLocalPath = jpg)))
        assertTrue("uploaded over a scrape", byHand(media.copy(
            boxArtLocalPath = picture("card/eor_media/boxart/12.png", 300, 400).path, boxArtRemoteUrl = "https://x")))
        assertFalse("3DS icon", byHand(media.copy(boxArtLocalPath = picture("card/eor_media/boxart/12.png", 48, 48).path)))
        assertFalse("Switch icon", byHand(media.copy(boxArtLocalPath = picture("card/eor_media/boxart/12.png", 256, 256).path)))
        assertTrue("uploaded logo", byHand(media.copy(wheelLogoLocalPath = file("card/eor_media/wheels/12.png").path, wheelLogoRemoteUrl = "https://x")))
        assertFalse("ES-DE", byHand(media.copy(boxArtLocalPath = "/sd/ES-DE/downloaded_media/n3ds/covers/12.png")))
    }

    @Test fun `only the 48 pixel icon of a 3DS game counts as an icon`() {
        assertTrue(isGameIcon(picture("icon.png", 48, 48).path))
        assertFalse(isGameIcon(picture("cover.png", 300, 400).path))
        assertFalse(isGameIcon(file("broken.png").path))
        assertFalse(isGameIcon("/nowhere/12.png"))
        assertFalse(isGameIcon(null))
    }
}
