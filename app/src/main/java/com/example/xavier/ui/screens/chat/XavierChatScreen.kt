package com.example.xavier.ui.screens.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
                aiEngine = DependencyProvider.getAiRouter(),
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

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(horizontal = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(NeonCyan),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SmartToy,
                        contentDescription = "XAVIER AI",
                        tint = OledBlack,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "XAVIER ASSISTANT",
                        style = Typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = if (uiState.isAiThinking) "Processing query..." else "Hybrid AI Gateway Ready",
                        style = Typography.labelSmall,
                        color = if (uiState.isAiThinking) NeonYellow else AccentCyan
                    )
                }
            }
            XavierStatusBadge(
                statusText = "HYBRID ROUTER",
                badgeColor = NeonCyan
            )
        }

        // Message Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(uiState.messages, key = { it.id }) { msg ->
                ChatBubble(msg, onCheckChange = { checklistItemId ->
                    actualViewModel.toggleChecklistItem(msg.id, checklistItemId)
                })
            }
        }

        // Live Cognitive Reasoning Trace (ReAct Agent Steps)
        if (uiState.latestReasoningSteps.isNotEmpty() || uiState.isAiThinking) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = SurfaceDark.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (uiState.isAiThinking) "● REASONING IN PROGRESS..." else "● REASONING TRACE (ReAct Steps)",
                            style = Typography.labelSmall,
                            color = if (uiState.isAiThinking) NeonYellow else AccentCyan,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.isAiThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = NeonYellow,
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    if (uiState.latestReasoningSteps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        uiState.latestReasoningSteps.takeLast(3).forEach { step ->
                            Text(
                                text = "[Step ${step.stepIndex}] ${step.actionName ?: "THINK"}: ${step.thought}",
                                style = Typography.bodySmall,
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                            if (step.observation != null) {
                                Text(
                                    text = "  ↳ Observation: ${step.observation.take(90)}",
                                    style = Typography.bodySmall,
                                    color = NeonCyan,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Suggestion Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val suggestions = listOf("Explain", "Summarize", "Plan", "Code")
            suggestions.forEach { suggestion ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceBorderDark,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable {
                        actualViewModel.onSuggestionClicked(suggestion)
                    }
                ) {
                    Text(
                        text = suggestion,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = Typography.labelMedium,
                        color = NeonCyan
                    )
                }
            }
        }

        // Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = { actualViewModel.onInputTextChanged(it) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask XAVIER or pick prompt...", color = TextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = SurfaceBorderDark,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark
                ),
                shape = RoundedCornerShape(24.dp),
                trailingIcon = {
                    IconButton(onClick = {
                        val hasAudioPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasAudioPermission) {
                            actualViewModel.toggleVoiceListening()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Icon(
                            imageVector = if (uiState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Toggle Mic",
                            tint = if (uiState.isListening) NeonRed else NeonCyan
                        )
                    }
                }
            )

            IconButton(
                onClick = { actualViewModel.sendMessage() },
                modifier = Modifier
                    .size(52.dp)
                    .background(NeonCyan, CircleShape)
                    .border(1.dp, NeonCyan, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = OledBlack
                )
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    onCheckChange: (String) -> Unit
) {
    val isUser = message.sender == MessageSender.USER
    val isSystem = message.sender == MessageSender.SYSTEM
    val boxAlignment = when {
        isUser -> Alignment.CenterEnd
        isSystem -> Alignment.Center
        else -> Alignment.CenterStart
    }

    val bubbleColor = when {
        isUser -> SurfaceVariantDark
        isSystem -> SurfaceDark
        else -> SurfaceBorderDark
    }

    val borderColor = when {
        isUser -> AccentCyan
        isSystem -> NeonYellow
        else -> NeonCyan
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        contentAlignment = boxAlignment
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .padding(horizontal = 4.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Text(
                        text = if (isSystem) "SYSTEM PROMPT" else "XAVIER AI",
                        style = Typography.labelSmall,
                        color = if (isSystem) NeonYellow else NeonCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Text(
                    text = message.text,
                    style = Typography.bodyLarge,
                    color = TextPrimary
                )

                if (message.checklistItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "STUDY CHECKLIST:",
                        style = Typography.labelSmall,
                        color = AccentCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    message.checklistItems.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCheckChange(item.id) }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (item.isChecked) NeonGreen else Color.Transparent)
                                    .border(1.5.dp, if (item.isChecked) NeonGreen else NeonCyan, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.isChecked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Checked",
                                        tint = OledBlack,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item.title,
                                style = Typography.bodyMedium.copy(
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
