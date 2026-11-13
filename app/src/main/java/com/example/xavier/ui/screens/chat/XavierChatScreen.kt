package com.example.xavier.ui.screens.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.data.DependencyProvider
import com.example.xavier.data.RepositoryProvider
import com.example.xavier.data.models.ChatMessage
import com.example.xavier.data.models.MessageSender
import com.example.xavier.ui.theme.*

// Visual Design Tokens matching the reference image exactly
private val EmeraldBgTop = Color(0xFF0A221C)
private val EmeraldBgMid = Color(0xFF071915)
private val EmeraldBgBottom = Color(0xFF040E0C)

private val EmeraldCardBg = Color(0xFF0F2620)
private val EmeraldCardBorder = Color(0xFF194035)
private val UserBubbleBg = Color(0xFF163C33)

private val LuminousMintGlow = Color(0xFF2DE2B6)
private val BrightMintAccent = Color(0xFF4EEDB2)
private val PulsePillBg = Color(0xFF19483C)
private val HeaderCircleBtnBg = Color(0xFF132F27)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XavierChatScreen(
    viewModel: ChatViewModel? = null
) {
    val context = LocalContext.current
    val actualViewModel: ChatViewModel = viewModel ?: viewModel(
        factory = remember(context) {
            ChatViewModelFactory(
                conversationRepository = RepositoryProvider.getConversationRepository(context),
                memoryRepository = RepositoryProvider.getMemoryRepository(context),
                aiEngine = DependencyProvider.getAiRouter(context),
                voiceController = DependencyProvider.getVoiceController(context),
                cognitiveLoop = DependencyProvider.getCognitiveLoop(context)
            )
        }
    )
    val uiState by actualViewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            actualViewModel.toggleVoiceListening()
        }
    }

    val mediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val typeStr = context.contentResolver.getType(it) ?: "media/file"
            val mimeCategory = when {
                typeStr.startsWith("image/") -> "image"
                typeStr.startsWith("video/") -> "video"
                else -> "file"
            }
            val fileName = it.lastPathSegment?.substringAfterLast('/') ?: "Attachment"
            actualViewModel.setAttachment(it.toString(), mimeCategory, fileName)
        }
    }

    val lastMessageText = uiState.messages.lastOrNull()?.text
    LaunchedEffect(uiState.messages.size, lastMessageText, uiState.isAiThinking) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(EmeraldBgTop, EmeraldBgMid, EmeraldBgBottom)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // 1. TOP HEADER (Matching reference image: Menu button | Glowing Pulse Pill | New Chat button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Circular frosted glass menu button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(HeaderCircleBtnBg)
                        .border(1.dp, EmeraldCardBorder, CircleShape)
                        .clickable { actualViewModel.clearChatHistory() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Menu",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Center: Glowing emerald pill "✦ Get pulse"
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PulsePillBg,
                    border = BorderStroke(1.dp, LuminousMintGlow.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .height(38.dp)
                        .clickable { actualViewModel.regenerateLastResponse() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Pulse",
                            tint = LuminousMintGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Get pulse",
                            style = Typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            fontSize = 13.sp
                        )
                    }
                }

                // Right: Circular frosted glass new chat button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(HeaderCircleBtnBg)
                        .border(1.dp, EmeraldCardBorder, CircleShape)
                        .clickable { actualViewModel.clearChatHistory() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = "New Chat",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 2. CONVERSATION STREAM OR GREETING STATE
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = if (uiState.messages.isEmpty() || (uiState.messages.size == 1 && uiState.messages[0].sender == MessageSender.SYSTEM)) {
                    Alignment.Center
                } else {
                    Alignment.TopStart
                }
            ) {
                if (uiState.messages.isEmpty() || (uiState.messages.size == 1 && uiState.messages[0].sender == MessageSender.SYSTEM)) {
                    // Minimalist Greeting Screen (Matching left screenshot: "Hello, I'm LuminAI / How can I help you today?")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 60.dp)
                    ) {
                        Text(
                            text = "Hello, I'm XAVIER",
                            style = Typography.headlineMedium.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "How can I help you today?",
                            style = Typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                color = TextMuted
                            )
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)
                    ) {
                        items(uiState.messages, key = { it.id }) { msg ->
                            ModernLuminChatBubble(
                                message = msg,
                                onCheckChange = { checklistItemId ->
                                    actualViewModel.toggleChecklistItem(msg.id, checklistItemId)
                                },
                                onEditClicked = {
                                    actualViewModel.onInputTextChanged(msg.text)
                                }
                            )
                        }
                    }
                }
            }

            // 3. LIVE COGNITIVE REASONING TRACE (ReAct Agent Steps)
            if (uiState.latestReasoningSteps.isNotEmpty() || uiState.isAiThinking) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCardBg.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, LuminousMintGlow.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (uiState.isAiThinking) "✦ REASONING IN PROGRESS..." else "✦ COGNITIVE REASONING TRACE",
                                style = Typography.labelSmall,
                                color = if (uiState.isAiThinking) NeonYellow else LuminousMintGlow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            if (uiState.isAiThinking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = LuminousMintGlow,
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        if (uiState.latestReasoningSteps.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            uiState.latestReasoningSteps.takeLast(2).forEach { step ->
                                Text(
                                    text = "[Step ${step.stepIndex}] ${step.actionName ?: "THINK"}: ${step.thought}",
                                    style = Typography.bodySmall,
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                                if (step.observation != null) {
                                    Text(
                                        text = "  ↳ Observation: ${step.observation.take(80)}",
                                        style = Typography.bodySmall,
                                        color = BrightMintAccent,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. PRE-PROMPT FEATURE TOGGLE OPTIONS (Deep Think R1 | Search | Local AI | Vision Track)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPillChip(
                    icon = Icons.Rounded.Psychology,
                    label = "Deep Think (R1)",
                    isActive = uiState.isDeepThinkEnabled,
                    onClick = { actualViewModel.toggleDeepThink() }
                )
                FilterPillChip(
                    icon = Icons.Rounded.Language,
                    label = "Search",
                    isActive = uiState.isSearchEnabled,
                    onClick = { actualViewModel.toggleSearch() }
                )
                FilterPillChip(
                    icon = Icons.Rounded.Memory,
                    label = "Local AI",
                    isActive = uiState.isLocalAiOnly,
                    onClick = { actualViewModel.toggleLocalAi() }
                )
                FilterPillChip(
                    icon = Icons.Rounded.CenterFocusStrong,
                    label = "Vision Track",
                    isActive = uiState.isVisionTrackEnabled,
                    onClick = { actualViewModel.toggleVisionTrack() }
                )
            }

            // 4.5. ATTACHMENT PREVIEW BADGE (when a file/image/video is uploaded)
            if (uiState.attachedUri != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldCardBg,
                    border = BorderStroke(1.dp, LuminousMintGlow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (uiState.attachedType) {
                                    "image" -> Icons.Rounded.Image
                                    "video" -> Icons.Rounded.Videocam
                                    else -> Icons.Rounded.Description
                                },
                                contentDescription = "Attached File",
                                tint = LuminousMintGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.attachedName ?: "Attachment",
                                style = Typography.bodyMedium.copy(fontSize = 13.sp, color = TextPrimary)
                            )
                        }
                        IconButton(
                            onClick = { actualViewModel.clearAttachment() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove Attachment",
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 5. SIGNATURE FLOATING INPUT CAPSULE & STANDALONE MIC BUTTON
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Unified Input Capsule (with inside + button and slanted send airplane button)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp, max = 120.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = EmeraldCardBg,
                    border = BorderStroke(1.dp, EmeraldCardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Attachment "+" button (Launches File / Image / Video Picker)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { mediaLauncher.launch("*/*") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add Attachment",
                                tint = LuminousMintGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Text Field
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (uiState.inputText.isEmpty()) {
                                Text(
                                    text = "What is web3?",
                                    style = Typography.bodyLarge.copy(color = TextMuted, fontSize = 15.sp)
                                )
                            }
                            BasicTextField(
                                value = uiState.inputText,
                                onValueChange = { actualViewModel.onInputTextChanged(it) },
                                textStyle = TextStyle(
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                maxLines = 4,
                                cursorBrush = SolidColor(LuminousMintGlow),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Send or Stop Generation Button
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (uiState.isAiThinking) DeepBlack else PulsePillBg)
                                .border(1.dp, if (uiState.isAiThinking) NeonRed.copy(alpha = 0.6f) else LuminousMintGlow.copy(alpha = 0.4f), CircleShape)
                                .clickable {
                                    if (uiState.isAiThinking) {
                                        actualViewModel.stopGeneration()
                                    } else {
                                        actualViewModel.sendMessage()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.isAiThinking) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop",
                                    tint = NeonRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    tint = LuminousMintGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Standalone Circular Mic Button
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(HeaderCircleBtnBg)
                        .border(1.dp, if (uiState.isListening) NeonRed else EmeraldCardBorder, CircleShape)
                        .clickable {
                            val hasAudioPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED

                            if (hasAudioPermission) {
                                actualViewModel.toggleVoiceListening()
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (uiState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Voice Input",
                        tint = if (uiState.isListening) NeonRed else TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Filter Chip matching the reference image's sleek dark pill buttons.
 * Supports active feature mode toggle styling.
 */
@Composable
private fun FilterPillChip(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = if (isActive) PulsePillBg else EmeraldCardBg
    val borderColor = if (isActive) LuminousMintGlow else EmeraldCardBorder
    val iconTint = if (isActive) BrightMintAccent else LuminousMintGlow
    val textColor = if (isActive) TextPrimary else TextSecondary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .height(36.dp)
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = Typography.labelMedium,
                color = textColor,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp
            )
        }
    }
}

/**
 * Modern Chat Bubble matching the reference screenshots.
 * User: right-aligned dark-teal rounded container with edit pencil icon.
 * AI: left-aligned with circular glowing mint emblem, dark frosted bubble,
 * and visual media cards when relevant.
 */
@Composable
fun ModernLuminChatBubble(
    message: ChatMessage,
    onCheckChange: (String) -> Unit,
    onEditClicked: () -> Unit = {}
) {
    val isUser = message.sender == MessageSender.USER
    val isSystem = message.sender == MessageSender.SYSTEM

    val isMediaMessage = !isUser && (
            message.text.contains("star", ignoreCase = true) ||
            message.text.contains("sky", ignoreCase = true) ||
            message.text.contains("image", ignoreCase = true) ||
            message.text.contains("firework", ignoreCase = true) ||
            message.text.contains("visual", ignoreCase = true)
    )

    if (isUser) {
        // User Message Row: [Edit Icon] [Bubble]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Subtle Edit Icon
            IconButton(
                onClick = onEditClicked,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit message",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                color = UserBubbleBg,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (message.attachmentUri != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x33000000))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = when (message.attachmentType) {
                                    "image" -> Icons.Rounded.Image
                                    "video" -> Icons.Rounded.Videocam
                                    else -> Icons.Rounded.Description
                                },
                                contentDescription = "Attached File",
                                tint = LuminousMintGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = message.attachmentName ?: "Attached File",
                                style = Typography.bodySmall.copy(fontSize = 12.sp, color = TextPrimary)
                            )
                        }
                    }
                    Text(
                        text = message.text,
                        style = Typography.bodyLarge.copy(fontSize = 15.sp, color = TextPrimary)
                    )
                }
            }
        }
    } else {
        // AI Message Row: [Avatar] [Bubble / Media Card]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            // Circular Glowing Mint Avatar
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(HeaderCircleBtnBg)
                    .border(1.dp, EmeraldCardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Adjust,
                    contentDescription = "XAVIER Emblem",
                    tint = LuminousMintGlow,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.widthIn(max = 300.dp)) {
                // If visual media card:
                if (isMediaMessage) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = EmeraldCardBg,
                        border = BorderStroke(1.dp, EmeraldCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            // Media Canvas / Visual Display
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF1E3A2F),
                                                Color(0xFF0E221C),
                                                Color(0xFF030A08)
                                            )
                                        )
                                    )
                            ) {
                                // Floating Top Action Icons
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x88000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FileDownload,
                                            contentDescription = "Download",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x88000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Options",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                // Centered Sci-Fi / Visual Particle Burst
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Visual Spark",
                                    tint = LuminousMintGlow.copy(alpha = 0.8f),
                                    modifier = Modifier.size(48.dp).align(Alignment.Center)
                                )

                                // Carousel Dots Indicator (•••••)
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    repeat(5) { idx ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (idx == 0) 6.dp else 4.dp)
                                                .clip(CircleShape)
                                                .background(if (idx == 0) LuminousMintGlow else Color(0x66FFFFFF))
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = message.text,
                                style = Typography.bodyMedium.copy(fontSize = 14.sp, color = TextPrimary)
                            )
                        }
                    }
                } else {
                    // Standard AI Text Bubble
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = EmeraldCardBg,
                        border = BorderStroke(1.dp, EmeraldCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (isSystem) {
                                Text(
                                    text = "SYSTEM GATEWAY",
                                    style = Typography.labelSmall.copy(color = NeonYellow, fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            Text(
                                text = message.text,
                                style = Typography.bodyLarge.copy(fontSize = 15.sp, color = TextPrimary)
                            )

                            if (message.checklistItems.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "STUDY CHECKLIST:",
                                    style = Typography.labelSmall.copy(color = LuminousMintGlow, fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                message.checklistItems.forEach { item ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onCheckChange(item.id) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (item.isChecked) LuminousMintGlow else Color.Transparent)
                                                .border(1.5.dp, if (item.isChecked) LuminousMintGlow else EmeraldCardBorder, RoundedCornerShape(4.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (item.isChecked) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Checked",
                                                    tint = PineBlack,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item.title,
                                            style = Typography.bodyMedium.copy(
                                                fontSize = 13.sp,
                                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (item.isChecked) TextMuted else TextPrimary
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
