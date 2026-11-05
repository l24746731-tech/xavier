def detect_routes(message: str) -> list[str]:
    """
    Detect all MA subsystems needed for a user request.
    """

    text = message.lower().strip()
    routes = []

    # -----------------------------------------
    # ROBOT
    # -----------------------------------------
    robot_words = [
        "robot",
        "move forward",
        "move backward",
        "go forward",
        "go backward",
        "turn left",
        "turn right",
        "stop robot",
        "follow me",
        "come here",
        "drive forward",
        "drive backward",
    ]

    if any(word in text for word in robot_words):
        routes.append("robot")

    # -----------------------------------------
    # PC CONTROL
    # -----------------------------------------
    pc_words = [
        "open chrome",
        "open browser",
        "open youtube",
        "open notepad",
        "open file",
        "close chrome",
        "shutdown computer",
        "shut down computer",
        "restart computer",
        "lock computer",
        "open calculator",
    ]

    if any(word in text for word in pc_words):
        routes.append("pc")

    # -----------------------------------------
    # WEB / CURRENT INFORMATION
    # -----------------------------------------
    web_words = [
        "weather",
        "temperature",
        "today",
        "tomorrow",
        "latest",
        "news",
        "current",
        "price",
        "stock",
        "search the web",
        "search online",
        "online",
        "who is",
        "what happened",
    ]

    if any(word in text for word in web_words):
        routes.append("web")

    # -----------------------------------------
    # MEMORY
    # -----------------------------------------
    memory_words = [
        "remember",
        "don't forget",
        "do not forget",
        "do you remember",
        "my name is",
        "what is my name",
        "forget this",
    ]

    if any(word in text for word in memory_words):
        routes.append("memory")

    # -----------------------------------------
    # NORMAL CHAT
    # -----------------------------------------
    if not routes:
        routes.append("chat")

    return routes


def route_message(message: str) -> str:
    """
    Backward-compatible single-route function.
    Returns the first detected subsystem.
    """

    routes = detect_routes(message)
    return routes[0]