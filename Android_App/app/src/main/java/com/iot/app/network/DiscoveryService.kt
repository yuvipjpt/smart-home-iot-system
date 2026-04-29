package com.iot.app.network

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveryResponse(
    val device_name: String,
    val ip: String,
    val mode: String
)

object DiscoveryService {
    private const val PORT = 8888
    private const val DISCOVERY_PAYLOAD = "DISCOVER_IOT_DEVICE"
    private const val TIMEOUT_MS = 2000

    suspend fun discoverDevices(): List<DiscoveryResponse> = withContext(Dispatchers.IO) {
        val devices = mutableMapOf<String, DiscoveryResponse>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.broadcast = true
            socket.soTimeout = TIMEOUT_MS

            val sendData = DISCOVERY_PAYLOAD.toByteArray()
            val broadcastAddress = InetAddress.getByName("255.255.255.255")
            val sendPacket = DatagramPacket(sendData, sendData.size, broadcastAddress, PORT)
            
            socket.send(sendPacket)

            val gson = Gson()
            val recvBuf = ByteArray(1024)
            val receivePacket = DatagramPacket(recvBuf, recvBuf.size)
            
            // Loop until timeout to catch all responses
            while (true) {
                socket.receive(receivePacket)
                val responseString = String(receivePacket.data, 0, receivePacket.length)
                Log.d("DiscoveryService", "Discovered: $responseString")
                
                try {
                    val device = gson.fromJson(responseString, DiscoveryResponse::class.java)
                    if (device != null) {
                        devices[device.ip] = device
                    }
                } catch (e: Exception) {
                    Log.e("DiscoveryService", "Failed to parse discovery response", e)
                }
            }

        } catch (e: SocketTimeoutException) {
            Log.d("DiscoveryService", "Discovery timeout reached. Found ${devices.size} devices.")
        } catch (e: Exception) {
            Log.e("DiscoveryService", "Error in discovery", e)
        } finally {
            socket?.close()
        }
        return@withContext devices.values.toList()
    }
}
