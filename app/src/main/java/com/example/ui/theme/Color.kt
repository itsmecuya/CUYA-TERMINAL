package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core AMOLED Cyber Minimalism palette
val AmoledVoid = Color(0xFF030303)
val AmoledBase = Color(0xFF050505)
val SurfaceElevated1 = Color(0xFF0B0B0E)
val SurfaceElevated2 = Color(0xFF101014)
val SurfacePurpleTint = Color(0xFF211B29)

val AccentPurpleDeep = Color(0xFF9333EA)
val AccentPurple = Color(0xFFA855F7)
val AccentPurpleGlow = Color(0xFFC084FC)

// Alternative subtle accent presets selectable in Settings
val AccentVioletDeep = Color(0xFF7C3AED)
val AccentViolet = Color(0xFF8B5CF6)
val AccentVioletGlow = Color(0xFFA78BFA)

val AccentOrchidDeep = Color(0xFFA21CAF)
val AccentOrchid = Color(0xFFD946EF)
val AccentOrchidGlow = Color(0xFFE879F9)

// Neutrals and hairlines
val OutlineSubtle = Color(0xFF1E1E26)
val OutlineStrong = Color(0xFF2E2A3A)
val TextPrimary = Color(0xFFF4F4F6)
val TextSecondary = Color(0xFFA1A1AA)
val TextTertiary = Color(0xFF71717A)

// Semantic status colors (restrained for AMOLED clarity)
val StatusRunning = Color(0xFF34D399)
val StatusRunningBg = Color(0xFF0B241B)
val StatusStarting = Color(0xFFFBBF24)
val StatusStartingBg = Color(0xFF281F09)
val StatusCrashed = Color(0xFFF87171)
val StatusCrashedBg = Color(0xFF2A1010)
val StatusStopped = Color(0xFF94A3B8)
val StatusStoppedBg = Color(0xFF171920)
val StatusInfo = Color(0xFF60A5FA)
val StatusInfoBg = Color(0xFF0F1B2E)

enum class AccentPreset(
    val id: String,
    val label: String,
    val primary: Color,
    val deep: Color,
    val glow: Color
) {
    PURPLE("purple", "Cyber Purple", AccentPurple, AccentPurpleDeep, AccentPurpleGlow),
    VIOLET("violet", "Deep Violet", AccentViolet, AccentVioletDeep, AccentVioletGlow),
    ORCHID("orchid", "Neon Orchid", AccentOrchid, AccentOrchidDeep, AccentOrchidGlow);

    companion object {
        fun fromId(id: String): AccentPreset = entries.firstOrNull { it.id == id } ?: PURPLE
    }
}
