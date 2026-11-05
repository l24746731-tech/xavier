package com.example.xavier.domain.engine

data class ActionRequest(
    val actionType: String,
    val params: Map<String, String> = emptyMap(),
    val requiresUserConfirmation: Boolean = false,
    val isConfirmedByUser: Boolean = false
)

data class ActionResult(
    val isSuccess: Boolean,
    val outputMessage: String,
    val data: Any? = null
)

/**
 * Executes authorized application capabilities dispatched by ToolExecutionManager.
 */
class XavierActionExecutor(
    private val robotConnector: Esp32RobotConnector? = null,
    private val robotCommandPipeline: CentralRobotCommandPipeline? = null,
    private val memoryStore: MemoryStore? = null,
    private val visionProcessor: VisionProcessor? = null,
    private val worldModelEngine: WorldModelEngine? = null,
    private val aiRouter: AiRouter? = null,
    private val onNavigate: ((String) -> Unit)? = null
) {
    suspend fun executeAction(request: ActionRequest): ActionResult {
        return when (request.actionType.uppercase()) {
            "NAVIGATE" -> {
                val screenRoute = request.params["route"] ?: "home"
                onNavigate?.invoke(screenRoute)
                ActionResult(isSuccess = true, outputMessage = "Navigated to screen '$screenRoute'.")
            }
            "START_VISION_SCAN" -> {
                visionProcessor?.analyzeFrame(byteArrayOf())
                val detections = visionProcessor?.detections?.value ?: emptyList()
                val summary = if (detections.isNotEmpty()) {
                    "Optical scan detected ${detections.size} targets: " + detections.joinToString { it.label }
                } else {
                    "Optical scan completed. No distinct targets identified in field."
                }
                ActionResult(isSuccess = true, outputMessage = summary, data = detections)
            }
            "START_OBJECT_TRACKING" -> {
                val targetLabel = request.params["targetLabel"] ?: "Target"
                visionProcessor?.startRealtimeAnalysis()
                visionProcessor?.startTrackingObject(targetLabel)
                ActionResult(isSuccess = true, outputMessage = "Continuous tracking engaged for '$targetLabel'.")
            }
            "STOP_OBJECT_TRACKING" -> {
                visionProcessor?.stopRealtimeAnalysis()
                ActionResult(isSuccess = true, outputMessage = "Continuous object tracking disengaged.")
            }
            "SEARCH_MEMORY" -> {
                val query = request.params["query"] ?: ""
                val results = memoryStore?.searchMemories(query) ?: emptyList()
                val summary = if (results.isNotEmpty()) {
                    "Found ${results.size} memory items for '$query':\n" + results.joinToString("\n") { "• ${it.key}: ${it.value}" }
                } else {
                    "No matching memories found for '$query'."
                }
                ActionResult(isSuccess = true, outputMessage = summary, data = results)
            }
            "ADD_MEMORY" -> {
                val key = request.params["key"] ?: "General Note"
                val value = request.params["value"] ?: ""
                val category = request.params["category"] ?: "KNOWLEDGE"
                val saved = memoryStore?.saveMemory(key, value, category)
                ActionResult(isSuccess = true, outputMessage = "Saved memory: '$key' under category '$category'.", data = saved)
            }
            "DELETE_MEMORY" -> {
                val id = request.params["id"] ?: ""
                memoryStore?.deleteMemory(id)
                ActionResult(isSuccess = true, outputMessage = "Deleted memory node with ID '$id'.")
            }
            "CHECK_MODEL_STATUS" -> {
                val status = aiRouter?.status?.value
                val statusMsg = "Active Provider: ${status?.activeProviderName ?: "LOCAL AI"} | Mode: ${status?.activeMode ?: "LOCAL"} | Online: ${status?.isOnline ?: false}"
                ActionResult(isSuccess = true, outputMessage = statusMsg, data = status)
            }
            "QUERY_HARDWARE_PINS" -> {
                val component = request.params["component"] ?: "ESP32"
                val context = worldModelEngine?.getHardwareContext(component)
                    ?: "No pinout data found for '$component'."
                ActionResult(isSuccess = true, outputMessage = context)
            }
            "ROBOT_CONNECT" -> {
                val ip = request.params["ipAddress"] ?: "192.168.4.1"
                robotConnector?.connect(ip)
                ActionResult(isSuccess = true, outputMessage = "Initiating Wi-Fi connection to robot at $ip.")
            }
            "ROBOT_MOVE" -> {
                val linear = request.params["linearSpeed"]?.toFloatOrNull() ?: 0.0f
                val angular = request.params["angularSpeed"]?.toFloatOrNull() ?: 0.0f
                val success = robotCommandPipeline?.requestMove(
                    requestedMode = ControlMode.AI_AUTOMATION,
                    direction = if (linear > 0) "FORWARD" else if (linear < 0) "BACKWARD" else "ROTATE",
                    linearSpeed = linear,
                    angularSpeed = angular
                ) ?: false

                if (success) {
                    ActionResult(isSuccess = true, outputMessage = "Robot movement executed (linear: $linear, angular: $angular).")
                } else {
                    ActionResult(isSuccess = false, outputMessage = "Robot movement rejected by Safety Pipeline (Pipeline disarmed or disconnected).")
                }
            }
            "EMERGENCY_STOP" -> {
                robotCommandPipeline?.emergencyStop()
                ActionResult(isSuccess = true, outputMessage = "EMERGENCY STOP OVERRIDE ACTIVATED. Physical motors halted.")
            }
            else -> {
                ActionResult(isSuccess = false, outputMessage = "Unknown or unsupported capability '${request.actionType}'.")
            }
        }
    }
}
