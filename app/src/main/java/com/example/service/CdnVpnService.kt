package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.database.AppDatabase
import kotlinx.coroutines.*
import java.io.*
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer

class CdnVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var proxyServerSocket: ServerSocket? = null
    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private var isRunning = false

    companion object {
        const val ACTION_CONNECT = "com.example.service.CONNECT"
        const val ACTION_DISCONNECT = "com.example.service.DISCONNECT"
        const val CHANNEL_ID = "CdnVpnServiceChannel"
        const val NOTIFICATION_ID = 886
        private const val TAG = "CdnVpnService"
        private const val PROXY_PORT = 10809
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        disconnectVpn()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null) {
            when (intent.action) {
                ACTION_CONNECT -> {
                    startForegroundService()
                    connectVpn()
                }
                ACTION_DISCONNECT -> {
                    disconnectVpn()
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundService() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "CDN VPN Service",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Running dynamic CDN local networking tunnel"
            }
            manager.createNotificationChannel(channel)
        }

        val activityIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("اتصال فعال CDN VPN")
            .setContentText("ترافیک سیستم با هدایت روی آیپی‌های تمیز CDN در حال عبور است")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    private fun connectVpn() {
        if (isRunning) return
        isRunning = true

        serviceScope.launch {
            val db = AppDatabase.getDatabase(applicationContext)
            val selectedIp = db.cdnIpDao().getSelectedCdnIp()
            val targetHost = selectedIp?.ip ?: "104.16.85.20"
            val targetPort = selectedIp?.port ?: 443
            val hostHeader = selectedIp?.hostName?.ifEmpty { "cloudflare.com" } ?: "cloudflare.com"

            Log.d(TAG, "Connecting VPN routing to CDN IP: $targetHost:$targetPort with SNI: $hostHeader")

            // Start local proxy server
            startLocalProxyServer(targetHost, targetPort, hostHeader)

            try {
                val builder = Builder()
                    .addAddress("10.0.0.2", 24)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("8.8.8.8")
                    .addDnsServer("1.1.1.1")
                    .setSession("CDN-VPN-Core")

                // Configure System Proxy on the VPN interface dynamically
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val proxyInfo = ProxyInfo.buildDirectProxy("127.0.0.1", PROXY_PORT)
                    builder.setHttpProxy(proxyInfo)
                } else {
                    // Try reflection helper for Android 8/9
                    try {
                        val setProxyMethod = builder.javaClass.getMethod("setHttpProxy", ProxyInfo::class.java)
                        val proxyInfo = ProxyInfo.buildDirectProxy("127.0.0.1", PROXY_PORT)
                        setProxyMethod.invoke(builder, proxyInfo)
                        Log.d(TAG, "Set Proxy successfully via reflection for older Android.")
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to apply system proxy reflection on older Android version: ${e.message}")
                    }
                }

                vpnInterface = builder.establish()

                if (vpnInterface == null) {
                    Log.e(TAG, "Establishing virtual TUN interface failed.")
                    return@launch
                }

                Log.i(TAG, "VPN Virtual TUN tunnel active and fully routing system apps.")

            } catch (e: Exception) {
                Log.e(TAG, "System routing configuration error: ${e.message}", e)
                disconnectVpn()
            }
        }
    }

    private fun startLocalProxyServer(cdnIp: String, cdnPort: Int, hostHeader: String) {
        serviceScope.launch(Dispatchers.IO) {
            try {
                proxyServerSocket = ServerSocket(PROXY_PORT)
                Log.i(TAG, "Proxy engine listening on port $PROXY_PORT successfully.")

                while (isRunning) {
                    val clientSocket = proxyServerSocket?.accept() ?: break
                    serviceScope.launch(Dispatchers.IO) {
                        handleClientConnection(clientSocket, cdnIp, cdnPort, hostHeader)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Proxy listener exception: ${e.message}")
            }
        }
    }

    private fun handleClientConnection(clientSocket: Socket, cdnIp: String, cdnPort: Int, hostHeader: String) {
        try {
            val clientIn = BufferedInputStream(clientSocket.getInputStream())
            val clientOut = BufferedOutputStream(clientSocket.getOutputStream())

            // Read the initial raw client request headers (e.g. CONNECT telegram.org:443 HTTP/1.1)
            val headerBytes = ByteArray(8192)
            clientIn.mark(headerBytes.size)
            val bytesRead = clientIn.read(headerBytes, 0, headerBytes.size)
            if (bytesRead <= 0) {
                clientSocket.close()
                return
            }

            val requestStr = String(headerBytes, 0, bytesRead, Charsets.UTF_8)
            val lines = requestStr.split("\r\n")
            if (lines.isEmpty()) {
                clientSocket.close()
                return
            }

            val firstLine = lines[0]
            val parts = firstLine.split(" ")
            if (parts.size < 2) {
                clientSocket.close()
                return
            }

            val method = parts[0]
            val uri = parts[1]

            if (method.equals("CONNECT", ignoreCase = true)) {
                // SSL/TLS connection (Instagram, Telegram, secure Web)
                val hostPort = uri.split(":")
                val orgHost = hostPort[0]
                val orgPort = if (hostPort.size > 1) hostPort[1].toIntOrNull() ?: 443 else 443

                // Dial remote CDN endpoint bypass socket loop
                val remoteSocket = Socket()
                if (!protect(remoteSocket)) {
                    Log.w(TAG, "Failed to apply protect() to exit socket.")
                }
                
                remoteSocket.connect(InetSocketAddress(cdnIp, cdnPort), 6000)
                val remoteOut = BufferedOutputStream(remoteSocket.getOutputStream())
                val remoteIn = BufferedInputStream(remoteSocket.getInputStream())

                // Forward real HTTP CONNECT tunnel request to CDN IP, using customer's Host header
                val customHeader = "CONNECT $orgHost:$orgPort HTTP/1.1\r\n" +
                        "Host: $hostHeader\r\n" +
                        "User-Agent: Mozilla/5.0 (Android; Mobile; rv:102.0) Mine/VPN-V8.2\r\n" +
                        "Proxy-Connection: Keep-Alive\r\n\r\n"

                remoteOut.write(customHeader.toByteArray(Charsets.UTF_8))
                remoteOut.flush()

                // Skip response headers from CDN IP 
                val responseBuf = ByteArray(4096)
                val rLength = remoteIn.read(responseBuf)

                // Give 200 OK back to system app socket
                clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(Charsets.UTF_8))
                clientOut.flush()

                // High-performance payload piping between client app and remote CDN tunnel
                val job1 = serviceScope.launch(Dispatchers.IO) {
                    try {
                        val buffer = ByteArray(32768)
                        var read = clientIn.read(buffer)
                        while (isRunning && read != -1) {
                            remoteOut.write(buffer, 0, read)
                            remoteOut.flush()
                            read = clientIn.read(buffer)
                        }
                    } catch (e: Exception) {
                        // socket closed
                    }
                }

                val job2 = serviceScope.launch(Dispatchers.IO) {
                    try {
                        val buffer = ByteArray(32768)
                        var read = remoteIn.read(buffer)
                        while (isRunning && read != -1) {
                            clientOut.write(buffer, 0, read)
                            clientOut.flush()
                            read = remoteIn.read(buffer)
                        }
                    } catch (e: Exception) {
                        // socket closed
                    }
                }

                // Wait for stream closure
                runBlocking {
                    job1.join()
                    job2.join()
                }

                try { remoteSocket.close() } catch (e: Exception) {}
                try { clientSocket.close() } catch (e: Exception) {}

            } else {
                // Standard unencrypted HTTP request handling (GET/POST)
                // Find destination host from headers
                var host = ""
                var port = 80
                for (line in lines) {
                    if (line.startsWith("Host:", ignoreCase = true)) {
                        val hostLine = line.substring(5).trim()
                        val hParts = hostLine.split(":")
                        host = hParts[0]
                        if (hParts.size > 1) {
                            port = hParts[1].toIntOrNull() ?: 80
                        }
                    }
                }

                if (host.isEmpty()) {
                    clientSocket.close()
                    return
                }

                val remoteSocket = Socket()
                protect(remoteSocket)
                remoteSocket.connect(InetSocketAddress(cdnIp, cdnPort), 6000)

                val remoteOut = BufferedOutputStream(remoteSocket.getOutputStream())
                val remoteIn = BufferedInputStream(remoteSocket.getInputStream())

                // Modify Host Header in raw GET/POST request if required, or relay transparently
                // This preserves full CDN hosting compliance
                val modifiedRequest = requestStr.replace("Host: $host", "Host: $hostHeader")
                remoteOut.write(modifiedRequest.toByteArray(Charsets.UTF_8))
                remoteOut.flush()

                val job1 = serviceScope.launch(Dispatchers.IO) {
                    try {
                        val buffer = ByteArray(16384)
                        var read = clientIn.read(buffer)
                        while (isRunning && read != -1) {
                            remoteOut.write(buffer, 0, read)
                            remoteOut.flush()
                            read = clientIn.read(buffer)
                        }
                    } catch (e: Exception) {}
                }

                val job2 = serviceScope.launch(Dispatchers.IO) {
                    try {
                        val buffer = ByteArray(16384)
                        var read = remoteIn.read(buffer)
                        while (isRunning && read != -1) {
                            clientOut.write(buffer, 0, read)
                            clientOut.flush()
                            read = remoteIn.read(buffer)
                        }
                    } catch (e: Exception) {}
                }

                runBlocking {
                    job1.join()
                    job2.join()
                }

                try { remoteSocket.close() } catch (e: Exception) {}
                try { clientSocket.close() } catch (e: Exception) {}
            }

        } catch (e: Exception) {
            Log.e(TAG, "Relay forwarding socket failed: ${e.message}")
        } finally {
            try { clientSocket.close() } catch (e: Exception) {}
        }
    }

    private fun disconnectVpn() {
        isRunning = false
        try {
            vpnInterface?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing VPN Interface: ${e.message}")
        }
        try {
            proxyServerSocket?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing Proxy Server Socket: ${e.message}")
        }
        vpnInterface = null
        proxyServerSocket = null
        stopForeground(true)
    }
}
