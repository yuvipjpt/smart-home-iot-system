package com.iot.app.network

import com.iot.app.model.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ApiService {
    @GET("/api/status")
    suspend fun getStatus(): Response<SystemStatus>

    @GET("/api/networks")
    suspend fun getNetworks(): Response<NetworkScanResponse>

    @POST("/api/connect")
    suspend fun connectToWifi(@Body request: ConnectRequest): Response<BasicResponse>

    @POST("/api/relay")
    suspend fun toggleRelay(@Body request: RelayRequest): Response<BasicResponse>

    @POST("/api/config")
    suspend fun updateConfig(@Body request: ConfigRequest): Response<BasicResponse>

    @POST("/api/reset")
    suspend fun resetDevice(): Response<BasicResponse>
}
