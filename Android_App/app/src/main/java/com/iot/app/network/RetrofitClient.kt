package com.iot.app.network

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private var retrofit: Retrofit? = null
    // Update this when ESP connects to home WiFi. For AP mode, it's 192.168.4.1
    var baseUrl = "http://192.168.4.1/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun getInstance(newBaseUrl: String? = null): Retrofit {
        if (newBaseUrl != null && newBaseUrl != baseUrl) {
            baseUrl = newBaseUrl
            retrofit = null // Rebuild with new URL
        }

        if (retrofit == null) {
            retrofit = Retrofit.Builder()
                .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!
    }

    val apiService: ApiService
        get() = getInstance().create(ApiService::class.java)
}
