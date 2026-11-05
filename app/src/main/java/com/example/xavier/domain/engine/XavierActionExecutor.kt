package com.example.xavier.domain.engine

data class ActionRequest(
    val actionType: String, // "NAVIGATE", "CREATE_TASK", "ROBOT_MOVE", "EMERGENCY_STOP"
    val params: Map<String, String> = emptyMap(),
    val requiresUserConfirmation: Boolean = false
)

data class ActionResult(
    val isSuccess: Boolean,
    val outputMessage: String
)

/**
 * Modular Action & Tool Execution Engine for XAVIER Companion.
 */
class XavierActionExecutor(
    private val robotConnector: Esp32RobotConnector? = null,
    private val onNavigate: ((String) -> Unit)? = null
) {
    suspend fun executeAction(request: ActionRequest): ActionResult {
        return when (request.actionType.uppercase()) {
            "NAVIGATE" -> {
                val screenRoute = request.params["route"] ?: "home"
                onNavigate?.invoke(screenRoute)
                ActionResult(isSuccess = true, outputMessage = "Navigated to screen '$screenRoute'.")
            }
            "ROBOT_MOVE" -> {
                val linear = request.params["linearSpeed"]?.toFloatOrNull() ?: 0.0f
                val angular = request.params["angularSpeed"]?.toFloatOrNull() ?: 0.0f
                robotConnector?.sendMoveCommand(linear, angular)
                ActionResult(isSuccess = true, outputMessage = "Robot movement executed (linear: $linear, angular: $angular).")
            }
            "EMERGENCY_STOP" -> {
                robotConnector?.emergencyStop()
                ActionResult(isSuccess = true, outputMessage = "EMERGENCY STOP OVERRIDE ACTIVATED. Physical motors halted.")
            }
            else -> {
                ActionResult(isSuccess = false, outputMessage = "Unknown or unsupported action type '${request.actionType}'.")
            }
        }
    }
}
