package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.model.CdnIp
import com.example.data.repository.CdnIpRepository
import com.example.service.CdnVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

class CdnVpnViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: CdnIpRepository
    val cdnIpList: StateFlow<List<CdnIp>>
    val selectedCdnIp: StateFlow<CdnIp?>

    private val _isVpnConnected = MutableStateFlow(false)
    val isVpnConnected: StateFlow<Boolean> = _isVpnConnected.asStateFlow()

    private val _isTestingLatency = MutableStateFlow(false)
    val isTestingLatency: StateFlow<Boolean> = _isTestingLatency.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = CdnIpRepository(database.cdnIpDao())
        
        cdnIpList = repository.allCdnIps.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        selectedCdnIp = repository.selectedCdnIp.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

        // Seed some famous default CDN IPs to allow instant usage if user desires (Cloudflare, Fastly, GCore)
        viewModelScope.launch {
            val list = repository.getCdnIpList()
            if (list.isEmpty()) {
                repository.insert(CdnIp(ip = "104.16.85.20", port = 443, hostName = "cloudflare.com", remarks = "Cloudflare Global Edge"))
                repository.insert(CdnIp(ip = "151.101.1.6", port = 443, hostName = "fastly.com", remarks = "Fastly Edge Router"))
                repository.insert(CdnIp(ip = "92.223.111.127", port = 443, hostName = "gcore.com", remarks = "G-Core CDN Node"))
            }
        }
    }

    fun addNewCdnIp(ip: String, port: Int, host: String, remarks: String) {
        viewModelScope.launch {
            repository.insert(CdnIp(ip = ip, port = port, hostName = host, remarks = remarks))
        }
    }

    fun addBulkCdnIps(rawIps: String, defaultPort: Int, defaultHost: String) {
        viewModelScope.launch {
            val ipLines = rawIps.split(",", "\n", " ").map { it.trim() }.filter { it.isNotEmpty() }
            repository.insertBulk(ipLines, defaultPort, defaultHost)
        }
    }

    fun deleteCdnIp(cdnIp: CdnIp) {
        viewModelScope.launch {
            repository.delete(cdnIp)
        }
    }

    fun clearAllCdnIps() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }

    fun selectCdnIp(cdnIp: CdnIp) {
        viewModelScope.launch {
            repository.selectCdnIp(cdnIp.id)
        }
    }

    fun toggleVpn(context: Context) {
        if (_isVpnConnected.value) {
            // Disconnect standard VPN Service
            val intent = Intent(context, CdnVpnService::class.java).apply {
                action = CdnVpnService.ACTION_DISCONNECT
            }
            context.startService(intent)
            _isVpnConnected.value = false
        } else {
            // Prepare and prompt user consent for VpnService
            val vpnPrepareIntent = VpnService.prepare(context)
            if (vpnPrepareIntent != null) {
                // Return fallback status so user knows to grant android consent inside UI
                _isVpnConnected.value = false
            } else {
                startVpnService(context)
            }
        }
    }

    fun forceVpnState(connected: Boolean) {
        _isVpnConnected.value = connected
    }

    fun startVpnService(context: Context) {
        val intent = Intent(context, CdnVpnService::class.java).apply {
            action = CdnVpnService.ACTION_CONNECT
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        _isVpnConnected.value = true
    }

    fun testAllLatencies() {
        if (_isTestingLatency.value) return
        _isTestingLatency.value = true

        viewModelScope.launch {
            val currentList = repository.getCdnIpList()
            for (cdn in currentList) {
                val pingTime = pingCdnIp(cdn.ip, cdn.port)
                val updatedCdn = cdn.copy(latency = pingTime, lastTested = System.currentTimeMillis())
                repository.update(updatedCdn)
            }
            _isTestingLatency.value = false
        }
    }

    private suspend fun pingCdnIp(ipAddress: String, portAddress: Int): Long = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var socket: Socket? = null
        try {
            socket = Socket()
            // High efficiency socket ping timeout to preserve user resource battery
            socket.connect(InetSocketAddress(ipAddress, portAddress), 1500)
            System.currentTimeMillis() - start
        } catch (e: IOException) {
            -1L // Connection Failed ping status indicator
        } finally {
            try {
                socket?.close()
            } catch (e: IOException) {
                // Ignore close errors
            }
        }
    }
}
