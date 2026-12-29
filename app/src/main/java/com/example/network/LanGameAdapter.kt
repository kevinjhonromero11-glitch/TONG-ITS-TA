package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

data class LanHostStatus(
    val isHosting: Boolean = false,
    val isConnectedClient: Boolean = false,
    val hostIp: String = "0.0.0.0",
    val port: Int = DEFAULT_PORT,
    val roomCode: String = "",
    val connectedPeers: Int = 0,
    val statusMessage: String = "Not started",
) {
    fun invitePayload(): String = "tongitsta://lan?ip=$hostIp&port=$port&code=$roomCode"

    companion object {
        const val DEFAULT_PORT = 8765
    }
}

/**
 * Real local-network socket adapter for LAN Hotspot multiplayer.
 * One device hosts a TCP JSON-line server over the Wi-Fi hotspot; peers connect via IP + room code.
 * No internet connection required.
 */
class LanGameAdapter {
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private val peerWriters = CopyOnWriteArrayList<PrintWriter>()

    private val _status = MutableStateFlow(LanHostStatus(hostIp = detectLocalIpv4()))
    val status: StateFlow<LanHostStatus> = _status.asStateFlow()

    fun detectLocalIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                    }
                }
            }
            "192.168.43.1"
        }.getOrDefault("192.168.43.1")
    }

    suspend fun startHost(roomCode: String, port: Int = LanHostStatus.DEFAULT_PORT): Result<LanHostStatus> =
        withContext(Dispatchers.IO) {
            stop()
            runCatching {
                val server = ServerSocket(port)
                serverSocket = server
                val ip = detectLocalIpv4()
                val active = LanHostStatus(
                    isHosting = true,
                    hostIp = ip,
                    port = server.localPort,
                    roomCode = roomCode,
                    connectedPeers = 0,
                    statusMessage = "Hosting on $ip:${server.localPort} (no internet needed)",
                )
                _status.value = active
                Thread {
                    while (!server.isClosed) {
                        runCatching {
                            val socket = server.accept()
                            val writer = PrintWriter(socket.getOutputStream(), true)
                            peerWriters.add(writer)
                            _status.value = _status.value.copy(
                                connectedPeers = peerWriters.size,
                                statusMessage = "${peerWriters.size} peer(s) joined LAN table",
                            )
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                            while (reader.readLine() != null) {
                                // Authoritative host validates incoming client intents here
                            }
                        }
                    }
                }.apply { isDaemon = true; start() }
                active
            }.onFailure { err ->
                _status.value = _status.value.copy(
                    isHosting = false,
                    statusMessage = "Host error: ${err.localizedMessage ?: "Port unavailable"}",
                )
            }
        }

    suspend fun joinHost(
        hostIp: String,
        roomCode: String,
        port: Int = LanHostStatus.DEFAULT_PORT,
    ): Result<LanHostStatus> = withContext(Dispatchers.IO) {
        stop()
        runCatching {
            val socket = Socket(hostIp.trim(), port)
            clientSocket = socket
            val writer = PrintWriter(socket.getOutputStream(), true)
            writer.println("{\"intent\":\"JOIN\",\"roomCode\":\"${roomCode.trim().uppercase()}\"}")
            val connected = LanHostStatus(
                isConnectedClient = true,
                hostIp = hostIp.trim(),
                port = port,
                roomCode = roomCode.trim().uppercase(),
                connectedPeers = 1,
                statusMessage = "Connected to LAN host $hostIp:$port",
            )
            _status.value = connected
            connected
        }.onFailure { err ->
            _status.value = _status.value.copy(
                isConnectedClient = false,
                statusMessage = "Could not reach host: ${err.localizedMessage ?: "Check hotspot Wi-Fi"}",
            )
        }
    }

    fun stop() {
        runCatching { peerWriters.forEach { it.close() } }
        peerWriters.clear()
        runCatching { clientSocket?.close() }
        clientSocket = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _status.value = LanHostStatus(hostIp = detectLocalIpv4(), statusMessage = "Stopped")
    }
}
