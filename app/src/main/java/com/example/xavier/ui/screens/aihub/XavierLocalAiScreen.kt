package com.example.xavier.ui.screens.aihub

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.xavier.domain.engine.ModelManager
import com.example.xavier.domain.engine.ModelState
import com.example.xavier.ui.theme.*

@Composable
fun XavierLocalAiScreen(
    modelManager: ModelManager
) {
    val state by modelManager.state.collectAsState()
    var pendingImportModelId by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            val modelId = pendingImportModelId ?: "gemma-4-e2b-it"
            modelManager.importModelFromUri(selectedUri, modelId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepBlack)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "LOCAL INTELLIGENCE",
            style = Typography.displayMedium,
            color = ElectricCyan
        )
        Text(
            text = "Autonomous on-device inference modules. Guaranteed zero-cloud privacy.",
            style = Typography.bodyMedium,
            color = TextSecondary
        )

        // Hardware Profile & Speed Benchmark Card
        val coroutineScope = rememberCoroutineScope()
        var isBenchmarking by remember { mutableStateOf(false) }

        XavierCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ElectricCyan.copy(alpha = 0.5f)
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
                        text = "HARDWARE ENGINE PROFILER",
                        style = Typography.titleMedium,
                        color = ElectricCyan
                    )
                    XavierStatusBadge(
                        statusText = if (state.hardwareProfile.gpuAccelerationSupported) "GPU/NPU READY" else "CPU ONLY",
                        badgeColor = StatusSuccess
                    )
                }

                Text(
                    text = "Cores: ${state.hardwareProfile.availableCores} • RAM: ~${state.hardwareProfile.totalRamGb}GB • Recommended: ${state.hardwareProfile.recommendedModelId}",
                    style = Typography.bodySmall,
                    color = TextSecondary
                )

                val bench = state.latestBenchmark
                if (bench != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Throughput: %.1f tokens/sec".format(bench.tokensPerSecond),
                            style = Typography.labelMedium,
                            color = StatusSuccess
                        )
                        Text(
                            text = "Latency: ${bench.latencyMs}ms",
                            style = Typography.labelMedium,
                            color = IceBlue
                        )
                    }
                }

                XavierButton(
                    text = if (isBenchmarking) "RUNNING BENCHMARK..." else "RUN SPEED BENCHMARK",
                    onClick = {
                        if (!isBenchmarking) {
                            isBenchmarking = true
                            coroutineScope.launch {
                                modelManager.runInferenceBenchmark()
                                isBenchmarking = false
                            }
                        }
                    },
                    color = DeepBlueMetallic,
                    textColor = ElectricCyan
                )
            }
        }

        state.availableModels.forEach { model ->
            val isActive = state.activeModelId == model.id
            val currentModelStatus = if (isActive) state.currentModelState else ModelState.NOT_DOWNLOADED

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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = model.name,
                                style = Typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Format: ${model.format} • RAM: ~${model.requiresRamGb}GB",
                                style = Typography.labelSmall,
                                color = TextMuted
                            )
                        }

                        val badgeColor = when (currentModelStatus) {
                            ModelState.READY -> StatusSuccess
                            ModelState.DOWNLOADING, ModelState.INITIALIZING, ModelState.TESTING -> ElectricCyan
                            ModelState.VERIFYING -> Amber
                            ModelState.ERROR -> StatusError
                            else -> IceBlue
                        }

                        XavierStatusBadge(
                            statusText = if (isActive) currentModelStatus.name else "STANDBY",
                            badgeColor = badgeColor
                        )
                    }

                    Text("Quantization: ${model.quantization} • Parameters: ${model.parameters}", style = Typography.bodySmall, color = TextMuted)
                    Text(model.runtimeCompatibility, style = Typography.labelSmall, color = IceBlue)
                    val sizeMb = model.sizeBytes / (1024 * 1024)
                    Text("Storage Footprint: ~${sizeMb} MB", style = Typography.bodySmall, color = TextSecondary)

                    // Download Progress & Telemetry Section
                    if (isActive && currentModelStatus == ModelState.DOWNLOADING) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { state.downloadProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = ElectricCyan,
                            trackColor = LayeredNavy
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${(state.downloadProgress * 100).toInt()}% • ${state.downloadSpeedFormatted}",
                                style = Typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = state.etaFormatted,
                                style = Typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }

                    // Verification / Testing State Notice
                    if (isActive && (currentModelStatus == ModelState.VERIFYING || currentModelStatus == ModelState.INITIALIZING || currentModelStatus == ModelState.TESTING)) {
                        Text(
                            text = "Phase: ${currentModelStatus.name} (Running offline self-test)",
                            style = Typography.labelSmall,
                            color = Amber
                        )
                    }

                    // Ready Badge with Offline Inference Confirmation
                    if (isActive && currentModelStatus == ModelState.READY) {
                        Text(
                            text = "✔ Offline inference self-test verified. Local model active.",
                            style = Typography.labelSmall,
                            color = StatusSuccess
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (currentModelStatus == ModelState.NOT_DOWNLOADED || !isActive) {
                            XavierButton(
                                text = "DOWNLOAD",
                                onClick = { modelManager.downloadAndInstallModel(model.id) },
                                color = DeepBlueMetallic
                            )
                            if (model.format == "LiteRT-LM") {
                                XavierButton(
                                    text = "IMPORT (.litertlm)",
                                    onClick = {
                                        pendingImportModelId = model.id
                                        filePickerLauncher.launch(arrayOf("*/*"))
                                    },
                                    color = LayeredNavy,
                                    textColor = ElectricCyan
                                )
                            }
                        } else if (currentModelStatus == ModelState.DOWNLOADING) {
                            XavierButton(
                                text = "CANCEL",
                                onClick = { modelManager.cancelDownload() },
                                color = LayeredNavy,
                                textColor = StatusError
                            )
                        } else if (currentModelStatus == ModelState.READY) {
                            XavierButton(
                                text = "UNLOAD",
                                onClick = { modelManager.unloadModel() },
                                color = LayeredNavy,
                                textColor = TextSecondary
                            )
                            XavierButton(
                                text = "DELETE",
                                onClick = { modelManager.deleteModel(model.id) },
                                color = StatusError.copy(alpha = 0.15f),
                                textColor = StatusError
                            )
                        } else if (currentModelStatus == ModelState.ERROR) {
                            XavierButton(
                                text = "RETRY",
                                onClick = { modelManager.downloadAndInstallModel(model.id) },
                                color = StatusError.copy(alpha = 0.2f),
                                textColor = StatusError
                            )
                            if (model.format == "LiteRT-LM") {
                                XavierButton(
                                    text = "IMPORT (.litertlm)",
                                    onClick = {
                                        pendingImportModelId = model.id
                                        filePickerLauncher.launch(arrayOf("*/*"))
                                    },
                                    color = LayeredNavy,
                                    textColor = ElectricCyan
                                )
                            }
                        }
                    }

                    if (state.errorString != null && isActive) {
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

        Spacer(modifier = Modifier.height(16.dp))
    }
}
