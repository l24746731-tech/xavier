package com.example.xavier.ui.screens.mind

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xavier.domain.engine.*
import com.example.xavier.ui.theme.*

@Composable
fun MindScreen(
    capabilityRegistry: CapabilityRegistry = remember { CapabilityRegistry() },
    worldModelEngine: WorldModelEngine = remember { WorldModelEngine() },
    curiosityEngine: CuriosityEngine = remember { CuriosityEngine(capabilityRegistry) }
) {
    val tools = remember { capabilityRegistry.getAvailableTools() }
    val knownHardware by worldModelEngine.knownObjects.collectAsState()
    val suggestions by curiosityEngine.activeSuggestions.collectAsState()

    LaunchedEffect(Unit) {
        curiosityEngine.discoverFeatures()
    }

    val memoryLayers = listOf(
        Triple("WORKING MEMORY", "Active session prompt & immediate task context", NeonCyan),
        Triple("EPISODIC MEMORY", "Logged events, conversation turns & milestones", CyberpunkBlue),
        Triple("SEMANTIC MEMORY", "Facts, technical concepts & verified domain knowledge", NeonPurple),
        Triple("PERSONAL MEMORY", "User preferences, communication style & goals", NeonGreen),
        Triple("PROCEDURAL MEMORY", "Verified workflows, study routines & scripts", NeonYellow),
        Triple("PROJECT MEMORY", "Robotics rover specs, pinouts & milestone deadlines", Amber),
        Triple("PROSPECTIVE MEMORY", "Future plans, scheduled telemetry & pending actions", AccentCyan)
    )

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
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = "XAVIER MIND",
                    tint = NeonPurple,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "XAVIER MIND COGNITION",
                        style = Typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "COGNITIVE ARCHITECTURE & WORLD MODEL",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            XavierStatusBadge(
                statusText = "COGNITIVE CORE OK",
                badgeColor = NeonPurple
            )
        }

        // 1. Cognitive Processing Cycle
        XavierGlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = NeonCyan
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("COGNITIVE PROCESSING CYCLE", style = Typography.labelMedium, color = NeonCyan, fontWeight = FontWeight.Bold)
                Text("PERCEIVE → UNDERSTAND → RECALL → REASON → PLAN → ACT → EVALUATE → LEARN", style = Typography.labelSmall, color = TextPrimary)
                Text("Status: Loop Standby • Active Pipeline: Central Xavier Core", style = Typography.bodySmall, color = TextMuted)
            }
        }

        // 2. Hardware Resource & Architecture Telemetry
        XavierGlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = CyberpunkBlue
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("DEVICE RUNTIME TELEMETRY", style = Typography.labelMedium, color = CyberpunkBlue, fontWeight = FontWeight.Bold)
                    XavierStatusBadge(statusText = "NOTHING PHONE 2A+", badgeColor = IceBlue)
                }
                Text("SoC: MediaTek Dimensity 7350 Pro (4nm TSMC)", style = Typography.bodySmall, color = TextPrimary)
                Text("Physical RAM: 8 GB LPDDR5 • Storage: 256 GB UFS 2.2", style = Typography.bodySmall, color = TextMuted)
                Text("Local AI Acceleration: OpenCL GPU Pipeline + CPU Fallback", style = Typography.bodySmall, color = StatusSuccess)
            }
        }

        // 3. 7-Layer Multi-Memory Store
        Text("MULTI-LAYER MEMORY STORE (7 LAYERS)", style = Typography.titleMedium, color = NeonPurple)

        memoryLayers.forEach { (title, desc, glowColor) ->
            XavierGlowCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = glowColor
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = Typography.titleMedium, color = glowColor, fontWeight = FontWeight.Bold)
                        Text(desc, style = Typography.bodySmall, color = TextMuted)
                    }
                    XavierStatusBadge(statusText = "INDEXED", badgeColor = glowColor)
                }
            }
        }

        // 4. Structured World Model Hardware Nodes
        Text("ROBOTICS WORLD MODEL NODES", style = Typography.titleMedium, color = NeonGreen)

        knownHardware.forEach { hw ->
            XavierCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = MidnightNavy,
                borderColor = if (hw.isPhysicalObservation) StatusSuccess.copy(alpha = 0.6f) else LayeredNavy
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(hw.name, style = Typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        XavierStatusBadge(
                            statusText = if (hw.isPhysicalObservation) "PHYSICALLY OBSERVED" else "THEORETICAL FACT",
                            badgeColor = if (hw.isPhysicalObservation) StatusSuccess else IceBlue
                        )
                    }
                    Text(hw.functionDescription, style = Typography.bodySmall, color = TextSecondary)
                    Text("Interface: ${hw.interfaceType}", style = Typography.labelSmall, color = IceBlue)
                    Text("Controller Link: ${hw.controllerRelationship}", style = Typography.labelSmall, color = TextMuted)
                }
            }
        }

        // 5. Capability Registry Tool Inventory
        Text("APPLICATION CAPABILITY REGISTRY (${tools.size} TOOLS)", style = Typography.titleMedium, color = ElectricCyan)

        tools.forEach { tool ->
            val permColor = when (tool.permissionLevel) {
                ToolPermissionLevel.SAFE -> StatusSuccess
                ToolPermissionLevel.SENSITIVE -> Amber
                ToolPermissionLevel.DANGEROUS -> StatusError
            }

            XavierCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = DeepBlueMetallic
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tool.name, style = Typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(tool.description, style = Typography.bodySmall, color = TextMuted)
                        Text("Category: ${tool.riskCategory} • ID: ${tool.toolId}", style = Typography.labelSmall, color = IceBlue)
                    }
                    XavierStatusBadge(statusText = tool.permissionLevel.name, badgeColor = permColor)
                }
            }
        }

        // 6. Curiosity & Feature Suggestions Backlog
        if (suggestions.isNotEmpty()) {
            Text("CURIOSITY & INITIATIVE ENGINE SUGGESTIONS", style = Typography.titleMedium, color = Amber)

            suggestions.forEach { suggestion ->
                XavierCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = MidnightNavy,
                    borderColor = Amber.copy(alpha = 0.5f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(suggestion.featureName, style = Typography.titleMedium, color = Amber, fontWeight = FontWeight.Bold)
                            XavierStatusBadge(statusText = "COMPLEXITY: ${suggestion.complexity}", badgeColor = Amber)
                        }
                        Text("Capability Gap: ${suggestion.capabilityGap}", style = Typography.bodySmall, color = TextPrimary)
                        Text("Benefit: ${suggestion.userBenefit}", style = Typography.bodySmall, color = TextSecondary)
                        Text("Technical Plan: ${suggestion.technicalExplanation}", style = Typography.labelSmall, color = IceBlue)
                        Text("Risks: ${suggestion.risks}", style = Typography.labelSmall, color = StatusError)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
