package io.github.jeiel85.offlinechat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import io.github.jeiel85.offlinechat.data.db.MessageEntity
import io.github.jeiel85.offlinechat.data.db.PeerEntity

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val conversations by viewModel.conversations.collectAsState()
    val selectedPeerId by viewModel.selectedPeerId.collectAsState()
    val activeMessages by viewModel.activeChatMessages.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val myUsername by viewModel.username.collectAsState()
    val isSimulationEnabled by viewModel.isSimulationEnabled.collectAsState()
    val currentRelayMode by viewModel.relayBatteryMode.collectAsState()
    val currentBobMode by viewModel.bobBatteryMode.collectAsState()
    val selfDestructDuration by viewModel.selfDestructDuration.collectAsState()
    val typingStates by viewModel.typingStates.collectAsState()
    val peersList by viewModel.peers.collectAsState()
    val isPeerTyping = selectedPeerId?.let { typingStates[it] == true } ?: false

    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    var isSearching by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        list.toTypedArray()
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            viewModel.addNetworkLog("All Wi-Fi P2P and location permissions granted.")
        } else {
            viewModel.addNetworkLog("Warning: Wi-Fi P2P or location permissions denied. Local discovery may be restricted.")
        }
    }

    LaunchedEffect(Unit) {
        permissionsLauncher.launch(requiredPermissions)
    }

    var showKeyDialog by remember { mutableStateOf<String?>(null) } // PEM text
    var showLogsDrawer by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) } // 0 = Standard Chat, 1 = Mesh Sandbox

    var wifiRssi by remember { mutableStateOf(-100) }
    var wifiLevel by remember { mutableStateOf(0) }
    var wifiSpeed by remember { mutableStateOf(0) }
    var localIp by remember { mutableStateOf("127.0.0.1") }
    var wifiSsid by remember { mutableStateOf("현 로컬 Wi-Fi") }

    LaunchedEffect(Unit) {
        while (true) {
            wifiRssi = viewModel.getWifiRssi()
            wifiLevel = viewModel.getWifiLevel()
            wifiSpeed = viewModel.getWifiLinkSpeed()
            localIp = viewModel.getLocalIpAddress()
            wifiSsid = viewModel.getWifiSsid()
            kotlinx.coroutines.delay(3000)
        }
    }

    val activeConversation = conversations.find { it.peer.id == selectedPeerId }
    val activePeer = activeConversation?.peer

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. E2EE Header Banner
        E2EEBanner(
            myId = viewModel.myId,
            myUsername = myUsername,
            myPublicKey = viewModel.myPublicKeyPem,
            onUsernameChange = { viewModel.setUsername(it) },
            onShowMyKey = { showKeyDialog = viewModel.myPublicKeyPem },
            onOpenSettings = { showSettingsDialog = true }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Tab Selection Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { activeTab = 0 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (activeTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("💬 1:1 P2P 암호 채팅 (Wi-Fi/Sim)", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { activeTab = 1 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeTab == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (activeTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("📡 오직 스마트폰뿐인 재난 다중 홉 메쉬", fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 2. Main Dashboard & Active View
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isLandscape = maxWidth > 650.dp

            if (activeTab == 0) {
                if (isLandscape) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left Panel: Connection Center & Contacts (Always shown or takes up 350.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(360.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                .padding(12.dp)
                        ) {
                            ConnectionCenter(
                                isDiscovering = isDiscovering,
                                isSimulationEnabled = isSimulationEnabled,
                                wifiLevel = wifiLevel,
                                wifiRssi = wifiRssi,
                                wifiSpeed = wifiSpeed,
                                localIp = localIp,
                                wifiSsid = wifiSsid,
                                conversations = conversations,
                                viewModel = viewModel,
                                onToggleSimulation = { viewModel.toggleSimulation(it) },
                                onStartScan = {
                                    permissionsLauncher.launch(requiredPermissions)
                                    viewModel.startDiscovery()
                                },
                                onStopScan = { viewModel.stopDiscovery() }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Local Search Card
                            LocalSearchCard(
                                searchQuery = searchQuery,
                                isSearching = isSearching,
                                onSearchQueryChange = {
                                    isSearching = it.isNotEmpty()
                                    viewModel.setSearchQuery(it)
                                },
                                onClearSearch = {
                                    isSearching = false
                                    viewModel.setSearchQuery("")
                                }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            if (isSearching) {
                                if (searchResults.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "🔍",
                                                style = MaterialTheme.typography.headlineMedium
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "검색 결과가 없습니다.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        item {
                                            Text(
                                                text = "검색 결과 (${searchResults.size}개)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                        items(searchResults) { msg ->
                                            SearchResultItem(
                                                message = msg,
                                                peersList = peersList,
                                                myId = viewModel.myId,
                                                onClick = {
                                                    viewModel.selectChat(msg.chatId)
                                                    isSearching = false
                                                    viewModel.setSearchQuery("")
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "발견된 오프라인 기기 목록 (${conversations.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                if (conversations.isEmpty()) {
                                    EmptyPeersPlaceholder()
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        items(conversations) { conv ->
                                            PeerCard(
                                                conversation = conv,
                                                isSelected = conv.peer.id == selectedPeerId,
                                                viewModel = viewModel,
                                                onClick = { viewModel.selectChat(conv.peer.id) },
                                                onDelete = { viewModel.deletePeer(conv.peer) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Right Panel: Active Chat Stream
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (activePeer == null) {
                                EmptyChatPlaceholder()
                            } else {
                                ChatPane(
                                    peer = activePeer,
                                    messages = activeMessages,
                                    isPeerTyping = isPeerTyping,
                                    onUserTyping = { viewModel.onUserTyping(it) },
                                    onSendMessage = { viewModel.sendMessage(it) },
                                    onShowKey = { showKeyDialog = activePeer.publicKeyPem },
                                    onMarkAsRead = { viewModel.selectChat(activePeer.id) },
                                    onSendReaction = { msgId, reaction -> viewModel.sendReaction(msgId, reaction) },
                                    peersList = peersList
                                )
                            }
                        }
                    }
                } else {
                    // Mobile Portrait Mode
                    if (activePeer == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(12.dp)
                        ) {
                            ConnectionCenter(
                                isDiscovering = isDiscovering,
                                isSimulationEnabled = isSimulationEnabled,
                                wifiLevel = wifiLevel,
                                wifiRssi = wifiRssi,
                                wifiSpeed = wifiSpeed,
                                localIp = localIp,
                                wifiSsid = wifiSsid,
                                conversations = conversations,
                                viewModel = viewModel,
                                onToggleSimulation = { viewModel.toggleSimulation(it) },
                                onStartScan = {
                                    permissionsLauncher.launch(requiredPermissions)
                                    viewModel.startDiscovery()
                                },
                                onStopScan = { viewModel.stopDiscovery() }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Local Search Card
                            LocalSearchCard(
                                searchQuery = searchQuery,
                                isSearching = isSearching,
                                onSearchQueryChange = {
                                    isSearching = it.isNotEmpty()
                                    viewModel.setSearchQuery(it)
                                },
                                onClearSearch = {
                                    isSearching = false
                                    viewModel.setSearchQuery("")
                                }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            if (isSearching) {
                                if (searchResults.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "🔍",
                                                style = MaterialTheme.typography.headlineMedium
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "검색 결과가 없습니다.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        item {
                                            Text(
                                                text = "검색 결과 (${searchResults.size}개)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                        items(searchResults) { msg ->
                                            SearchResultItem(
                                                message = msg,
                                                peersList = peersList,
                                                myId = viewModel.myId,
                                                onClick = {
                                                    viewModel.selectChat(msg.chatId)
                                                    isSearching = false
                                                    viewModel.setSearchQuery("")
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "발견된 오프라인 기기 목록 (${conversations.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                if (conversations.isEmpty()) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        EmptyPeersPlaceholder()
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        items(conversations) { conv ->
                                            PeerCard(
                                                conversation = conv,
                                                isSelected = false,
                                                viewModel = viewModel,
                                                onClick = { viewModel.selectChat(conv.peer.id) },
                                                onDelete = { viewModel.deletePeer(conv.peer) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        ChatPane(
                            peer = activePeer,
                            messages = activeMessages,
                            isPeerTyping = isPeerTyping,
                            onUserTyping = { viewModel.onUserTyping(it) },
                            onSendMessage = { viewModel.sendMessage(it) },
                            onShowKey = { showKeyDialog = activePeer.publicKeyPem },
                            onMarkAsRead = { viewModel.selectChat(activePeer.id) },
                            onBack = { viewModel.selectChat(null) },
                            onSendReaction = { msgId, reaction -> viewModel.sendReaction(msgId, reaction) },
                            peersList = peersList
                        )
                    }
                }
            } else {
                DisasterMeshSandbox(viewModel = viewModel, modifier = Modifier.fillMaxSize())
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 3. Bottom Logs Console Drawer
        LogsDrawer(
            logs = logs,
            isExpanded = showLogsDrawer,
            onToggle = { showLogsDrawer = !showLogsDrawer }
        )
    }

    // Key Viewer Dialog
    showKeyDialog?.let { pem ->
        KeyViewerDialog(
            pem = pem,
            onDismiss = { showKeyDialog = null }
        )
    }

    // Battery & Relay Settings Dialog
    if (showSettingsDialog) {
        BatterySettingsDialog(
            currentRelayMode = currentRelayMode,
            onRelayModeChange = { viewModel.setRelayBatteryMode(it) },
            currentBobMode = currentBobMode,
            onBobModeChange = { viewModel.setBobBatteryMode(it) },
            selfDestructDuration = selfDestructDuration,
            onSelfDestructDurationChange = { viewModel.setSelfDestructDuration(it) },
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
fun E2EEBanner(
    myId: String,
    myUsername: String,
    myPublicKey: String,
    onUsernameChange: (String) -> Unit,
    onShowMyKey: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isLandscape = maxWidth > 650.dp
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Security Active",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline Secure Chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "E2EE 종단간 암호화 프로토콜 활성화됨 • ID: $myId",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }

                    // User Username Editor
                    var textVal by remember(myUsername) { mutableStateOf(myUsername) }
                    var isEditing by remember { mutableStateOf(false) }

                    if (isEditing) {
                        OutlinedTextField(
                            value = textVal,
                            onValueChange = { textVal = it },
                            modifier = Modifier.width(140.dp),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                onUsernameChange(textVal)
                                isEditing = false
                            })
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(onClick = {
                            onUsernameChange(textVal)
                            isEditing = false
                        }) {
                            Icon(Icons.Default.Check, "Save", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        Text(
                            text = myUsername,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { isEditing = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onShowMyKey,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("내 RSA 키", fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "설정",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            } else {
                // Mobile Portrait layout - optimized to prevent wrapping
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Security Active",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Secure Chat",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "E2EE 종단간 암호화 활성화 • ID: $myId",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        OutlinedButton(
                            onClick = onShowMyKey,
                            modifier = Modifier.height(32.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("내 RSA 키", fontSize = 10.sp)
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "설정",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "내 별명: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        var textVal by remember(myUsername) { mutableStateOf(myUsername) }
                        var isEditing by remember { mutableStateOf(false) }

                        if (isEditing) {
                            OutlinedTextField(
                                value = textVal,
                                onValueChange = { textVal = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    onUsernameChange(textVal)
                                    isEditing = false
                                })
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    onUsernameChange(textVal)
                                    isEditing = false
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Check, "Save", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Text(
                                text = myUsername,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { isEditing = true }
                                    .padding(vertical = 2.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit username",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { isEditing = true }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionCenter(
    isDiscovering: Boolean,
    isSimulationEnabled: Boolean,
    wifiLevel: Int,
    wifiRssi: Int,
    wifiSpeed: Int,
    localIp: String,
    wifiSsid: String,
    conversations: List<PeerConversation>,
    viewModel: ChatViewModel,
    onToggleSimulation: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit
) {
    var showAnalyzer by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Simulation Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "로컬 샌드박스 시뮬레이션",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "단일 기기에서 E2EE와 읽음 확인을 테스트합니다.",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isSimulationEnabled,
                    onCheckedChange = onToggleSimulation,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(10.dp))

            // Real Network Scanning Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDiscovering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "주변 P2P 기기 탐색 중...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onStopScan,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)
                    ) {
                        Text("정지", fontSize = 11.sp)
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Scan icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "오프라인 Wi-Fi 통신망",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = onStartScan,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("검색 시작", fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(10.dp))

            // Real Wi-Fi Network Connection Strength Status Indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val wifiColor = when {
                    wifiLevel >= 3 -> Color(0xFF2E7D32)
                    wifiLevel == 2 -> Color(0xFFFDD835)
                    wifiLevel == 1 -> Color(0xFFE53935)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(wifiColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Wi-Fi Indicator",
                        tint = wifiColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Wi-Fi 신호 상태:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (wifiLevel) {
                                4 -> "매우 좋음"
                                3 -> "좋음"
                                2 -> "보통"
                                1 -> "약함"
                                else -> "미연결 / 비활성"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = wifiColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                    if (wifiLevel > 0) {
                        Text(
                            text = "SSID: $wifiSsid | IP: $localIp",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "RSSI: ${wifiRssi} dBm" + if (wifiSpeed > 0) " | 속도: ${wifiSpeed} Mbps" else "",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Wi-Fi 수신 감도 측정 대기 중...",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                SignalBars(level = wifiLevel)
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            Spacer(modifier = Modifier.height(8.dp))

            // Expandable Network Analyzer Toggle
            TextButton(
                onClick = { showAnalyzer = !showAnalyzer },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (showAnalyzer) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Toggle Analyzer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (showAnalyzer) "네트워크 분석기 접기" else "네트워크 세부 분석 (Network Analyzer)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Expanded Analyzer Content
            if (showAnalyzer) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Diagnostic fields
                    Text(
                        text = "📊 실시간 네트워크 진단",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("로컬 IP 주소", style = MaterialTheme.typography.bodySmall, fontSize = 9.sp, color = Color.Gray)
                            Text(localIp, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("현재 Wi-Fi SSID", style = MaterialTheme.typography.bodySmall, fontSize = 9.sp, color = Color.Gray)
                            Text(wifiSsid, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("NSD 프로토콜", style = MaterialTheme.typography.bodySmall, fontSize = 9.sp, color = Color.Gray)
                            Text("_chatp2p._tcp", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("기기 고유 식별자", style = MaterialTheme.typography.bodySmall, fontSize = 9.sp, color = Color.Gray)
                            Text(viewModel.myId, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(4.dp))

                    // 2. Peers list inside analyzer
                    Text(
                        text = "📡 발견된 P2P 노드 디렉토리 (${conversations.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (conversations.isEmpty()) {
                        Text(
                            text = "현재 연결된 피어가 없습니다. 대화 상대를 탐색해 주세요.",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            conversations.forEach { conv ->
                                val peer = conv.peer
                                val address = viewModel.getResolvedPeerAddress(peer.id)
                                val latency = viewModel.getPeerLatency(peer.id)
                                val isConnected = peer.connectionStatus == "CONNECTED"
                                val isSim = peer.id.startsWith("sim_") || peer.id == "alice_e2ee"

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                                        .clickable { viewModel.selectChat(peer.id) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(if (isConnected) Color(0xFF2E7D32) else Color.Gray)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = peer.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (peer.publicKeyPem.isNotEmpty()) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Secure",
                                                    tint = Color(0xFF2E7D32),
                                                    modifier = Modifier.size(10.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (isSim) "샌드박스 가상 소켓"
                                                  else if (address != null) "${address.first}:${address.second}"
                                                  else "주소 해석 중 (Resolving...)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isConnected) {
                                            SignalBars(level = conv.connectionStrength, modifier = Modifier.padding(end = 6.dp))
                                            Text(
                                                text = if (latency >= 0) "${latency}ms" else "대기",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (latency in 0..45) Color(0xFF2E7D32) else if (latency > 45) Color(0xFFFDD835) else Color.Gray,
                                                modifier = Modifier
                                                    .background(
                                                        color = (if (latency in 0..45) Color(0xFF2E7D32) else if (latency > 45) Color(0xFFFDD835) else Color.Gray).copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(4.dp)
                                                    )
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "오프라인",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 9.sp,
                                                color = Color.Gray
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignalBars(level: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            val barColor = if (i <= level) {
                when (level) {
                    1 -> Color(0xFFE53935)
                    2 -> Color(0xFFFDD835)
                    3 -> Color(0xFF43A047)
                    else -> Color(0xFF2E7D32)
                }
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((i * 4).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(barColor)
            )
        }
    }
}

fun formatLastSeen(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    if (diff <= 0L) return "방금 전"
    val diffSecs = diff / 1000L
    if (diffSecs < 60) return "방금 전"
    val diffMins = diffSecs / 60
    if (diffMins < 60) return "${diffMins}분 전"
    val diffHours = diffMins / 60
    if (diffHours < 24) return "${diffHours}시간 전"
    val diffDays = diffHours / 24
    if (diffDays < 7) return "${diffDays}일 전"
    val sdf = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.getDefault())
    return sdf.format(java.util.Date(timestamp))
}

fun formatMessageTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val oneDay = 24 * 60 * 60 * 1000L
    return when {
        diff < 0 -> ""
        diff < oneDay -> {
            val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            sdf.format(java.util.Date(timestamp))
        }
        diff < 2 * oneDay -> "어제"
        else -> {
            val sdf = java.text.SimpleDateFormat("MM/dd", java.util.Locale.getDefault())
            sdf.format(java.util.Date(timestamp))
        }
    }
}

@Composable
fun PeerCard(
    conversation: PeerConversation,
    isSelected: Boolean,
    viewModel: ChatViewModel,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val peer = conversation.peer
    val isConnected = peer.connectionStatus == "CONNECTED"
    val cardElevation = if (isSelected) {
        CardDefaults.cardElevation(defaultElevation = 6.dp)
    } else {
        CardDefaults.cardElevation(defaultElevation = 1.dp)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = cardElevation,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: User Avatar with Online Dot indicator
            Box(
                modifier = Modifier.size(44.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (peer.id == "group_chat") MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)
                            else if (isConnected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (peer.id == "group_chat") {
                        Text(
                            text = "모임",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                // Online Dot overlay
                if (isConnected) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(5.5.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(5.5.dp))
                            .background(Color(0xFF2E7D32))
                            .align(Alignment.BottomEnd)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Middle: Details Column
            Column(modifier = Modifier.weight(1f)) {
                // Top Row: Name, Lock, Timestamp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = peer.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (peer.publicKeyPem.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "E2EE Key Exchanged",
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    if (conversation.lastMessage != null) {
                        Text(
                            text = formatMessageTime(conversation.lastMessage.timestamp),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Middle Row: Message Preview Text
                val previewText = when {
                    conversation.lastMessage != null -> conversation.lastMessage.decryptedText
                    peer.publicKeyPem.isNotEmpty() -> "비밀 대화 시작 준비 완료."
                    else -> "대화 기록 없음."
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (conversation.lastMessage != null && !conversation.lastMessage.isIncoming) {
                        val checkColor = when (conversation.lastMessage.status) {
                            "READ" -> MaterialTheme.colorScheme.primary
                            "DELIVERED" -> Color.Gray
                            else -> Color.LightGray
                        }
                        if (conversation.lastMessage.status == "READ") {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(end = 10.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Read",
                                    tint = checkColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Read",
                                    tint = checkColor,
                                    modifier = Modifier.size(13.dp).offset(x = 5.dp)
                                )
                            }
                        } else if (conversation.lastMessage.status == "DELIVERED") {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Delivered",
                                tint = checkColor,
                                modifier = Modifier.size(13.dp).padding(end = 4.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Sent",
                                tint = checkColor,
                                modifier = Modifier.size(13.dp).padding(end = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (conversation.unreadCount > 0) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom Row: Connection label + Signal Bars + Latency ping
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isConnected) "연결됨" else "오프라인 (${formatLastSeen(peer.lastSeen)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isConnected) Color(0xFF2E7D32) else Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isConnected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SignalBars(level = conversation.connectionStrength)
                        Spacer(modifier = Modifier.width(6.dp))
                        val latency = viewModel.getPeerLatency(peer.id)
                        if (latency >= 0) {
                            Text(
                                text = "${latency} ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Right Column: Unread badge + delete button
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(start = 6.dp)
            ) {
                if (conversation.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .size(20.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.error),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = conversation.unreadCount.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
                if (peer.id != "group_chat") {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete contact",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TypingBubble(peerName: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = peerName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "typing")
                    val dotAlpha1 by infiniteTransition.animateFloat(
                        initialValue = 0.2f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = keyframes {
                                durationMillis = 1000
                                0.2f at 0
                                1.0f at 200
                                0.2f at 600
                            },
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "dot1"
                    )
                    val dotAlpha2 by infiniteTransition.animateFloat(
                        initialValue = 0.2f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = keyframes {
                                durationMillis = 1000
                                0.2f at 150
                                1.0f at 350
                                0.2f at 750
                            },
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "dot2"
                    )
                    val dotAlpha3 by infiniteTransition.animateFloat(
                        initialValue = 0.2f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = keyframes {
                                durationMillis = 1000
                                0.2f at 300
                                1.0f at 500
                                0.2f at 900
                            },
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "dot3"
                    )

                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = dotAlpha1))
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = dotAlpha2))
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = dotAlpha3))
                    )
                }
            }
        }
    }
}

@Composable
fun ChatPane(
    peer: PeerEntity,
    messages: List<MessageEntity>,
    isPeerTyping: Boolean,
    onUserTyping: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onShowKey: () -> Unit,
    onMarkAsRead: () -> Unit,
    onBack: (() -> Unit)? = null,
    onSendReaction: (String, String?) -> Unit,
    peersList: List<PeerEntity> = emptyList()
) {
    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Scroll to the bottom whenever a new message is received or peer starts typing
    LaunchedEffect(messages.size, isPeerTyping) {
        if (messages.isNotEmpty() || isPeerTyping) {
            val lastIndex = if (isPeerTyping) messages.size else messages.size - 1
            if (lastIndex >= 0) {
                listState.animateScrollToItem(lastIndex)
            }
        }
        // Also mark messages as read
        onMarkAsRead()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Chat Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = peer.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val isOnline = peer.connectionStatus == "CONNECTED"
                        val statusText = if (isPeerTyping) "입력 중..." else if (isOnline) "온라인" else "오프라인 (${formatLastSeen(peer.lastSeen)})"
                        val statusColor = if (isPeerTyping) MaterialTheme.colorScheme.primary else if (isOnline) Color(0xFF2E7D32) else Color.Gray
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            color = statusColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "E2EE Secured",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (peer.publicKeyPem.isNotEmpty()) "RSA-2048 / AES-GCM 보안 채널 연결됨" else "E2EE 교환 보류 중...",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (peer.publicKeyPem.isNotEmpty()) Color(0xFF2E7D32) else Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }

                if (peer.publicKeyPem.isNotEmpty()) {
                    OutlinedButton(onClick = onShowKey) {
                        Text("상대방 RSA 키", fontSize = 11.sp)
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Messages Stream
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            items(messages) { message ->
                val senderName = if (message.isIncoming) {
                    peersList.find { it.id == message.senderId }?.displayName ?: message.senderId
                } else {
                    "나"
                }
                MessageBubble(
                    message = message,
                    senderName = senderName,
                    onReactionSelected = { reaction -> onSendReaction(message.id, reaction) }
                )
            }
            if (isPeerTyping) {
                item {
                    TypingBubble(peerName = peer.displayName)
                }
            }
        }

        // Bottom Message Input
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = {
                        textInput = it
                        onUserTyping(it)
                    },
                    placeholder = { Text("보안 메시지 전송...", fontSize = 14.sp) },
                    modifier = Modifier.weight(1f),
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (textInput.isNotBlank()) {
                                onSendMessage(textInput)
                                textInput = ""
                                onUserTyping("")
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            onSendMessage(textInput)
                            textInput = ""
                            onUserTyping("")
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (textInput.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (textInput.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: MessageEntity,
    senderName: String? = null,
    onReactionSelected: (String?) -> Unit
) {
    val isIncoming = message.isIncoming
    var showRawDetails by remember { mutableStateOf(false) }
    var showReactionMenu by remember { mutableStateOf(false) }

    val alignment = if (isIncoming) Alignment.Start else Alignment.End
    val bubbleColor = if (isIncoming) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    val textColor = if (isIncoming) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    val bubbleShape = if (isIncoming) {
        RoundedCornerShape(topStart = 0.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 0.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    }

    Column(
        horizontalAlignment = alignment,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (isIncoming) Arrangement.Start else Arrangement.End,
            modifier = Modifier.fillMaxWidth(0.85f).align(alignment)
        ) {
            if (!isIncoming) {
                // Outgoing Read Receipt Indicators
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    val statusText = when (message.status) {
                        "READ" -> "읽음"
                        "DELIVERED" -> "전송됨"
                        "SENT" -> "전송중"
                        else -> "실패"
                    }
                    val statusColor = when (message.status) {
                        "READ" -> MaterialTheme.colorScheme.primary
                        "DELIVERED" -> Color.Gray
                        else -> MaterialTheme.colorScheme.error
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (message.status == "READ") {
                            Box(contentAlignment = Alignment.CenterStart) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Read",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Read",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp).offset(x = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(5.dp))
                        } else if (message.status == "DELIVERED") {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Delivered",
                                tint = Color.Gray,
                                modifier = Modifier.size(12.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Sent",
                                tint = Color.LightGray,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Text(
                        text = statusText,
                        fontSize = 8.sp,
                        color = statusColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // The Message Bubble card itself wrapped in a Box to support reactions
            Box(
                modifier = Modifier.widthIn(max = 280.dp),
                contentAlignment = if (isIncoming) Alignment.BottomEnd else Alignment.BottomStart
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = bubbleColor),
                    shape = bubbleShape,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .combinedClickable(
                            onClick = { showRawDetails = !showRawDetails },
                            onLongClick = { showReactionMenu = true }
                        )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        if (message.chatId == "group_chat" && isIncoming && senderName != null) {
                            Text(
                                text = senderName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            text = message.decryptedText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                    }
                }

                // Reaction Pill (overlapping bottom right or left of bubble)
                if (message.reaction != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .offset(y = 10.dp, x = if (isIncoming) (-10).dp else 10.dp)
                            .clickable {
                                onReactionSelected(null)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = message.reaction, fontSize = 12.sp)
                        }
                    }
                }

                // Reaction Picker Dropdown Menu
                DropdownMenu(
                    expanded = showReactionMenu,
                    onDismissRequest = { showReactionMenu = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val reactions = listOf("👍", "❤️", "😆", "😮", "😢", "🔥")
                        reactions.forEach { reactionChar ->
                            IconButton(
                                onClick = {
                                    onReactionSelected(reactionChar)
                                    showReactionMenu = false
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Text(text = reactionChar, fontSize = 20.sp)
                            }
                        }
                        if (message.reaction != null) {
                            IconButton(
                                onClick = {
                                    onReactionSelected(null)
                                    showReactionMenu = false
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Remove reaction",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isIncoming) {
                Spacer(modifier = Modifier.width(6.dp))
                // Incoming indicator (padlock)
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Decrypted",
                    tint = Color(0xFF2E7D32).copy(alpha = 0.5f),
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        if (message.reaction != null) {
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            Spacer(modifier = Modifier.height(2.dp))
        }

        // Cryptographic Debug Option
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .clickable { showRawDetails = !showRawDetails }
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Crypto payload details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(10.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = if (showRawDetails) "암호 패킷 숨기기" else "암호화 패킷 보기 (E2EE 검증)",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }

        AnimatedVisibility(
            visible = showRawDetails,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "🔐 E2EE 하이브리드 암호 패킷 정보",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "1. AES-256 GCM IV (Base64):\n${message.iv}",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "2. RSA-Encrypted AES Key:\n${message.encryptedAesKey}",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "3. AES-Encrypted Text:\n${message.encryptedData}",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LogsDrawer(
    logs: List<String>,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        color = Color(0xFF1E1E1E), // Dark developer console background
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Green)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "오프라인 시스템 로그 모니터",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = Color.LightGray
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Color(0xFF121212))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    if (logs.isEmpty()) {
                        item {
                            Text("대기 중... 네트워크 이벤트가 기록됩니다.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    } else {
                        items(logs.reversed()) { log ->
                            Text(
                                text = log,
                                color = if (log.contains("E2EE") || log.contains("SIMULATOR")) Color(0xFF64B5F6) else Color(0xFF81C784),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KeyViewerDialog(
    pem: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🔐 E2EE RSA Public Key PEM",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                ) {
                    LazyColumn(modifier = Modifier.padding(12.dp)) {
                        item {
                            Text(
                                text = "-----BEGIN PUBLIC KEY-----\n$pem\n-----END PUBLIC KEY-----",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("닫기")
                }
            }
        }
    }
}

@Composable
fun BatterySettingsDialog(
    currentRelayMode: String,
    onRelayModeChange: (String) -> Unit,
    currentBobMode: String,
    onBobModeChange: (String) -> Unit,
    selfDestructDuration: String,
    onSelfDestructDurationChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "🔋 배터리 및 중계 우선순위 설정",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Text(
                    text = "내 스마트폰이 비상망 중계기(Relay)로 기능할 때의 배터리 최적화 등급과 전력 모드를 세부 설정합니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "1. 내 기기의 실시간 중계 전력 모드",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BatteryOptionCard(
                        title = "⚡ 고성능 모드 (Performance)",
                        description = "패킷을 즉시 중계하여 메쉬 지연 시간을 최소화합니다. (무제한)",
                        isSelected = currentRelayMode == "HIGH",
                        onClick = { onRelayModeChange("HIGH") }
                    )

                    BatteryOptionCard(
                        title = "🔋 균형 조정 모드 (Balanced)",
                        description = "1.5초의 중계 Throttling 딜레이를 주어 기기를 휴식시킵니다.",
                        isSelected = currentRelayMode == "BALANCED",
                        onClick = { onRelayModeChange("BALANCED") }
                    )

                    BatteryOptionCard(
                        title = "🔕 초절전 모드 (Battery Saver)",
                        description = "내 스마트폰을 경유하는 타인의 백그라운드 중계 포워딩을 완전히 차단합니다.",
                        isSelected = currentRelayMode == "POWER_SAVE",
                        onClick = { onRelayModeChange("POWER_SAVE") }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "2. 메쉬 시뮬레이션 중계기 Bob(B) 모드",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "메쉬 샌드박스 탭에서 릴레이 노드 Bob의 배터리 상태에 따른 라우팅 변화를 교육용으로 실습해 봅니다.",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BatteryOptionCard(
                        title = "Bob: ⚡ 고성능 모드",
                        description = "Bob이 A ──> B ──> C 패킷을 지연 없이 즉시 중계합니다.",
                        isSelected = currentBobMode == "HIGH",
                        onClick = { onBobModeChange("HIGH") }
                    )

                    BatteryOptionCard(
                        title = "Bob: 🔋 균형 조정 모드",
                        description = "Bob 경유 시 배터리 절약을 위해 1.5초 인위적 지연이 발생합니다.",
                        isSelected = currentBobMode == "BALANCED",
                        onClick = { onBobModeChange("BALANCED") }
                    )

                    BatteryOptionCard(
                        title = "Bob: 🔕 초절전 모드",
                        description = "Bob이 초절전 모드여서 중계를 거부해 홉 라우팅이 차단/실패합니다.",
                        isSelected = currentBobMode == "POWER_SAVE",
                        onClick = { onBobModeChange("POWER_SAVE") }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "3. 메시지 자동 파괴 설정 (Self-Destruct)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "대화 메시지가 로컬 기기에 머무르는 시간을 설정합니다. 설정된 시간 경과 시 자동으로 영구 삭제됩니다.",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BatteryOptionCard(
                        title = "❌ 자동 삭제 비활성화 (OFF)",
                        description = "메시지를 삭제하지 않고 영구 보관합니다.",
                        isSelected = selfDestructDuration == "OFF",
                        onClick = { onSelfDestructDurationChange("OFF") }
                    )

                    BatteryOptionCard(
                        title = "⏱️ 10초 후 자동 삭제 (Demo)",
                        description = "실시간 자동 삭제 반응을 즉시 테스트할 수 있는 초단기 파괴 옵션입니다.",
                        isSelected = selfDestructDuration == "10S",
                        onClick = { onSelfDestructDurationChange("10S") }
                    )

                    BatteryOptionCard(
                        title = "⏱️ 30초 후 자동 삭제",
                        description = "30초가 지나면 메시지가 로컬 DB에서 영구 삭제됩니다.",
                        isSelected = selfDestructDuration == "30S",
                        onClick = { onSelfDestructDurationChange("30S") }
                    )

                    BatteryOptionCard(
                        title = "⏱️ 1분 후 자동 삭제",
                        description = "1분 경과 시 메시지가 로컬 DB에서 영구 삭제됩니다.",
                        isSelected = selfDestructDuration == "1M",
                        onClick = { onSelfDestructDurationChange("1M") }
                    )

                    BatteryOptionCard(
                        title = "⏱️ 5분 후 자동 삭제",
                        description = "5분 경과 시 메시지가 로컬 DB에서 영구 삭제됩니다.",
                        isSelected = selfDestructDuration == "5M",
                        onClick = { onSelfDestructDurationChange("5M") }
                    )

                    BatteryOptionCard(
                        title = "📅 1일 후 자동 삭제",
                        description = "하루가 지나면 메시지가 로컬 DB에서 영구 삭제됩니다.",
                        isSelected = selfDestructDuration == "1D",
                        onClick = { onSelfDestructDurationChange("1D") }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("설정 저장 및 닫기", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BatteryOptionCard(
    title: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        shape = RoundedCornerShape(12.dp),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.5f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "선택됨",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyPeersPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "No peers found",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "근처에 발견된 기기가 없습니다.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "스캔을 눌러 찾거나 상단의 '샌드박스 시뮬레이션'을 활성화해보세요!",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

@Composable
fun EmptyChatPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Secure lock icon",
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            modifier = Modifier.size(72.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "보안 오프라인 대화 시작하기",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "인터넷이 마비되거나 오프라인 환경이어도, 로컬 Wi-Fi 및 블루투스 다이렉트망을 통해 100% 종단간 암호화(E2EE) 처리된 메시지를 전달합니다.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.85f)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "💡 좌측 목록에서 장치를 선택하여 대화를 나눠보세요. 장치가 없다면 '샌드박스 시뮬레이션' 스위치를 켜서 가상 친구 'Alice'와 E2EE 기능, 파란색 더블체크 읽음 확인을 실시간으로 주고받으며 확인해보세요!",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.85f)
        )
    }
}

data class OfflineLandmark(
    val id: String,
    val name: String,
    val description: String,
    val x: Float,
    val y: Float,
    val icon: String
)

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

private fun checkConnectionState(
    node1: io.github.jeiel85.offlinechat.network.MeshNode,
    node2: io.github.jeiel85.offlinechat.network.MeshNode,
    baseRangePx: Float,
    enableTerrain: Boolean,
    mapStyle: Int
): Triple<Boolean, Boolean, Float> {
    val dx = node1.x - node2.x
    val dy = node1.y - node2.y
    val distance = kotlin.math.sqrt(dx * dx + dy * dy)
    
    val isObstructed = enableTerrain && when (mapStyle) {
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
    
    val effectiveRange = if (isObstructed) baseRangePx * 0.60f else baseRangePx
    val inRange = distance <= effectiveRange
    return Triple(inRange, isObstructed, effectiveRange)
}

private fun checkLandmarkCoverage(
    landmark: OfflineLandmark,
    nodes: List<io.github.jeiel85.offlinechat.network.MeshNode>,
    rangePx: Float,
    enableTerrain: Boolean,
    mapStyle: Int
): io.github.jeiel85.offlinechat.network.MeshNode? {
    return nodes.find { node ->
        val dx = node.x - landmark.x
        val dy = node.y - landmark.y
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        
        val isObstructed = enableTerrain && when (mapStyle) {
            0 -> {
                isLineIntersectingRect(node.x, node.y, landmark.x, landmark.y, 240f, 180f, 320f, 280f) ||
                isLineIntersectingRect(node.x, node.y, landmark.x, landmark.y, 520f, 150f, 620f, 250f)
            }
            1 -> {
                isLineIntersectingCircle(node.x, node.y, landmark.x, landmark.y, 420f, 220f, 85f)
            }
            2 -> {
                isLineIntersectingCircle(node.x, node.y, landmark.x, landmark.y, 350f, 180f, 75f)
            }
            else -> false
        }
        val effectiveRange = if (isObstructed) rangePx * 0.60f else rangePx
        dist <= effectiveRange
    }
}

@Composable
fun DisasterMeshSandbox(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val nodes by viewModel.meshNodes.collectAsState()
    val meshLogs by viewModel.meshLogs.collectAsState()
    val transmissionState by viewModel.meshActiveTransmission.collectAsState()
    val nodeAMessages by viewModel.meshNodeAMessages.collectAsState()
    val nodeCMessages by viewModel.meshNodeCMessages.collectAsState()
    val transmissionRange by viewModel.meshTransmissionRange.collectAsState()
    val currentRelayMode by viewModel.relayBatteryMode.collectAsState()
    val currentBobMode by viewModel.bobBatteryMode.collectAsState()

    val selectedMapStyle by viewModel.selectedMapStyle.collectAsState()
    val enableTerrainAttenuation by viewModel.enableTerrainAttenuation.collectAsState()

    val landmarks = remember(selectedMapStyle) {
        when (selectedMapStyle) {
            0 -> listOf(
                OfflineLandmark("shelter_1", "중앙 대피소 🏥", "난방 및 의약품 구비", 250f, 150f, "🏥"),
                OfflineLandmark("medical_1", "임시 의료 센터 🚑", "응급 환자 처치실", 130f, 320f, "🚑"),
                OfflineLandmark("water_1", "급수 및 배급본부 💧", "생수 및 비상 식량", 480f, 380f, "💧"),
                OfflineLandmark("command_1", "현장 지휘소 ⛺", "재난 합동구조단", 720f, 120f, "⛺")
            )
            1 -> listOf(
                OfflineLandmark("shelter_2", "제1 피난캠프 ⛺", "산악 대피 시설", 300f, 120f, "⛺"),
                OfflineLandmark("medical_2", "산악 의료 지원단 🩺", "특수 약물 및 들것", 150f, 380f, "🩺"),
                OfflineLandmark("water_2", "비상 취수장 🚰", "천연 지하수 정수", 500f, 350f, "🚰"),
                OfflineLandmark("command_2", "산불 방재 센터 📡", "소방 헬기 무전국", 750f, 200f, "📡")
            )
            else -> listOf(
                OfflineLandmark("alpha_zone", "ALPHA 대피구역 🛡️", "방사능/화학 대피소", 280f, 160f, "🛡️"),
                OfflineLandmark("bravo_zone", "BRAVO 작전지점 🎯", "현장 대기 초소", 140f, 340f, "🎯"),
                OfflineLandmark("supply_drop", "식량 배급 거점 📦", "정부 보급 공중 투하", 460f, 400f, "📦"),
                OfflineLandmark("comms_relay", "통합 통신 지휘소 🎛️", "전술 작전 통제실", 740f, 140f, "🎛️")
            )
        }
    }

    var messageText by remember { mutableStateOf("") }
    var selectedNodeTab by remember { mutableStateOf(0) } // 0 = logs, 1 = node A inbox, 2 = node C inbox

    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val isLandscape = maxWidth > 650.dp

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Column: The Interactive Coverage Map (Canvas)
                Card(
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "📡 재난 대응 로컬 오프라인 지도망",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when (selectedMapStyle) {
                                        0 -> "💾 시가지 대피 지형 캐시 (콘크리트 빌딩군 전파 차단 수신)"
                                        1 -> "💾 지안 등고선 지형도 캐시 (고지대 봉우리 산악 회절 감쇄)"
                                        else -> "💾 수색 작전 전술 캐시 (통신 교란 전술 하이브리드 구역)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { viewModel.resetMeshSimulation() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "reset", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("자가망 리셋", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Interactive Map Area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when (selectedMapStyle) {
                                        0 -> Color(0xFF0F111A) // Dark slate
                                        1 -> Color(0xFF0C130D) // Forest dark green
                                        else -> Color(0xFF05111D) // Tactical deep navy
                                    }
                                )
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val nodeA = nodes.find { it.id == "node_a" }
                                val nodeB = nodes.find { it.id == "node_b" }
                                val nodeC = nodes.find { it.id == "node_c" }

                                // 0. Draw Offline Map Background Layer
                                when (selectedMapStyle) {
                                    0 -> { // Urban Evacuation Map
                                        // Draw roads
                                        drawLine(
                                            color = Color(0xFF1B202F),
                                            start = Offset(0f, 250f),
                                            end = Offset(size.width, 250f),
                                            strokeWidth = 32f
                                        )
                                        drawLine(
                                            color = Color(0x30FFFFFF),
                                            start = Offset(0f, 250f),
                                            end = Offset(size.width, 250f),
                                            strokeWidth = 1.5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                                        )
                                        // Vertical road A
                                        drawLine(
                                            color = Color(0xFF1B202F),
                                            start = Offset(200f, 0f),
                                            end = Offset(200f, size.height),
                                            strokeWidth = 24f
                                        )
                                        drawLine(
                                            color = Color(0x25FFFFFF),
                                            start = Offset(200f, 0f),
                                            end = Offset(200f, size.height),
                                            strokeWidth = 1f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                        )
                                        // Vertical road B
                                        drawLine(
                                            color = Color(0xFF1B202F),
                                            start = Offset(520f, 0f),
                                            end = Offset(520f, size.height),
                                            strokeWidth = 24f
                                        )
                                        drawLine(
                                            color = Color(0x25FFFFFF),
                                            start = Offset(520f, 0f),
                                            end = Offset(520f, size.height),
                                            strokeWidth = 1f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                        )

                                        // Draw building block obstructions
                                        drawRect(
                                            color = Color(0x40D32F2F),
                                            topLeft = Offset(240f, 180f),
                                            size = Size(80f, 100f)
                                        )
                                        drawRect(
                                            color = Color(0xFFD32F2F).copy(alpha = 0.6f),
                                            topLeft = Offset(240f, 180f),
                                            size = Size(80f, 100f),
                                            style = Stroke(width = 1.5f)
                                        )

                                        drawRect(
                                            color = Color(0x40D32F2F),
                                            topLeft = Offset(520f, 150f),
                                            size = Size(100f, 100f)
                                        )
                                        drawRect(
                                            color = Color(0xFFD32F2F).copy(alpha = 0.6f),
                                            topLeft = Offset(520f, 150f),
                                            size = Size(100f, 100f),
                                            style = Stroke(width = 1.5f)
                                        )
                                    }
                                    1 -> { // Mountain topographic Map
                                        // Draw contour rings
                                        drawCircle(
                                            color = Color(0x15FFFFFF),
                                            radius = 160f,
                                            center = Offset(420f, 220f),
                                            style = Stroke(width = 1f)
                                        )
                                        drawCircle(
                                            color = Color(0x1EFFFFFF),
                                            radius = 120f,
                                            center = Offset(420f, 220f),
                                            style = Stroke(width = 1f)
                                        )

                                        // Draw mountain peak obstacle
                                        drawCircle(
                                            color = Color(0x358D6E63),
                                            radius = 85f,
                                            center = Offset(420f, 220f)
                                        )
                                        drawCircle(
                                            color = Color(0x758D6E63),
                                            radius = 85f,
                                            center = Offset(420f, 220f),
                                            style = Stroke(width = 1.5f)
                                        )

                                        // Draw river path
                                        val riverPath = Path().apply {
                                            moveTo(0f, 80f)
                                            quadraticTo(300f, 60f, 480f, 380f)
                                            lineTo(size.width, size.height - 40f)
                                        }
                                        drawPath(
                                            path = riverPath,
                                            color = Color(0x2529B6F6),
                                            style = Stroke(width = 8f)
                                        )
                                    }
                                    2 -> { // Tactical Rescue Blueprint
                                        // Draw radar grid
                                        val step = 60f
                                        var x = 0f
                                        while (x < size.width) {
                                            drawLine(Color(0x0800E5FF), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                            x += step
                                        }
                                        var y = 0f
                                        while (y < size.height) {
                                            drawLine(Color(0x0800E5FF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                            y += step
                                        }

                                        drawCircle(
                                            color = Color(0x1000E5FF),
                                            radius = 220f,
                                            center = Offset(450f, 220f),
                                            style = Stroke(width = 1f)
                                        )
                                        drawCircle(
                                            color = Color(0x1500E5FF),
                                            radius = 120f,
                                            center = Offset(450f, 220f),
                                            style = Stroke(width = 1f)
                                        )

                                        // Draw Jamming Zone
                                        drawCircle(
                                            color = Color(0x3000E5FF),
                                            radius = 75f,
                                            center = Offset(350f, 180f)
                                        )
                                        drawCircle(
                                            color = Color(0x7000E5FF),
                                            radius = 75f,
                                            center = Offset(350f, 180f),
                                            style = Stroke(
                                                width = 1.5f,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                            )
                                        )
                                    }
                                }

                                // Native text overlay for obstacles
                                drawIntoCanvas { canvas ->
                                    val paint = android.graphics.Paint().apply {
                                        color = android.graphics.Color.parseColor("#708090")
                                        textSize = 22f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                                    }
                                    when (selectedMapStyle) {
                                        0 -> {
                                            canvas.nativeCanvas.drawText("🏢 빌딩 장애물 A (전파감쇄)", 280f, 235f, paint)
                                            canvas.nativeCanvas.drawText("🏢 빌딩 장애물 B (전파감쇄)", 570f, 205f, paint)
                                        }
                                        1 -> {
                                            paint.color = android.graphics.Color.parseColor("#8D6E63")
                                            canvas.nativeCanvas.drawText("⛰️ 관악산 봉우리 (전파차단)", 420f, 225f, paint)
                                        }
                                        2 -> {
                                            paint.color = android.graphics.Color.parseColor("#00E5FF")
                                            canvas.nativeCanvas.drawText("🚨 전자파 교란 구역 (수신불가)", 350f, 185f, paint)
                                        }
                                    }
                                }

                                if (nodeA != null && nodeB != null && nodeC != null) {
                                    val rangePx = with(density) { transmissionRange.dp.toPx() }

                                    // Calculate distances and obstructions
                                    val (abInRange, abObstructed, _) = checkConnectionState(nodeA, nodeB, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                    val (bcInRange, bcObstructed, _) = checkConnectionState(nodeB, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                    val (acInRange, acObstructed, _) = checkConnectionState(nodeA, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)

                                    // 1. Draw range circles around nodes (taking into account terrain obstruction visually by drawing solid vs dashed)
                                    nodes.forEach { node ->
                                        val center = Offset(node.x, node.y)
                                        drawCircle(
                                            color = if (node.id == "node_b") Color(0x0C5C6BC0) else Color(0x0C26A69A),
                                            radius = rangePx,
                                            center = center
                                        )
                                        drawCircle(
                                            color = if (node.id == "node_b") Color(0x255C6BC0) else Color(0x2526A69A),
                                            radius = rangePx,
                                            center = center,
                                            style = Stroke(
                                                width = 1.2f,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                            )
                                        )
                                    }

                                    // 2. Draw dynamic wire lines
                                    // Link A <-> B
                                    if (abObstructed) {
                                        drawLine(
                                            color = if (abInRange) Color(0xFFFFB74D) else Color(0xFFEF5350),
                                            start = Offset(nodeA.x, nodeA.y),
                                            end = Offset(nodeB.x, nodeB.y),
                                            strokeWidth = if (abInRange) 3.5f else 1.5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                        )
                                    } else {
                                        drawLine(
                                            color = if (abInRange) Color(0xFF26A69A) else Color(0xFFEF5350),
                                            start = Offset(nodeA.x, nodeA.y),
                                            end = Offset(nodeB.x, nodeB.y),
                                            strokeWidth = if (abInRange) 4f else 2f,
                                            pathEffect = if (abInRange) null else PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                        )
                                    }

                                    // Link B <-> C
                                    if (bcObstructed) {
                                        drawLine(
                                            color = if (bcInRange) Color(0xFFFFB74D) else Color(0xFFEF5350),
                                            start = Offset(nodeB.x, nodeB.y),
                                            end = Offset(nodeC.x, nodeC.y),
                                            strokeWidth = if (bcInRange) 3.5f else 1.5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                        )
                                    } else {
                                        drawLine(
                                            color = if (bcInRange) Color(0xFF26A69A) else Color(0xFFEF5350),
                                            start = Offset(nodeB.x, nodeB.y),
                                            end = Offset(nodeC.x, nodeC.y),
                                            strokeWidth = if (bcInRange) 4f else 2f,
                                            pathEffect = if (bcInRange) null else PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                        )
                                    }

                                    // Link A <-> C (Direct link helper)
                                    if (acInRange) {
                                        drawLine(
                                            color = if (acObstructed) Color(0x35FFB74D) else Color(0x5026A69A),
                                            start = Offset(nodeA.x, nodeA.y),
                                            end = Offset(nodeC.x, nodeC.y),
                                            strokeWidth = 3f,
                                            pathEffect = if (acObstructed) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null
                                        )
                                    }

                                    // 3. Draw flowing packet simulation
                                    transmissionState?.let { anim ->
                                        val fromNode = nodes.find { it.id == anim.fromNodeId }
                                        val toNode = nodes.find { it.id == anim.toNodeId }
                                        if (fromNode != null && toNode != null) {
                                            val currentX = fromNode.x + (toNode.x - fromNode.x) * anim.currentProgress
                                            val currentY = fromNode.y + (toNode.y - fromNode.y) * anim.currentProgress

                                            val color = when (anim.packetType) {
                                                "DELIVERED" -> Color(0xFF66BB6A)
                                                "READ" -> Color(0xFF42A5F5)
                                                else -> Color(0xFFFFCA28)
                                            }
                                            // Outer glow
                                            drawCircle(
                                                color = color.copy(alpha = 0.4f),
                                                radius = 20f,
                                                center = Offset(currentX, currentY)
                                            )
                                            // Base bullet
                                            drawCircle(
                                                color = color,
                                                radius = 10f,
                                                center = Offset(currentX, currentY)
                                            )
                                            // Inner light
                                            drawCircle(
                                                color = Color.White,
                                                radius = 5f,
                                                center = Offset(currentX, currentY)
                                            )
                                        }
                                    }
                                }
                            }

                            // Render Map Landmarks as beautiful floating badges
                            val rangePx = with(density) { transmissionRange.dp.toPx() }
                            landmarks.forEach { landmark ->
                                val sizeDp = 34.dp
                                val sizePx = with(density) { sizeDp.toPx() }

                                // Check coverage
                                val coveringNode = checkLandmarkCoverage(landmark, nodes, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                val isCovered = coveringNode != null

                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (landmark.x - sizePx / 2).toInt(),
                                                (landmark.y - sizePx / 2).toInt()
                                            )
                                        }
                                        .size(sizeDp)
                                        .background(
                                            color = if (isCovered) {
                                                when (coveringNode?.id) {
                                                    "node_a" -> Color(0xFF26A69A).copy(alpha = 0.85f)
                                                    "node_b" -> Color(0xFF5C6BC0).copy(alpha = 0.85f)
                                                    else -> Color(0xFFAB47BC).copy(alpha = 0.85f)
                                                }
                                            } else {
                                                Color(0xDD212121)
                                            },
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        )
                                        .border(
                                            width = if (isCovered) 1.5.dp else 1.dp,
                                            color = if (isCovered) Color.White else Color(0x6090A4AE),
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(landmark.icon, fontSize = 15.sp)
                                }

                                // Text badge overlay below landmark
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (landmark.x - 100f).toInt(),
                                                (landmark.y + sizePx / 2 + 3f).toInt()
                                            )
                                        }
                                        .size(width = 200f.dp, height = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = landmark.name.split(" ")[0],
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isCovered) FontWeight.ExtraBold else FontWeight.Normal,
                                        color = if (isCovered) Color(0xFF80CBC4) else Color(0xB3FFFFFF),
                                        fontSize = 8.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // Render Draggable nodes
                            nodes.forEach { node ->
                                val sizeDp = 76.dp
                                val sizePx = with(density) { sizeDp.toPx() }

                                Card(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (node.x - sizePx / 2).toInt(),
                                                (node.y - sizePx / 2).toInt()
                                            )
                                        }
                                        .size(sizeDp)
                                        .pointerInput(node.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val newX = (node.x + dragAmount.x).coerceIn(40f, 920f)
                                                val newY = (node.y + dragAmount.y).coerceIn(40f, 480f)
                                                viewModel.updateMeshNodePosition(node.id, newX, newY)
                                            }
                                        },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (node.id == "node_a") MaterialTheme.colorScheme.primaryContainer
                                        else if (node.id == "node_b") MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.tertiaryContainer
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (node.id == "node_a") Icons.Default.Person
                                            else if (node.id == "node_b") Icons.Default.Refresh
                                            else Icons.Default.Lock,
                                            contentDescription = node.name,
                                            tint = if (node.id == "node_a") MaterialTheme.colorScheme.onPrimaryContainer
                                            else if (node.id == "node_b") MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (node.id == "node_a") "내 스마트폰 (A)\n[🔋${if(currentRelayMode=="HIGH") "⚡고성능" else if(currentRelayMode=="BALANCED") "균형" else "🔕절전"}]"
                                                   else if (node.id == "node_b") "Bob의 스마트폰 (B)\n[🔋${if(currentBobMode=="HIGH") "⚡고성능" else if(currentBobMode=="BALANCED") "균형" else "🔕절전"}]"
                                                   else "Chloe (C)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = if (node.id == "node_a") MaterialTheme.colorScheme.onPrimaryContainer
                                            else if (node.id == "node_b") MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onTertiaryContainer,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            // Floating dynamic distance indicator card
                            Card(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val nodeA = nodes.find { it.id == "node_a" }
                                    val nodeB = nodes.find { it.id == "node_b" }
                                    val nodeC = nodes.find { it.id == "node_c" }
                                    if (nodeA != null && nodeB != null && nodeC != null) {
                                        val (abInRange, abObstructed, _) = checkConnectionState(nodeA, nodeB, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                        val (bcInRange, bcObstructed, _) = checkConnectionState(nodeB, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                        val (acInRange, acObstructed, _) = checkConnectionState(nodeA, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)

                                        // Calculate coverage stats
                                        val coveredList = landmarks.filter { checkLandmarkCoverage(it, nodes, rangePx, enableTerrainAttenuation, selectedMapStyle) != null }

                                        when {
                                            acInRange -> {
                                                Icon(Icons.Default.Check, contentDescription = "Direct", tint = Color(0xFF26A69A), modifier = Modifier.size(18.dp))
                                                Text("A와 C가 다이렉트 통신 범위 내에 존재 (가장 이상적, 중간 공유기 불필요)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF26A69A))
                                            }
                                            abInRange && bcInRange -> {
                                                if (currentBobMode == "POWER_SAVE") {
                                                    Icon(Icons.Default.Warning, contentDescription = "Mesh Relay Blocked", tint = Color(0xFFFFB74D), modifier = Modifier.size(18.dp))
                                                    Text("물리 경로는 연결되었으나 Bob이 [초절전 모드] 상태여서 중계를 거부했습니다! (설정에서 변경 가능)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFFFFB74D))
                                                } else if (currentBobMode == "BALANCED") {
                                                    Icon(Icons.Default.Check, contentDescription = "Mesh Relay Throttled", tint = Color(0xFF42A5F5), modifier = Modifier.size(18.dp))
                                                    Text("자동 백그라운드 중계 연결 완료: A ──> Bob(B) ──> Chloe(C) [균형 조정 모드로 1.5초 지연 중계]", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF42A5F5))
                                                } else {
                                                    Icon(Icons.Default.Check, contentDescription = "Mesh Relay OK", tint = Color(0xFF42A5F5), modifier = Modifier.size(18.dp))
                                                    Text("자동 백그라운드 중계 연결 완료: A ──> Bob(B) ──> Chloe(C) [고성능 즉시 중계 송수신 가능]", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF42A5F5))
                                                }
                                            }
                                            else -> {
                                                Icon(Icons.Default.Warning, contentDescription = "Out of range", tint = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                                                Text("통신 두절! 기기가 너무 멉니다. 중간에 있는 Bob(B)을 A와 C 사이에 놓아 다리를 놓아주세요.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFFEF5350))
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))
                                        VerticalDivider(modifier = Modifier.height(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))

                                        Text(
                                            text = "📍 오프라인 대피소 커버리지: ${coveredList.size}/${landmarks.size}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (coveredList.size == landmarks.size) Color(0xFF26A69A) else Color(0xFFFFB74D)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Right Column: Controls, Message Input, and Dynamic Cryptographic Log Logs
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Controls Panel Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "⚙️ 가상 무선 전파 범위 조절",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "커버리지 반경: ${transmissionRange.toInt()} dp",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.width(130.dp)
                                )
                                Slider(
                                    value = transmissionRange,
                                    onValueChange = { viewModel.setMeshTransmissionRange(it) },
                                    valueRange = 100f..350f,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "💾 오프라인 로컬 지도 캐시 선택 (Cached Map Data)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("🏢 시가지 대피", "⛰️ 지형 고도", "🧭 전술 작전").forEachIndexed { index, name ->
                                    val selected = selectedMapStyle == index
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { viewModel.setSelectedMapStyle(index) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setEnableTerrainAttenuation(!enableTerrainAttenuation) }
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "terrain_interference",
                                    tint = if (enableTerrainAttenuation) Color(0xFFFFB74D) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "지형/장애물 무선 전파 감쇄",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "장애물 통과 시 40% 무선 도달 반경 페널티 적용",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = enableTerrainAttenuation,
                                    onCheckedChange = { viewModel.setEnableTerrainAttenuation(it) }
                                )
                            }
                        }
                    }

                    // 2. Transmit Message Panel Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "✉️ 종단간 암호화(E2EE) 홉 패킷 송신 (Node A ──> C)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = messageText,
                                    onValueChange = { messageText = it },
                                    placeholder = { Text("보안 자가망(Mesh)을 통해 보낼 메시지...") },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                    )
                                )
                                Button(
                                    onClick = {
                                        if (messageText.isNotBlank()) {
                                            viewModel.sendMeshMessage(messageText)
                                            messageText = ""
                                        }
                                    },
                                    enabled = messageText.isNotBlank() && transmissionState == null,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "send")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("메쉬 전송")
                                }
                            }
                        }
                    }

                    // 2.5 Real-time Routing Path Dashboard
                    MeshPathVisualizationDashboard(
                        nodes = nodes,
                        transmissionRange = transmissionRange,
                        currentRelayMode = currentRelayMode,
                        currentBobMode = currentBobMode,
                        activeTransmission = transmissionState
                    )

                    // 3. Cryptographic Relay State Logs & Datastore Explorer Tab Card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Tab Headers
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            ) {
                                listOf("실시간 무선 트랜잭션 로그", "Node A (내 송신함)", "Node C (Chloe 수신함)").forEachIndexed { index, title ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { selectedNodeTab = index }
                                            .background(
                                                if (selectedNodeTab == index) MaterialTheme.colorScheme.surface
                                                else Color.Transparent
                                            )
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selectedNodeTab == index) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selectedNodeTab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Tab Contents
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            ) {
                                when (selectedNodeTab) {
                                    0 -> {
                                        if (meshLogs.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text(
                                                    "메시지를 전송하여 다중 홉 종단간(E2EE) 암호화 트랜잭션을 실행해 보세요.\n실시간 전송 경로 탐색 및 암복호화 단계가 모니터링됩니다.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else {
                                            LazyColumn(
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                items(meshLogs.reversed()) { log ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                when (log.type) {
                                                                    io.github.jeiel85.offlinechat.network.LogType.CRYPTO -> Color(0x0FFF9800)
                                                                    io.github.jeiel85.offlinechat.network.LogType.TRANSMIT -> Color(0x0F2196F3)
                                                                    io.github.jeiel85.offlinechat.network.LogType.SUCCESS -> Color(0x0F4CAF50)
                                                                    else -> Color.Transparent
                                                                }
                                                            )
                                                            .padding(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val icon = when (log.type) {
                                                            io.github.jeiel85.offlinechat.network.LogType.CRYPTO -> "🔐"
                                                            io.github.jeiel85.offlinechat.network.LogType.TRANSMIT -> "📡"
                                                            io.github.jeiel85.offlinechat.network.LogType.SUCCESS -> "✅"
                                                            else -> "ℹ️"
                                                        }
                                                        Text(icon, modifier = Modifier.padding(end = 8.dp))
                                                        Text(
                                                            text = log.message,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = when (log.type) {
                                                                io.github.jeiel85.offlinechat.network.LogType.CRYPTO -> Color(0xFFE65100)
                                                                io.github.jeiel85.offlinechat.network.LogType.TRANSMIT -> Color(0xFF0D47A1)
                                                                io.github.jeiel85.offlinechat.network.LogType.SUCCESS -> Color(0xFF1B5E20)
                                                                else -> MaterialTheme.colorScheme.onSurface
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    1 -> {
                                        if (nodeAMessages.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text("Node A의 아웃박스가 비어 있습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        } else {
                                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(nodeAMessages) { msg ->
                                                    Card(
                                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                    ) {
                                                        Column(modifier = Modifier.padding(10.dp)) {
                                                            Text("최종 목적지: Chloe (C)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                            Text("원본 텍스트(평문): ${msg.decryptedText}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 4.dp))
                                                            Text("E2EE AES 암호 대칭키:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                            Text(msg.encryptedAesKey, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text("암호문 데이터 (Ciphertext):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                            Text(msg.encryptedData.take(80) + "...", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    2 -> {
                                        if (nodeCMessages.isEmpty()) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text("Node C의 보안 수신함이 비어 있습니다.\n(중간 릴레이 기기인 Bob(B)은 복호화 비밀키가 없으므로 어떠한 대화 내용도 열람하거나 저장할 수 없어 E2EE가 완전하게 보장됩니다)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                                            }
                                        } else {
                                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(nodeCMessages) { msg ->
                                                    Card(
                                                        colors = CardDefaults.cardColors(containerColor = Color(0x1026A69A)),
                                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x3026A69A))
                                                    ) {
                                                        Column(modifier = Modifier.padding(10.dp)) {
                                                            Text("송신처: Node A", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                            Text("해독 완료 메시지: ${msg.decryptedText}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(vertical = 4.dp))
                                                            Text("거쳐온 실제 패킷 경로: ${msg.path.joinToString(" ─> ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Mobile portrait stack: Column with Scroll
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Interactive Coverage Map Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(390.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "📡 재난 대응 로컬 오프라인 지도망",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when (selectedMapStyle) {
                                        0 -> "💾 시가지 대피 지형 캐시"
                                        1 -> "💾 지안 등고선 지형도 캐시"
                                        else -> "💾 수색 작전 전술 캐시"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = { viewModel.resetMeshSimulation() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "reset", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("리셋", style = MaterialTheme.typography.bodySmall, fontSize = 10.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Interactive Map Area inside phone
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when (selectedMapStyle) {
                                        0 -> Color(0xFF0F111A)
                                        1 -> Color(0xFF0C130D)
                                        else -> Color(0xFF05111D)
                                    }
                                )
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val nodeA = nodes.find { it.id == "node_a" }
                                val nodeB = nodes.find { it.id == "node_b" }
                                val nodeC = nodes.find { it.id == "node_c" }

                                // 0. Draw Offline Map Background Layer
                                when (selectedMapStyle) {
                                    0 -> { // Urban Evacuation Map
                                        drawLine(
                                            color = Color(0xFF1B202F),
                                            start = Offset(0f, 180f),
                                            end = Offset(size.width, 180f),
                                            strokeWidth = 24f
                                        )
                                        drawLine(
                                            color = Color(0xFF1B202F),
                                            start = Offset(150f, 0f),
                                            end = Offset(150f, size.height),
                                            strokeWidth = 18f
                                        )
                                        drawLine(
                                            color = Color(0xFF1B202F),
                                            start = Offset(400f, 0f),
                                            end = Offset(400f, size.height),
                                            strokeWidth = 18f
                                        )

                                        // Obstacles
                                        drawRect(
                                            color = Color(0x40D32F2F),
                                            topLeft = Offset(240f, 130f),
                                            size = Size(60f, 80f)
                                        )
                                        drawRect(
                                            color = Color(0xFFD32F2F).copy(alpha = 0.5f),
                                            topLeft = Offset(240f, 130f),
                                            size = Size(60f, 80f),
                                            style = Stroke(width = 1f)
                                        )
                                        drawRect(
                                            color = Color(0x40D32F2F),
                                            topLeft = Offset(520f, 110f),
                                            size = Size(80f, 80f)
                                        )
                                    }
                                    1 -> { // Mountain
                                        drawCircle(
                                            color = Color(0x12FFFFFF),
                                            radius = 120f,
                                            center = Offset(420f, 160f),
                                            style = Stroke(width = 1f)
                                        )
                                        drawCircle(
                                            color = Color(0x308D6E63),
                                            radius = 85f,
                                            center = Offset(420f, 160f)
                                        )
                                        drawCircle(
                                            color = Color(0x608D6E63),
                                            radius = 85f,
                                            center = Offset(420f, 160f),
                                            style = Stroke(width = 1f)
                                        )
                                    }
                                    2 -> { // Tactical
                                        var gx = 0f
                                        while (gx < size.width) {
                                            drawLine(Color(0x0600E5FF), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                                            gx += 50f
                                        }
                                        drawCircle(
                                            color = Color(0x2500E5FF),
                                            radius = 75f,
                                            center = Offset(350f, 150f)
                                        )
                                    }
                                }

                                if (nodeA != null && nodeB != null && nodeC != null) {
                                    val rangePx = with(density) { transmissionRange.dp.toPx() }

                                    // Check connections
                                    val (abInRange, abObstructed, _) = checkConnectionState(nodeA, nodeB, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                    val (bcInRange, bcObstructed, _) = checkConnectionState(nodeB, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                    val (acInRange, acObstructed, _) = checkConnectionState(nodeA, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)

                                    // 1. Draw range circles around nodes
                                    nodes.forEach { node ->
                                        val center = Offset(node.x, node.y)
                                        drawCircle(
                                            color = if (node.id == "node_b") Color(0x0C5C6BC0) else Color(0x0C26A69A),
                                            radius = rangePx,
                                            center = center
                                        )
                                        drawCircle(
                                            color = if (node.id == "node_b") Color(0x255C6BC0) else Color(0x2526A69A),
                                            radius = rangePx,
                                            center = center,
                                            style = Stroke(
                                                width = 1.2f,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                            )
                                        )
                                    }

                                    // 2. Draw dynamic wire lines
                                    // Link A <-> B
                                    if (abObstructed) {
                                        drawLine(
                                            color = if (abInRange) Color(0xFFFFB74D) else Color(0xFFEF5350),
                                            start = Offset(nodeA.x, nodeA.y),
                                            end = Offset(nodeB.x, nodeB.y),
                                            strokeWidth = if (abInRange) 3f else 1.5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                        )
                                    } else {
                                        drawLine(
                                            color = if (abInRange) Color(0xFF26A69A) else Color(0xFFEF5350),
                                            start = Offset(nodeA.x, nodeA.y),
                                            end = Offset(nodeB.x, nodeB.y),
                                            strokeWidth = if (abInRange) 3.5f else 1.5f,
                                            pathEffect = if (abInRange) null else PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                        )
                                    }

                                    // Link B <-> C
                                    if (bcObstructed) {
                                        drawLine(
                                            color = if (bcInRange) Color(0xFFFFB74D) else Color(0xFFEF5350),
                                            start = Offset(nodeB.x, nodeB.y),
                                            end = Offset(nodeC.x, nodeC.y),
                                            strokeWidth = if (bcInRange) 3f else 1.5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                        )
                                    } else {
                                        drawLine(
                                            color = if (bcInRange) Color(0xFF26A69A) else Color(0xFFEF5350),
                                            start = Offset(nodeB.x, nodeB.y),
                                            end = Offset(nodeC.x, nodeC.y),
                                            strokeWidth = if (bcInRange) 3.5f else 1.5f,
                                            pathEffect = if (bcInRange) null else PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                        )
                                    }

                                    // Link A <-> C (Direct link helper)
                                    if (acInRange) {
                                        drawLine(
                                            color = if (acObstructed) Color(0x30FFB74D) else Color(0x4026A69A),
                                            start = Offset(nodeA.x, nodeA.y),
                                            end = Offset(nodeC.x, nodeC.y),
                                            strokeWidth = 2.5f,
                                            pathEffect = if (acObstructed) PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) else null
                                        )
                                    }

                                    // 3. Draw flowing packet simulation
                                    transmissionState?.let { anim ->
                                        val fromNode = nodes.find { it.id == anim.fromNodeId }
                                        val toNode = nodes.find { it.id == anim.toNodeId }
                                        if (fromNode != null && toNode != null) {
                                            val currentX = fromNode.x + (toNode.x - fromNode.x) * anim.currentProgress
                                            val currentY = fromNode.y + (toNode.y - fromNode.y) * anim.currentProgress

                                            val color = when (anim.packetType) {
                                                "DELIVERED" -> Color(0xFF66BB6A)
                                                "READ" -> Color(0xFF42A5F5)
                                                else -> Color(0xFFFFCA28)
                                            }
                                            // Outer glow
                                            drawCircle(
                                                color = color.copy(alpha = 0.4f),
                                                radius = 16f,
                                                center = Offset(currentX, currentY)
                                            )
                                            // Base bullet
                                            drawCircle(
                                                color = color,
                                                radius = 8f,
                                                center = Offset(currentX, currentY)
                                            )
                                        }
                                    }
                                }
                            }

                            // Render Map Landmarks in Portrait
                            val rangePx = with(density) { transmissionRange.dp.toPx() }
                            landmarks.forEach { landmark ->
                                val sizeDp = 28.dp
                                val sizePx = with(density) { sizeDp.toPx() }

                                val coveringNode = checkLandmarkCoverage(landmark, nodes, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                val isCovered = coveringNode != null

                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (landmark.x - sizePx / 2).toInt(),
                                                (landmark.y - sizePx / 2).toInt()
                                            )
                                        }
                                        .size(sizeDp)
                                        .background(
                                            color = if (isCovered) Color(0xFF26A69A).copy(alpha = 0.85f) else Color(0xDD212121),
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (isCovered) Color.White else Color(0x5090A4AE),
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(landmark.icon, fontSize = 12.sp)
                                }
                            }

                            // Render Draggable nodes
                            nodes.forEach { node ->
                                val sizeDp = 64.dp
                                val sizePx = with(density) { sizeDp.toPx() }

                                Card(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (node.x - sizePx / 2).toInt(),
                                                (node.y - sizePx / 2).toInt()
                                            )
                                        }
                                        .size(sizeDp)
                                        .pointerInput(node.id) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                val newX = (node.x + dragAmount.x).coerceIn(30f, 800f)
                                                val newY = (node.y + dragAmount.y).coerceIn(30f, 750f)
                                                viewModel.updateMeshNodePosition(node.id, newX, newY)
                                            }
                                        },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (node.id == "node_a") MaterialTheme.colorScheme.primaryContainer
                                        else if (node.id == "node_b") MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.tertiaryContainer
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (node.id == "node_a") Icons.Default.Person
                                            else if (node.id == "node_b") Icons.Default.Refresh
                                            else Icons.Default.Lock,
                                            contentDescription = node.name,
                                            tint = if (node.id == "node_a") MaterialTheme.colorScheme.onPrimaryContainer
                                            else if (node.id == "node_b") MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (node.id == "node_a") "A (나)\n[🔋${if(currentRelayMode=="HIGH") "⚡고" else if(currentRelayMode=="BALANCED") "균형" else "🔕절전"}]"
                                                   else if (node.id == "node_b") "Bob (B)\n[🔋${if(currentBobMode=="HIGH") "⚡고" else if(currentBobMode=="BALANCED") "균형" else "🔕절전"}]"
                                                   else "C (Chloe)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = if (node.id == "node_a") MaterialTheme.colorScheme.onPrimaryContainer
                                            else if (node.id == "node_b") MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onTertiaryContainer,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            // Floating dynamic distance indicator card
                            Card(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val nodeA = nodes.find { it.id == "node_a" }
                                    val nodeB = nodes.find { it.id == "node_b" }
                                    val nodeC = nodes.find { it.id == "node_c" }
                                    if (nodeA != null && nodeB != null && nodeC != null) {
                                        val (abInRange, abObstructed, _) = checkConnectionState(nodeA, nodeB, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                        val (bcInRange, bcObstructed, _) = checkConnectionState(nodeB, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)
                                        val (acInRange, acObstructed, _) = checkConnectionState(nodeA, nodeC, rangePx, enableTerrainAttenuation, selectedMapStyle)

                                        // Calculate coverage stats
                                        val coveredList = landmarks.filter { checkLandmarkCoverage(it, nodes, rangePx, enableTerrainAttenuation, selectedMapStyle) != null }

                                        when {
                                            acInRange -> {
                                                Icon(Icons.Default.Check, contentDescription = "Direct", tint = Color(0xFF26A69A), modifier = Modifier.size(16.dp))
                                                Text("A-C 직접 연결됨", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF26A69A))
                                            }
                                            abInRange && bcInRange -> {
                                                if (currentBobMode == "POWER_SAVE") {
                                                    Icon(Icons.Default.Warning, contentDescription = "Mesh Relay Blocked", tint = Color(0xFFFFB74D), modifier = Modifier.size(16.dp))
                                                    Text("Bob이 절전 상태", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFFFB74D))
                                                } else {
                                                    Icon(Icons.Default.Check, contentDescription = "Mesh Relay OK", tint = Color(0xFF42A5F5), modifier = Modifier.size(16.dp))
                                                    Text("중계 완료: A─>B─>C", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF42A5F5))
                                                }
                                            }
                                            else -> {
                                                Icon(Icons.Default.Warning, contentDescription = "Out of range", tint = Color(0xFFEF5350), modifier = Modifier.size(16.dp))
                                                Text("통신 두절 상태", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFEF5350))
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "📍 대피소: ${coveredList.size}/${landmarks.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (coveredList.size == landmarks.size) Color(0xFF26A69A) else Color(0xFFFFB74D)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Controls & Message Input & Logs Panel Stack
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "⚙️ 가상 무선 전파 범위 및 로컬 지도",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "반경: ${transmissionRange.toInt()} dp",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(100.dp)
                            )
                            Slider(
                                value = transmissionRange,
                                onValueChange = { viewModel.setMeshTransmissionRange(it) },
                                valueRange = 100f..350f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "💾 캐시 지도 선택 (Offline Map Data)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("🏢 시가지", "⛰️ 지형", "🧭 전술").forEachIndexed { index, name ->
                                val selected = selectedMapStyle == index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { viewModel.setSelectedMapStyle(index) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setEnableTerrainAttenuation(!enableTerrainAttenuation) }
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "terrain_interference",
                                tint = if (enableTerrainAttenuation) Color(0xFFFFB74D) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "지형/장애물 전파 감쇄 적용",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Switch(
                                checked = enableTerrainAttenuation,
                                onCheckedChange = { viewModel.setEnableTerrainAttenuation(it) }
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "✉️ 종단간 암호화(E2EE) 홉 패킷 송신 (Node A ──> C)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = messageText,
                                onValueChange = { messageText = it },
                                placeholder = { Text("메시지 입력...") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                            Button(
                                onClick = {
                                    if (messageText.isNotBlank()) {
                                        viewModel.sendMeshMessage(messageText)
                                        messageText = ""
                                    }
                                },
                                enabled = messageText.isNotBlank() && transmissionState == null,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("전송", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Real-time Routing Path Dashboard for Portrait
                MeshPathVisualizationDashboard(
                    nodes = nodes,
                    transmissionRange = transmissionRange,
                    currentRelayMode = currentRelayMode,
                    currentBobMode = currentBobMode,
                    activeTransmission = transmissionState,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Tab Headers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        ) {
                            listOf("실시간 로그", "A 송신함", "C 수신함").forEachIndexed { index, title ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedNodeTab = index }
                                        .background(
                                            if (selectedNodeTab == index) MaterialTheme.colorScheme.surface
                                            else Color.Transparent
                                        )
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selectedNodeTab == index) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selectedNodeTab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Tab Contents
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(8.dp)
                        ) {
                            when (selectedNodeTab) {
                                0 -> {
                                    if (meshLogs.isEmpty()) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(
                                                "메시지를 전송하여 E2EE 암호화 홉 전송을 실행해 보세요.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(meshLogs.reversed()) { log ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(
                                                            when (log.type) {
                                                                io.github.jeiel85.offlinechat.network.LogType.CRYPTO -> Color(0x0FFF9800)
                                                                io.github.jeiel85.offlinechat.network.LogType.TRANSMIT -> Color(0x0F2196F3)
                                                                io.github.jeiel85.offlinechat.network.LogType.SUCCESS -> Color(0x0F4CAF50)
                                                                else -> Color.Transparent
                                                            }
                                                        )
                                                        .padding(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val icon = when (log.type) {
                                                        io.github.jeiel85.offlinechat.network.LogType.CRYPTO -> "🔐"
                                                        io.github.jeiel85.offlinechat.network.LogType.TRANSMIT -> "📡"
                                                        io.github.jeiel85.offlinechat.network.LogType.SUCCESS -> "✅"
                                                        else -> "ℹ️"
                                                    }
                                                    Text(icon, modifier = Modifier.padding(end = 6.dp), fontSize = 11.sp)
                                                    Text(
                                                        text = log.message,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontSize = 11.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = when (log.type) {
                                                            io.github.jeiel85.offlinechat.network.LogType.CRYPTO -> Color(0xFFE65100)
                                                            io.github.jeiel85.offlinechat.network.LogType.TRANSMIT -> Color(0xFF0D47A1)
                                                            io.github.jeiel85.offlinechat.network.LogType.SUCCESS -> Color(0xFF1B5E20)
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                1 -> {
                                    if (nodeAMessages.isEmpty()) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("A의 송신함이 비어 있습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(nodeAMessages) { msg ->
                                                Card(
                                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                ) {
                                                    Column(modifier = Modifier.padding(8.dp)) {
                                                        Text("최종 목적지: C (Chloe)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                        Text("평문: ${msg.decryptedText}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                                                        Text("AES Key:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                        Text(msg.encryptedAesKey, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("암호문:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                        Text(msg.encryptedData.take(50) + "...", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                2 -> {
                                    if (nodeCMessages.isEmpty()) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("C의 보안 수신함이 비어 있습니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                                        }
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(nodeCMessages) { msg ->
                                                Card(
                                                    colors = CardDefaults.cardColors(containerColor = Color(0x1026A69A)),
                                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x3026A69A))
                                                ) {
                                                    Column(modifier = Modifier.padding(8.dp)) {
                                                        Text("송신처: Node A", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                        Text("해독 메시지: ${msg.decryptedText}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(vertical = 2.dp))
                                                        Text("거쳐온 경로: ${msg.path.joinToString(" ─> ")}", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MeshPathVisualizationDashboard(
    nodes: List<io.github.jeiel85.offlinechat.network.MeshNode>,
    transmissionRange: Float,
    currentRelayMode: String,
    currentBobMode: String,
    activeTransmission: io.github.jeiel85.offlinechat.network.MeshSimulationEngine.TransmissionState?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val nodeA = nodes.find { it.id == "node_a" }
    val nodeB = nodes.find { it.id == "node_b" }
    val nodeC = nodes.find { it.id == "node_c" }

    if (nodeA == null || nodeB == null || nodeC == null) return

    val distAB = kotlin.math.sqrt((nodeA.x - nodeB.x) * (nodeA.x - nodeB.x) + (nodeA.y - nodeB.y) * (nodeA.y - nodeB.y))
    val distBC = kotlin.math.sqrt((nodeB.x - nodeC.x) * (nodeB.x - nodeC.x) + (nodeB.y - nodeC.y) * (nodeB.y - nodeC.y))
    val distAC = kotlin.math.sqrt((nodeA.x - nodeC.x) * (nodeA.x - nodeC.x) + (nodeA.y - nodeC.y) * (nodeA.y - nodeC.y))
    val rangePx = with(density) { transmissionRange.dp.toPx() }

    val abInRange = distAB <= rangePx
    val bcInRange = distBC <= rangePx
    val acInRange = distAC <= rangePx

    val isDirect = acInRange
    val isRelayPossible = !isDirect && abInRange && bcInRange
    val isBobBlocking = isRelayPossible && currentBobMode == "POWER_SAVE"
    val isDisconnected = !isDirect && !isRelayPossible

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🌐 실시간 메쉬 네트워크 경로 시각화 대시보드",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                // Current Route Status badge
                val statusText = when {
                    isDirect -> "🟢 최적 직접 경로 연결됨"
                    isBobBlocking -> "🔴 중계 거부됨 (Bob 절전)"
                    isRelayPossible -> if (currentBobMode == "BALANCED") "🟡 균형 중계 중 (1.5s 지연)" else "🟢 최적 릴레이 중계됨"
                    else -> "❌ 네트워크 경로 단절"
                }
                val statusColor = when {
                    isDirect -> Color(0xFFE8F5E9)
                    isBobBlocking -> Color(0xFFFFEBEE)
                    isRelayPossible -> if (currentBobMode == "BALANCED") Color(0xFFFFFDE7) else Color(0xFFE8F5E9)
                    else -> Color(0xFFFFEBEE)
                }
                val statusTextColor = when {
                    isDirect -> Color(0xFF2E7D32)
                    isBobBlocking -> Color(0xFFC62828)
                    isRelayPossible -> if (currentBobMode == "BALANCED") Color(0xFFF57F17) else Color(0xFF2E7D32)
                    else -> Color(0xFFC62828)
                }

                Surface(
                    color = statusColor,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTextColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Visually rendered route path
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F111A).copy(alpha = 0.95f), shape = RoundedCornerShape(12.dp))
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Node A (나)
                NodeBadge(
                    nodeName = "A (나)",
                    batteryText = "내 기기",
                    batteryIcon = "📱",
                    isActive = true,
                    nodeColor = MaterialTheme.colorScheme.primaryContainer,
                    nodeTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                )

                // Arrow from A to C / B
                if (isDirect) {
                    // Direct Link to C
                    RouteArrow(
                        text = "직접 무선망",
                        subtext = "${(distAC / 10).toInt()}m",
                        isOptimal = true,
                        isActive = activeTransmission != null
                    )

                    // Node C (Chloe)
                    NodeBadge(
                        nodeName = "C (Chloe)",
                        batteryText = "수신처",
                        batteryIcon = "🔒",
                        isActive = true,
                        nodeColor = MaterialTheme.colorScheme.tertiaryContainer,
                        nodeTextColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                } else {
                    // Path A to B
                    RouteArrow(
                        text = if (abInRange) "무선 연결" else "도달 불가",
                        subtext = "${(distAB / 10).toInt()}m",
                        isOptimal = abInRange,
                        isActive = activeTransmission != null && activeTransmission.fromNodeId == "node_a"
                    )

                    // Node B (Bob)
                    val bobBatteryStateText = when (currentBobMode) {
                        "HIGH" -> "⚡ 고성능"
                        "BALANCED" -> "🔋 균형"
                        else -> "🔕 초절전"
                    }
                    NodeBadge(
                        nodeName = "B (Bob)",
                        batteryText = bobBatteryStateText,
                        batteryIcon = if (currentBobMode == "HIGH") "⚡" else if (currentBobMode == "BALANCED") "🔋" else "🪫",
                        isActive = abInRange && bcInRange && currentBobMode != "POWER_SAVE",
                        nodeColor = MaterialTheme.colorScheme.secondaryContainer,
                        nodeTextColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )

                    // Path B to C
                    RouteArrow(
                        text = if (bcInRange && currentBobMode != "POWER_SAVE") "릴레이 중계" else if (currentBobMode == "POWER_SAVE" && bcInRange) "중계 차단" else "도달 불가",
                        subtext = "${(distBC / 10).toInt()}m",
                        isOptimal = bcInRange && currentBobMode != "POWER_SAVE",
                        isActive = activeTransmission != null && activeTransmission.fromNodeId == "node_b"
                    )

                    // Node C (Chloe)
                    NodeBadge(
                        nodeName = "C (Chloe)",
                        batteryText = "최종 목적지",
                        batteryIcon = "🔒",
                        isActive = abInRange && bcInRange && currentBobMode != "POWER_SAVE",
                        nodeColor = MaterialTheme.colorScheme.tertiaryContainer,
                        nodeTextColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Active transmission progress / hint section
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeTransmission != null) {
                        CircularProgressIndicator(
                            progress = { activeTransmission.currentProgress },
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "📡 전송 트래픽 감지: ${activeTransmission.description}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = if (isDisconnected) "⚠️ 네트워크 단절 상태: 기기를 드래그하여 연결 범위를 복구하세요."
                                   else if (isBobBlocking) "⚠️ Bob이 초절전 모드입니다. 다른 사용자의 메시지를 중계하지 않습니다."
                                   else "💡 홉 바이 홉 전송 준비 완료. 상단 입력창에 글을 작성해 전송해보세요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDisconnected || isBobBlocking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NodeBadge(
    nodeName: String,
    batteryText: String,
    batteryIcon: String,
    isActive: Boolean,
    nodeColor: Color,
    nodeTextColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = if (isActive) nodeColor else Color.DarkGray,
            shape = RoundedCornerShape(12.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.size(width = 86.dp, height = 48.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(4.dp)
            ) {
                Text(
                    text = nodeName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) nodeTextColor else Color.LightGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(batteryIcon, fontSize = 10.sp)
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = batteryText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isActive) nodeTextColor.copy(alpha = 0.8f) else Color.LightGray.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
fun RouteArrow(
    text: String,
    subtext: String,
    isOptimal: Boolean,
    isActive: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.sp,
            color = if (isActive) MaterialTheme.colorScheme.primary 
                    else if (isOptimal) Color(0xFF66BB6A) 
                    else Color(0xFFEF5350),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isActive) "⚡ ──> ⚡" else if (isOptimal) "──────>" else "── X ──",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.ExtraBold,
            color = if (isActive) MaterialTheme.colorScheme.primary 
                    else if (isOptimal) Color(0xFF66BB6A) 
                    else Color(0xFFEF5350),
        )
        Text(
            text = subtext,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.sp,
            color = Color.Gray
        )
    }
}

@Composable
fun LocalSearchCard(
    searchQuery: String,
    isSearching: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search icon",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "대화 메시지 검색 (Local Search)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.weight(1f))
                if (isSearching) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("메시지 또는 키워드 입력...", style = MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("local_search_input"),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun SearchResultItem(
    message: MessageEntity,
    peersList: List<PeerEntity>,
    myId: String,
    onClick: () -> Unit
) {
    val chatRoomName = if (message.chatId == "group_chat") {
        "👥 전체 그룹 채팅"
    } else {
        val peer = peersList.find { it.id == message.chatId }
        "👤 ${peer?.displayName ?: message.chatId}"
    }

    val senderName = if (message.senderId == myId) {
        "나"
    } else {
        val peer = peersList.find { it.id == message.senderId }
        peer?.displayName ?: message.senderId
    }

    val timeStr = remember(message.timestamp) {
        val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
        sdf.format(java.util.Date(message.timestamp))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("search_result_item"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = chatRoomName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$senderName: ${message.decryptedText}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
