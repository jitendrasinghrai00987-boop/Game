package com.example.data

enum class RoomType(val label: String) {
    ALL("All"),
    LIVING_ROOM("Living Room"),
    WORKSHOP("Workshop"),
    BEDROOM("Bedroom"),
    PERIMETER("Perimeter")
}

enum class DeviceCategory {
    LIGHT,
    CLIMATE,
    SECURITY,
    AUDIO,
    SHADES,
    PURIFIER
}

enum class CoreVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ALERT
}

enum class LogSource(val badge: String) {
    VOICE("VOICE"),
    AI("JARVIS"),
    HOME("HOME"),
    GAME("AEGIS"),
    SYSTEM("SYS")
}

data class SmartDevice(
    val id: String,
    val name: String,
    val room: RoomType,
    val category: DeviceCategory,
    val isOn: Boolean,
    val level: Int,
    val minLevel: Int,
    val maxLevel: Int,
    val unit: String,
    val modeLabel: String,
    val baseWatts: Int
) {
    val activeWatts: Int
        get() = if (!isOn) 0 else when (category) {
            DeviceCategory.CLIMATE -> baseWatts
            DeviceCategory.SECURITY -> baseWatts
            else -> ((baseWatts * (level.coerceAtLeast(10) / 100f))).toInt().coerceAtLeast(5)
        }
}

data class HomeScene(
    val id: String,
    val name: String,
    val subtitle: String,
    val statusText: String
)

data class ChatEntry(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val hudBadge: String? = null,
    val timestampLabel: String
)

data class TelemetryLogEntry(
    val id: String,
    val timestamp: String,
    val source: LogSource,
    val title: String,
    val detail: String,
    val isAlert: Boolean = false
)

object DefaultSmartHomeData {
    val initialDevices: List<SmartDevice> = listOf(
        SmartDevice(
            id = "living_lights",
            name = "Arc Ceiling Array",
            room = RoomType.LIVING_ROOM,
            category = DeviceCategory.LIGHT,
            isOn = true,
            level = 72,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Cool Daylight",
            baseWatts = 65
        ),
        SmartDevice(
            id = "main_thermostat",
            name = "Quantum Climate",
            room = RoomType.LIVING_ROOM,
            category = DeviceCategory.CLIMATE,
            isOn = true,
            level = 70,
            minLevel = 60,
            maxLevel = 82,
            unit = "°F",
            modeLabel = "Auto Eco",
            baseWatts = 420
        ),
        SmartDevice(
            id = "front_lock",
            name = "Biometric Door Lock",
            room = RoomType.PERIMETER,
            category = DeviceCategory.SECURITY,
            isOn = true,
            level = 100,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Secured",
            baseWatts = 8
        ),
        SmartDevice(
            id = "workshop_lights",
            name = "Lab Bench Strip",
            room = RoomType.WORKSHOP,
            category = DeviceCategory.LIGHT,
            isOn = true,
            level = 90,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Precision 5000K",
            baseWatts = 85
        ),
        SmartDevice(
            id = "acoustic_core",
            name = "Spatial Audio Core",
            room = RoomType.LIVING_ROOM,
            category = DeviceCategory.AUDIO,
            isOn = false,
            level = 45,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Spatial Standby",
            baseWatts = 48
        ),
        SmartDevice(
            id = "bedroom_blinds",
            name = "Electrochromic Blinds",
            room = RoomType.BEDROOM,
            category = DeviceCategory.SHADES,
            isOn = true,
            level = 60,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Tint Open",
            baseWatts = 14
        ),
        SmartDevice(
            id = "air_purifier",
            name = "HEPA Ionizer Matrix",
            room = RoomType.BEDROOM,
            category = DeviceCategory.PURIFIER,
            isOn = true,
            level = 40,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Silent Flow",
            baseWatts = 38
        ),
        SmartDevice(
            id = "perimeter_sensors",
            name = "Perimeter Drone Grid",
            room = RoomType.PERIMETER,
            category = DeviceCategory.SECURITY,
            isOn = true,
            level = 100,
            minLevel = 0,
            maxLevel = 100,
            unit = "%",
            modeLabel = "Armed",
            baseWatts = 24
        )
    )

    val scenes: List<HomeScene> = listOf(
        HomeScene(
            id = "morning_wake",
            name = "Morning Wake",
            subtitle = "75% lights · Blinds 100% · 71°F",
            statusText = "MORNING PROTOCOL"
        ),
        HomeScene(
            id = "focus_lab",
            name = "Focus Lab",
            subtitle = "Lab 100% · Purifier 70% · Quiet",
            statusText = "WORKSHOP OVERDRIVE"
        ),
        HomeScene(
            id = "movie_night",
            name = "Movie Night",
            subtitle = "Lights 15% · Audio 65% · Blinds 0%",
            statusText = "CINEMA IMMERSION"
        ),
        HomeScene(
            id = "night_lockdown",
            name = "Night Lockdown",
            subtitle = "All locks armed · Lights off · 68°F",
            statusText = "PERIMETER LOCKED"
        )
    )
}
