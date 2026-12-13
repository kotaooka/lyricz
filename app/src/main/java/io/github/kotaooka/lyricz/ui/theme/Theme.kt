package io.github.kotaooka.lyricz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.kotaooka.lyricz.R

private val Gold = Color(0xFFFFB12F)
private val OnGold = Color(0xFF333333)

@Immutable
data class Glass(val ground: Color, val veil: Color, val pane: Color, val line: Color, val backdropAlpha: Float)

private val DarkGlass = Glass(
    ground = Color(0xFF121212),
    veil = Color(0x8C121212),
    pane = Color(0x8C242424),
    line = Color(0x1FFFFFFF),
    backdropAlpha = 0.55f,
)
private val LightGlass = Glass(
    ground = Color(0xFFFFFFFF),
    veil = Color(0xB8FFFFFF),
    pane = Color(0x99FFFFFF),
    line = Color(0x14000000),
    backdropAlpha = 0.6f,
)

val LocalGlass = staticCompositionLocalOf { DarkGlass }

private val DarkColors = darkColorScheme(
    primary = Gold,
    onPrimary = OnGold,
    background = Color(0xFF121212),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceContainer = Color(0xFF242424),
    surfaceContainerHigh = Color(0xFF2C2C2C),
    outline = Color(0xFF5E5E5E),
    outlineVariant = Color(0xFF3A3A3A),
    secondaryContainer = Gold,
    onSecondaryContainer = OnGold,
)

private val LightColors = lightColorScheme(
    primary = Gold,
    onPrimary = OnGold,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF333333),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF333333),
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF616161),
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHigh = Color(0xFFEAEAEA),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFFDDDDDD),
    secondaryContainer = Gold,
    onSecondaryContainer = OnGold,
)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Sora = FontFamily(variable(R.font.sora, 400), variable(R.font.sora, 600))
val MPlus2 = FontFamily(variable(R.font.mplus2, 400), variable(R.font.mplus2, 500), variable(R.font.mplus2, 700))

private val LyriczTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Sora, fontWeight = FontWeight(600), fontSize = 30.sp, lineHeight = 38.sp),
    headlineSmall = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(700), fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Sora, fontWeight = FontWeight(400), fontSize = 20.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = Sora, fontWeight = FontWeight(600), fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(400), fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(400), fontSize = 15.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(400), fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(500), fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(500), fontSize = 14.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = MPlus2, fontWeight = FontWeight(400), fontSize = 12.sp, lineHeight = 16.sp),
)

@Composable
fun LyriczTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlass provides if (dark) DarkGlass else LightGlass) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = LyriczTypography,
            content = content,
        )
    }
}
