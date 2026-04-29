package com.iot.app.model

import com.google.gson.annotations.SerializedName

data class Relay(
    val id: Int,
    val name: String,
    var state: Boolean
)

data class SystemStatus(
    @SerializedName("device_name") val deviceName: String,
    val mode: String,
    val relays: List<Relay>
)

data class WifiNetwork(
    val ssid: String,
    val rssi: Int,
    val encryption: Int
)

data class NetworkScanResponse(
    val networks: List<WifiNetwork>
)

data class ConnectRequest(
    @SerializedName("device_name") val deviceName: String?,
    val ssid: String,
    val pass: String
)

data class RelayRequest(
    val id: Int,
    val state: Boolean
)

data class BasicResponse(
    val status: String,
    val message: String?,
    val error: String?
)

data class RelayConfigItem(
    val id: Int,
    val name: String
)

data class ConfigRequest(
    @SerializedName("device_name") val deviceName: String? = null,
    val relays: List<RelayConfigItem>? = null
)
