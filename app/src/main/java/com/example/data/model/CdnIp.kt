package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cdn_ips")
data class CdnIp(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ip: String,
    val port: Int = 443,
    val hostName: String = "",
    val remarks: String = "",
    val latency: Long = -1, // in milliseconds, -1 means failed/untested
    val lastTested: Long = 0,
    val isSelected: Boolean = false
)
