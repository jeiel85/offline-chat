package io.github.jeiel85.offlinechat.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import io.github.jeiel85.offlinechat.data.db.MessageEntity
import io.github.jeiel85.offlinechat.data.db.PeerEntity
import io.github.jeiel85.offlinechat.data.repository.ChatRepository
import io.github.jeiel85.offlinechat.security.EncryptionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID

class NsdChatManager(
    private val context: Context,
    private val repository: ChatRepository,
    private val myId: String,
    private val myPrivateKeyPem: String,
    private val myPublicKeyPem: String
) {
    private val tag = "NsdChatManager"
    private val serviceType = "_offlinechat._tcp."
    @Volatile
    private var serviceName = "Device_$myId"

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var serverSocket: ServerSocket? = null
    private var localPort: Int = -1
    private var isRunning = false

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    // Keeps track of resolved IPs/ports for active peers
    private val resolvedPeers = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Int>>() // PeerId -> Pair(IP, Port)
    private val peerLatencies = java.util.concurrent.ConcurrentHashMap<String, Long>() // PeerId -> RTT in ms
    private var pingJob: kotlinx.coroutines.Job? = null

    // Observable states for the UI
    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering

    private val _typingStates = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val typingStates: StateFlow<Map<String, Boolean>> = _typingStates

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs

    private val logLock = Any()

    // Active chat screen tracking for auto-sending READ receipts (ACK)
    var activeChatId: String? = null

    // Simulation states
    private var isSimulationMode = false
    var relayBatteryMode = "HIGH" // "HIGH", "BALANCED", "POWER_SAVE"
    private var simulatedPeerId = "alice_e2ee"
    private var simulatedPeerName = "Alice (Secure P2P)"
    private var simulatedPeerPrivateKeyPem = ""
    private var simulatedPeerPublicKeyPem = ""

    init {
        addLog("System initialized. RSA KeyPair active.")
        setupSimulationKeys()
        scope.launch {
            try {
                val groupPeer = PeerEntity(
                    id = "group_chat",
                    displayName = "전체 그룹 채팅 (Group Chat)",
                    publicKeyPem = "",
                    connectionStatus = "CONNECTED",
                    lastSeen = System.currentTimeMillis()
                )
                repository.insertPeer(groupPeer)
                addLog("Group Chat Room initialized.")
            } catch (e: Exception) {
                addLog("Failed to initialize Group Chat Room: ${e.message}")
            }
        }
    }

    fun addLog(message: String) {
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        synchronized(logLock) {
            _logs.value = _logs.value.takeLast(99) + "[$timestamp] $message"
        }
        Log.d(tag, message)
    }

    private fun setupSimulationKeys() {
        scope.launch {
            try {
                // Generate genuine RSA keys for Alice to perform real cryptographic E2EE simulation
                val keyPair = EncryptionManager.generateKeyPair()
                simulatedPeerPrivateKeyPem = EncryptionManager.privateKeyToPem(keyPair.private)
                simulatedPeerPublicKeyPem = EncryptionManager.publicKeyToPem(keyPair.public)
                addLog("Cryptographic keys for Simulated Peer loaded.")
            } catch (e: Exception) {
                addLog("Failed to generate simulation keys: ${e.message}")
            }
        }
    }

    fun setSimulationMode(enabled: Boolean) {
        isSimulationMode = enabled
        addLog("Simulation Mode: ${if (enabled) "ENABLED" else "DISABLED"}")
        if (enabled) {
            scope.launch {
                // Insert simulated peer into database
                val alice = PeerEntity(
                    id = simulatedPeerId,
                    displayName = simulatedPeerName,
                    publicKeyPem = simulatedPeerPublicKeyPem,
                    connectionStatus = "CONNECTED",
                    lastSeen = System.currentTimeMillis()
                )
                repository.insertPeer(alice)
                addLog("Simulated Contact '${simulatedPeerName}' added to Database.")
                delay(500)
                addLog("E2EE Public Key Exchange with Alice completed.")
            }
        } else {
            scope.launch {
                val peer = repository.getPeerById(simulatedPeerId)
                if (peer != null) {
                    repository.updateConnectionStatus(simulatedPeerId, "DISCONNECTED")
                }
            }
        }
    }

    /**
     * Starts the ServerSocket and registers the service with NSD for real offline Wi-Fi P2P.
     */
    fun startRealNetwork(username: String) {
        if (isRunning) return
        isRunning = true
        serviceName = username.ifBlank { "User_$myId" }

        addLog("Starting offline Wi-Fi network services...")
        startServerSocket()
        
        // Automatically start scanning the network for nearby offline peers
        startDiscovery()

        // Start background ping loop to measure latencies/network connection strength of peers
        startPingLoop()
    }

    fun stopRealNetwork() {
        if (!isRunning) return
        isRunning = false
        pingJob?.cancel()
        pingJob = null
        stopServerSocket()
        unregisterService()
        stopDiscovery()
        addLog("Offline network services stopped.")
    }

    private fun startServerSocket() {
        scope.launch {
            try {
                serverSocket = ServerSocket(0) // Let OS choose an ephemeral port
                localPort = serverSocket!!.localPort
                addLog("TCP Sockets server running on port $localPort")

                registerService(localPort)

                while (isRunning) {
                    val socket = serverSocket?.accept() ?: break
                    handleIncomingSocket(socket)
                }
            } catch (e: Exception) {
                addLog("ServerSocket error: ${e.message}")
            }
        }
    }

    private fun stopServerSocket() {
        try {
            serverSocket?.close()
            serverSocket = null
        } catch (e: Exception) {
            Log.e(tag, "Error closing server socket", e)
        }
    }

    private fun handleIncomingSocket(socket: Socket) {
        scope.launch {
            val rawLine = try {
                socket.use {
                    it.soTimeout = 5000 // 5-second read timeout to prevent thread blocking
                    // Bounded read: a peer that never sends '\n' cannot grow our buffer without limit.
                    readBoundedLine(it.getInputStream().buffered())
                }
            } catch (e: Exception) {
                addLog("Error reading incoming connection: ${e.message}")
                return@launch
            } ?: return@launch // Empty connection (e.g. a peer's reachability ping)

            val packet = try {
                SocketPacket.fromJson(rawLine)
            } catch (e: MalformedPacketException) {
                addLog("Dropped malformed packet: ${e.message}")
                return@launch
            }
            try {
                processPacket(packet)
            } catch (e: Exception) {
                addLog("Error processing '${packet.type}' packet: ${e.message}")
                Log.e(tag, "Error processing packet", e)
            }
        }
    }

    private suspend fun processPacket(packet: SocketPacket) {
        withContext(Dispatchers.IO) {
            // Peers that found us through NSD address us by the id derived from our service name.
            val localIds = setOf(myId, nsdPeerId(serviceName))
            when (PacketPolicy.route(packet, localIds)) {
                PacketPolicy.Route.DROP_INVALID -> {
                    addLog("Dropped packet without type or sender.")
                    return@withContext
                }
                PacketPolicy.Route.DROP_OWN -> {
                    addLog("[Mesh Relay] Dropped our own packet that looped back through a relay.")
                    return@withContext
                }
                PacketPolicy.Route.DROP_TTL_EXPIRED -> {
                    addLog("[Mesh Relay] Dropped packet for '${packet.recipientId}': relay hop limit reached.")
                    return@withContext
                }
                PacketPolicy.Route.RELAY -> {
                    relayPacket(packet.forwarded())
                    return@withContext
                }
                PacketPolicy.Route.DELIVER_LOCAL -> Unit
            }

            if (PacketPolicy.requiresMessageId(packet.type) && packet.messageId.isBlank()) {
                addLog("Dropped '${packet.type}' packet without a message id.")
                return@withContext
            }

            when (packet.type) {
                "KEY_EXCHANGE" -> {
                    addLog("Received public key from peer '${packet.senderName}'")
                    // Read the stored peer BEFORE writing, so the reply decision sees the old state.
                    val existingPeer = repository.getPeerById(packet.senderId)
                    when (PacketPolicy.keyExchangeDecision(existingPeer?.publicKeyPem, packet.encryptedData)) {
                        PacketPolicy.KeyDecision.REJECT_BLANK -> {
                            addLog("Rejected key exchange from '${packet.senderName}': empty public key.")
                            return@withContext
                        }
                        PacketPolicy.KeyDecision.REJECT_CHANGED -> {
                            addLog("SECURITY: '${packet.senderName}' (${packet.senderId}) sent a different public key than the one on record. Rejected. Delete the contact to pair again if the device was reset.")
                            return@withContext
                        }
                        PacketPolicy.KeyDecision.STORE -> Unit
                    }
                    try {
                        // Reject keys we cannot parse instead of storing them and failing on every send.
                        EncryptionManager.pemToPublicKey(packet.encryptedData)
                    } catch (e: Exception) {
                        addLog("Rejected key exchange from '${packet.senderName}': invalid public key.")
                        return@withContext
                    }
                    val peer = PeerEntity(
                        id = packet.senderId,
                        displayName = packet.senderName,
                        publicKeyPem = packet.encryptedData, // PEM stored in encryptedData field
                        connectionStatus = "CONNECTED",
                        lastSeen = System.currentTimeMillis()
                    )
                    repository.insertPeer(peer)
                    addLog("E2EE Connection established with '${packet.senderName}'")

                    // Automatically reply with our Public Key if we didn't have their key yet
                    if (existingPeer == null || existingPeer.publicKeyPem.isBlank() || existingPeer.connectionStatus != "CONNECTED") {
                        sendPublicKeyDirect(packet.senderId)
                    }
                }
                "CHAT_MESSAGE" -> {
                    addLog("Received encrypted message package from '${packet.senderName}'")
                    if (!PacketPolicy.canStoreIncomingMessage(repository.getMessageById(packet.messageId) != null)) {
                        addLog("Ignored message ${packet.messageId.take(8)}...: id already exists (duplicate or replay).")
                        return@withContext
                    }
                    val decryptedText = try {
                        decryptIncoming(packet)
                    } catch (e: Exception) {
                        addLog("E2EE: Decryption failed! Verification signature mismatch: ${e.message}")
                        return@withContext
                    }
                    addLog("E2EE: Message decrypted successfully (${decryptedText.length} chars).")

                    val isChatActive = activeChatId == packet.senderId
                    val msgStatus = if (isChatActive) "READ" else "DELIVERED"

                    val msg = MessageEntity(
                        id = packet.messageId,
                        chatId = packet.senderId,
                        senderId = packet.senderId,
                        encryptedData = packet.encryptedData,
                        encryptedAesKey = packet.encryptedAesKey,
                        iv = packet.iv,
                        decryptedText = decryptedText,
                        timestamp = System.currentTimeMillis(),
                        status = msgStatus,
                        isIncoming = true
                    )
                    repository.insertMessage(msg)

                    // Send "DELIVERED" receipt back to peer
                    sendReceipt(packet.senderId, packet.messageId, "DELIVERED")

                    // If user is currently in this chat, automatically transmit READ receipt (ACK) as well
                    if (isChatActive) {
                        sendReceipt(packet.senderId, packet.messageId, "READ")
                        addLog("Automatically sent READ status notification (ACK) back to '${packet.senderName}'")
                    }
                }
                "RECEIPT" -> {
                    val target = repository.getMessageById(packet.messageId)
                    if (PacketPolicy.canApplyReceipt(target?.chatId, target?.isIncoming, packet.senderId, packet.status)) {
                        addLog("Received '${packet.status}' receipt for message: ${packet.messageId.take(8)}...")
                        repository.updateMessageStatus(packet.messageId, packet.status)
                    } else {
                        addLog("Ignored '${packet.status}' receipt from '${packet.senderId}' for a message outside that chat.")
                    }
                }
                "TYPING" -> {
                    val isTyping = packet.status == "TYPING"
                    _typingStates.value = _typingStates.value + (packet.senderId to isTyping)
                }
                "REACTION", "GROUP_REACTION" -> {
                    val isGroup = packet.type == "GROUP_REACTION"
                    val target = repository.getMessageById(packet.messageId)
                    if (PacketPolicy.canApplyReaction(target?.chatId, packet.senderId, isGroup)) {
                        addLog("Received reaction '${packet.status}' from '${packet.senderName}' for message ${packet.messageId.take(8)}...")
                        repository.updateMessageReaction(packet.messageId, packet.status.ifEmpty { null })
                    } else {
                        addLog("Ignored reaction from '${packet.senderId}' for a message outside that chat.")
                    }
                }
                "GROUP_CHAT" -> {
                    addLog("Received encrypted GROUP chat message from '${packet.senderName}'")
                    if (!PacketPolicy.canStoreIncomingMessage(repository.getMessageById(packet.messageId) != null)) {
                        addLog("Ignored group message ${packet.messageId.take(8)}...: id already exists (duplicate or replay).")
                        return@withContext
                    }
                    val decryptedText = try {
                        decryptIncoming(packet)
                    } catch (e: Exception) {
                        addLog("Group E2EE decryption error: ${e.message}")
                        return@withContext
                    }
                    addLog("Group E2EE: Message decrypted successfully (${decryptedText.length} chars).")

                    // Ensure the sender is in our database so we have their name/avatar
                    val senderPeer = repository.getPeerById(packet.senderId)
                    if (senderPeer == null) {
                        val newPeer = PeerEntity(
                            id = packet.senderId,
                            displayName = packet.senderName,
                            publicKeyPem = "",
                            connectionStatus = "CONNECTED",
                            lastSeen = System.currentTimeMillis()
                        )
                        repository.insertPeer(newPeer)
                    }

                    val msg = MessageEntity(
                        id = packet.messageId,
                        chatId = PacketPolicy.GROUP_CHAT_ID,
                        senderId = packet.senderId,
                        encryptedData = packet.encryptedData,
                        encryptedAesKey = packet.encryptedAesKey,
                        iv = packet.iv,
                        decryptedText = decryptedText,
                        timestamp = System.currentTimeMillis(),
                        status = "SENT", // Group messages don't need individual receipts
                        isIncoming = true
                    )
                    repository.insertMessage(msg)
                }
                else -> addLog("Ignored packet of unknown type '${packet.type.take(32)}'.")
            }
        }
    }

    /** Decrypts with RSA-OAEP (Web Crypto compatible), falling back to legacy PKCS#1 padding. */
    private fun decryptIncoming(packet: SocketPacket): String {
        val encryptedPayload = io.github.jeiel85.offlinechat.security.EncryptedPayload(
            encryptedData = packet.encryptedData,
            encryptedAesKey = packet.encryptedAesKey,
            iv = packet.iv
        )
        return try {
            EncryptionManager.decryptWebCrypto(encryptedPayload, myPrivateKeyPem)
        } catch (e: Exception) {
            EncryptionManager.decrypt(encryptedPayload, myPrivateKeyPem)
        }
    }

    private suspend fun relayPacket(packet: SocketPacket) {
        when (relayBatteryMode) {
            "POWER_SAVE" -> {
                addLog("[Mesh Relay] 🔋 [배터리 초절전 모드] 백그라운드 중계가 완전히 차단되어 포워딩 요청을 거부했습니다.")
                return
            }
            "BALANCED" -> {
                addLog("[Mesh Relay] 🔋 [배터리 균형 조정 모드] 기기 휴식을 위해 1.5초 지연 후 백그라운드 중계를 포워딩합니다...")
                delay(1500)
            }
            else -> addLog("[Mesh Relay] ⚡ [고성능 중계 모드] 즉시 백그라운드 중계를 포워딩합니다...")
        }
        val success = sendPacket(packet.recipientId, packet)
        if (success) {
            addLog("[Mesh Relay] Packet successfully forwarded in background to final recipient '${packet.recipientId}'!")
        } else {
            addLog("[Mesh Relay] Forwarding failed: Destination recipient '${packet.recipientId}' is unreachable.")
        }
    }

    /**
     * Registers this device's server with Android Network Service Discovery (NSD)
     */
    private fun registerService(port: Int) {
        try {
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = this@NsdChatManager.serviceName
                serviceType = this@NsdChatManager.serviceType
                setPort(port)
            }

            registrationListener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {
                    serviceName = info.serviceName
                    addLog("Local NSD Service registered: '${info.serviceName}'")
                }

                override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                    addLog("NSD Service registration failed. Error code: $errorCode")
                }

                override fun onServiceUnregistered(info: NsdServiceInfo) {
                    addLog("NSD Service unregistered successfully.")
                }

                override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                    addLog("NSD Service unregistration failed. Error code: $errorCode")
                }
            }

            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            addLog("NSD Registration error: ${e.message}")
        }
    }

    private fun unregisterService() {
        try {
            registrationListener?.let {
                nsdManager.unregisterService(it)
                registrationListener = null
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to unregister NSD", e)
        }
    }

    /**
     * Scan the local Wi-Fi network for nearby offline chat peers
     */
    fun startDiscovery() {
        if (_isDiscovering.value) return
        _isDiscovering.value = true
        addLog("Scanning Wi-Fi local network for active peers...")

        // Acquire MulticastLock to receive mDNS/DNS-SD discovery packets
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicastLock = wifiManager.createMulticastLock("NsdChatMulticastLock").apply {
                setReferenceCounted(false)
                acquire()
            }
            addLog("Acquired Wi-Fi Multicast Lock for NSD.")
        } catch (e: Exception) {
            addLog("Error acquiring MulticastLock: ${e.message}")
        }

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                addLog("Network scan failed to start. Error: $errorCode")
                stopDiscovery()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                addLog("Network scan stop failed. Error: $errorCode")
                _isDiscovering.value = false
            }

            override fun onDiscoveryStarted(serviceType: String) {
                addLog("Local Wi-Fi discovery active. Searching...")
            }

            override fun onDiscoveryStopped(serviceType: String) {
                addLog("Network scan stopped.")
                _isDiscovering.value = false
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                addLog("Service found: ${serviceInfo.serviceName}")
                // Skip if it's our own service
                if (serviceInfo.serviceName == serviceName) {
                    addLog("Discovered self. Skipping.")
                    return
                }
                // Resolve service IP/port
                resolveService(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                addLog("Service lost: ${serviceInfo.serviceName}")
                val peerIdFromHash = nsdPeerId(serviceInfo.serviceName)
                scope.launch {
                    try {
                        val directPeer = repository.getPeerById(peerIdFromHash)
                        if (directPeer != null) {
                            repository.updateConnectionStatus(peerIdFromHash, "DISCONNECTED")
                            resolvedPeers.remove(peerIdFromHash)
                            addLog("Updated connection status of lost peer (by ID) to DISCONNECTED.")
                        } else {
                            val peersList = repository.allPeers.first()
                            val peer = peersList.find { it.displayName == serviceInfo.serviceName }
                            if (peer != null) {
                                repository.updateConnectionStatus(peer.id, "DISCONNECTED")
                                resolvedPeers.remove(peer.id)
                                addLog("Updated connection status of lost peer (by Name) to DISCONNECTED.")
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(tag, "Error handling lost service", e)
                    }
                }
            }
        }

        try {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            addLog("Error starting discovery: ${e.message}")
            _isDiscovering.value = false
        }
    }

    fun stopDiscovery() {
        try {
            discoveryListener?.let {
                nsdManager.stopServiceDiscovery(it)
                discoveryListener = null
            }
        } catch (e: Exception) {
            Log.e(tag, "Error stopping discovery", e)
        } finally {
            _isDiscovering.value = false
            // Release MulticastLock
            try {
                multicastLock?.let {
                    if (it.isHeld) {
                        it.release()
                    }
                }
                multicastLock = null
                addLog("Released Wi-Fi Multicast Lock.")
            } catch (e: Exception) {
                Log.e(tag, "Error releasing MulticastLock", e)
            }
        }
    }

    private fun resolveService(serviceInfo: NsdServiceInfo, retryCount: Int = 0) {
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                addLog("Failed to resolve IP for peer: ${info.serviceName}. Error code: $errorCode")
                if (retryCount < 3) {
                    scope.launch {
                        delay(1500)
                        addLog("Retrying resolve for peer: ${info.serviceName} (Attempt ${retryCount + 1})...")
                        resolveService(info, retryCount + 1)
                    }
                }
            }

            override fun onServiceResolved(info: NsdServiceInfo) {
                val host = info.host.hostAddress ?: "127.0.0.1"
                val port = info.port
                val peerId = nsdPeerId(info.serviceName)

                addLog("Resolved IP of ${info.serviceName} to $host:$port")
                resolvedPeers[peerId] = Pair(host, port)

                scope.launch {
                    val existing = repository.getPeerById(peerId)
                    if (existing == null) {
                        // Create a temporary peer until key exchange completes
                        val tempPeer = PeerEntity(
                            id = peerId,
                            displayName = info.serviceName,
                            publicKeyPem = "", // Key exchange will fill this
                            connectionStatus = "CONNECTED",
                            lastSeen = System.currentTimeMillis()
                        )
                        repository.insertPeer(tempPeer)
                        // Trigger Key Exchange
                        sendPublicKeyDirect(peerId)
                    } else {
                        repository.updateConnectionStatus(peerId, "CONNECTED")
                        sendPublicKeyDirect(peerId)
                    }
                }
            }
        }
        try {
            nsdManager.resolveService(serviceInfo, resolveListener)
        } catch (e: Exception) {
            addLog("Resolve initialization error: ${e.message}")
        }
    }

    /**
     * Sends our Public Key PEM to exchange cryptographic keys
     */
    private fun sendPublicKeyDirect(peerId: String) {
        scope.launch {
            val packet = SocketPacket(
                type = "KEY_EXCHANGE",
                senderId = myId,
                senderName = serviceName,
                encryptedData = myPublicKeyPem, // Exchange PEM
                recipientId = peerId
            )
            sendPacket(peerId, packet)
        }
    }

    /**
     * Send an E2EE encrypted chat message to a peer (Real or Simulated)
     */
    fun sendMessage(peerId: String, text: String) {
        scope.launch {
            if (peerId == "group_chat") {
                val msgId = UUID.randomUUID().toString()
                
                // Save group message locally in DB as SENT
                val msg = MessageEntity(
                    id = msgId,
                    chatId = "group_chat",
                    senderId = myId,
                    encryptedData = "",
                    encryptedAesKey = "",
                    iv = "",
                    decryptedText = text,
                    timestamp = System.currentTimeMillis(),
                    status = "SENT",
                    isIncoming = false
                )
                repository.insertMessage(msg)
                addLog("Broadcasting group message (${text.length} chars) to all peers...")

                // 1. Send to all real resolved peers
                val resolvedActivePeers = resolvedPeers.keys.toList()
                for (pId in resolvedActivePeers) {
                    val p = repository.getPeerById(pId)
                    if (p != null && p.publicKeyPem.isNotBlank()) {
                        try {
                            val encrypted = EncryptionManager.encryptWebCrypto(text, p.publicKeyPem)
                            val packet = SocketPacket(
                                type = "GROUP_CHAT",
                                senderId = myId,
                                senderName = serviceName,
                                messageId = msgId,
                                encryptedData = encrypted.encryptedData,
                                encryptedAesKey = encrypted.encryptedAesKey,
                                iv = encrypted.iv,
                                recipientId = "group_chat"
                            )
                            sendPacket(pId, packet)
                        } catch (e: Exception) {
                            addLog("Failed to encrypt group message for ${p.displayName}: ${e.message}")
                        }
                    }
                }

                // 2. Trigger simulated response if simulation is active
                if (isSimulationMode) {
                    delay(1200)
                    simulateAliceGroupReply(text)
                }
                return@launch
            }

            val peer = repository.getPeerById(peerId) ?: return@launch
            val msgId = UUID.randomUUID().toString()

            if (isSimulationMode && peerId == simulatedPeerId) {
                // RUN SIMULATED CRYPTO CHANNEL FLOW
                addLog("SIMULATOR: Beginning E2EE packet exchange with Alice...")

                // 1. Encrypt message using Alice's simulated RSA Public Key (Web Crypto compliant)
                val encryptedPayload = EncryptionManager.encryptWebCrypto(text, simulatedPeerPublicKeyPem)
                addLog("SIMULATOR: Plaintext message encrypted with Alice's Public Key (RSA-OAEP-256).")

                // Save message locally in DB as SENT
                val msg = MessageEntity(
                    id = msgId,
                    chatId = peerId,
                    senderId = myId,
                    encryptedData = encryptedPayload.encryptedData,
                    encryptedAesKey = encryptedPayload.encryptedAesKey,
                    iv = encryptedPayload.iv,
                    decryptedText = text, // Plaintext saved in our local history
                    timestamp = System.currentTimeMillis(),
                    status = "SENT",
                    isIncoming = false
                )
                repository.insertMessage(msg)
                addLog("SIMULATOR: Encrypted TCP packet sent to Alice.")

                // 2. Peer delivers message (DELIVERED status)
                delay(800)
                repository.updateMessageStatus(msgId, "DELIVERED")
                addLog("SIMULATOR: Alice's socket returned 'DELIVERED' status receipt.")

                // 3. Peer reads message (READ status)
                delay(1000)
                repository.updateMessageStatus(msgId, "READ")
                addLog("SIMULATOR: Alice opened the chat. Double Blue checkmark updated (READ receipt).")

                // 4. Generate intelligent offline response from Alice
                delay(1200)
                simulateAliceReply(text)
            } else {
                // REAL WI-FI NSD SOCKET FLOW
                if (peer.publicKeyPem.isBlank()) {
                    addLog("Cannot send E2EE Message: Cryptographic Key Exchange not completed yet!")
                    return@launch
                }

                try {
                    addLog("E2EE: Encrypting message for ${peer.displayName} (Web Crypto RSA-OAEP)...")
                    val encrypted = EncryptionManager.encryptWebCrypto(text, peer.publicKeyPem)

                    // Save message in local DB
                    val msg = MessageEntity(
                        id = msgId,
                        chatId = peerId,
                        senderId = myId,
                        encryptedData = encrypted.encryptedData,
                        encryptedAesKey = encrypted.encryptedAesKey,
                        iv = encrypted.iv,
                        decryptedText = text,
                        timestamp = System.currentTimeMillis(),
                        status = "SENT",
                        isIncoming = false
                    )
                    repository.insertMessage(msg)

                    // Write to Socket
                    val packet = SocketPacket(
                        type = "CHAT_MESSAGE",
                        senderId = myId,
                        senderName = serviceName,
                        messageId = msgId,
                        encryptedData = encrypted.encryptedData,
                        encryptedAesKey = encrypted.encryptedAesKey,
                        iv = encrypted.iv,
                        recipientId = peerId
                    )
                    val success = sendPacket(peerId, packet)
                    if (success) {
                        addLog("Encrypted packet transmitted successfully over Wi-Fi.")
                    } else {
                        addLog("Packet transmit failed. Device is unreachable.")
                        repository.updateMessageStatus(msgId, "FAILED")
                    }
                } catch (e: Exception) {
                    addLog("Encryption/transmission error: ${e.message}")
                }
            }
        }
    }

    /**
     * Send delivery/read receipt back to a real peer over socket
     */
    private fun sendReceipt(peerId: String, messageId: String, status: String) {
        scope.launch {
            val packet = SocketPacket(
                type = "RECEIPT",
                senderId = myId,
                senderName = serviceName,
                messageId = messageId,
                status = status,
                recipientId = peerId
            )
            sendPacket(peerId, packet)
        }
    }

    /**
     * Send typing status back to a peer over socket
     */
    fun sendTypingStatus(peerId: String, isTyping: Boolean) {
        scope.launch {
            if (isSimulationMode && peerId == simulatedPeerId) {
                // Simulation mode handles typing state locally for Alice
            } else {
                val packet = SocketPacket(
                    type = "TYPING",
                    senderId = myId,
                    senderName = serviceName,
                    status = if (isTyping) "TYPING" else "IDLE",
                    recipientId = peerId
                )
                sendPacket(peerId, packet)
            }
        }
    }

    /**
     * Send reaction back to a peer over socket
     */
    fun sendReaction(peerId: String, messageId: String, reaction: String?) {
        scope.launch {
            if (peerId == "group_chat") {
                repository.updateMessageReaction(messageId, reaction)
                addLog("Broadcasting group reaction '${reaction ?: "none"}' for message ${messageId.take(8)}...")

                // 1. Send to all real resolved peers
                val resolvedActivePeers = resolvedPeers.keys.toList()
                for (pId in resolvedActivePeers) {
                    val packet = SocketPacket(
                        type = "GROUP_REACTION",
                        senderId = myId,
                        senderName = serviceName,
                        messageId = messageId,
                        status = reaction ?: "",
                        recipientId = "group_chat"
                    )
                    sendPacket(pId, packet)
                }

                // 2. Trigger simulated reaction if simulation is active
                if (isSimulationMode && reaction != null) {
                    delay(1000)
                    repository.updateMessageReaction(messageId, "❤️")
                    addLog("SIMULATOR: Alice reacted '❤️' to your message in Group Chat.")
                }
                return@launch
            }

            if (isSimulationMode && peerId == simulatedPeerId) {
                // In simulation mode, update Alice's reaction locally
                repository.updateMessageReaction(messageId, reaction)
                addLog("SIMULATOR: You reacted '${reaction ?: "none"}' to message ${messageId.take(8)}")
                if (reaction != null) {
                    delay(1200)
                    // Let simulated Alice react back to the exact message
                    repository.updateMessageReaction(messageId, "❤️")
                    addLog("SIMULATOR: Alice reacted '❤️' to your message.")
                }
            } else {
                repository.updateMessageReaction(messageId, reaction)
                val packet = SocketPacket(
                    type = "REACTION",
                    senderId = myId,
                    senderName = serviceName,
                    messageId = messageId,
                    status = reaction ?: "",
                    recipientId = peerId
                )
                sendPacket(peerId, packet)
            }
        }
    }

    /**
     * Mark a message as read in our database and notify the peer
     */
    fun markAsRead(peerId: String) {
        scope.launch {
            if (isSimulationMode && peerId == simulatedPeerId) {
                // If we are looking at Alice's chat, mark all messages as read
                repository.markIncomingMessagesAsRead(simulatedPeerId)
            } else {
                val unread = repository.getUnreadIncomingMessages(peerId)
                if (unread.isNotEmpty()) {
                    repository.markIncomingMessagesAsRead(peerId)
                    unread.forEach { msg ->
                        sendReceipt(peerId, msg.id, "READ")
                    }
                    addLog("Sent READ receipt to ${peerId} for ${unread.size} messages.")
                }
            }
        }
    }

    private suspend fun sendPacket(peerId: String, packet: SocketPacket): Boolean {
        val dest = resolvedPeers[peerId]
        if (dest != null) {
            // Direct transmission
            return sendPacketToHost(dest.first, dest.second, packet)
        } else {
            // Recipient is not in direct range! Try multi-hop routing via other connected peers.
            val otherPeers = resolvedPeers.filter { it.key != myId && it.key != peerId }
            if (otherPeers.isNotEmpty()) {
                addLog("[Mesh Router] Destination '$peerId' is not in direct range. Attempting background multi-hop relay via neighbors...")
                for ((relayId, relayDest) in otherPeers) {
                    addLog("[Mesh Router] Trying relay neighbor: '$relayId'...")
                    val success = sendPacketToHost(relayDest.first, relayDest.second, packet)
                    if (success) {
                        addLog("[Mesh Router] Handed packet to relay '$relayId' for final delivery to '$peerId'.")
                        return true
                    }
                }
            }
            return false
        }
    }

    private suspend fun sendPacketToHost(host: String, port: Int, packet: SocketPacket): Boolean {
        return withContext(Dispatchers.IO) {
            val line = packet.toJson()
            if (line.toByteArray(Charsets.UTF_8).size > SocketPacket.MAX_FRAME_BYTES) {
                addLog("Packet too large to send (limit ${SocketPacket.MAX_FRAME_BYTES / 1024} KiB).")
                return@withContext false
            }
            try {
                // use {} closes the socket even when connect() or the write fails.
                Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress(host, port), 3000) // 3-second connection timeout
                    val writer = PrintWriter(java.io.OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8), false)
                    writer.print(line)
                    writer.print('\n')
                    writer.flush()
                    if (writer.checkError()) throw java.io.IOException("Socket write failed")
                }
                true
            } catch (e: Exception) {
                Log.e(tag, "Failed to send packet to $host:$port", e)
                false
            }
        }
    }

    /**
     * Simulated AI reply logic
     */
    private suspend fun simulateAliceReply(userText: String) {
        val replyText = when {
            userText.contains("안녕", ignoreCase = true) || userText.contains("hello", ignoreCase = true) -> {
                "안녕하세요! 인터넷 연결 없이도 E2EE 암호화로 대화할 수 있는 안전한 오프라인 채팅에 오신 것을 환영해요. 잘 들리시나요? 😊"
            }
            userText.contains("암호화", ignoreCase = true) || userText.contains("보안", ignoreCase = true) -> {
                "네! 저희가 주고받은 이 메시지는 저의 2048비트 RSA 공개키로 암호화되었어요. 오직 저의 개인키로만 해독할 수 있어 무선 스니핑을 완벽히 차단합니다! 🔐"
            }
            userText.contains("읽음", ignoreCase = true) || userText.contains("확인", ignoreCase = true) -> {
                "맞아요! 제가 이 메시지를 확인하는 순간, 사용자님 화면의 체크표시가 파란색 더블 체크(✓✓)로 변하게 될 거예요. 즉시 실시간 확인이 가능해요!"
            }
            userText.contains("와이파이", ignoreCase = true) || userText.contains("블루투스", ignoreCase = true) -> {
                "이 앱은 로컬 NSD(Network Service Discovery)와 소켓 통신을 이용해요. 인터넷 공유기에 연결되어 있다면 공유기 통신망을 통해 주변 기기들을 자동으로 찾아 연결합니다!"
            }
            else -> {
                "정말 유익한 대화네요! 인터넷이 전혀 연결되지 않은 오지나 재난 상황에서도 이 오프라인 채팅을 사용하면 안전하게 기기 간 암호화 소통이 가능해요! 👍"
            }
        }

        addLog("SIMULATOR: Alice is generating an E2EE reply...")
        _typingStates.value = _typingStates.value + (simulatedPeerId to true)
        delay(1500)
        _typingStates.value = _typingStates.value + (simulatedPeerId to false)

        // Encrypt the reply with our public key! (The simulator has myPublicKeyPem)
        val encryptedPayload = EncryptionManager.encryptWebCrypto(replyText, myPublicKeyPem)
        addLog("SIMULATOR: Alice encrypted the reply with your RSA Public Key (RSA-OAEP-256).")

        val msgId = UUID.randomUUID().toString()
        val isChatActive = activeChatId == simulatedPeerId
        val msgStatus = if (isChatActive) "READ" else "DELIVERED"

        val incomingMsg = MessageEntity(
            id = msgId,
            chatId = simulatedPeerId,
            senderId = simulatedPeerId,
            encryptedData = encryptedPayload.encryptedData,
            encryptedAesKey = encryptedPayload.encryptedAesKey,
            iv = encryptedPayload.iv,
            decryptedText = replyText, // Plaintext decoded by client on receipt
            timestamp = System.currentTimeMillis(),
            status = msgStatus,
            isIncoming = true
        )
        repository.insertMessage(incomingMsg)
        if (isChatActive) {
            addLog("SIMULATOR: Automatically processed READ status for Alice's message.")
        }
        addLog("SIMULATOR: Received encrypted packet from Alice. Decrypted locally and displayed.")
    }

    private suspend fun simulateAliceGroupReply(userText: String) {
        val replyText = when {
            userText.contains("안녕", ignoreCase = true) || userText.contains("hello", ignoreCase = true) -> {
                "와, 안녕하세요 여러분! 그룹 채팅방이 아주 잘 동작하네요! 🎉"
            }
            userText.contains("그룹", ignoreCase = true) || userText.contains("단체", ignoreCase = true) -> {
                "맞아요! 이 그룹 채팅방은 연결된 모든 피어들에게 메시지를 각각의 암호화 키로 개별 암호화하여 브로드캐스트합니다. 완벽한 그룹 E2EE예요! 🔒"
            }
            userText.contains("반갑", ignoreCase = true) || userText.contains("반가워", ignoreCase = true) -> {
                "저도 정말 반가워요! 와이파이나 블루투스를 통해 실시간으로 다수가 소통하는 재미가 있네요. 😆"
            }
            else -> {
                "그룹 채팅방을 통해 오프라인 메쉬 망 내의 다수가 안전하게 협업하고 재난 정보를 공유할 수 있겠어요! 정말 멋진 기술입니다. 🚀"
            }
        }

        addLog("SIMULATOR: Alice is generating a Group E2EE reply...")
        _typingStates.value = _typingStates.value + ("group_chat" to true)
        delay(1500)
        _typingStates.value = _typingStates.value + ("group_chat" to false)

        val msgId = UUID.randomUUID().toString()
        val incomingMsg = MessageEntity(
            id = msgId,
            chatId = "group_chat",
            senderId = simulatedPeerId,
            encryptedData = "",
            encryptedAesKey = "",
            iv = "",
            decryptedText = replyText,
            timestamp = System.currentTimeMillis(),
            status = "SENT",
            isIncoming = true
        )
        repository.insertMessage(incomingMsg)
        addLog("SIMULATOR: Alice posted a Group E2EE message.")
    }

    fun getWifiRssi(): Int {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val info = wifiManager.connectionInfo
            info?.rssi ?: -100
        } catch (e: Exception) {
            -100
        }
    }

    fun getWifiLinkSpeed(): Int {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val info = wifiManager.connectionInfo
            info?.linkSpeed ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun getLocalIpAddress(): String {
        return try {
            val interfaces = java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
            for (networkInterface in interfaces) {
                val addresses = java.util.Collections.list(networkInterface.inetAddresses)
                for (address in addresses) {
                    if (!address.isLoopbackAddress && address is java.net.Inet4Address) {
                        val ip = address.hostAddress
                        if (ip != null && !ip.startsWith("127.")) {
                            return ip
                        }
                    }
                }
            }
            "127.0.0.1"
        } catch (e: Exception) {
            "127.0.0.1"
        }
    }

    fun getWifiSsid(): String {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val info = wifiManager.connectionInfo
            val ssid = info?.ssid ?: ""
            if (ssid == "<unknown ssid>" || ssid.isEmpty()) "현 로컬 Wi-Fi" else ssid.replace("\"", "")
        } catch (e: Exception) {
            "현 로컬 Wi-Fi"
        }
    }

    fun getWifiLevel(): Int {
        val rssi = getWifiRssi()
        return when {
            rssi >= -55 -> 4      // Excellent
            rssi >= -68 -> 3      // Good
            rssi >= -82 -> 2      // Fair
            rssi >= -90 -> 1      // Poor
            else -> 0             // No signal
        }
    }

    fun getPeerSignalLevel(peerId: String): Int {
        if (peerId.startsWith("sim_") || peerId == "alice_e2ee") {
            // Simulated peer signal fluctuates slightly to feel alive!
            val sec = (System.currentTimeMillis() / 1000) % 60
            return if (sec % 12 == 0L) 3 else 4
        }
        val rtt = peerLatencies[peerId] ?: return 0
        return when {
            rtt < 35 -> 4      // Excellent (<35ms)
            rtt < 100 -> 3     // Good (35-100ms)
            rtt < 250 -> 2     // Fair (100-250ms)
            else -> 1          // Poor (>250ms)
        }
    }

    fun getPeerLatency(peerId: String): Long {
        if (peerId.startsWith("sim_") || peerId == "alice_e2ee") {
            return 3 + (System.currentTimeMillis() % 4)
        }
        return peerLatencies[peerId] ?: -1L
    }

    fun getResolvedPeerAddress(peerId: String): Pair<String, Int>? {
        return resolvedPeers[peerId]
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isRunning) {
                delay(6000) // Ping every 6 seconds to keep latency fresh
                val peersToPing = resolvedPeers.keys.toList()
                for (peerId in peersToPing) {
                    val dest = resolvedPeers[peerId] ?: continue
                    val startTime = System.currentTimeMillis()
                    val reachable = pingHost(dest.first, dest.second)
                    val endTime = System.currentTimeMillis()
                    if (reachable) {
                        val rtt = endTime - startTime
                        peerLatencies[peerId] = rtt
                        repository.updateConnectionStatus(peerId, "CONNECTED")
                    } else {
                        // Mark as disconnected if ping fails
                        peerLatencies.remove(peerId)
                        repository.updateConnectionStatus(peerId, "DISCONNECTED")
                        resolvedPeers.remove(peerId)
                        addLog("Peer '$peerId' became unreachable via ping.")
                    }
                }
            }
        }
    }

    private suspend fun pingHost(host: String, port: Int): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress(host, port), 1500) // 1.5-second timeout
                }
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun nsdPeerId(nsdServiceName: String): String = "peer_${nsdServiceName.hashCode()}"
}
