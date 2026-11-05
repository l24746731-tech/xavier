package com.example.xavier.ui.screens.aihub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.xavier.domain.engine.ModelManager
import com.example.xavier.domain.engine.ModelState
import com.example.xavier.ui.theme.XavierButton
import com.example.xavier.ui.theme.XavierCard
import com.example.xavier.ui.theme.XavierStatusBadge
import com.example.xavier.ui.theme.*

@Composable
fun XavierLocalAiScreen(
    modelManager: ModelManager
) {
    val state by modelManager.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "LOCAL INTELLIGENCE",
            style = Typography.displayMedium,
            color = ElectricCyan
        )
        Text(
            text = "Offline on-device inference modules.",
            style = Typography.bodyMedium,
            color = TextSecondary
        )

        state.availableModels.forEach { model ->
            XavierCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = model.name,
                            style = Typography.titleLarge,
                            color = TextPrimary
                        )
                        XavierStatusBadge(
                            statusText = if (state.activeModelId == model.id) state.currentModelState.name else "AVAILABLE",
                            badgeColor = if (state.currentModelState == ModelState.READY) StatusSuccess else IceBlue
                        )
                    }

                    Text("Provider: SoAIHQ", style = Typography.bodySmall, color = TextMuted)
                    Text("Quantization: ${model.quantization}", style = Typography.bodySmall, color = TextMuted)
                    Text("Architecture: Qwen3.5 (${model.parameters})", style = Typography.bodySmall, color = TextMuted)
                    val sizeMb = model.sizeBytes / (1024 * 1024)
                    Text("Size: ${sizeMb} MB", style = Typography.bodySmall, color = TextSecondary)

                    Spacer(modifier = Modifier.height(12.dp))

                    if (state.activeModelId == model.id && state.currentModelState == ModelState.DOWNLOADING) {
                        LinearProgressIndicator(
                            progress = { state.downloadProgress },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = ElectricCyan,
                            trackColor = LayeredNavy
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.currentModelState == ModelState.NOT_DOWNLOADED || (state.activeModelId != model.id)) {
                            XavierButton(
                                text = "DOWNLOAD & INSTALL",
                                onClick = { modelManager.downloadAndInstallModel(model.id) },
                                color = DeepBlueMetallic
                            )
                        } else if (state.currentModelState == ModelState.READY) {
                            XavierButton(
                                text = "UNLOAD",
                                onClick = { modelManager.unloadModel() },
                                color = LayeredNavy,
                                textColor = TextSecondary
                            )
                        } else if (state.currentModelState == ModelState.ERROR) {
                            XavierButton(
                                text = "RETRY",
                                onClick = { modelManager.downloadAndInstallModel(model.id) },
                                color = StatusError.copy(alpha = 0.2f),
                                textColor = StatusError
                            )
                        }
                    }

                    if (state.errorString != null && state.activeModelId == model.id) {
                        Text(
                            text = "Error: ${state.errorString}",
                            style = Typography.bodySmall,
                            color = StatusError,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
