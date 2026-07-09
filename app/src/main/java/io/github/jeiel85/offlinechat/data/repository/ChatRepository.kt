package io.github.jeiel85.offlinechat.data.repository

import io.github.jeiel85.offlinechat.data.db.MessageDao
import io.github.jeiel85.offlinechat.data.db.MessageEntity
import io.github.jeiel85.offlinechat.data.db.PeerDao
import io.github.jeiel85.offlinechat.data.db.PeerEntity
import kotlinx.coroutines.flow.Flow

class ChatRepository(
    private val peerDao: PeerDao,
    private val messageDao: MessageDao
) {
    val allPeers: Flow<List<PeerEntity>> = peerDao.getAllPeers()

    fun getAllMessagesFlow(): Flow<List<MessageEntity>> =
        messageDao.getAllMessagesFlow()

    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>> =
        messageDao.getMessagesForChat(chatId)

    suspend fun getPeerById(id: String): PeerEntity? =
        peerDao.getPeerById(id)

    suspend fun insertPeer(peer: PeerEntity) =
        peerDao.insertPeer(peer)

    suspend fun updateConnectionStatus(id: String, status: String) {
        peerDao.updateConnectionStatus(id, status)
    }

    suspend fun updateDisplayName(id: String, displayName: String) {
        peerDao.updateDisplayName(id, displayName)
    }

    suspend fun deletePeer(peer: PeerEntity) =
        peerDao.deletePeer(peer)

    suspend fun getMessageById(id: String): MessageEntity? =
        messageDao.getMessageById(id)

    suspend fun insertMessage(message: MessageEntity) =
        messageDao.insertMessage(message)

    suspend fun updateMessageStatus(id: String, status: String) =
        messageDao.updateMessageStatus(id, status)

    suspend fun updateMessageReaction(id: String, reaction: String?) =
        messageDao.updateMessageReaction(id, reaction)

    suspend fun markIncomingMessagesAsRead(chatId: String) =
        messageDao.markIncomingMessagesAsRead(chatId)

    suspend fun getUnreadIncomingMessages(chatId: String): List<MessageEntity> =
        messageDao.getUnreadIncomingMessages(chatId)

    fun searchMessagesFlow(query: String): Flow<List<MessageEntity>> =
        messageDao.searchMessagesFlow(query)

    suspend fun deleteMessagesOlderThan(thresholdTime: Long) =
        messageDao.deleteMessagesOlderThan(thresholdTime)
}
