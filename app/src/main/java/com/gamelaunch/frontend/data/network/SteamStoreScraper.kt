package com.gamelaunch.frontend.data.network

import com.gamelaunch.frontend.data.network.dto.SteamAssets
import com.gamelaunch.frontend.data.network.dto.SteamItemDto
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/** Artwork and details for a Steam game, looked up by its exact app id on Steam's public store. */
@Singleton
class SteamStoreScraper @Inject constructor(
    private val api: SteamStoreApi
) {
    data class SteamGame(
        val title: String?,
        val description: String?,
        val genre: String?,
        val releaseYear: Int?,
        val cover: String?,
        val logo: String?,
        val screenshot: String?
    )

    /** Null when Steam doesn't know [appId] or can't be reached. */
    suspend fun find(appId: String, wantBoxArt: Boolean, wantLogo: Boolean, wantGenre: Boolean): SteamGame? {
        val item = attempt { api.items(itemsQuery(appId)) }?.takeIf { it.isSuccessful }?.body()
            ?.response?.items?.firstOrNull { it.appid?.toString() == appId && it.success == 1 }
            ?: return null
        return SteamGame(
            title       = item.name?.let(::cleanTitle)?.ifBlank { null },
            description = item.basicInfo?.shortDescription?.replace(Regex("\\s+"), " ")?.trim()?.ifBlank { null },
            genre       = if (wantGenre) genre(appId) else null,
            releaseYear = releaseYear(item),
            // Older games also answer at a fixed address, for when the store lists no cover file.
            cover       = if (wantBoxArt) coverUrl(item.assets) ?: ifExists("$CDN/steam/apps/$appId/library_600x900.jpg") else null,
            // The store data never names a logo, so only the fixed address can be tried.
            logo        = if (wantLogo) ifExists("$CDN/steam/apps/$appId/logo.png") else null,
            screenshot  = item.screenshots?.allAges.orEmpty()
                .filter { !it.filename.isNullOrBlank() }
                .minByOrNull { it.ordinal ?: Int.MAX_VALUE }
                ?.let { "$CDN/${it.filename}" }
        )
    }

    private suspend fun genre(appId: String): String? =
        attempt { api.details(appId) }?.takeIf { it.isSuccessful }?.body()?.get(appId)
            ?.data?.genres?.firstOrNull()?.description?.ifBlank { null }

    private suspend fun ifExists(url: String): String? =
        url.takeIf { attempt { api.head(it) }?.isSuccessful == true }

    /** A failed request only means this source has nothing; cancelling a scrape must still cancel. */
    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    companion object {
        private const val CDN = "https://shared.akamai.steamstatic.com/store_item_assets"

        fun itemsQuery(appId: String): String =
            """{"ids":[{"appid":$appId}],"context":{"language":"english","country_code":"US"},""" +
                """"data_request":{"include_assets":true,"include_basic_info":true,"include_release":true,"include_screenshots":true}}"""

        fun coverUrl(assets: SteamAssets?): String? {
            val file = assets?.coverLarge?.ifBlank { null } ?: assets?.cover?.ifBlank { null } ?: return null
            val format = assets?.urlFormat?.takeIf { FILENAME in it } ?: return null
            return "$CDN/${format.replace(FILENAME, file)}"
        }

        fun cleanTitle(name: String): String =
            name.replace(Regex("[\u2122\u00AE\u00A9]"), "").replace(Regex("\\s+"), " ").trim()

        fun releaseYear(item: SteamItemDto): Int? =
            (item.release?.originalDate?.takeIf { it > 0 } ?: item.release?.steamDate?.takeIf { it > 0 })
                ?.let { Instant.ofEpochSecond(it).atZone(ZoneOffset.UTC).year }

        private const val FILENAME = "\${FILENAME}"
    }
}
