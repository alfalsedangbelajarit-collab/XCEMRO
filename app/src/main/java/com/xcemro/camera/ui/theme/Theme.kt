package com.xcemro.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object XcemroColors {
    val ObsidianVoid = Color(0xFF050507)
    val ObsidianDeep = Color(0xFF0B0D12)
    val GlassSurfaceDark = Color(0xB811141C)
    val GlassSurfaceElevated = Color(0xCC181C27)
    val GlassSpecularTop = Color(0x61FFFFFF)
    val GlassSpecularMid = Color(0x14FFFFFF)
    val GlassSpecularRim = Color(0x3894B8E8)
    val GlassSheenTop = Color(0x24FFFFFF)

    val LiquidSilver = Color(0xFFF3F6FC)
    val LiquidMuted = Color(0xFFA2ABB9)
    val LiquidIceAccent = Color(0xFF72D6FF)
    val AmberFlash = Color(0xFFFFCA58)
    val RecordingCrimson = Color(0xFFFF384D)
    val EmeraldReady = Color(0xFF34D399)
}

private val XcemroDarkColorScheme = darkColorScheme(
    primary = XcemroColors.LiquidIceAccent,
    onPrimary = XcemroColors.ObsidianVoid,
    secondary = XcemroColors.LiquidSilver,
    onSecondary = XcemroColors.ObsidianVoid,
    background = XcemroColors.ObsidianVoid,
    onBackground = XcemroColors.LiquidSilver,
    surface = XcemroColors.ObsidianDeep,
    onSurface = XcemroColors.LiquidSilver,
    surfaceVariant = XcemroColors.GlassSurfaceElevated,
    onSurfaceVariant = XcemroColors.LiquidMuted,
    error = XcemroColors.RecordingCrimson
)

private val XcemroTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.6.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
)

@Composable
fun XcemroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = XcemroDarkColorScheme,
        typography = XcemroTypography,
        content = content
    )
}
