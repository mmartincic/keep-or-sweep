package app.keeporsweep.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.keeporsweep.R

// Immich palette
val ImmichPrimary = Color(0xFF4250AF)
val ImmichDarkPrimary = Color(0xFFACCBFA)
val SweepRed = Color(0xFFE5484D)
val KeepGreen = Color(0xFF30A46C)

private val Light = lightColorScheme(
    primary = ImmichPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF00105C),
    secondary = Color(0xFF5B5D72),
    secondaryContainer = Color(0xFFE0E0F9),
    onSecondaryContainer = Color(0xFF181A2C),
    background = Color.White,
    onBackground = Color(0xFF1B1B1F),
    surface = Color.White,
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = Color(0xFF46464F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F7FC),
    surfaceContainer = Color(0xFFF1F2FA),
    surfaceContainerHigh = Color(0xFFEBECF5),
    surfaceContainerHighest = Color(0xFFE5E6F0),
    outline = Color(0xFF777680),
    outlineVariant = Color(0xFFDBDCE6),
    error = Color(0xFFBA1A1A),
)

private val Dark = darkColorScheme(
    primary = ImmichDarkPrimary,
    onPrimary = Color(0xFF0E1D3A),
    primaryContainer = Color(0xFF29386B),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFFC4C5DD),
    secondaryContainer = Color(0xFF2B2E42),
    onSecondaryContainer = Color(0xFFE0E0F9),
    background = Color.Black,
    onBackground = Color(0xFFE4E1E6),
    surface = Color.Black,
    onSurface = Color(0xFFE4E1E6),
    surfaceVariant = Color(0xFF2A2B31),
    onSurfaceVariant = Color(0xFFC7C5D0),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF111214),
    surfaceContainer = Color(0xFF17181C),
    surfaceContainerHigh = Color(0xFF1F2025),
    surfaceContainerHighest = Color(0xFF292A2F),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF34353B),
    error = Color(0xFFFFB4AB),
)

@OptIn(ExperimentalTextApi::class)
private fun overpass(weight: Int) = Font(
    R.font.overpass,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Overpass = FontFamily(overpass(400), overpass(500), overpass(600), overpass(700))

private val Base = Typography()
private val AppTypography = Typography(
    displayLarge = Base.displayLarge.copy(fontFamily = Overpass),
    displayMedium = Base.displayMedium.copy(fontFamily = Overpass),
    displaySmall = Base.displaySmall.copy(fontFamily = Overpass),
    headlineLarge = Base.headlineLarge.copy(fontFamily = Overpass, fontWeight = FontWeight.Bold),
    headlineMedium = Base.headlineMedium.copy(fontFamily = Overpass, fontWeight = FontWeight.Bold),
    headlineSmall = Base.headlineSmall.copy(fontFamily = Overpass, fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.copy(fontFamily = Overpass, fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontFamily = Overpass, fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontFamily = Overpass, fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(fontFamily = Overpass),
    bodyMedium = Base.bodyMedium.copy(fontFamily = Overpass),
    bodySmall = Base.bodySmall.copy(fontFamily = Overpass),
    labelLarge = Base.labelLarge.copy(fontFamily = Overpass, fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.copy(fontFamily = Overpass, fontWeight = FontWeight.SemiBold),
    labelSmall = Base.labelSmall.copy(fontFamily = Overpass),
)

@Composable
fun KeepOrSweepTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
        content = content,
    )
}

val isDark: Boolean
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background == Color.Black
