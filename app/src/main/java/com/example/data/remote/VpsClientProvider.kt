package com.example.data.remote

import com.example.config.VpsConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object VpsClientProvider {
    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val token = VpsConfig.apiToken
                val request = if (token.isNotEmpty()) {
                    original.newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    original
                }
                chain.proceed(request)
            }
            .build()
    }

    val streamClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }

    fun createApiService(): VpsApiService? {
        val baseUrl = VpsConfig.apiBaseUrl
        if (baseUrl.isEmpty()) return null
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(VpsApiService::class.java)
    }

    fun buildStreamRequest(): Request? {
        val baseUrl = VpsConfig.apiBaseUrl
        if (baseUrl.isEmpty()) return null
        return Request.Builder()
            .url("${baseUrl}api/rooms/stream")
            .header("Accept", "text/event-stream")
            .build()
    }
}
