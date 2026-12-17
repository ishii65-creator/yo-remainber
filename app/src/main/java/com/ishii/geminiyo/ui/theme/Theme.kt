package com.ishii.geminiyo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val GeminiOrchid = Color(0xFFD69FE0)
val GeminiLavender = Color(0xFFA992EE)
val GeminiPeriwinkle = Color(0xFF8B84EC)
val GeminiDeepIndigo = Color(0xFF2B2252)
val GeminiSurface = Color(0xFFFAF7FF)
val GeminiSurfaceVariant = Color(0xFFF1EBFA)
val GeminiStarGold = Color(0xFFFFD86B)

private val LightColors = lightColorScheme(
    primary = Color(0xFF7A63E6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE4FF),
    onPrimaryContainer = GeminiDeepIndigo,
    secondary = Color(0xFFC97FD6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF9E6FC),
    onSecondaryContainer = Color(0xFF471B52),
    background = GeminiSurface,
    onBackground = GeminiDeepIndigo,
    surface = Color.White,
    onSurface = GeminiDeepIndigo,
    surfaceVariant = GeminiSurfaceVariant,
    onSurfaceVariant = Color(0xFF5D5378),
    outline = Color(0xFFD8CFF0)
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )
)

/**
 * Vibrant yet soft pastel-inspired gradients for friend Yo buttons,
 * harmonized with Gemini-kun's lavender/orchid/star palette.
 */
object FriendCardPalette {
    private val gradients: List<Pair<Color, Color>> = listOf(
        Color(0xFF9B7CF6) to Color(0xFF7B8FF7), // Gemini Lavender -> Periwinkle
        Color(0xFFDF8BE0) to Color(0xFFB386F6), // Orchid Pink -> Lavender
        Color(0xFF6BB5F5) to Color(0xFF7E8DF2), // Sky -> Indigo
        Color(0xFF5FCBB3) to Color(0xFF58A6E5), // Mint -> Aqua
        Color(0xFFF495B4) to Color(0xFFDA8CE3), // Berry Peach -> Orchid
        Color(0xFFF6A77A) to Color(0xFFEC84A8)  // Warm Coral -> Rose
    )

    fun brushFor(colorIndex: Int): Brush {
        val pair = gradients[Math.floorMod(colorIndex, gradients.size)]
        return Brush.horizontalGradient(listOf(pair.first, pair.second))
    }
}

@Composable
fun GeminiYoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
