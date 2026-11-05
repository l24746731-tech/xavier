package com.example.xavier.domain.engine

enum class ToolPermissionLevel {
    SAFE,
    SENSITIVE,
    DANGEROUS
}

data class ToolSchema(
    val toolId: String,
    val name: String,
    val description: String,
    val parameters: Map<String, String>, // Param name to description
    val permissionLevel: ToolPermissionLevel
)

/**
 * Registry of all available application capabilities (Tools) for XAVIER.
 */
class CapabilityRegistry {
    private val registeredTools = mutableMapOf<String, ToolSchema>()

    init {
        // Register default built-in capabilities
        registerTool(
            ToolSchema(
                toolId = "NAVIGATE",
                name = "Navigate Screens",
                description = "Navigates the application UI to a specified module.",
                parameters = mapOf("route" to "String: Target screen route (e.g., 'home', 'vision', 'chat')"),
                permissionLevel = ToolPermissionLevel.SAFE
            )
        )

        registerTool(
            ToolSchema(
                toolId = "ROBOT_MOVE",
                name = "Move Robot",
                description = "Sends linear and angular movement commands to the ESP32 robot.",
                parameters = mapOf(
                    "linearSpeed" to "Float: -1.0 to 1.0 (backward to forward)",
                    "angularSpeed" to "Float: -1.0 to 1.0 (left to right)"
                ),
                permissionLevel = ToolPermissionLevel.DANGEROUS
            )
        )

        registerTool(
            ToolSchema(
                toolId = "EMERGENCY_STOP",
                name = "Emergency Stop Robot",
                description = "Halts all physical robot movement immediately.",
                parameters = emptyMap(),
                permissionLevel = ToolPermissionLevel.SAFE // Safety mechanisms are safe to trigger
            )
        )
    }

    fun registerTool(tool: ToolSchema) {
        registeredTools[tool.toolId] = tool
    }

    fun getAvailableTools(): List<ToolSchema> {
        return registeredTools.values.toList()
    }

    fun getToolSchema(toolId: String): ToolSchema? {
        return registeredTools[toolId]
    }
}
