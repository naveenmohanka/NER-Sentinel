package com.kiit.nersentinel.network

import com.kiit.nersentinel.BuildConfig
import com.kiit.nersentinel.auth.OidcSession
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    private val retrofit: Retrofit by lazy {
        val client = OkHttpClient.Builder()
            .followRedirects(!BuildConfig.FIELD_TEST)
            .followSslRedirects(!BuildConfig.FIELD_TEST)
            .addInterceptor { chain ->
                val token = OidcSession.accessToken()
                val request = chain.request().newBuilder()
                if (token.isNotBlank()) request.header("Authorization", "Bearer $token")
                chain.proceed(request.build())
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val apiService: ApiService by lazy { retrofit.create(ApiService::class.java) }
    val alerts: com.kiit.nersentinel.alerts.AlertApi by lazy {
        retrofit.create(com.kiit.nersentinel.alerts.AlertApi::class.java)
    }
}
