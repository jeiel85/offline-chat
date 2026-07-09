package io.github.jeiel85.offlinechat.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestamp DESC")
    fun getAllMessagesFlow(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE messages SET status = :status WHERE id = :id")
    suspend fun updateMessageStatus(id: String, status: String)

    @Query("UPDATE messages SET reaction = :reaction WHERE id = :id")
    suspend fun updateMessageReaction(id: String, reaction: String?)

    @Query("UPDATE messages SET status = 'READ' WHERE chatId = :chatId AND isIncoming = 1 AND status != 'READ'")
    suspend fun markIncomingMessagesAsRead(chatId: String)

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND isIncoming = 1 AND status != 'READ'")
    suspend fun getUnreadIncomingMessages(chatId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE decryptedText LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    fun searchMessagesFlow(query: String): Flow<List<MessageEntity>>

    @Query("DELETE FROM messages WHERE timestamp < :thresholdTime")
    suspend fun deleteMessagesOlderThan(thresholdTime: Long)
}
