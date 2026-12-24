package com.wynstella.musicparty.core.network

import com.wynstella.musicparty.core.model.AutoPlayState
import com.wynstella.musicparty.core.model.DailyRecommendations
import com.wynstella.musicparty.core.model.ListeningReportData
import com.wynstella.musicparty.core.model.FavoriteStatusResponse
import com.wynstella.musicparty.core.model.Music
import com.wynstella.musicparty.core.model.NeteaseVisitorStatus
import com.wynstella.musicparty.core.model.PlayableResponse
import com.wynstella.musicparty.core.model.Playlist
import com.wynstella.musicparty.core.model.QrPollResponse
import com.wynstella.musicparty.core.model.QrStartResponse
import com.wynstella.musicparty.core.model.SearchResponse
import com.wynstella.musicparty.core.model.User
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Body
import retrofit2.http.Query

interface MusicPartyApi {

    @GET("api/profile")
    suspend fun getProfile(): User

    @GET("api/musicservices")
    suspend fun getMusicServices(): List<String>

    @GET("api/NeteaseCloudMusic/search")
    suspend fun searchNeteaseSongs(
        @Query("keyword") keyword: String,
        @Query("offset") offset: Int = 0
    ): SearchResponse

    @GET("api/NeteaseCloudMusic/daily")
    suspend fun getNeteaseDaily(): DailyRecommendations

    @GET("api/{apiName}/myplaylists")
    suspend fun getMyPlaylists(@Path("apiName") apiName: String = "NeteaseCloudMusic"): List<Playlist>

    @GET("api/{apiName}/playlistmusics/{id}")
    suspend fun getPlaylistMusics(
        @Path("apiName") apiName: String = "NeteaseCloudMusic",
        @Path("id") id: String,
        @Query("page") page: Int = 1
    ): List<Music>

    @POST("api/neteasecloudmusic/qr")
    suspend fun startNeteaseQrLogin(): QrStartResponse

    @GET("api/neteasecloudmusic/qr")
    suspend fun pollNeteaseQrLogin(): QrPollResponse

    @GET("api/neteasecloudmusic/visitor")
    suspend fun getNeteaseVisitorStatus(): NeteaseVisitorStatus

    @GET("api/NeteaseCloudMusic/like/{id}")
    suspend fun getNeteaseFavoriteStatus(@Path("id") id: String): FavoriteStatusResponse

    @POST("api/NeteaseCloudMusic/like/{id}")
    suspend fun toggleNeteaseLike(@Path("id") id: String)

    @GET("api/{apiName}/playable/{id}")
    suspend fun getPlayableMusic(
        @Path("apiName") apiName: String,
        @Path("id") id: String,
        @Query("quality") quality: String
    ): PlayableResponse

    @GET("api/autoplay")
    suspend fun getAutoPlay(): AutoPlayState

    @POST("api/autoplay")
    suspend fun setAutoPlay(
        @Query("radio") radio: Boolean,
        @Query("fade") fade: Int,
        @Body enabled: Boolean
    ): AutoPlayState

    @GET("api/reports/{period}")
    suspend fun getListeningReport(@Path("period") period: String): ListeningReportData

    companion object {
        fun normalizeBaseUrl(raw: String): String {
            var trimmed = raw.trim()
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                trimmed = "http://$trimmed"
            }
            if (!trimmed.endsWith("/")) {
                trimmed += "/"
            }
            return trimmed
        }

        fun resolveRelativeUrl(baseUrl: String, path: String?): String? {
            if (path.isNullOrBlank()) return null
            if (path.startsWith("http://") || path.startsWith("https://")) return path
            val cleanBase = normalizeBaseUrl(baseUrl).trimEnd('/')
            val cleanPath = if (path.startsWith("/")) path else "/$path"
            return "$cleanBase$cleanPath"
        }

        fun create(baseUrl: String, client: OkHttpClient): MusicPartyApi {
            return Retrofit.Builder()
                .baseUrl(normalizeBaseUrl(baseUrl))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(MusicPartyApi::class.java)
        }
    }
}
