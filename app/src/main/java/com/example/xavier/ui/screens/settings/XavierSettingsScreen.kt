package com.example.xavier.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.domain.engine.AiProviderMode
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.NeonGreen
import com.example.xavier.ui.theme.NeonPurple
import com.example.xavier.ui.theme.NeonRed
import com.example.xavier.ui.theme.NeonYellow
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.SurfaceVariantDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextPrimary
import com.example.xavier.ui.theme.TextSecondary
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierGlowCard
import com.example.xavier.ui.theme.XavierGlowingButton
import com.example.xavier.ui.theme.XavierStatusBadge
import com.example.xavier.ui.theme.glowingBorder
import java.util.Locale

@Composable
fun XavierSettingsScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val viewModel: SettingsViewModel = viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(context) as T
            }
        }
    )
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "SYSTEM CONFIG",
                        style = Typography.titleLarge,
                        color = TextSecondary
                    )
                    Text(
                        text = "XAVIER COMPANION PREFERENCES",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            XavierStatusBadge(
                statusText = uiState.systemStatus,
                badgeColor = NeonGreen
            )
        }

        // 0. Hybrid AI Engine & Gemini Router Section
        Text("HYBRID INTELLIGENCE & PROVIDER ROUTER", style = Typography.titleMedium, color = NeonCyan)
        HybridAiConfigCard(
            uiState = uiState,
            onModeSelected = { viewModel.updateAiProviderMode(it) },
            onApiKeyChanged = { viewModel.updateGeminiApiKey(it) },
            onModelNameChanged = { viewModel.updateGeminiModelName(it) },
            onToggleMemorySharing = { viewModel.toggleMemorySharingWithGemini(it) },
            onToggleCameraSharing = { viewModel.toggleCameraSharingWithCloud(it) }
        )

        // 1. Companion Personality Mode Selector
        Text("COMPANION PERSONALITY MODE", style = Typography.titleMedium, color = NeonPurple)
        PersonalitySelectorCard(
            selectedMode = uiState.personalityMode,
            onModeSelected = { viewModel.updatePersonalityMode(it) }
        )

        // 2. Voice & Speech Settings
        Text("VOICE & SPEECH SYNTHESIS", style = Typography.titleMedium, color = NeonCyan)
        VoiceSettingsCard(
            uiState = uiState,
            onToggleVoice = { viewModel.toggleVoiceFeedback(it) },
            onPitchChanged = { viewModel.updateVoicePitch(it) },
            onSpeedChanged = { viewModel.updateVoiceSpeed(it) }
        )

        // 3. Local AI Engine Config
        Text("LOCAL AI ENGINE & INFERENCE", style = Typography.titleMedium, color = CyberpunkBlue)
        LocalAiConfigCard(
            uiState = uiState,
            onModelSelected = { viewModel.updateAiModel(it) },
            onQuantSelected = { viewModel.updateQuantizationMode(it) },
            onMaxTokensChanged = { viewModel.updateMaxTokens(it.toInt()) }
        )

        // 4. Visual Effects & Theme Config
        Text("VISUAL EFFECTS & OLED THEME", style = Typography.titleMedium, color = NeonYellow)
        VisualEffectsCard(
            uiState = uiState,
            onToggleGlow = { viewModel.toggleGlowEffects(it) },
            onGlowIntensityChanged = { viewModel.updateGlowIntensity(it) },
            onToggleOled = { viewModel.toggleOledTrueBlack(it) }
        )

        // 5. Privacy & Diagnostics Section
        Text("PRIVACY & SYSTEM DIAGNOSTICS", style = Typography.titleMedium, color = NeonRed)
        PrivacyDiagnosticsCard(
            uiState = uiState,
            onToggleZeroCloud = { viewModel.toggleZeroCloudData(it) },
            onResetClicked = { viewModel.setResetConfirmDialogVisible(true) }
        )
    }

    // Reset Confirmation Dialog
    if (uiState.showResetConfirmDialog) {
        ResetDataConfirmationDialog(
            onDismiss = { viewModel.setResetConfirmDialogVisible(false) },
            onConfirm = { viewModel.resetAllData() }
        )
    }
}

@Composable
fun HybridAiConfigCard(
    uiState: SettingsUiState,
    onModeSelected: (AiProviderMode) -> Unit,
    onApiKeyChanged: (String) -> Unit,
    onModelNameChanged: (String) -> Unit,
    onToggleMemorySharing: (Boolean) -> Unit,
    onToggleCameraSharing: (Boolean) -> Unit
) {
    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = NeonCyan
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI PROVIDER MODE SELECTOR", style = Typography.labelSmall, color = NeonCyan)
            }

            // Provider Mode Selector Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiProviderMode.entries.forEach { mode ->
                    val isSelected = uiState.aiProviderMode == mode
                    val (label, badgeColor) = when (mode) {
                        AiProviderMode.LOCAL -> "LOCAL (Offline)" to NeonGreen
                        AiProviderMode.GEMINI -> "GEMINI (Online)" to NeonCyan
                        AiProviderMode.AUTO -> "AUTO (Smart Fallback)" to NeonPurple
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) badgeColor.copy(alpha = 0.25f) else SurfaceDark)
                            .border(1.dp, if (isSelected) badgeColor else SurfaceVariantDark, RoundedCornerShape(12.dp))
                            .clickable { onModeSelected(mode) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = Typography.labelSmall,
                            color = if (isSelected) badgeColor else TextMuted
                        )
                    }
                }
            }

            if (uiState.aiProviderMode == AiProviderMode.GEMINI || uiState.aiProviderMode == AiProviderMode.AUTO) {
                Spacer(modifier = Modifier.height(4.dp))

                // Gemini API Key Field
                Text("Gemini API Key (Development Personal Key):", style = Typography.labelSmall, color = TextMuted)
                OutlinedTextField(
                    value = uiState.geminiApiKey,
                    onValueChange = onApiKeyChanged,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Enter Google Gemini API Key...", color = TextMuted) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = SurfaceVariantDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = SurfaceDark,
                        unfocusedContainerColor = SurfaceDark
                    ),
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = NeonCyan)
                    }
                )

                // Gemini Model Identifier Field
                Text("Configurable Gemini Model:", style = Typography.labelSmall, color = TextMuted)
                val modelOptions = listOf("gemini-2.0-flash", "gemini-3.8-flash", "gemini-1.5-pro")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(modelOptions) { opt ->
                        val isSel = uiState.geminiModelName == opt
                        FilterChip(
                            selected = isSel,
                            onClick = { onModelNameChanged(opt) },
                            label = { Text(opt, style = Typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.4f),
                                selectedLabelColor = TextPrimary,
                                containerColor = SurfaceVariantDark,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                // Privacy Consents
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Share Memory Context with Gemini", style = Typography.bodyMedium, color = TextPrimary)
                        Text("Allows relevant local memory items in online prompts", style = Typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = uiState.allowMemorySharingWithGemini,
                        onCheckedChange = onToggleMemorySharing,
                        colors = SwitchDefaults.colors(checkedThumbColor = OledBlack, checkedTrackColor = NeonCyan)
                    )
                }
            }
        }
    }
}

@Composable
fun PersonalitySelectorCard(
    selectedMode: String,
    onModeSelected: (String) -> Unit
) {
    val modes = listOf(
        Triple("JARVIS Professional", "Formal, precise, analytical companion response style", NeonCyan),
        Triple("Cozmo Playful", "Playful, humorous, expressive robot behavior & audio", NeonPurple),
        Triple("Balanced Companion", "Balanced, friendly, adaptive hybrid intelligence", NeonGreen)
    )

    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = NeonPurple
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Face, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PERSONALITY PROFILE", style = Typography.labelSmall, color = NeonPurple)
            }

            modes.forEach { (modeTitle, desc, color) ->
                val isSelected = selectedMode == modeTitle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) color.copy(alpha = 0.2f) else SurfaceDark)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) color else SurfaceVariantDark,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onModeSelected(modeTitle) }
                        .padding(12.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(modeTitle, style = Typography.titleMedium, color = if (isSelected) color else TextPrimary)
                            if (isSelected) {
                                XavierStatusBadge(statusText = "ACTIVE", badgeColor = color)
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(desc, style = Typography.labelSmall, color = TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceSettingsCard(
    uiState: SettingsUiState,
    onToggleVoice: (Boolean) -> Unit,
    onPitchChanged: (Float) -> Unit,
    onSpeedChanged: (Float) -> Unit
) {
    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = NeonCyan
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("OFFLINE TTS SYNTHESIS ENGINE", style = Typography.labelSmall, color = NeonCyan)
                }
                XavierStatusBadge(statusText = uiState.ttsEngineStatus, badgeColor = NeonCyan)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Voice Feedback", style = Typography.titleMedium, color = TextPrimary)
                    Text("Spoken audio responses from companion", style = Typography.labelSmall, color = TextMuted)
                }
                Switch(
                    checked = uiState.isVoiceFeedbackEnabled,
                    onCheckedChange = onToggleVoice,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OledBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            if (uiState.isVoiceFeedbackEnabled) {
                // Pitch Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Pitch", style = Typography.bodyMedium, color = TextPrimary)
                        Text(String.format(Locale.US, "%.1fx", uiState.voicePitch), style = Typography.titleMedium, color = NeonCyan)
                    }
                    Slider(
                        value = uiState.voicePitch,
                        onValueChange = onPitchChanged,
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                    )
                }

                // Speed Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Speed Rate", style = Typography.bodyMedium, color = TextPrimary)
                        Text(String.format(Locale.US, "%.1fx", uiState.voiceSpeed), style = Typography.titleMedium, color = NeonCyan)
                    }
                    Slider(
                        value = uiState.voiceSpeed,
                        onValueChange = onSpeedChanged,
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                    )
                }
            }
        }
    }
}

@Composable
fun LocalAiConfigCard(
    uiState: SettingsUiState,
    onModelSelected: (String) -> Unit,
    onQuantSelected: (String) -> Unit,
    onMaxTokensChanged: (Float) -> Unit
) {
    val models = listOf("LiteRT-LM 1.5B", "LiteRT-LM 3B", "XAVIER-Local-7B-Quant")
    val quants = listOf("INT4 (Fastest)", "INT8 (Balanced)", "FP16 (High Precision)")

    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = CyberpunkBlue
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = CyberpunkBlue, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("LOCAL ON-DEVICE MODEL ENGINE", style = Typography.labelSmall, color = CyberpunkBlue)
            }

            Text("Select Local LLM Model:", style = Typography.labelSmall, color = TextMuted)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(models) { m ->
                    val isSelected = uiState.aiModelName == m
                    FilterChip(
                        selected = isSelected,
                        onClick = { onModelSelected(m) },
                        label = { Text(m, style = Typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberpunkBlue.copy(alpha = 0.4f),
                            selectedLabelColor = TextPrimary,
                            containerColor = SurfaceVariantDark,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Text("Quantization Mode:", style = Typography.labelSmall, color = TextMuted)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quants) { q ->
                    val isSelected = uiState.quantizationMode == q
                    FilterChip(
                        selected = isSelected,
                        onClick = { onQuantSelected(q) },
                        label = { Text(q, style = Typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberpunkBlue.copy(alpha = 0.4f),
                            selectedLabelColor = TextPrimary,
                            containerColor = SurfaceVariantDark,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            // Max Tokens Slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max Generation Tokens", style = Typography.bodyMedium, color = TextPrimary)
                    Text("${uiState.maxTokens} tokens", style = Typography.titleMedium, color = CyberpunkBlue)
                }
                Slider(
                    value = uiState.maxTokens.toFloat(),
                    onValueChange = onMaxTokensChanged,
                    valueRange = 256f..4096f,
                    steps = 15,
                    colors = SliderDefaults.colors(thumbColor = CyberpunkBlue, activeTrackColor = CyberpunkBlue)
                )
            }
        }
    }
}

@Composable
fun VisualEffectsCard(
    uiState: SettingsUiState,
    onToggleGlow: (Boolean) -> Unit,
    onGlowIntensityChanged: (Float) -> Unit,
    onToggleOled: (Boolean) -> Unit
) {
    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = NeonYellow
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = NeonYellow, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("CYBERPUNK VISUAL ENGINE", style = Typography.labelSmall, color = NeonYellow)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("OLED True Black Background", style = Typography.titleMedium, color = TextPrimary)
                    Text("#000000 pure black theme for OLED screens", style = Typography.labelSmall, color = TextMuted)
                }
                Switch(
                    checked = uiState.isOledTrueBlack,
                    onCheckedChange = onToggleOled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OledBlack,
                        checkedTrackColor = NeonYellow
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Neon Glow Effects", style = Typography.titleMedium, color = TextPrimary)
                    Text("Interactive cyan & purple glowing borders", style = Typography.labelSmall, color = TextMuted)
                }
                Switch(
                    checked = uiState.isGlowingEffectsEnabled,
                    onCheckedChange = onToggleGlow,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OledBlack,
                        checkedTrackColor = NeonYellow
                    )
                )
            }

            if (uiState.isGlowingEffectsEnabled) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cyan Glow Intensity", style = Typography.bodyMedium, color = TextPrimary)
                        Text("${(uiState.glowIntensity * 100).toInt()}%", style = Typography.titleMedium, color = NeonYellow)
                    }
                    Slider(
                        value = uiState.glowIntensity,
                        onValueChange = onGlowIntensityChanged,
                        valueRange = 0f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = NeonYellow, activeTrackColor = NeonYellow)
                    )
                }
            }
        }
    }
}

@Composable
fun PrivacyDiagnosticsCard(
    uiState: SettingsUiState,
    onToggleZeroCloud: (Boolean) -> Unit,
    onResetClicked: () -> Unit
) {
    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = NeonRed
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = NeonRed, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PRIVACY & SYSTEM DIAGNOSTICS", style = Typography.labelSmall, color = NeonRed)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Zero Cloud Data Toggle", style = Typography.titleMedium, color = TextPrimary)
                    Text("🔒 100% On-Device operations (Zero cloud data transmission)", style = Typography.labelSmall, color = NeonCyan)
                }
                Switch(
                    checked = uiState.isZeroCloudData,
                    onCheckedChange = onToggleZeroCloud,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OledBlack,
                        checkedTrackColor = NeonRed
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Reset Factory Defaults", style = Typography.titleMedium, color = TextPrimary)
                    Text("Reset companion settings & clear logs", style = Typography.labelSmall, color = TextMuted)
                }
                XavierGlowingButton(
                    text = "RESET DATA",
                    onClick = onResetClicked,
                    glowColor = NeonRed
                )
            }

            // System Diagnostics Output Terminal Card
            Text("Real-Time Diagnostics Output Log:", style = Typography.labelSmall, color = TextMuted)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceDark)
                    .border(1.dp, SurfaceVariantDark, RoundedCornerShape(8.dp))
                    .padding(8.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    uiState.diagnosticsLogs.forEach { log ->
                        Text(
                            text = log,
                            style = Typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (log.contains("PRIVACY") || log.contains("RESET")) NeonCyan else NeonGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ResetDataConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = NeonRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text("RESET SYSTEM SETTINGS?", style = Typography.titleLarge, color = NeonRed)
            }
        },
        text = {
            Text(
                text = "Are you sure you want to reset all companion preferences and configurations to factory defaults?",
                style = Typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            XavierGlowingButton(
                text = "CONFIRM RESET",
                onClick = onConfirm,
                glowColor = NeonRed
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextMuted)
            }
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun XavierSettingsScreenPreview() {
    XavierSettingsScreen()
}
