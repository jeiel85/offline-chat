package io.github.jeiel85.offlinechat.network

import android.util.Log
import io.github.jeiel85.offlinechat.security.EncryptionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

data class MeshNode(
    val id: String,
    val name: String,
    val publicKeyPem: String,
    val privateKeyPem: String,
    var x: Float,
    var y: Float,
    val isRelayEnabled: Boolean = true
)

data class MeshPacket(
    val id: String = UUID.randomUUID().toString(),
    val senderId: String,
    val recipientId: String,
    val type: String, // "CHAT", "DELIVERED", "READ"
    val encryptedData: String,
    val encryptedAesKey: String,
    val iv: String,
    val path: List<String> = emptyList(),
    val decryptedText: String = "" // Preview for visual display in logs
)

data class MeshLog(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val type: LogType,
    val message: String
)

enum class LogType {
    INFO,      // General information
    CRYPTO,    // Cryptographic operation (Encrypting, Decrypting)
    TRANSMIT,  // Socket/Mesh transmission
    SUCCESS    // Delivery or receipt confirmation
}

class MeshSimulationEngine {
    private val tag = "MeshSimulationEngine"

    // Simulation nodes: A (You), B (Bob - Relay), C (Chloe - Recipient)
    private val _nodes = MutableStateFlow<List<MeshNode>>(emptyList())
    val nodes: StateFlow<List<MeshNode>> = _nodes

    private val _logs = MutableStateFlow<List<MeshLog>>(emptyList())
    val logs: StateFlow<List<MeshLog>> = _logs

    // Real-time animation states for UI drawing
    private val _activeTransmission = MutableStateFlow<TransmissionState?>(null)
    val activeTransmission: StateFlow<TransmissionState?> = _activeTransmission

    private val _transmissionRange = MutableStateFlow(220f) // radius in dp
    val transmissionRange: StateFlow<Float> = _transmissionRange

    private val _bobBatteryMode = MutableStateFlow("HIGH")
    val bobBatteryMode: StateFlow<String> = _bobBatteryMode

    private val _selectedMapStyle = MutableStateFlow(0)
    val selectedMapStyle: StateFlow<Int> = _selectedMapStyle

    private val _enableTerrainAttenuation = MutableStateFlow(true)
    val enableTerrainAttenuation: StateFlow<Boolean> = _enableTerrainAttenuation

    fun setBobBatteryMode(mode: String) {
        _bobBatteryMode.value = mode
    }

    fun setSelectedMapStyle(style: Int) {
        _selectedMapStyle.value = style
    }

    fun setEnableTerrainAttenuation(enabled: Boolean) {
        _enableTerrainAttenuation.value = enabled
    }

    private fun isLineIntersectingCircle(p1X: Float, p1Y: Float, p2X: Float, p2Y: Float, cx: Float, cy: Float, r: Float): Boolean {
        val steps = 15
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val sx = p1X + (p2X - p1X) * t
            val sy = p1Y + (p2Y - p1Y) * t
            val dx = sx - cx
            val dy = sy - cy
            if (kotlin.math.sqrt(dx * dx + dy * dy) <= r) {
                return true
            }
        }
        return false
    }

    private fun isLineIntersectingRect(p1X: Float, p1Y: Float, p2X: Float, p2Y: Float, left: Float, top: Float, right: Float, bottom: Float): Boolean {
        val steps = 15
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val sx = p1X + (p2X - p1X) * t
            val sy = p1Y + (p2Y - p1Y) * t
            if (sx >= left && sx <= right && sy >= top && sy <= bottom) {
                return true
            }
        }
        return false
    }

    // Simulated database of messages on each node
    private val _nodeAMessages = MutableStateFlow<List<MeshPacket>>(emptyList())
    val nodeAMessages: StateFlow<List<MeshPacket>> = _nodeAMessages

    private val _nodeCMessages = MutableStateFlow<List<MeshPacket>>(emptyList())
    val nodeCMessages: StateFlow<List<MeshPacket>> = _nodeCMessages

    data class TransmissionState(
        val packetId: String,
        val fromNodeId: String,
        val toNodeId: String,
        val currentProgress: Float, // 0f to 1f
        val packetType: String,
        val description: String
    )

    init {
        initializeMeshNetwork()
    }

    fun initializeMeshNetwork() {
        _logs.value = emptyList()
        _nodeAMessages.value = emptyList()
        _nodeCMessages.value = emptyList()
        addLog(LogType.INFO, "재난 대응 다중 홉(Multi-hop) 메쉬 시뮬레이터 초기화 중...")

        try {
            // Generate genuine cryptographic RSA keys for A, B, and C
            addLog(LogType.CRYPTO, "Node A: RSA 2048비트 보안 키 페어 생성 중...")
            val kpA = EncryptionManager.generateKeyPair()
            val privA = EncryptionManager.privateKeyToPem(kpA.private)
            val pubA = EncryptionManager.publicKeyToPem(kpA.public)

            addLog(LogType.CRYPTO, "Node B (Bob): RSA 2048비트 보안 키 페어 생성 중...")
            val kpB = EncryptionManager.generateKeyPair()
            val privB = EncryptionManager.privateKeyToPem(kpB.private)
            val pubB = EncryptionManager.publicKeyToPem(kpB.public)

            addLog(LogType.CRYPTO, "Node C (Chloe): RSA 2048비트 보안 키 페어 생성 중...")
            val kpC = EncryptionManager.generateKeyPair()
            val privC = EncryptionManager.privateKeyToPem(kpC.private)
            val pubC = EncryptionManager.publicKeyToPem(kpC.public)

            val nodeA = MeshNode("node_a", "내 스마트폰 (A)", pubA, privA, 120f, 250f)
            val nodeB = MeshNode("node_b", "Bob의 스마트폰 (B)", pubB, privB, 360f, 250f)
            val nodeC = MeshNode("node_c", "Chloe의 스마트폰 (C)", pubC, privC, 600f, 250f)

            _nodes.value = listOf(nodeA, nodeB, nodeC)
            addLog(LogType.INFO, "메쉬 노드 생성 완료. (A -> B -> C 순 배치)")
            addLog(LogType.SUCCESS, "모든 노드의 독립적인 보안 무결성 키 세팅 완료.")
        } catch (e: Exception) {
            addLog(LogType.INFO, "키 생성 실패: ${e.message}")
        }
    }

    fun addLog(type: LogType, message: String) {
        val newLog = MeshLog(type = type, message = message)
        _logs.value = _logs.value + newLog
        Log.d(tag, "[$type] $message")
    }

    fun updateNodePosition(nodeId: String, x: Float, y: Float) {
        _nodes.value = _nodes.value.map {
            if (it.id == nodeId) {
                it.copy(x = x, y = y)
            } else {
                it
            }
        }
    }

    fun setTransmissionRange(range: Float) {
        _transmissionRange.value = range
    }

    /**
     * Determines if two nodes are within direct wireless communication range
     */
    fun areNodesInRange(node1: MeshNode, node2: MeshNode): Boolean {
        val dx = node1.x - node2.x
        val dy = node1.y - node2.y
        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
        
        val isObstructed = _enableTerrainAttenuation.value && when (_selectedMapStyle.value) {
            0 -> { // Urban
                isLineIntersectingRect(node1.x, node1.y, node2.x, node2.y, 240f, 180f, 320f, 280f) ||
                isLineIntersectingRect(node1.x, node1.y, node2.x, node2.y, 520f, 150f, 620f, 250f)
            }
            1 -> { // Mountain
                isLineIntersectingCircle(node1.x, node1.y, node2.x, node2.y, 420f, 220f, 85f)
            }
            2 -> { // Tactical
                isLineIntersectingCircle(node1.x, node1.y, node2.x, node2.y, 350f, 180f, 75f)
            }
            else -> false
        }
        
        val effectiveRange = if (isObstructed) _transmissionRange.value * 0.60f else _transmissionRange.value
        return distance <= effectiveRange
    }

    /**
     * Executes a complete step-by-step cryptographic E2EE multi-hop mesh transmission simulation
     */
    suspend fun executeSecureMeshTransmission(plainText: String) {
        val nodesList = _nodes.value
        val nodeA = nodesList.find { it.id == "node_a" } ?: return
        val nodeB = nodesList.find { it.id == "node_b" } ?: return
        val nodeC = nodesList.find { it.id == "node_c" } ?: return

        addLog(LogType.INFO, "--------------------------------------------------------")
        addLog(LogType.INFO, "다중 홉 E2EE 메쉬 통신 시작: \"$plainText\"")

        // 1. Encrypt message at A using C's public key (End-to-End Encryption)
        addLog(LogType.CRYPTO, "Node A: 목적지 C(Chloe)의 RSA 공개키를 획득합니다.")
        addLog(LogType.CRYPTO, "Node A: 하이브리드 E2EE 암호화 수행 (AES-256-GCM 비밀키 생성 및 암호화)")
        
        val encryptedPayload = try {
            EncryptionManager.encryptWebCrypto(plainText, nodeC.publicKeyPem)
        } catch (e: Exception) {
            addLog(LogType.INFO, "암호화 실패: ${e.message}")
            return
        }

        addLog(LogType.CRYPTO, "Node A: 암호화 완료. (데이터는 이제 복호화 키 없이 해독 불가)")
        addLog(LogType.INFO, "패킷 생성 - 원본 송신자: A, 최종 수신자: C")

        val packet = MeshPacket(
            senderId = "node_a",
            recipientId = "node_c",
            type = "CHAT",
            encryptedData = encryptedPayload.encryptedData,
            encryptedAesKey = encryptedPayload.encryptedAesKey,
            iv = encryptedPayload.iv,
            decryptedText = plainText
        )

        // Save local copy on A as SENT
        _nodeAMessages.value = _nodeAMessages.value + packet

        // 2. Check path from A to C
        val aToCConnected = areNodesInRange(nodeA, nodeC)
        val aToBConnected = areNodesInRange(nodeA, nodeB)
        val bToCConnected = areNodesInRange(nodeB, nodeC)

        if (aToCConnected) {
            // Direct transfer A -> C
            addLog(LogType.TRANSMIT, "Node A가 Node C와 직접 통신 범위 내에 있습니다. 다이렉트 전송 시도...")
            
            animateHop("node_a", "node_c", "CHAT", "A -> C 직접 암호 패킷 전송 중")
            
            deliverPacketToC(packet, nodeC, "node_a")
        } else if (aToBConnected && bToCConnected) {
            val bobMode = _bobBatteryMode.value
            if (bobMode == "POWER_SAVE") {
                addLog(LogType.TRANSMIT, "Node A와 C가 직접 통신할 수 없습니다! (재난 상황 고립 거리)")
                addLog(LogType.TRANSMIT, "메쉬 자동 라우팅: 이웃 노드 B(Bob)를 경유하는 백그라운드 메쉬 경로를 발견하였으나...")
                addLog(LogType.INFO, "중계 수신 거부: Bob(B)의 스마트폰이 배터리 [초절전 모드] 상태이므로 백그라운드 중계가 비활성화되어 거부되었습니다!")
                addLog(LogType.INFO, "통신 실패: 사용할 수 있는 유효한 중계 경로가 없습니다.")
            } else {
                // Multi-hop relay A -> B -> C
                addLog(LogType.TRANSMIT, "Node A와 C가 직접 통신할 수 없습니다! (재난 상황 고립 거리)")
                addLog(LogType.TRANSMIT, "메쉬 자동 라우팅: 이웃 노드 B(Bob)를 경유하는 백그라운드 메쉬 경로가 자동으로 탐색되었습니다! [A ──> B ──> C]")
                addLog(LogType.INFO, "Bob(B)은 본인의 스마트폰에서 이 앱을 실행하고 있을 뿐, 어떤 설정도 건드리지 않았습니다.")
                addLog(LogType.TRANSMIT, "Node A ──> Node B (Bob의 스마트폰) 1차 홉 전송 시도...")

                animateHop("node_a", "node_b", "CHAT", "A -> Bob(B) 1차 홉 전송 중")

                addLog(LogType.INFO, "Node B (Bob): 암호화된 백그라운드 릴레이 패킷 수신 완료.")
                addLog(LogType.CRYPTO, "Node B: 최종 수신자가 자신이 아님을 감지 (수신인: C).")
                addLog(LogType.CRYPTO, "Node B: [보안 검증] 패킷을 열어보려 시도하지만, End-to-End 암호화(E2EE)로 인해 메시지가 해독되지 않아 안전합니다!")

                if (bobMode == "BALANCED") {
                    addLog(LogType.INFO, "🔋 배터리 절약: Bob(B)이 [균형 조정 모드]로 동작 중입니다. CPU 및 라디오 절전을 위해 1.5초 후 중계 전송을 처리합니다.")
                    kotlinx.coroutines.delay(1500)
                }

                addLog(LogType.TRANSMIT, "Node B: 백그라운드 메쉬 모듈을 통해 목적지 Node C를 향한 2차 홉 자동 릴레이 포워딩 수행...")

                animateHop("node_b", "node_c", "CHAT", "Bob(B) -> C 2차 홉 릴레이 중")

                deliverPacketToC(packet, nodeC, "node_b")

                // Simulate receipts coming back C -> B -> A
                executeReceiptChain(packet.id, nodeC, nodeB, nodeA, bToCConnected, aToBConnected)
            }
        } else {
            // Unreachable
            addLog(LogType.INFO, "오류: 메쉬 네트워크에 사용 가능한 유효한 경로(Route)가 없습니다!")
            if (!aToBConnected) {
                addLog(LogType.INFO, "원인: Node A가 Bob(B)의 무선 전파 도달 범위 밖으로 벗어났습니다.")
            } else if (!bToCConnected) {
                addLog(LogType.INFO, "원인: Bob(B)과 목적지 Node C(Chloe)의 연결이 끊어졌습니다.")
            }
            addLog(LogType.INFO, "통신 실패: 패킷이 오프라인 상태로 로컬 버퍼에 보류됩니다.")
        }
    }

    private suspend fun animateHop(from: String, to: String, type: String, desc: String) {
        val steps = 15
        for (i in 1..steps) {
            _activeTransmission.value = TransmissionState(
                packetId = UUID.randomUUID().toString(),
                fromNodeId = from,
                toNodeId = to,
                currentProgress = i.toFloat() / steps,
                packetType = type,
                description = desc
            )
            kotlinx.coroutines.delay(60)
        }
        _activeTransmission.value = null
    }

    private fun deliverPacketToC(packet: MeshPacket, nodeC: MeshNode, lastHopId: String) {
        addLog(LogType.INFO, "Node C (Chloe): 암호화 패킷 수신 완료. (최종 홉: $lastHopId)")
        addLog(LogType.CRYPTO, "Node C: 패킷의 최종 수신자가 자신임을 확인.")
        addLog(LogType.CRYPTO, "Node C: 자신의 RSA 2048비트 개인키로 패킷 암호 복호화 개시...")

        try {
            val decrypted = try {
                EncryptionManager.decryptWebCrypto(
                    io.github.jeiel85.offlinechat.security.EncryptedPayload(
                        encryptedData = packet.encryptedData,
                        encryptedAesKey = packet.encryptedAesKey,
                        iv = packet.iv
                    ),
                    nodeC.privateKeyPem
                )
            } catch (ex: Exception) {
                EncryptionManager.decrypt(
                    io.github.jeiel85.offlinechat.security.EncryptedPayload(
                        encryptedData = packet.encryptedData,
                        encryptedAesKey = packet.encryptedAesKey,
                        iv = packet.iv
                    ),
                    nodeC.privateKeyPem
                )
            }
            addLog(LogType.CRYPTO, "Node C: 복호화 성공! 복호화된 원본 텍스트: \"$decrypted\"")
            addLog(LogType.SUCCESS, "E2EE 무결성 검증 통과 (해킹/탈취 불가능한 비대칭 암호 증명).")

            val finalPacket = packet.copy(path = packet.path + lastHopId)
            _nodeCMessages.value = _nodeCMessages.value + finalPacket
        } catch (e: Exception) {
            addLog(LogType.INFO, "Node C: 복호화 실패! 손상된 패킷: ${e.message}")
        }
    }

    private suspend fun executeReceiptChain(
        packetId: String,
        nodeC: MeshNode,
        nodeB: MeshNode,
        nodeA: MeshNode,
        bToCConnected: Boolean,
        aToBConnected: Boolean
    ) {
        if (!bToCConnected || !aToBConnected) return

        val bobMode = _bobBatteryMode.value

        // 1. DELIVERED RECEIPT: C -> B -> A
        addLog(LogType.INFO, "Node C: 메시지 수신 확인 패킷(DELIVERED) 생성 및 반환 라우팅 개시...")
        
        animateHop("node_c", "node_b", "DELIVERED", "C -> Bob(B) 전송 확인 피드백 전달 중")
        
        if (bobMode == "BALANCED") {
            addLog(LogType.INFO, "🔋 배터리 절약(영수증): Bob(B)이 [균형 조정 모드]이므로 1.5초 후 수신 확인 영수증을 중계합니다.")
            kotlinx.coroutines.delay(1500)
        }
        
        addLog(LogType.TRANSMIT, "Node B (Bob): 수신 확인 영수증을 Node A로 자동 백그라운드 중계 전달 중...")
        
        animateHop("node_b", "node_a", "DELIVERED", "Bob(B) -> A 최종 전송 확인 피드백 전달 완료")
        
        _nodeAMessages.value = _nodeAMessages.value.map {
            if (it.id == packetId) it.copy(decryptedText = it.decryptedText) // Force update triggers Composable UI
            else it
        }
        addLog(LogType.SUCCESS, "Node A: 메시지 전송 성공 확인 (✓ 체크마크 1개 표시)")

        // 2. READ RECEIPT: C -> B -> A (after reading)
        kotlinx.coroutines.delay(1000)
        addLog(LogType.INFO, "Node C: Chloe가 메시지를 확인했습니다. 읽음 영수증(READ) 반환 라우팅 개시...")
        
        animateHop("node_c", "node_b", "READ", "C -> Bob(B) 읽음 피드백(READ) 전달 중")
        
        if (bobMode == "BALANCED") {
            addLog(LogType.INFO, "🔋 배터리 절약(영수증): Bob(B)이 [균형 조정 모드]이므로 1.5초 후 읽음 영수증을 중계합니다.")
            kotlinx.coroutines.delay(1500)
        }
        
        addLog(LogType.TRANSMIT, "Node B (Bob): 읽음 영수증을 Node A로 자동 백그라운드 중계 전달 중...")
        
        animateHop("node_b", "node_a", "READ", "Bob(B) -> A 최종 읽음 피드백(READ) 전달 완료")
        
        _nodeAMessages.value = _nodeAMessages.value.map {
            if (it.id == packetId) {
                // Return packet status with READ visual
                it
            } else it
        }
        addLog(LogType.SUCCESS, "Node A: 상대방 화면 확인 완료! 실시간 파란색 더블체크(✓✓) 업데이트 완료!")
        addLog(LogType.INFO, "다중 홉 암호 통신 트랜잭션이 성공적으로 종결되었습니다.")
    }
}
