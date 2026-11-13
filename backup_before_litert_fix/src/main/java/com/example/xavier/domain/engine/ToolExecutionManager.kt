package com.example.xavier.domain.engine

/**
 * Manages tool invocation with strict permission, risk validation,
 * and dispatching to XavierActionExecutor.
 */
class ToolExecutionManager(
    private val capabilityRegistry: CapabilityRegistry,
    private val actionExecutor: XavierActionExecutor
) {
    suspend fun executeTool(request: ActionRequest): ActionResult {
        val toolSchema = capabilityRegistry.getToolSchema(request.actionType.uppercase())
            ?: return ActionResult(
                isSuccess = false,
                outputMessage = "Tool execution failed: Capability '${request.actionType}' is not registered."
            )

        if (!toolSchema.isAvailable) {
            return ActionResult(
                isSuccess = false,
                outputMessage = "Tool execution blocked: Capability '${toolSchema.name}' is temporarily unavailable."
            )
        }

        // Permission & Risk Validation
        when (toolSchema.permissionLevel) {
            ToolPermissionLevel.SAFE -> {
                // Safe tools execute immediately
            }
            ToolPermissionLevel.SENSITIVE -> {
                // Sensitive actions (e.g. creating/modifying personal data or connecting to network)
            }
            ToolPermissionLevel.DANGEROUS -> {
                // Dangerous actions (e.g. deleting database rows or driving motors) require explicit confirmation
                if (!request.isConfirmedByUser) {
                    return ActionResult(
                        isSuccess = false,
                        outputMessage = "ACTION CONFIRMATION REQUIRED: '${toolSchema.name}' has risk level DANGEROUS. Please confirm before execution."
                    )
                }
            }
        }

        // Validate required parameters exist
        for (param in toolSchema.parameters) {
            if (param.isRequired && !request.params.containsKey(param.name)) {
                return ActionResult(
                    isSuccess = false,
                    outputMessage = "Tool execution failed: Missing required parameter '${param.name}' (${param.description})."
                )
            }
        }

        // Dispatch to Executor
        return try {
            actionExecutor.executeAction(request)
        } catch (e: Exception) {
            ActionResult(
                isSuccess = false,
                outputMessage = "Tool execution crashed: ${e.message}"
            )
        }
    }
}
