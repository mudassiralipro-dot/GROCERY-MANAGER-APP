package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light palette — Fresh Market Emerald & Warm Cream
val EmeraldPrimary = Color(0xFF0F5C4D)
val EmeraldOnPrimary = Color(0xFFFFFFFF)
val EmeraldPrimaryContainer = Color(0xFFCDECE1)
val EmeraldOnPrimaryContainer = Color(0xFF03211A)

val TerracottaSecondary = Color(0xFFC96528)
val TerracottaOnSecondary = Color(0xFFFFFFFF)
val TerracottaSecondaryContainer = Color(0xFFFFE1CE)
val TerracottaOnSecondaryContainer = Color(0xFF391400)

val MarketGoldTertiary = Color(0xFF8C5D08)
val MarketGoldOnTertiary = Color(0xFFFFFFFF)
val MarketGoldTertiaryContainer = Color(0xFFFFE6B3)
val MarketGoldOnTertiaryContainer = Color(0xFF2D1B00)

val WarmCreamBackground = Color(0xFFFAF7F1)
val WarmCreamOnBackground = Color(0xFF1A1F1D)
val WarmSurface = Color(0xFFFAF7F1)
val WarmOnSurface = Color(0xFF1A1F1D)
val WarmSurfaceVariant = Color(0xFFEBE6DC)
val WarmOnSurfaceVariant = Color(0xFF47524D)
val WarmSurfaceLowest = Color(0xFFFFFFFF)
val WarmSurfaceLow = Color(0xFFF5F1E9)
val WarmSurfaceContainer = Color(0xFFEFEAE0)
val WarmSurfaceHigh = Color(0xFFE9E3D8)
val WarmSurfaceHighest = Color(0xFFE2DCD0)
val WarmOutline = Color(0xFF727E78)
val WarmOutlineVariant = Color(0xFFD5CFC3)

val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF410002)

// Dark palette — Deep Pine Ledger
val EmeraldPrimaryDark = Color(0xFF7ED4BE)
val EmeraldOnPrimaryDark = Color(0xFF00382C)
val EmeraldPrimaryContainerDark = Color(0xFF005141)
val EmeraldOnPrimaryContainerDark = Color(0xFFCDECE1)

val TerracottaSecondaryDark = Color(0xFFFFB68B)
val TerracottaOnSecondaryDark = Color(0xFF542200)
val TerracottaSecondaryContainerDark = Color(0xFF76330A)
val TerracottaOnSecondaryContainerDark = Color(0xFFFFE1CE)

val MarketGoldTertiaryDark = Color(0xFFF6C26B)
val MarketGoldOnTertiaryDark = Color(0xFF492E00)
val MarketGoldTertiaryContainerDark = Color(0xFF694400)
val MarketGoldOnTertiaryContainerDark = Color(0xFFFFE6B3)

val PineBackgroundDark = Color(0xFF0E1614)
val PineOnBackgroundDark = Color(0xFFE1EAE6)
val PineSurfaceDark = Color(0xFF0E1614)
val PineOnSurfaceDark = Color(0xFFE1EAE6)
val PineSurfaceVariantDark = Color(0xFF283430)
val PineOnSurfaceVariantDark = Color(0xFFBAC6C0)
val PineSurfaceLowestDark = Color(0xFF09100E)
val PineSurfaceLowDark = Color(0xFF131D1A)
val PineSurfaceContainerDark = Color(0xFF17221F)
val PineSurfaceHighDark = Color(0xFF212D29)
val PineSurfaceHighestDark = Color(0xFF2C3834)
val PineOutlineDark = Color(0xFF86928C)
val PineOutlineVariantDark = Color(0xFF394641)

val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD6)

@Immutable
data class SemanticColors(
    val profit: Color,
    val profitContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
)

val LightSemanticColors = SemanticColors(
    profit = Color(0xFF137333),
    profitContainer = Color(0xFFD4F0DD),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF0D6),
    danger = Color(0xFFC02626),
    dangerContainer = Color(0xFFFEE2E2),
    info = Color(0xFF1D5B8F),
    infoContainer = Color(0xFFDCEBF8),
)

val DarkSemanticColors = SemanticColors(
    profit = Color(0xFF7BE39C),
    profitContainer = Color(0xFF104224),
    warning = Color(0xFFF8BE62),
    warningContainer = Color(0xFF4C3304),
    danger = Color(0xFFFF8F8A),
    dangerContainer = Color(0xFF5D1313),
    info = Color(0xFF8FC4F5),
    infoContainer = Color(0xFF113557),
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
