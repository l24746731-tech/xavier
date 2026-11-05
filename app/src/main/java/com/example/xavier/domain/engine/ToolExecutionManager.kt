package com.example.xavier.domain.engine

/**
 * Manages the execution of AI tools, performing permission checks,
 * validation against the Capability Registry, and dispatching to the Action Executor.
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

        // Permission & Risk Validation
        when (toolSchema.permissionLevel) {
            ToolPermissionLevel.SAFE -> {
                // Safe tools execute immediately
            }
            ToolPermissionLevel.SENSITIVE, ToolPermissionLevel.DANGEROUS -> {
                if (!request.requiresUserConfirmation) {
                    return ActionResult(
                        isSuccess = false,
                        outputMessage = "Tool execution blocked: '${toolSchema.name}' requires explicit user confirmation."
                    )
                }
            }
        }

        // Validate required parameters exist (basic check)
        for (param in toolSchema.parameters.keys) {
            if (!request.params.containsKey(param)) {
                return ActionResult(
                    isSuccess = false,
                    outputMessage = "Tool execution failed: Missing required parameter '$param'."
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
