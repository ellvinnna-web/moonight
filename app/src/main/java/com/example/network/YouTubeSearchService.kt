package com.example.network

import androidx.core.text.HtmlCompat
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class YouTubeSearchResponse(
    val items: List<YouTubeSearchItem> = emptyList()
)

data class YouTubeSearchItem(
    val id: YouTubeVideoId? = null,
    val snippet: YouTubeSnippet? = null
)

data class YouTubeVideoId(
    val videoId: String? = null
)

data class YouTubeSnippet(
    val title: String? = null,
    val channelTitle: String? = null,
    val thumbnails: YouTubeThumbnails? = null
)

data class YouTubeThumbnails(
    val medium: YouTubeThumbnail? = null,
    @Json(name = "default") val defaultThumb: YouTubeThumbnail? = null,
    val high: YouTubeThumbnail? = null
)

data class YouTubeThumbnail(
    val url: String? = null
)

data class YouTubeVideoResult(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String
)

sealed interface YouTubeSearchUiState {
    data object Idle : YouTubeSearchUiState
    data object Loading : YouTubeSearchUiState
    data object MissingApiKey : YouTubeSearchUiState
    data class Success(val items: List<YouTubeVideoResult>) : YouTubeSearchUiState
    data class Error(val message: String) : YouTubeSearchUiState
}

interface YouTubeDataApi {
    @GET("search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("videoEmbeddable") videoEmbeddable: String = "true",
        @Query("safeSearch") safeSearch: String = "strict",
        @Query("maxResults") maxResults: Int = 10,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse
}

class YouTubeSearchRepository {

    private val api: YouTubeDataApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/youtube/v3/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YouTubeDataApi::class.java)
    }

    suspend fun search(rawQuery: String): YouTubeSearchUiState {
        val apiKey = BuildConfig.YOUTUBE_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_YOUTUBE_API_KEY") {
            return YouTubeSearchUiState.MissingApiKey
        }

        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return YouTubeSearchUiState.Idle

        return try {
            val response = api.searchVideos(
                query = trimmed,
                apiKey = apiKey
            )
            val results = response.items.mapNotNull { item ->
                val videoId = item.id?.videoId ?: return@mapNotNull null
                val snippet = item.snippet ?: return@mapNotNull null
                val rawTitle = snippet.title.orEmpty()
                val decodedTitle = HtmlCompat.fromHtml(
                    rawTitle,
                    HtmlCompat.FROM_HTML_MODE_LEGACY
                ).toString()
                val channel = snippet.channelTitle.orEmpty()
                val thumb = snippet.thumbnails?.medium?.url
                    ?: snippet.thumbnails?.high?.url
                    ?: snippet.thumbnails?.defaultThumb?.url
                    ?: "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
                YouTubeVideoResult(
                    videoId = videoId,
                    title = decodedTitle,
                    channelTitle = channel,
                    thumbnailUrl = thumb
                )
            }
            YouTubeSearchUiState.Success(results)
        } catch (e: Exception) {
            YouTubeSearchUiState.Error(e.localizedMessage ?: "YouTube API request failed")
        }
    }
}
