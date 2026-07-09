package io.github.jeiel85.offlinechat.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String, // Message UUID
    val chatId: String, // Peer's ID (the connection)
    val senderId: String, // Sender of the message (us or the peer)
    val encryptedData: String, // Ciphertext in Base64
    val encryptedAesKey: String, // Encrypted AES key in Base64
    val iv: String, // AES IV in Base64
    val decryptedText: String, // Plaintext decoded on receipt
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "SENT", // "SENT", "DELIVERED", or "READ"
    val isIncoming: Boolean,
    val reaction: String? = null
)
