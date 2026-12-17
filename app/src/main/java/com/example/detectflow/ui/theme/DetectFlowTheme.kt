package com.example.detectflow.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DetectFlowTokens {
    val DarkBackground = Color(0xFF0B1020)
    val DarkSurface = Color(0xFF121A2B)
    val DarkElevated = Color(0xFF1A2438)
    val DarkCard = Color(0xFF172238)
    val DarkPrimary = Color(0xFF7C5CFF)
    val DarkSecondary = Color(0xFF28C7FA)
    val DarkSuccess = Color(0xFF35D07F)
    val DarkWarning = Color(0xFFFFB547)
    val DarkError = Color(0xFFFF5C70)
    val DarkTextPrimary = Color(0xFFF5F7FF)
    val DarkTextSecondary = Color(0xFFAAB5CC)
    val DarkDivider = Color(0xFF26324A)

    val LightBackground = Color(0xFFF6F8FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightCard = Color(0xFFEEF2FA)
    val LightPrimary = Color(0xFF5B43D6)
    val LightSecondary = Color(0xFF087EA4)
    val LightError = Color(0xFFC62845)
    val LightTextPrimary = Color(0xFF121827)
    val LightTextSecondary = Color(0xFF536078)
    val LightDivider = Color(0xFFD8DFEC)
}

private val DarkColors = darkColorScheme(
    primary = DetectFlowTokens.DarkPrimary,
    secondary = DetectFlowTokens.DarkSecondary,
    tertiary = DetectFlowTokens.DarkSuccess,
    background = DetectFlowTokens.DarkBackground,
    surface = DetectFlowTokens.DarkSurface,
    surfaceVariant = DetectFlowTokens.DarkCard,
    error = DetectFlowTokens.DarkError,
    onPrimary = Color.White,
    onSecondary = DetectFlowTokens.DarkBackground,
    onBackground = DetectFlowTokens.DarkTextPrimary,
    onSurface = DetectFlowTokens.DarkTextPrimary,
    onSurfaceVariant = DetectFlowTokens.DarkTextSecondary,
    outline = DetectFlowTokens.DarkDivider
)

private val LightColors = lightColorScheme(
    primary = DetectFlowTokens.LightPrimary,
    secondary = DetectFlowTokens.LightSecondary,
    tertiary = Color(0xFF179C5B),
    background = DetectFlowTokens.LightBackground,
    surface = DetectFlowTokens.LightSurface,
    surfaceVariant = DetectFlowTokens.LightCard,
    error = DetectFlowTokens.LightError,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = DetectFlowTokens.LightTextPrimary,
    onSurface = DetectFlowTokens.LightTextPrimary,
    onSurfaceVariant = DetectFlowTokens.LightTextSecondary,
    outline = DetectFlowTokens.LightDivider
)

val DetectFlowTypography = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun DetectFlowTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DetectFlowTypography,
        content = content
    )
}

fun formatTimestamp(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Never"
    val fmt = SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}
