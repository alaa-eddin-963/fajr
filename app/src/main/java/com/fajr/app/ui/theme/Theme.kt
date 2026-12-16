package com.fajr.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Fajr {
    val Emerald = Color(0xFF073B35)
    val EmeraldDeep = Color(0xFF042824)
    val EmeraldLight = Color(0xFF0C4A42)
    val EmeraldSurface = Color(0xFF0A443D)
    val Gold = Color(0xFFE8BD70)
    val GoldPale = Color(0xFFF6DDA2)
    val GoldDeep = Color(0xFFC9954B)
    val Ivory = Color(0xFFF4EBDD)
    val Muted = Color(0xFF9DB8AE)
    val Silhouette = Color(0xFF05302A)
}

private val scheme = darkColorScheme(
    primary = Fajr.Gold,
    onPrimary = Fajr.EmeraldDeep,
    primaryContainer = Fajr.EmeraldSurface,
    onPrimaryContainer = Fajr.GoldPale,
    secondary = Fajr.GoldPale,
    onSecondary = Fajr.EmeraldDeep,
    background = Fajr.Emerald,
    onBackground = Fajr.Ivory,
    surface = Fajr.Emerald,
    onSurface = Fajr.Ivory,
    surfaceVariant = Fajr.EmeraldSurface,
    onSurfaceVariant = Fajr.Muted,
    surfaceContainer = Fajr.EmeraldSurface,
    surfaceContainerHigh = Fajr.EmeraldLight,
    outline = Fajr.Gold.copy(alpha = 0.35f),
    outlineVariant = Fajr.Gold.copy(alpha = 0.15f),
)

private val base = Typography()

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        letterSpacing = 1.sp,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Light, letterSpacing = 0.5.sp),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, letterSpacing = 6.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Normal),
    labelLarge = base.labelLarge.copy(letterSpacing = 1.5.sp),
    labelMedium = base.labelMedium.copy(letterSpacing = 2.sp),
)

@Composable
fun FajrTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
