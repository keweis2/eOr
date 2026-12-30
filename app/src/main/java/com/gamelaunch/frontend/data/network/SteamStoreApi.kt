package com.gamelaunch.frontend.data.network

import com.gamelaunch.frontend.data.network.dto.SteamAppDetails
import com.gamelaunch.frontend.data.network.dto.SteamItemsResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.HEAD
import retrofit2.http.Query
import retrofit2.http.Url

/** Steam's public store data. Needs no key or account. */
interface SteamStoreApi {

    @GET("https://api.steampowered.com/IStoreBrowseService/GetItems/v1/")
    suspend fun items(@Query("input_json") inputJson: String): Response<SteamItemsResponse>

    @GET("https://store.steampowered.com/api/appdetails")
    suspend fun details(
        @Query("appids") appId: String,
        @Query("filters") filters: String = "genres",
        @Query("l") language: String = "english"
    ): Response<Map<String, SteamAppDetails>>

    /** Whether an image exists, without downloading it. */
    @HEAD
    suspend fun head(@Url url: String): Response<Void>

    companion object {
        const val BASE_URL = "https://store.steampowered.com/"
    }
}
