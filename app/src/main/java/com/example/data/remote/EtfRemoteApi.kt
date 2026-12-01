package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

interface EtfRemoteApi {
  @GET("meta.json")
  suspend fun getMeta(): MetaResponse

  @GET("summary/recent_60d.json")
  suspend fun getRecent60d(): Recent60dResponse

  @GET("daily/{tradeDate}.json")
  suspend fun getDailyFlow(@Path("tradeDate") tradeDate: String): DailyFlowResponse
}

object EtfApiFactory {
  val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .build()

  /**
   * Validates and normalizes a user-configured GitHub Pages HTTPS base URL.
   */
  fun normalizeHttpsBaseUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    if (!lower.startsWith("https://")) return null
    val hostPart = trimmed.removePrefix("https://").removePrefix("HTTPS://")
    if (hostPart.isBlank() || !hostPart.contains('.')) return null
    return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
  }

  fun create(baseUrl: String): EtfRemoteApi {
    val normalized = normalizeHttpsBaseUrl(baseUrl)
      ?: throw IllegalArgumentException("请填写有效的 https:// GitHub Pages 数据源地址")
    return Retrofit.Builder()
      .baseUrl(normalized)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(EtfRemoteApi::class.java)
  }
}
