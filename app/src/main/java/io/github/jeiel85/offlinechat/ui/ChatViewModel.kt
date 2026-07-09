package io.github.jeiel85.offlinechat.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.jeiel85.offlinechat.data.db.AppDatabase
import io.github.jeiel85.offlinechat.data.db.MessageEntity
import io.github.jeiel85.offlinechat.data.db.PeerEntity
import io.github.jeiel85.offlinechat.data.repository.ChatRepository
import io.github.jeiel85.offlinechat.network.NsdChatManager
import io.github.jeiel85.offlinechat.security.EncryptionManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class PeerConversation(
    val peer: PeerEntity,
    val lastMessage: MessageEntity? = null,
    val unreadCount: Int = 0,
    val connectionStrength: Int = 0
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("offline_chat_preferences", Context.MODE_PRIVATE)

    val myId: String
    val myPrivateKeyPem: String
    val myPublicKeyPem: String

    private val repository: ChatRepository
    private val nsdChatManager: NsdChatManager

    // Multi-hop Mesh Simulation Engine
    val meshEngine = io.github.jeiel85.offlinechat.network.MeshSimulationEngine()
    val meshNodes = meshEngine.nodes
    val meshLogs = meshEngine.logs
    val meshActiveTransmission = meshEngine.activeTransmission
    val meshNodeAMessages = meshEngine.nodeAMessages
    val meshNodeCMessages = meshEngine.nodeCMessages
    val meshTransmissionRange = meshEngine.transmissionRange
    val selectedMapStyle = meshEngine.selectedMapStyle
    val enableTerrainAttenuation = meshEngine.enableTerrainAttenuation

    // Expose flows from Repository
    val peers: StateFlow<List<PeerEntity>>
    val conversations: StateFlow<List<PeerConversation>>

    // Current active chat selection
    private val _selectedPeerId = MutableStateFlow<String?>(null)
    val selectedPeerId: StateFlow<String?> = _selectedPeerId

    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username

    private val _isSimulationEnabled = MutableStateFlow(false)
    val isSimulationEnabled: StateFlow<Boolean> = _isSimulationEnabled

    private val _relayBatteryMode = MutableStateFlow(prefs.getString("relay_battery_mode", "HIGH") ?: "HIGH")
    val relayBatteryMode: StateFlow<String> = _relayBatteryMode

    private val _bobBatteryMode = MutableStateFlow(prefs.getString("bob_battery_mode", "HIGH") ?: "HIGH")
    val bobBatteryMode: StateFlow<String> = _bobBatteryMode

    private val _selfDestructDuration = MutableStateFlow(prefs.getString("self_destruct_duration", "OFF") ?: "OFF")
    val selfDestructDuration: StateFlow<String> = _selfDestructDuration

    // Expose logs and scan status from network manager
    val logs: StateFlow<List<String>>
    val isDiscovering: StateFlow<Boolean>
    val typingStates: StateFlow<Map<String, Boolean>>

    init {
        // 1. Setup/retrieve permanent cryptographic identity keys for E2EE
        var savedId = prefs.getString("my_device_id", null)
        if (savedId == null) {
            savedId = "dev_" + UUID.randomUUID().toString().take(6)
            prefs.edit().putString("my_device_id", savedId).apply()
        }
        myId = savedId

        var savedPriv = prefs.getString("my_private_key_pem", null)
        var savedPub = prefs.getString("my_public_key_pem", null)
        if (savedPriv == null || savedPub == null) {
            val keyPair = EncryptionManager.generateKeyPair()
            savedPriv = EncryptionManager.privateKeyToPem(keyPair.private)
            savedPub = EncryptionManager.publicKeyToPem(keyPair.public)
            prefs.edit()
                .putString("my_private_key_pem", savedPriv)
                .putString("my_public_key_pem", savedPub)
                .apply()
        }
        myPrivateKeyPem = savedPriv
        myPublicKeyPem = savedPub

        val savedUsername = prefs.getString("my_username", "Device_$myId") ?: "Device_$myId"
        _username.value = savedUsername

        // 2. Initialize Database and Repository
        val database = AppDatabase.getDatabase(application)
        repository = ChatRepository(database.peerDao(), database.messageDao())

        // 3. Initialize Network Manager
        nsdChatManager = NsdChatManager(
            context = application,
            repository = repository,
            myId = myId,
            myPrivateKeyPem = myPrivateKeyPem,
            myPublicKeyPem = myPublicKeyPem
        )
        nsdChatManager.relayBatteryMode = _relayBatteryMode.value
        meshEngine.setBobBatteryMode(_bobBatteryMode.value)

        peers = repository.allPeers.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        conversations = combine(
            repository.allPeers,
            repository.getAllMessagesFlow()
        ) { peerList, messageList ->
            peerList.map { peer ->
                val peerMessages = messageList.filter { it.chatId == peer.id }
                val lastMessage = peerMessages.maxByOrNull { it.timestamp }
                val unreadCount = peerMessages.count { it.isIncoming && it.status != "READ" }
                val strength = nsdChatManager.getPeerSignalLevel(peer.id)
                PeerConversation(
                    peer = peer,
                    lastMessage = lastMessage,
                    unreadCount = unreadCount,
                    connectionStrength = strength
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        logs = nsdChatManager.logs
        isDiscovering = nsdChatManager.isDiscovering
        typingStates = nsdChatManager.typingStates

        // 4. Periodically check and delete self-destructing messages if enabled
        viewModelScope.launch {
            while (true) {
                val durationStr = _selfDestructDuration.value
                if (durationStr != "OFF") {
                    val durationMs = when (durationStr) {
                        "10S" -> 10_000L
                        "30S" -> 30_000L
                        "1M" -> 60_000L
                        "5M" -> 5 * 60_000L
                        "1H" -> 60 * 60_000L
                        "1D" -> 24 * 60 * 60_000L
                        else -> 0L
                    }
                    if (durationMs > 0) {
                        val cutoff = System.currentTimeMillis() - durationMs
                        repository.deleteMessagesOlderThan(cutoff)
                    }
                }
                kotlinx.coroutines.delay(1000) // check every second
            }
        }

        // Start local TCP server and register with network service discovery
        nsdChatManager.startRealNetwork(savedUsername)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeChatMessages: StateFlow<List<MessageEntity>> = _selectedPeerId
        .flatMapLatest { peerId ->
            if (peerId == null) {
                flowOf(emptyList())
            } else {
                repository.getMessagesForChat(peerId)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Local search states
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: StateFlow<List<MessageEntity>> = _searchQuery
        .flatMapLatest { query ->
            if (query.trim().isEmpty()) {
                flowOf(emptyList())
            } else {
                repository.searchMessagesFlow(query.trim())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelfDestructDuration(duration: String) {
        _selfDestructDuration.value = duration
        prefs.edit().putString("self_destruct_duration", duration).apply()
    }

    fun setUsername(newUsername: String) {
        val cleanName = newUsername.trim()
        if (cleanName.isNotBlank()) {
            _username.value = cleanName
            prefs.edit().putString("my_username", cleanName).apply()
            nsdChatManager.stopRealNetwork()
            nsdChatManager.startRealNetwork(cleanName)
        }
    }

    private var typingJob: kotlinx.coroutines.Job? = null
    private var isCurrentlyTyping = false

    fun onUserTyping(text: String) {
        val peerId = _selectedPeerId.value ?: return
        if (text.isEmpty()) {
            if (isCurrentlyTyping) {
                isCurrentlyTyping = false
                nsdChatManager.sendTypingStatus(peerId, false)
            }
            typingJob?.cancel()
            return
        }

        if (!isCurrentlyTyping) {
            isCurrentlyTyping = true
            nsdChatManager.sendTypingStatus(peerId, true)
        }

        typingJob?.cancel()
        typingJob = viewModelScope.launch {
            kotlinx.coroutines.delay(3000)
            isCurrentlyTyping = false
            nsdChatManager.sendTypingStatus(peerId, false)
        }
    }

    fun selectChat(peerId: String?) {
        val previousPeerId = _selectedPeerId.value
        if (previousPeerId != null && isCurrentlyTyping) {
            isCurrentlyTyping = false
            nsdChatManager.sendTypingStatus(previousPeerId, false)
        }
        typingJob?.cancel()

        _selectedPeerId.value = peerId
        nsdChatManager.activeChatId = peerId
        if (peerId != null) {
            // When chat is selected, mark all incoming messages as READ and notify peer
            viewModelScope.launch {
                nsdChatManager.markAsRead(peerId)
            }
        }
    }

    fun toggleSimulation(enabled: Boolean) {
        _isSimulationEnabled.value = enabled
        nsdChatManager.setSimulationMode(enabled)
    }

    fun addNetworkLog(message: String) {
        nsdChatManager.addLog(message)
    }

    fun startDiscovery() {
        viewModelScope.launch {
            nsdChatManager.startDiscovery()
        }
    }

    fun stopDiscovery() {
        viewModelScope.launch {
            nsdChatManager.stopDiscovery()
        }
    }

    fun sendMessage(text: String) {
        val peerId = _selectedPeerId.value ?: return
        val cleanText = text.trim()
        if (cleanText.isNotEmpty()) {
            viewModelScope.launch {
                nsdChatManager.sendMessage(peerId, cleanText)
            }
        }
    }

    fun sendReaction(messageId: String, reaction: String?) {
        val peerId = _selectedPeerId.value ?: return
        viewModelScope.launch {
            nsdChatManager.sendReaction(peerId, messageId, reaction)
        }
    }

    fun deletePeer(peer: PeerEntity) {
        viewModelScope.launch {
            if (peer.id == "group_chat") return@launch
            if (_selectedPeerId.value == peer.id) {
                _selectedPeerId.value = null
            }
            repository.deletePeer(peer)
        }
    }

    fun updateMeshNodePosition(nodeId: String, x: Float, y: Float) {
        meshEngine.updateNodePosition(nodeId, x, y)
    }

    fun setMeshTransmissionRange(range: Float) {
        meshEngine.setTransmissionRange(range)
    }

    fun setSelectedMapStyle(style: Int) {
        meshEngine.setSelectedMapStyle(style)
    }

    fun setEnableTerrainAttenuation(enabled: Boolean) {
        meshEngine.setEnableTerrainAttenuation(enabled)
    }

    fun sendMeshMessage(text: String) {
        viewModelScope.launch {
            meshEngine.executeSecureMeshTransmission(text)
        }
    }

    fun resetMeshSimulation() {
        meshEngine.initializeMeshNetwork()
    }

    fun setRelayBatteryMode(mode: String) {
        _relayBatteryMode.value = mode
        prefs.edit().putString("relay_battery_mode", mode).apply()
        nsdChatManager.relayBatteryMode = mode
    }

    fun setBobBatteryMode(mode: String) {
        _bobBatteryMode.value = mode
        prefs.edit().putString("bob_battery_mode", mode).apply()
        meshEngine.setBobBatteryMode(mode)
    }

    fun getWifiLevel(): Int = nsdChatManager.getWifiLevel()
    fun getWifiRssi(): Int = nsdChatManager.getWifiRssi()
    fun getWifiLinkSpeed(): Int = nsdChatManager.getWifiLinkSpeed()
    fun getLocalIpAddress(): String = nsdChatManager.getLocalIpAddress()
    fun getWifiSsid(): String = nsdChatManager.getWifiSsid()
    fun getPeerLatency(peerId: String): Long = nsdChatManager.getPeerLatency(peerId)
    fun getPeerSignalLevel(peerId: String): Int = nsdChatManager.getPeerSignalLevel(peerId)
    fun getResolvedPeerAddress(peerId: String): Pair<String, Int>? = nsdChatManager.getResolvedPeerAddress(peerId)

    override fun onCleared() {
        super.onCleared()
        nsdChatManager.stopRealNetwork()
    }
}
