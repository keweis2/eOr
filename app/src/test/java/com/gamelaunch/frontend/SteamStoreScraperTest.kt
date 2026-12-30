package com.gamelaunch.frontend

import com.gamelaunch.frontend.data.network.SteamStoreApi
import com.gamelaunch.frontend.data.network.SteamStoreScraper
import com.gamelaunch.frontend.data.network.dto.SteamAppDetails
import com.gamelaunch.frontend.data.network.dto.SteamItemsResponse
import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class SteamStoreScraperTest {

    private val cdn = "https://shared.akamai.steamstatic.com/store_item_assets/steam/apps"

    /** Answers like Steam does, with [existing] as the only images at fixed addresses. */
    private class FakeApi(val json: String, val existing: Set<String> = emptySet()) : SteamStoreApi {
        var detailCalls = 0
        override suspend fun items(inputJson: String): Response<SteamItemsResponse> =
            Response.success(Gson().fromJson(json, SteamItemsResponse::class.java))
        override suspend fun details(appId: String, filters: String, language: String): Response<Map<String, SteamAppDetails>> {
            detailCalls++
            throw IOException("offline")
        }
        override suspend fun head(url: String): Response<Void> =
            if (url in existing) Response.success(null) else throw IOException("404")
    }

    private val full = """{"response":{"store_items":[{"appid":42,"success":1,"name":"Coin™  Pusher®",
        "basic_info":{"short_description":"Push\r\ncoins."},
        "assets":{"asset_url_format":"steam/apps/42/${'$'}{FILENAME}?t=9","library_capsule":"aa/c.jpg","library_capsule_2x":"bb/c2.jpg"},
        "release":{"steam_release_date":1774945976,"original_release_date":946728000},
        "screenshots":{"all_ages_screenshots":[{"filename":"steam/apps/42/two.jpg","ordinal":2},{"filename":"steam/apps/42/one.jpg","ordinal":1}]}}]}}"""

    @Test fun `reads the cover, first screenshot and details`() = runTest {
        val g = SteamStoreScraper(FakeApi(full)).find("42", wantBoxArt = true, wantLogo = true, wantGenre = true)!!
        assertEquals("$cdn/42/bb/c2.jpg?t=9", g.cover)
        assertEquals("$cdn/42/one.jpg", g.screenshot)
        assertEquals("Coin Pusher", g.title)
        assertEquals("Push coins.", g.description)
        assertEquals(2000, g.releaseYear)
        assertNull("a logo that isn't there is not claimed", g.logo)
        assertNull("losing the genre request keeps the rest", g.genre)
    }

    @Test fun `without listed files, the fixed addresses are used only when they exist`() = runTest {
        val bare = """{"response":{"store_items":[{"appid":42,"success":1,"name":"Old"}]}}"""
        val api = FakeApi(bare, setOf("$cdn/42/library_600x900.jpg", "$cdn/42/logo.png"))
        val g = SteamStoreScraper(api).find("42", wantBoxArt = true, wantLogo = true, wantGenre = false)!!
        assertEquals("$cdn/42/library_600x900.jpg", g.cover)
        assertEquals("$cdn/42/logo.png", g.logo)
        assertEquals(0, api.detailCalls)
    }

    @Test fun `an unknown app gives nothing`() = runTest {
        val unknown = """{"response":{"store_items":[{"appid":42,"success":15}]}}"""
        assertNull(SteamStoreScraper(FakeApi(unknown)).find("42", true, true, true))
        assertNull(SteamStoreScraper(FakeApi("""{"response":{}}""")).find("42", true, true, true))
    }
}
