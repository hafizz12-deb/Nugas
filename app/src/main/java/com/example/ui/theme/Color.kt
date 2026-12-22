package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Dark Mode — Kain Tinta Espresso (Default)
val DarkBg = Color(0xFF141210)
val DarkSurfaceLow = Color(0xFF1B1815)
val DarkSurface = Color(0xFF221E1A)
val DarkSurfaceHigh = Color(0xFF2C2722)
val DarkSurfaceHighest = Color(0xFF363029)
val DarkHairline = Color(0xFF3A332C)
val DarkInk = Color(0xFFF2ECE1)
val DarkInkMuted = Color(0xFFA89E91)
val DarkInkSubtle = Color(0xFF7B7266)
val DarkTerracotta = Color(0xFFD97757)
val DarkOnTerracotta = Color(0xFF1C100B)
val DarkTerracottaContainer = Color(0xFF3E241B)
val DarkSage = Color(0xFF8FA68E)
val DarkOnSage = Color(0xFF111B11)
val DarkSageContainer = Color(0xFF222E22)
val DarkBrass = Color(0xFFC9A461)
val DarkBrassContainer = Color(0xFF332917)
val DarkDanger = Color(0xFFE06D60)
val DarkDangerContainer = Color(0xFF3C1F1C)
val DarkAtmosphereGlow = Color(0xFF2A1D15)

// Light Mode — Kertas Katun Gading
val LightBg = Color(0xFFF7F3EB)
val LightSurfaceLow = Color(0xFFEFE9DE)
val LightSurface = Color(0xFFE8E0D3)
val LightSurfaceHigh = Color(0xFFDFD6C7)
val LightSurfaceHighest = Color(0xFFD5CBB9)
val LightHairline = Color(0xFFCEC4B3)
val LightInk = Color(0xFF1F1A16)
val LightInkMuted = Color(0xFF6B6055)
val LightInkSubtle = Color(0xFF8F8375)
val LightTerracotta = Color(0xFFB55032)
val LightOnTerracotta = Color(0xFFFFF8F4)
val LightTerracottaContainer = Color(0xFFF1DCD4)
val LightSage = Color(0xFF4F6B50)
val LightOnSage = Color(0xFFF4F8F4)
val LightSageContainer = Color(0xFFDCE6DC)
val LightBrass = Color(0xFF8F6A28)
val LightBrassContainer = Color(0xFFEFE4CC)
val LightDanger = Color(0xFFAC3E32)
val LightDangerContainer = Color(0xFFF4DAD6)
val LightAtmosphereGlow = Color(0xFFEDE2CE)

@Immutable
data class JejakExtendedColors(
    val hairline: Color,
    val inkSubtle: Color,
    val sage: Color,
    val sageContainer: Color,
    val brass: Color,
    val brassContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val atmosphereGlow: Color,
    val isDark: Boolean,
)

val DarkJejakExtended = JejakExtendedColors(
    hairline = DarkHairline,
    inkSubtle = DarkInkSubtle,
    sage = DarkSage,
    sageContainer = DarkSageContainer,
    brass = DarkBrass,
    brassContainer = DarkBrassContainer,
    danger = DarkDanger,
    dangerContainer = DarkDangerContainer,
    atmosphereGlow = DarkAtmosphereGlow,
    isDark = true,
)

val LightJejakExtended = JejakExtendedColors(
    hairline = LightHairline,
    inkSubtle = LightInkSubtle,
    sage = LightSage,
    sageContainer = LightSageContainer,
    brass = LightBrass,
    brassContainer = LightBrassContainer,
    danger = LightDanger,
    dangerContainer = LightDangerContainer,
    atmosphereGlow = LightAtmosphereGlow,
    isDark = false,
)
