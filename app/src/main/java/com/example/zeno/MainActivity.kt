package com.example.zeno

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zeno.core.MAState
import com.example.zeno.network.ConnectionStatus
import com.example.zeno.network.NetworkManager
import com.example.zeno.network.OmenResult
import com.example.zeno.settings.ConnectionMode
import com.example.zeno.settings.MASettings
import com.example.zeno.ui.MARobotFace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

// ============================================================
// CHAT MESSAGE MODEL
// ============================================================

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isFromUser: Boolean,
    val route: String? = null
)

// ============================================================
// MAIN ACTIVITY
// ============================================================

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ZenoTheme {
                ZenoApp()
            }
        }
    }
}

// ============================================================
// ZENO THEME
// ============================================================

@Composable
fun ZenoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Color(0xFF050810),
            surface = Color(0xFF0A1020),
            surfaceVariant = Color(0xFF111A2B),
            primary = Color(0xFF4F8CFF),
            secondary = Color(0xFF7C5CFF)
        ),
        content = content
    )
}

// ============================================================
// MAIN ZENO APP
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenoApp() {

    var inputText by remember { mutableStateOf("") }
    var maState by remember { mutableStateOf(MAState.IDLE) }
    var omenStatus by remember {
        mutableStateOf(ConnectionStatus.OFFLINE)
    }
    var showSettingsDialog by remember {
        mutableStateOf(false)
    }
    var isFaceMode by remember {
        mutableStateOf(false)
    }
    var latestReply by remember {
        mutableStateOf("")
    }
    var currentSessionId by remember {
        mutableStateOf(UUID.randomUUID().toString())
    }

    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // --------------------------------------------------------
    // NETWORK MANAGER
    // --------------------------------------------------------

    val networkManager = remember {
        NetworkManager()
    }

    // --------------------------------------------------------
    // OMEN HEALTH MONITOR
    // --------------------------------------------------------

    LaunchedEffect(Unit) {

        while (true) {

            val status = withContext(Dispatchers.IO) {
                networkManager.checkOmen()
            }

            omenStatus = status

            delay(10_000)
        }
    }

    // --------------------------------------------------------
    // MESSAGE HISTORY
    // --------------------------------------------------------

    var messages by remember {

        mutableStateOf(
            listOf(
                ChatMessage(
                    text = "Hello. I'm MA.",
                    isFromUser = false
                ),
                ChatMessage(
                    text = "Your intelligent personal assistant is ready.",
                    isFromUser = false
                )
            )
        )
    }

    // --------------------------------------------------------
    // AUTO SCROLL
    // --------------------------------------------------------

    LaunchedEffect(messages.size) {

        if (messages.isNotEmpty()) {

            val lastMessageIndex =
                6 + messages.lastIndex

            listState.animateScrollToItem(
                lastMessageIndex
            )
        }
    }

    // --------------------------------------------------------
    // ADD MESSAGE
    // --------------------------------------------------------

    fun addMessage(
        text: String,
        fromUser: Boolean,
        route: String? = null
    ) {
        messages = messages +
                ChatMessage(
                    text = text,
                    isFromUser = fromUser,
                    route = route
                )
    }

    // --------------------------------------------------------
    // CAPABILITY ACTIONS
    // --------------------------------------------------------

    fun handleAction(action: String) {

        when (action) {

            "Chat" -> {

                maState = MAState.LISTENING

                addMessage(
                    "Chat mode selected. You can talk to MA here.",
                    false
                )
            }

            "Voice" -> {

                maState = MAState.LISTENING

                addMessage(
                    "Voice interface selected. Voice integration will be connected here.",
                    false
                )
            }

            "Vision" -> {

                maState = MAState.THINKING

                addMessage(
                    "Vision system selected. Camera and gesture recognition will be connected here.",
                    false
                )
            }

            "Robot" -> {

                maState = MAState.WORKING

                addMessage(
                    "Robot control selected. ESP32 and robot telemetry will be connected here.",
                    false
                )
            }

            "PC" -> {

                maState = MAState.WORKING

                addMessage(
                    "PC control selected. Windows tools will be connected here.",
                    false
                )
            }

            "Coding" -> {

                maState = MAState.THINKING

                addMessage(
                    "Coding workspace selected. Multi-AI coding pipeline will be connected here.",
                    false
                )
            }

            "Files" -> {

                maState = MAState.WORKING

                addMessage(
                    "File management selected.",
                    false
                )
            }

            "Creative" -> {

                maState = MAState.THINKING

                addMessage(
                    "Creative workspace selected for presentations, images and documents.",
                    false
                )
            }
        }
    }

    // --------------------------------------------------------
    // SEND MESSAGE TO OMEN
    // --------------------------------------------------------

    fun sendMessage() {

        if (inputText.isBlank()) {
            return
        }

        val userMessage = inputText.trim()

        addMessage(
            text = userMessage,
            fromUser = true
        )

        inputText = ""

        maState = MAState.THINKING

        coroutineScope.launch {

            val result = withContext(Dispatchers.IO) {
                networkManager.sendToOmen(userMessage, currentSessionId)
            }

            when (result) {

                is OmenResult.Success -> {

                    if (result.sessionId != null) {
                        currentSessionId = result.sessionId
                    }

                    omenStatus = if (result.connectionType == "REMOTE") {
                        ConnectionStatus.CONNECTED_REMOTE
                    } else {
                        ConnectionStatus.CONNECTED_LAN
                    }

                    maState = when (result.route) {
                        "robot", "pc", "files", "coding", "system", "planner", "vision" ->
                            MAState.WORKING
                        else ->
                            MAState.COMPLETE
                    }

                    latestReply = result.reply

                    addMessage(
                        text = result.reply,
                        fromUser = false,
                        route = result.route
                    )

                    delay(3500)
                    if (maState == MAState.WORKING || maState == MAState.COMPLETE) {
                        maState = MAState.IDLE
                    }
                }

                is OmenResult.Error -> {

                    omenStatus = when {
                        result.isTimeout -> ConnectionStatus.TIMEOUT
                        result.isOffline -> ConnectionStatus.OFFLINE
                        else -> ConnectionStatus.SERVER_ERROR
                    }

                    maState =
                        MAState.ERROR

                    val errorText =
                        buildString {

                            append(
                                "I couldn't connect to OMEN. "
                            )

                            append(
                                result.message
                            )

                            if (result.statusCode != null) {

                                append(
                                    " (HTTP ${result.statusCode})"
                                )
                            }
                        }

                    addMessage(
                        text = errorText,
                        fromUser = false
                    )
                }
            }
        }
    }

    // --------------------------------------------------------
    // SETTINGS DIALOG
    // --------------------------------------------------------

    if (showSettingsDialog) {
        var tempLanUrl by remember { mutableStateOf(MASettings.LAN_BASE_URL) }
        var tempRemoteUrl by remember { mutableStateOf(MASettings.REMOTE_BASE_URL) }
        var tempApiKey by remember { mutableStateOf(MASettings.API_KEY) }
        var tempMode by remember { mutableStateOf(MASettings.CONNECTION_MODE) }

        AlertDialog(
            onDismissRequest = {
                showSettingsDialog = false
            },
            title = {
                Text(
                    text = "MA Network Settings",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Connection Strategy",
                        color = Color(0xFF4F8CFF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(ConnectionMode.AUTO, ConnectionMode.LAN_ONLY, ConnectionMode.REMOTE_ONLY).forEach { mode ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (tempMode == mode) Color(0xFF1F3B68) else Color(0xFF0F1724),
                                modifier = Modifier.clickable { tempMode = mode }
                            ) {
                                Text(
                                    text = mode.name,
                                    fontSize = 10.sp,
                                    color = if (tempMode == mode) Color(0xFF66D17A) else Color.Gray,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Local Wi-Fi / LAN Base URL",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = tempLanUrl,
                        onValueChange = { tempLanUrl = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF4F8CFF),
                            unfocusedBorderColor = Color(0xFF1A263D),
                            focusedContainerColor = Color(0xFF0A1020),
                            unfocusedContainerColor = Color(0xFF0A1020),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Tailscale / Remote URL",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = tempRemoteUrl,
                        onValueChange = { tempRemoteUrl = it },
                        placeholder = { Text("e.g. http://omen.tailnet.ts.net:8000", fontSize = 11.sp, color = Color.DarkGray) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF4F8CFF),
                            unfocusedBorderColor = Color(0xFF1A263D),
                            focusedContainerColor = Color(0xFF0A1020),
                            unfocusedContainerColor = Color(0xFF0A1020),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "API Key (Optional / Pre-shared)",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = tempApiKey,
                        onValueChange = { tempApiKey = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = { Text("Pre-shared key (kept confidential)", fontSize = 11.sp, color = Color.DarkGray) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF4F8CFF),
                            unfocusedBorderColor = Color(0xFF1A263D),
                            focusedContainerColor = Color(0xFF0A1020),
                            unfocusedContainerColor = Color(0xFF0A1020),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        MASettings.LAN_BASE_URL = tempLanUrl.trim()
                        MASettings.REMOTE_BASE_URL = tempRemoteUrl.trim()
                        MASettings.API_KEY = tempApiKey.trim()
                        MASettings.CONNECTION_MODE = tempMode
                        showSettingsDialog = false
                    }
                ) {
                    Text("Save", color = Color(0xFF4F8CFF))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSettingsDialog = false
                    }
                ) {
                    Text("Cancel", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF0E1626)
        )
    }

    // ========================================================
    // SCAFFOLD
    // ========================================================

    if (isFaceMode) {
        MARobotFace(
            state = maState,
            latestReply = latestReply,
            onFaceTap = { isFaceMode = false }
        )
    } else {
        Scaffold(

            containerColor =
                MaterialTheme.colorScheme.background,

            // ----------------------------------------------------
            // TOP BAR
        // ----------------------------------------------------

        topBar = {

            TopAppBar(

                title = {

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {

                        Box(

                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF4F8CFF),
                                            Color(0xFF7C5CFF)
                                        )
                                    )
                                ),

                            contentAlignment =
                                Alignment.Center
                        ) {

                            Text(
                                text = "MA",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Spacer(
                            modifier = Modifier.width(10.dp)
                        )

                        Column {

                            Text(
                                text = "MA",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Text(
                                text = "My Assistant",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                    }
                },

                actions = {

                    val badge =
                        when (omenStatus) {

                            ConnectionStatus.CONNECTED_LAN ->
                                Triple(
                                    "● ONLINE (LAN)",
                                    Color(0xFF10251A),
                                    Color(0xFF66D17A)
                                )

                            ConnectionStatus.CONNECTED_REMOTE ->
                                Triple(
                                    "● ONLINE (TAILSCALE)",
                                    Color(0xFF152238),
                                    Color(0xFF4F8CFF)
                                )

                            ConnectionStatus.OFFLINE ->
                                Triple(
                                    "● OFFLINE",
                                    Color(0xFF281E10),
                                    Color(0xFFFFB454)
                                )

                            ConnectionStatus.TIMEOUT ->
                                Triple(
                                    "● TIMEOUT",
                                    Color(0xFF332011),
                                    Color(0xFFFF9244)
                                )

                            ConnectionStatus.SERVER_ERROR ->
                                Triple(
                                    "● ERROR",
                                    Color(0xFF2B1515),
                                    Color(0xFFFF7373)
                                )
                        }

                    Surface(
                        shape =
                            RoundedCornerShape(20.dp),

                        color = badge.second
                    ) {

                        Text(
                            text = badge.first,

                            modifier = Modifier.padding(
                                horizontal = 12.dp,
                                vertical = 7.dp
                            ),

                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badge.third
                        )
                    }

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    Text(
                        text = "🤖",
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .clickable {
                                isFaceMode = true
                            },
                        fontSize = 20.sp
                    )

                    Text(
                        text = "⚙",

                        modifier = Modifier
                            .padding(end = 16.dp)
                            .clickable {
                                showSettingsDialog = true
                            },

                        fontSize = 22.sp,
                        color = Color.LightGray
                    )
                },

                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor =
                            Color(0xFF050810)
                    )
            )
        },

        // ----------------------------------------------------
        // BOTTOM INPUT
        // ----------------------------------------------------

        bottomBar = {

            Surface(

                color = Color(0xFF070C16),

                tonalElevation = 8.dp,

                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {

                Row(

                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 10.dp,
                            vertical = 10.dp
                        ),

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    OutlinedTextField(

                        value = inputText,

                        onValueChange = {
                            inputText = it
                        },

                        modifier = Modifier.weight(1f),

                        placeholder = {
                            Text(
                                text = "Ask MA anything...",
                                color = Color.Gray
                            )
                        },

                        shape =
                            RoundedCornerShape(28.dp),

                        singleLine = true,

                        colors =
                            OutlinedTextFieldDefaults.colors(

                                focusedBorderColor =
                                    Color(0xFF4F8CFF),

                                unfocusedBorderColor =
                                    Color(0xFF1A263D),

                                focusedContainerColor =
                                    Color(0xFF0A1020),

                                unfocusedContainerColor =
                                    Color(0xFF0A1020)
                            ),

                        keyboardOptions =
                            KeyboardOptions(
                                imeAction = ImeAction.Send
                            ),

                        keyboardActions =
                            KeyboardActions(
                                onSend = {
                                    sendMessage()
                                }
                            )
                    )

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    FloatingActionButton(

                        onClick = {
                            sendMessage()
                        },

                        containerColor =
                            Color(0xFF4F8CFF),

                        modifier =
                            Modifier.size(52.dp),

                        shape = CircleShape
                    ) {

                        Text(
                            text = "➤",
                            fontSize = 23.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

    ) { paddingValues ->

        LazyColumn(

            state = listState,

            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 14.dp),

            verticalArrangement =
                Arrangement.spacedBy(12.dp),

            contentPadding =
                PaddingValues(
                    top = 18.dp,
                    bottom = 18.dp
                )
        ) {

            item {
                MASphereSection(
                    state = maState,
                    onSphereTap = { isFaceMode = true }
                )
            }

            item {
                SmartRouterCard(
                    omenStatus = omenStatus
                )
            }

            item {

                Text(
                    text = "Capabilities",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            item {

                CapabilityGrid(
                    onAction = {
                        handleAction(it)
                    }
                )
            }

            item {

                SystemStatusCard(
                    omenStatus = omenStatus,
                    activeRoute = networkManager.lastActiveRoute,
                    latencyMs = networkManager.diagnostics.lastLatencyMs,
                    lastSuccessfulRoute = networkManager.diagnostics.lastSuccessfulRoute
                )
            }

            item {

                Text(
                    text = "Recent Conversation",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(
                messages,
                key = { it.id }
            ) { message ->

                MessageBubble(
                    message = message
                )
            }
        }
    }
}
}

// ============================================================
// MA SPHERE
// ============================================================

@Composable
fun MASphereSection(
    state: MAState,
    onSphereTap: () -> Unit = {}
) {

    val infiniteTransition =
        rememberInfiniteTransition(
            label = "ma_sphere"
        )

    val pulse by
    infiniteTransition.animateFloat(

        initialValue = 0.94f,

        targetValue = 1.06f,

        animationSpec =
            infiniteRepeatable(

                animation = tween(
                    durationMillis = 1800,
                    easing = FastOutSlowInEasing
                ),

                repeatMode =
                    RepeatMode.Reverse
            ),

        label = "pulse"
    )

    val rotation by
    infiniteTransition.animateFloat(

        initialValue = 0f,

        targetValue = 360f,

        animationSpec =
            infiniteRepeatable(

                animation = tween(
                    durationMillis = 9000
                ),

                repeatMode =
                    RepeatMode.Restart
            ),

        label = "rotation"
    )

    Column(

        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),

        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {

        Box(

            modifier = Modifier
                .size(250.dp)
                .rotate(rotation * 0.08f)
                .clickable { onSphereTap() },

            contentAlignment =
                Alignment.Center
        ) {

            Box(

                modifier = Modifier
                    .size((218f * pulse).dp)
                    .clip(CircleShape)

                    .background(

                        Brush.radialGradient(
                            listOf(
                                Color(0xFF4E82FF),
                                Color(0xFF22438C),
                                Color(0xFF0B1630),
                                Color(0xFF050810)
                            )
                        )
                    )

                    .border(

                        width = 2.dp,

                        color =
                            when (state) {

                                MAState.ERROR ->
                                    Color(0xFFFF6363)

                                MAState.THINKING ->
                                    Color(0xFF9F7CFF)

                                MAState.WORKING ->
                                    Color(0xFF52D7FF)

                                MAState.LISTENING ->
                                    Color(0xFF66D17A)

                                MAState.COMPLETE ->
                                    Color(0xFF66D17A)

                                MAState.IDLE ->
                                    Color(0xFF4F8CFF)
                            },

                        shape = CircleShape
                    ),

                contentAlignment =
                    Alignment.Center
            ) {

                Box(

                    modifier = Modifier
                        .size(145.dp)
                        .clip(CircleShape)
                        .background(
                            Color(0xFF0A142A)
                        )
                        .border(
                            width = 1.dp,
                            color = Color(0xFF7EA5FF),
                            shape = CircleShape
                        ),

                    contentAlignment =
                        Alignment.Center
                ) {

                    Text(
                        text = "MA",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA7C2FF)
                    )
                }
            }
        }

        Spacer(
            modifier = Modifier.height(2.dp)
        )

        Text(
            text = "MA Core",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(
            modifier = Modifier.height(4.dp)
        )

        Text(

            text =
                when (state) {

                    MAState.LISTENING ->
                        "Listening to you..."

                    MAState.THINKING ->
                        "Thinking..."

                    MAState.WORKING ->
                        "Working on your request..."

                    MAState.COMPLETE ->
                        "Task complete"

                    MAState.ERROR ->
                        "Connection problem"

                    MAState.IDLE ->
                        "What can I do for you?"
                },

            fontSize = 14.sp,
            color = Color.Gray
        )

        Spacer(
            modifier = Modifier.height(9.dp)
        )

        Surface(

            shape =
                RoundedCornerShape(20.dp),

            color =
                when (state) {

                    MAState.ERROR ->
                        Color(0xFF2B1515)

                    MAState.THINKING ->
                        Color(0xFF1F1635)

                    MAState.WORKING ->
                        Color(0xFF102733)

                    MAState.LISTENING ->
                        Color(0xFF10251A)

                    MAState.COMPLETE ->
                        Color(0xFF10251A)

                    MAState.IDLE ->
                        Color(0xFF0E2118)
                }
        ) {

            Text(

                text = "● ${state.name}",

                modifier = Modifier.padding(
                    horizontal = 15.dp,
                    vertical = 7.dp
                ),

                fontSize = 12.sp,

                color =
                    when (state) {

                        MAState.ERROR ->
                            Color(0xFFFF7373)

                        MAState.THINKING ->
                            Color(0xFFB89AFF)

                        MAState.WORKING ->
                            Color(0xFF52D7FF)

                        else ->
                            Color(0xFF66D17A)
                    }
            )
        }
    }
}

// ============================================================
// SMART ROUTER
// ============================================================

@Composable
fun SmartRouterCard(
    omenStatus: ConnectionStatus
) {

    Surface(

        modifier =
            Modifier.fillMaxWidth(),

        shape =
            RoundedCornerShape(20.dp),

        color =
            Color(0xFF0B1424)
    ) {

        Column(
            modifier =
                Modifier.padding(17.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Text(
                    text = "◈",
                    fontSize = 27.sp,
                    color = Color(0xFF70A0FF)
                )

                Spacer(
                    modifier = Modifier.width(12.dp)
                )

                Column(
                    modifier =
                        Modifier.weight(1f)
                ) {

                    Text(
                        text = "Smart Router",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Text(
                        text = "Automatically chooses the best AI, tool or device.",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }

                Surface(
                    shape =
                        RoundedCornerShape(15.dp),

                    color =
                        Color(0xFF102B22)
                ) {

                    Text(
                        text = "AUTO",

                        modifier =
                            Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 5.dp
                            ),

                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF66D17A)
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(12.dp)
            )

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(7.dp)
            ) {

                StatusChip(
                    name = "Local AI",
                    status = "READY"
                )

                StatusChip(
                    name = "OMEN",

                    status =
                        when (omenStatus) {

                            ConnectionStatus.CONNECTED_LAN ->
                                "LAN"

                            ConnectionStatus.CONNECTED_REMOTE ->
                                "REMOTE"

                            ConnectionStatus.OFFLINE ->
                                "OFFLINE"

                            ConnectionStatus.TIMEOUT ->
                                "TIMEOUT"

                            ConnectionStatus.SERVER_ERROR ->
                                "ERROR"
                        }
                )

                StatusChip(
                    name = "Tools",
                    status = "READY"
                )
            }
        }
    }
}

// ============================================================
// STATUS CHIP
// ============================================================

@Composable
fun StatusChip(
    name: String,
    status: String
) {

    val statusColor =
        when (status) {

            "CONNECTED",
            "READY" ->
                Color(0xFF9DBFFF)

            "OFFLINE" ->
                Color(0xFFFFB454)

            "ERROR" ->
                Color(0xFFFF7373)

            else ->
                Color(0xFF9DBFFF)
        }

    Surface(
        shape =
            RoundedCornerShape(12.dp),

        color =
            Color(0xFF111B2C)
    ) {

        Text(
            text = "$name • $status",

            modifier =
                Modifier.padding(
                    horizontal = 9.dp,
                    vertical = 6.dp
                ),

            fontSize = 9.sp,
            color = statusColor
        )
    }
}

// ============================================================
// CAPABILITY GRID
// ============================================================

@Composable
fun CapabilityGrid(
    onAction: (String) -> Unit
) {

    Column(
        verticalArrangement =
            Arrangement.spacedBy(9.dp)
    ) {

        Row(

            modifier =
                Modifier.fillMaxWidth(),

            horizontalArrangement =
                Arrangement.spacedBy(9.dp)
        ) {

            CapabilityCard(
                icon = "💬",
                title = "Chat",
                subtitle = "Talk with MA",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Chat")
            }

            CapabilityCard(
                icon = "🎙",
                title = "Voice",
                subtitle = "Speak naturally",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Voice")
            }

            CapabilityCard(
                icon = "👁",
                title = "Vision",
                subtitle = "Camera & AI",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Vision")
            }

            CapabilityCard(
                icon = "🤖",
                title = "Robot",
                subtitle = "Control & Monitor",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Robot")
            }
        }

        Row(

            modifier =
                Modifier.fillMaxWidth(),

            horizontalArrangement =
                Arrangement.spacedBy(9.dp)
        ) {

            CapabilityCard(
                icon = "💻",
                title = "PC",
                subtitle = "Apps & System",
                modifier = Modifier.weight(1f)
            ) {
                onAction("PC")
            }

            CapabilityCard(
                icon = "</>",
                title = "Coding",
                subtitle = "Build & Debug",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Coding")
            }

            CapabilityCard(
                icon = "📁",
                title = "Files",
                subtitle = "Manage Files",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Files")
            }

            CapabilityCard(
                icon = "🎨",
                title = "Creative",
                subtitle = "PPT / Images / Docs",
                modifier = Modifier.weight(1f)
            ) {
                onAction("Creative")
            }
        }
    }
}

// ============================================================
// CAPABILITY CARD
// ============================================================

@Composable
fun CapabilityCard(
    icon: String,
    title: String,
    subtitle: String,
    modifier: Modifier,
    onClick: () -> Unit
) {

    Surface(

        modifier = modifier
            .height(88.dp)
            .clickable {
                onClick()
            },

        shape =
            RoundedCornerShape(17.dp),

        color =
            Color(0xFF0D1626)
    ) {

        Column(

            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally,

            verticalArrangement =
                Arrangement.Center
        ) {

            Text(
                text = icon,
                fontSize = 20.sp
            )

            Spacer(
                modifier = Modifier.height(3.dp)
            )

            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Text(
                text = subtitle,
                fontSize = 8.sp,
                color = Color.Gray
            )
        }
    }
}

// ============================================================
// SYSTEM STATUS
// ============================================================

@Composable
fun SystemStatusCard(
    omenStatus: ConnectionStatus,
    activeRoute: String = "LAN",
    latencyMs: Long = 0L,
    lastSuccessfulRoute: String? = null
) {

    val status =
        when (omenStatus) {

            ConnectionStatus.CONNECTED_LAN ->
                "LAN Connected" to Color(0xFF66D17A)

            ConnectionStatus.CONNECTED_REMOTE ->
                "Tailscale Remote" to Color(0xFF4F8CFF)

            ConnectionStatus.OFFLINE ->
                "OMEN Offline" to Color(0xFFFFB454)

            ConnectionStatus.TIMEOUT ->
                "Connection Timeout" to Color(0xFFFF9244)

            ConnectionStatus.SERVER_ERROR ->
                "Connection Error" to Color(0xFFFF7373)
        }

    Surface(

        modifier =
            Modifier.fillMaxWidth(),

        shape =
            RoundedCornerShape(20.dp),

        color =
            Color(0xFF0B1424)
    ) {

        Column(
            modifier =
                Modifier.padding(16.dp)
        ) {

            Row(

                modifier =
                    Modifier.fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.SpaceBetween,

                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Text(
                    text = "System Status",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = status.first,
                    fontSize = 11.sp,
                    color = status.second
                )
            }

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            StatusRow(
                name = "Local AI",
                state = "Online"
            )

            StatusRow(
                name = "OMEN",
                state =
                    when (omenStatus) {

                        ConnectionStatus.CONNECTED_LAN ->
                            "LAN Connected"

                        ConnectionStatus.CONNECTED_REMOTE ->
                            "Tailscale Connected"

                        ConnectionStatus.OFFLINE ->
                            "Offline"

                        ConnectionStatus.TIMEOUT ->
                            "Timeout"

                        ConnectionStatus.SERVER_ERROR ->
                            "Error"
                    }
            )

            StatusRow(
                name = "Active Route",
                state = if (omenStatus.isConnected) activeRoute else "None"
            )

            if (latencyMs > 0L) {
                StatusRow(
                    name = "Latency",
                    state = "${latencyMs} ms"
                )
            }

            StatusRow(
                name = "Tailscale",
                state = if (omenStatus == ConnectionStatus.CONNECTED_REMOTE) "Active" else "Ready"
            )

            StatusRow(
                name = "Robot",
                state = "Standby"
            )
        }
    }
}

// ============================================================
// STATUS ROW
// ============================================================

@Composable
fun StatusRow(
    name: String,
    state: String
) {

    val stateColor =
        when (state) {

            "Connected",
            "Online",
            "Ready",
            "Standby" ->
                Color(0xFF66D17A)

            "Offline" ->
                Color(0xFFFFB454)

            "Error" ->
                Color(0xFFFF7373)

            else ->
                Color(0xFF66D17A)
        }

    Row(

        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),

        horizontalArrangement =
            Arrangement.SpaceBetween
    ) {

        Text(
            text = name,
            fontSize = 12.sp,
            color = Color.White
        )

        Text(
            text = "● $state",
            fontSize = 11.sp,
            color = stateColor
        )
    }
}

// ============================================================
// MESSAGE BUBBLE
// ============================================================

@Composable
fun MessageBubble(
    message: ChatMessage
) {

    Row(

        modifier =
            Modifier.fillMaxWidth(),

        horizontalArrangement =
            if (message.isFromUser)
                Arrangement.End
            else
                Arrangement.Start
    ) {

        Surface(

            shape =
                if (message.isFromUser) {

                    RoundedCornerShape(
                        18.dp,
                        18.dp,
                        4.dp,
                        18.dp
                    )

                } else {

                    RoundedCornerShape(
                        18.dp,
                        18.dp,
                        18.dp,
                        4.dp
                    )
                },

            color =
                if (message.isFromUser)
                    Color(0xFF2563EB)
                else
                    Color(0xFF121C2B),

            modifier =
                Modifier
                    .widthIn(max = 300.dp)
                    .padding(horizontal = 2.dp)
        ) {

            Column(
                modifier = Modifier.padding(14.dp)
            ) {
                if (!message.isFromUser && message.route != null && message.route != "chat") {
                    Text(
                        text = "⚙ ${message.route.uppercase()}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF70A0FF),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Text(
                    text = message.text,
                    fontSize = 14.sp,
                    color =
                        if (message.isFromUser)
                            Color.White
                        else
                            Color(0xFFE2E8F0),
                    lineHeight = 20.sp
                )
            }
        }
    }
}