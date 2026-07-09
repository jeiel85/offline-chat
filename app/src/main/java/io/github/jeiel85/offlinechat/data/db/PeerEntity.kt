package io.github.jeiel85.offlinechat.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "peers")
data class PeerEntity(
    @PrimaryKey val id: String, // Unique identifier (such as peer's network name, UUID, or IP)
    val displayName: String,
    val publicKeyPem: String, // Exchange public key for End-to-End Encryption
    val connectionStatus: String = "DISCONNECTED", // "CONNECTED" or "DISCONNECTED"
    val lastSeen: Long = System.currentTimeMillis()
)
