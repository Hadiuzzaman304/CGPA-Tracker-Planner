package com.cgpatracker.app.ui.theme

import androidx.compose.ui.graphics.Color

// Exact palette sampled from user image: #D82800 (Flame Red), #F89000 (Warm Orange), #F8C000 (Golden Amber)
val FlameRed = Color(0xFFD82800)
val WarmOrange = Color(0xFFF89000)
val GoldenAmber = Color(0xFFF8C000)

// Light Palette
val PrimaryLight = FlameRed
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFFFEAE0)
val OnPrimaryContainerLight = Color(0xFF5A1000)

val SecondaryLight = Color(0xFFD97700)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFFFF0D4)
val OnSecondaryContainerLight = Color(0xFF4D2800)

val TertiaryLight = Color(0xFFC49200)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFFFF5CC)
val OnTertiaryContainerLight = Color(0xFF453300)

val BackgroundLight = Color(0xFFFFFBF8)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF7EFEA)
val OutlineLight = Color(0xFFDCC8BE)
val OutlineVariantLight = Color(0xFFEDE0D8)
val TextPrimaryLight = Color(0xFF1F1612)
val TextSecondaryLight = Color(0xFF6B5349)

// Dark Palette
val PrimaryDark = Color(0xFFFF6E45)
val OnPrimaryDark = Color(0xFF330800)
val PrimaryContainerDark = Color(0xFF7A1900)
val OnPrimaryContainerDark = Color(0xFFFFDED2)

val SecondaryDark = WarmOrange
val OnSecondaryDark = Color(0xFF2D1800)
val SecondaryContainerDark = Color(0xFF593300)
val OnSecondaryContainerDark = Color(0xFFFFE6BF)

val TertiaryDark = GoldenAmber
val OnTertiaryDark = Color(0xFF2B2000)
val TertiaryContainerDark = Color(0xFF523E00)
val OnTertiaryContainerDark = Color(0xFFFFF0B8)

val BackgroundDark = Color(0xFF140E0C)
val SurfaceDark = Color(0xFF1D1512)
val SurfaceVariantDark = Color(0xFF2A1F1B)
val OutlineDark = Color(0xFF5E483E)
val OutlineVariantDark = Color(0xFF342620)
val TextPrimaryDark = Color(0xFFFFF7F2)
val TextSecondaryDark = Color(0xFFC8B2A8)

// Semantic Status Colors (strictly derived from Golden Amber / Warm Orange / Flame Red)
val EmeraldSuccessLight = Color(0xFF9A6F00)
val EmeraldSuccessContainerLight = Color(0xFFFFF3C4)
val EmeraldSuccessDark = GoldenAmber
val EmeraldSuccessContainerDark = Color(0xFF4A3800)

val AmberWarningLight = Color(0xFFD46B00)
val AmberWarningContainerLight = Color(0xFFFFEBD2)
val AmberWarningDark = WarmOrange
val AmberWarningContainerDark = Color(0xFF542E00)

val CrimsonErrorLight = Color(0xFFC42200)
val CrimsonErrorContainerLight = Color(0xFFFFE0D6)
val CrimsonErrorDark = Color(0xFFFF7252)
val CrimsonErrorContainerDark = Color(0xFF661400)
