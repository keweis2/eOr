package com.gamelaunch.frontend.data.network.dto

import com.google.gson.annotations.SerializedName

// Steam's public store responses. Fields nullable because Gson fills missing ones with null
// regardless of Kotlin types. Lives in dto/ for the R8 keep rule.

/** IStoreBrowseService/GetItems: artwork file names, screenshots, description and release date. */
data class SteamItemsResponse(val response: SteamItems? = null)

data class SteamItems(@SerializedName("store_items") val items: List<SteamItemDto>? = null)

data class SteamItemDto(
    val appid: Long? = null,
    val success: Int? = null,
    val name: String? = null,
    @SerializedName("basic_info") val basicInfo: SteamBasicInfo? = null,
    val assets: SteamAssets? = null,
    val release: SteamRelease? = null,
    val screenshots: SteamScreenshots? = null
)

data class SteamBasicInfo(@SerializedName("short_description") val shortDescription: String? = null)

data class SteamAssets(
    /** Path with a `${FILENAME}` placeholder, e.g. `steam/apps/440/${FILENAME}?t=1`. */
    @SerializedName("asset_url_format") val urlFormat: String? = null,
    @SerializedName("library_capsule") val cover: String? = null,
    @SerializedName("library_capsule_2x") val coverLarge: String? = null
)

data class SteamRelease(
    @SerializedName("steam_release_date") val steamDate: Long? = null,
    @SerializedName("original_release_date") val originalDate: Long? = null
)

data class SteamScreenshots(@SerializedName("all_ages_screenshots") val allAges: List<SteamScreenshot>? = null)

data class SteamScreenshot(val filename: String? = null, val ordinal: Int? = null)

/** store.steampowered.com/api/appdetails, read only for its genre names. */
data class SteamAppDetails(val success: Boolean? = null, val data: SteamAppData? = null)

data class SteamAppData(val genres: List<SteamGenre>? = null)

data class SteamGenre(val description: String? = null)
