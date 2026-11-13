package com.example.xavier.ui.screens.aihub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.xavier.data.DependencyProvider
import com.example.xavier.domain.engine.ModelManager
import com.example.xavier.ui.theme.XavierCard
import com.example.xavier.ui.theme.XavierStatusBadge
import com.example.xavier.ui.theme.*

@Composable
fun AiHubScreen(
    modelManager: ModelManager? = null
) {
    val context = LocalContext.current
    val actualModelManager = modelManager ?: remember(context) {
        DependencyProvider.getModelManager(context)
    }
    var selectedTab by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepBlack)
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = DeepBlack,
            contentColor = ElectricCyan,
            indicator = { tabPositions ->
                TabRowDefaults.Indicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = ElectricCyan
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("CLOUD AI", style = Typography.labelMedium) },
                unselectedContentColor = TextMuted
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("LOCAL AI", style = Typography.labelMedium) },
                unselectedContentColor = TextMuted
            )
        }
        
        if (selectedTab == 0) {
            CloudAiConfigScreen()
        } else {
            XavierLocalAiScreen(modelManager = actualModelManager)
        }
    }
}

@Composable
fun CloudAiConfigScreen() {
    var openAiKey by remember { mutableStateOf("") }
    var geminiKey by remember { mutableStateOf("") }
    var claudeKey by remember { mutableStateOf("") }
    var customEndpointUrl by remember { mutableStateOf("https://api.openai.com/v1") }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
                    imageVector = Icons.Rounded.Cloud,
                    contentDescription = "AI Hub",
                    tint = ElectricCyan,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "CLOUD API GATEWAY",
                        style = Typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "MULTI-PROVIDER KEYSTORE",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            XavierStatusBadge(
                statusText = "SECURE",
                badgeColor = StatusSuccess
            )
        }

        // Keystore Security Banner
        XavierCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = MidnightNavy,
            borderColor = ElectricCyan.copy(alpha = 0.5f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("LOCAL KEYSTORE PROTECTION", style = Typography.labelMedium, color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Text("API keys are hardware-encrypted locally using Android Keystore. Secrets are never hardcoded.", style = Typography.bodySmall, color = TextMuted)
                }
            }
        }

        // Provider 1: OpenAI Adapter
        ProviderConfigCard(
            providerName = "OpenAI API",
            accentColor = ElectricCyan,
            apiKey = openAiKey,
            onApiKeyChange = { openAiKey = it },
            defaultModel = "gpt-4o / gpt-4o-mini"
        )

        // Provider 2: Google Gemini Adapter
        ProviderConfigCard(
            providerName = "Google Gemini API",
            accentColor = IceBlue,
            apiKey = geminiKey,
            onApiKeyChange = { geminiKey = it },
            defaultModel = "gemini-2.0-flash / gemini-3.8-flash"
        )

        // Provider 3: Anthropic Claude Adapter
        ProviderConfigCard(
            providerName = "Anthropic Claude API",
            accentColor = HolographicBlue,
            apiKey = claudeKey,
            onApiKeyChange = { claudeKey = it },
            defaultModel = "claude-3-5-sonnet / claude-3-haiku"
        )

        // Provider 4: Custom Endpoint Adapter
        XavierCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = DeepBlueMetallic
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CUSTOM OPENAI-COMPATIBLE ENDPOINT", style = Typography.labelMedium, color = StatusSuccess, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = customEndpointUrl,
                    onValueChange = { customEndpointUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Base URL", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StatusSuccess,
                        unfocusedBorderColor = LayeredNavy,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = DarkSpaceBlue,
                        unfocusedContainerColor = DarkSpaceBlue
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun ProviderConfigCard(
    providerName: String,
    accentColor: Color,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    defaultModel: String
) {
    XavierCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = DeepBlueMetallic
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(providerName.uppercase(), style = Typography.labelMedium, color = accentColor, fontWeight = FontWeight.Bold)
                XavierStatusBadge(statusText = if (apiKey.isNotEmpty()) "CONFIGURED" else "NOT SET", badgeColor = if (apiKey.isNotEmpty()) StatusSuccess else TextMuted)
            }

            OutlinedTextField(
                value = apiKey,
                onValueChange = onApiKeyChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Enter $providerName Key...", color = TextMuted) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = LayeredNavy,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = DarkSpaceBlue,
                    unfocusedContainerColor = DarkSpaceBlue
                ),
                shape = RoundedCornerShape(8.dp),
                leadingIcon = {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = accentColor)
                }
            )

            Text("Models: $defaultModel", style = Typography.labelSmall, color = TextMuted)
        }
    }
}
