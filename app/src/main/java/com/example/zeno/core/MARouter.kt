package com.example.zeno.core

enum class TaskRoute {
    LOCAL_AI,
    OMEN,
    TOOL,
    ROBOT,
    UNKNOWN
}

data class RouteDecision(
    val route: TaskRoute,
    val reason: String
)

class MARouter {

    fun route(message: String): RouteDecision {

        val text = message.trim().lowercase()

        if (text.isEmpty()) {
            return RouteDecision(
                TaskRoute.UNKNOWN,
                "Empty request"
            )
        }

        // Robot commands
        if (
            text.contains("robot") ||
            text.contains("move forward") ||
            text.contains("move backward") ||
            text.contains("turn left") ||
            text.contains("turn right") ||
            text.contains("stop robot")
        ) {
            return RouteDecision(
                TaskRoute.ROBOT,
                "Robot command detected"
            )
        }

        // Direct device/tool commands
        if (
            text.startsWith("open ") ||
            text.startsWith("launch ") ||
            text.startsWith("close ") ||
            text.contains("set brightness") ||
            text.contains("turn on") ||
            text.contains("turn off")
        ) {
            return RouteDecision(
                TaskRoute.TOOL,
                "Direct device action detected"
            )
        }

        // Complex tasks → OMEN
        if (
            text.contains("write code") ||
            text.contains("create code") ||
            text.contains("build an app") ||
            text.contains("debug") ||
            text.contains("architecture") ||
            text.contains("analyze") ||
            text.contains("research") ||
            text.contains("create a project")
        ) {
            return RouteDecision(
                TaskRoute.OMEN,
                "Complex task detected"
            )
        }

        // General tasks → local AI
        return RouteDecision(
            TaskRoute.LOCAL_AI,
            "General assistant request"
        )
    }
}