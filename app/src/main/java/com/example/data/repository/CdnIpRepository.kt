package com.example.data.repository

import com.example.data.database.CdnIpDao
import com.example.data.model.CdnIp
import kotlinx.coroutines.flow.Flow

class CdnIpRepository(private val cdnIpDao: CdnIpDao) {
    val allCdnIps: Flow<List<CdnIp>> = cdnIpDao.getAllCdnIps()
    val selectedCdnIp: Flow<CdnIp?> = cdnIpDao.getSelectedCdnIpFlow()

    suspend fun getSelectedCdnIp(): CdnIp? = cdnIpDao.getSelectedCdnIp()
    suspend fun getCdnIpList(): List<CdnIp> = cdnIpDao.getCdnIpList()

    suspend fun insert(cdnIp: CdnIp): Long = cdnIpDao.insertCdnIp(cdnIp)

    suspend fun insertBulk(ips: List<String>, defaultPort: Int = 444, defaultHost: String = "") {
        val entities = ips.map { ipRaw ->
            val clean = ipRaw.trim()
            if (clean.isNotEmpty()) {
                // Check if port is appended in IP (e.g., 104.16.0.1:443)
                val parts = clean.split(":")
                val ipAddr = parts[0]
                val ipPort = if (parts.size > 1) parts[1].toIntOrNull() ?: defaultPort else defaultPort
                CdnIp(
                    ip = ipAddr,
                    port = ipPort,
                    hostName = defaultHost,
                    remarks = "Imported List"
                )
            } else null
        }.filterNotNull()
        
        if (entities.isNotEmpty()) {
            cdnIpDao.insertCdnIps(entities)
        }
    }

    suspend fun update(cdnIp: CdnIp) = cdnIpDao.updateCdnIp(cdnIp)
    suspend fun delete(cdnIp: CdnIp) = cdnIpDao.deleteCdnIp(cdnIp)
    suspend fun deleteById(id: Long) = cdnIpDao.deleteCdnIpById(id)
    suspend fun clearAll() = cdnIpDao.clearAllCdnIps()
    suspend fun selectCdnIp(id: Long) = cdnIpDao.selectCdnIp(id)
}
