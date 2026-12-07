package app.peekowl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.peekowl.R

// Same names and values as the color library of the Penpot file.
object OwlColors {
    val Background = Color(0xFF070B16)
    val Surface = Color(0xFF0F1626)
    val Raised = Color(0xFF1A2438)
    val Line = Color(0xFF253350)
    val Primary = Color(0xFFF3F4FA)
    val Muted = Color(0xFF8C9ABF)
    val Cyan = Color(0xFF38D6FF)
    val Coral = Color(0xFFE4572E)
    val CoralText = Color(0xFFFF8A66)
}

@OptIn(ExperimentalTextApi::class)
private val Manrope = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { weight ->
        Font(
            R.font.manrope,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

private val OwlTypography = Typography().run {
    copy(
        bodyLarge = bodyLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.Medium),
        bodyMedium = bodyMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.Medium),
        bodySmall = bodySmall.copy(fontFamily = Manrope, fontWeight = FontWeight.Medium),
        titleLarge = titleLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold),
        titleMedium = titleMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold),
        labelLarge = labelLarge.copy(fontFamily = Manrope, fontWeight = FontWeight.Bold),
        labelMedium = labelMedium.copy(fontFamily = Manrope, fontWeight = FontWeight.Bold),
    )
}

private val OwlColorScheme = darkColorScheme(
    primary = OwlColors.Cyan,
    onPrimary = OwlColors.Surface,
    background = OwlColors.Background,
    onBackground = OwlColors.Primary,
    surface = OwlColors.Background,
    onSurface = OwlColors.Primary,
    onSurfaceVariant = OwlColors.Muted,
    outline = OwlColors.Line,
    outlineVariant = OwlColors.Line,
    error = OwlColors.Coral,
)

/** The design is dark only, so the system theme is ignored on purpose. */
@Composable
fun PeekOwlTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OwlColorScheme, typography = OwlTypography, content = content)
}
