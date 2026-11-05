package com.example.xavier.ui.screens.mind

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.xavier.ui.theme.AccentCyan
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.NeonPurple
import com.example.xavier.ui.theme.NeonYellow
import com.example.xavier.ui.theme.NeonGreen
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextPrimary
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierGlowCard
import com.example.xavier.ui.theme.XavierStatusBadge

@Composable
fun MindScreen() {
    val memoryLayers = listOf(
        Triple("WORKING MEMORY", "Active session prompt & immediate task context", NeonCyan),
        Triple("EPISODIC MEMORY", "Logged events, conversation turns & milestones", CyberpunkBlue),
        Triple("SEMANTIC MEMORY", "Facts, technical concepts & verified domain knowledge", NeonPurple),
        Triple("PERSONAL MEMORY", "User preferences, communication style & goals", NeonGreen),
        Triple("PROCEDURAL MEMORY", "Verified workflows, study routines & scripts", NeonYellow),
        Triple("PROSPECTIVE MEMORY", "Future plans, project deadlines & pending items", AccentCyan)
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
                        text = "XAVIER MIND DASHBOARD",
                        style = Typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "PERSONAL COGNITIVE ARCHITECTURE",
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

        // Cognitive Processing Loop Indicator Card
        XavierGlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = NeonCyan
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("COGNITIVE PROCESSING CYCLE", style = Typography.labelMedium, color = NeonCyan, fontWeight = FontWeight.Bold)
                Text("PERCEIVE → UNDERSTAND → RECALL → REASON → PLAN → ACT → EVALUATE → LEARN", style = Typography.labelSmall, color = TextPrimary)
            }
        }

        // 6-Layer Memory Inspector Cards
        Text("MULTI-LAYER MEMORY STORE", style = Typography.titleMedium, color = NeonPurple)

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
                    XavierStatusBadge(statusText = "ACTIVE", badgeColor = glowColor)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
