package com.example.data.database

import androidx.room.*
import com.example.data.model.CdnIp
import kotlinx.coroutines.flow.Flow

@Dao
interface CdnIpDao {
    @Query("SELECT * FROM cdn_ips ORDER BY id DESC")
    fun getAllCdnIps(): Flow<List<CdnIp>>

    @Query("SELECT * FROM cdn_ips WHERE isSelected = 1 LIMIT 1")
    fun getSelectedCdnIpFlow(): Flow<CdnIp?>

    @Query("SELECT * FROM cdn_ips WHERE isSelected = 1 LIMIT 1")
    suspend fun getSelectedCdnIp(): CdnIp?

    @Query("SELECT * FROM cdn_ips")
    suspend fun getCdnIpList(): List<CdnIp>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCdnIp(cdnIp: CdnIp): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCdnIps(cdnIps: List<CdnIp>)

    @Update
    suspend fun updateCdnIp(cdnIp: CdnIp)

    @Delete
    suspend fun deleteCdnIp(cdnIp: CdnIp)

    @Query("DELETE FROM cdn_ips WHERE id = :id")
    suspend fun deleteCdnIpById(id: Long)

    @Query("DELETE FROM cdn_ips")
    suspend fun clearAllCdnIps()

    @Transaction
    suspend fun selectCdnIp(id: Long) {
        deselectAll()
        internalSelectCdnIp(id)
    }

    @Query("UPDATE cdn_ips SET isSelected = 0")
    suspend fun deselectAll()

    @Query("UPDATE cdn_ips SET isSelected = 1 WHERE id = :id")
    suspend fun internalSelectCdnIp(id: Long)
}
