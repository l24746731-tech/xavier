package com.example.xavier.domain.engine

enum class ToolPermissionLevel {
    SAFE,
    SENSITIVE,
    DANGEROUS
}

data class ToolParameter(
    val name: String,
    val type: String,
    val description: String,
    val isRequired: Boolean = true
)

data class ToolSchema(
    val toolId: String,
    val name: String,
    val description: String,
    val parameters: List<ToolParameter>,
    val permissionLevel: ToolPermissionLevel,
    val riskCategory: String, // UI_NAVIGATION, MEMORY_MANAGEMENT, ROBOTICS_CONTROL, SENSOR_PERCEPTION, SYSTEM_DIAGNOSTICS
    val timeoutMs: Long = 5000L,
    val isAvailable: Boolean = true
)

/**
 * Authoritative Central Capability Registry of all tools available to XAVIER.
 */
class CapabilityRegistry {
    private val registeredTools = mutableMapOf<String, ToolSchema>()

    init {
        registerBuiltInTools()
    }

    private fun registerBuiltInTools() {
        registerTool(
            ToolSchema(
                toolId = "NAVIGATE",
                name = "Navigate Screens",
                description = "Navigates application UI to a specified module (home, chat, vision, tasks, memory, aihub, mind, settings, robot).",
                parameters = listOf(
                    ToolParameter("route", "String", "Target screen route e.g. 'vision', 'chat', 'memory', 'aihub'")
                ),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "UI_NAVIGATION"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "START_VISION_SCAN",
                name = "Scan Environment with Camera",
                description = "Activates CameraX optical analysis to detect electronic components in view.",
                parameters = emptyList(),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "SENSOR_PERCEPTION"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "START_OBJECT_TRACKING",
                name = "Start Continuous Tracking",
                description = "Engages multi-frame continuous tracking of a specified target object.",
                parameters = listOf(
                    ToolParameter("targetLabel", "String", "Label or category of object to track (e.g. 'ESP32', 'HC-SR04')")
                ),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "SENSOR_PERCEPTION"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "STOP_OBJECT_TRACKING",
                name = "Stop Continuous Tracking",
                description = "Disengages active object tracking.",
                parameters = emptyList(),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "SENSOR_PERCEPTION"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "SEARCH_MEMORY",
                name = "Search Knowledge Memory",
                description = "Searches persistent multi-layer memory store for notes, project facts, and user preferences.",
                parameters = listOf(
                    ToolParameter("query", "String", "Search query or keyword")
                ),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "MEMORY_MANAGEMENT"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "ADD_MEMORY",
                name = "Add Memory Note",
                description = "Stores a new persistent fact or user preference into long-term memory.",
                parameters = listOf(
                    ToolParameter("key", "String", "Title or key descriptor"),
                    ToolParameter("value", "String", "Detailed knowledge content or note"),
                    ToolParameter("category", "String", "Memory category e.g. 'USER_PROFILE', 'HARDWARE', 'KNOWLEDGE'")
                ),
                permissionLevel = ToolPermissionLevel.SENSITIVE,
                riskCategory = "MEMORY_MANAGEMENT"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "DELETE_MEMORY",
                name = "Delete Memory",
                description = "Permanently deletes a specific memory item from database.",
                parameters = listOf(
                    ToolParameter("id", "String", "UUID of memory item to delete")
                ),
                permissionLevel = ToolPermissionLevel.DANGEROUS,
                riskCategory = "MEMORY_MANAGEMENT"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "CREATE_TASK",
                name = "Create Study/Engineering Task",
                description = "Creates a new task in XAVIER's autonomous task queue.",
                parameters = listOf(
                    ToolParameter("title", "String", "Task title"),
                    ToolParameter("description", "String", "Task details and steps")
                ),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "TASK_MANAGEMENT"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "CHECK_MODEL_STATUS",
                name = "Check AI Engine Status",
                description = "Returns current AI provider mode (LOCAL, GEMINI, AUTO) and local model status.",
                parameters = emptyList(),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "SYSTEM_DIAGNOSTICS"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "QUERY_HARDWARE_PINS",
                name = "Query Hardware World Model",
                description = "Queries robotics hardware pinout, interfaces, and connections.",
                parameters = listOf(
                    ToolParameter("component", "String", "Component name e.g. 'HC-SR04', 'ESP32', 'TB6612FNG'")
                ),
                permissionLevel = ToolPermissionLevel.SAFE,
                riskCategory = "ROBOTICS_CONTROL"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "ROBOT_CONNECT",
                name = "Connect ESP32 Robot",
                description = "Initiates telemetry socket connection to ESP32 robot over Wi-Fi.",
                parameters = listOf(
                    ToolParameter("ipAddress", "String", "Target IP address e.g. '192.168.4.1'")
                ),
                permissionLevel = ToolPermissionLevel.SENSITIVE,
                riskCategory = "ROBOTICS_CONTROL"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "ROBOT_MOVE",
                name = "Move Robot",
                description = "Sends differential drive movement commands to physical ESP32 robot.",
                parameters = listOf(
                    ToolParameter("linearSpeed", "Float", "-1.0 to 1.0 (backward to forward)"),
                    ToolParameter("angularSpeed", "Float", "-1.0 to 1.0 (left to right)")
                ),
                permissionLevel = ToolPermissionLevel.DANGEROUS,
                riskCategory = "ROBOTICS_CONTROL"
            )
        )

        registerTool(
            ToolSchema(
                toolId = "EMERGENCY_STOP",
                name = "Emergency Stop Robot",
                description = "Instantly halts all physical robot movement and engages safety lock.",
                parameters = emptyList(),
                permissionLevel = ToolPermissionLevel.SAFE, // Safety override is safe to execute immediately
                riskCategory = "ROBOTICS_CONTROL"
            )
        )
    }

    fun registerTool(tool: ToolSchema) {
        registeredTools[tool.toolId.uppercase()] = tool
    }

    fun getAvailableTools(): List<ToolSchema> {
        return registeredTools.values.toList()
    }

    fun getToolSchema(toolId: String): ToolSchema? {
        return registeredTools[toolId.uppercase()]
    }
}
