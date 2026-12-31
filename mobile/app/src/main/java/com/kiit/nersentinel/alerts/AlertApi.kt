package com.kiit.nersentinel.alerts

import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

data class InboxAlert(
    val id: String,
    val zone: String,
    val expiresAt: Long,
    val messages: Map<String, String>
)

interface AlertApi {
    @GET("api/v1/alerts/inbox")
    suspend fun inbox(): List<InboxAlert>

    @POST("api/v1/alerts/{id}/ack")
    suspend fun acknowledge(@Path("id") id: String)
}
