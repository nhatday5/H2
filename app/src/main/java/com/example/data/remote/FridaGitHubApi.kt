package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
  @Json(name = "tag_name") val tagName: String,
  @Json(name = "name") val name: String?,
  @Json(name = "published_at") val publishedAt: String?,
  @Json(name = "html_url") val htmlUrl: String?,
  @Json(name = "assets") val assets: List<GitHubAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
  @Json(name = "name") val name: String,
  @Json(name = "size") val size: Long,
  @Json(name = "browser_download_url") val browserDownloadUrl: String
)

interface FridaGitHubApi {
  @Headers(
    "Accept: application/vnd.github+json",
    "User-Agent: FridaBox-Android-Workspace"
  )
  @GET("repos/frida/frida/releases")
  suspend fun getFridaReleases(
    @Query("per_page") perPage: Int = 12
  ): List<GitHubReleaseDto>

  companion object {
    fun create(): FridaGitHubApi {
      val builder = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
      com.example.debugbridge.DevBridgePlatform.networkInterceptor()?.let {
        builder.addInterceptor(it)
      }
      val client = builder.build()

      return Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()
        .create(FridaGitHubApi::class.java)
    }
  }
}
