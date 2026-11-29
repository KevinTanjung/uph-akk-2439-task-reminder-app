package edu.uph.learn.taskreminder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColors = lightColorScheme(
    primary = PrimaryTeal,
    onPrimary = Color.White,
    primaryContainer = SoftMint,
    onPrimaryContainer = Ink,
    secondary = PrimaryTeal,
    secondaryContainer = SoftMint,
    onSecondaryContainer = Ink,
    tertiary = CoralAccent,
    background = WarmBackground,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = MutedText,
    outline = MutedText,
    outlineVariant = SoftMintLight,
    error = Danger
)

@Composable
fun TaskReminderTheme(content: @Composable () -> Unit) {
    // Screens use the supplied light design, including fixed light backgrounds.
    MaterialTheme(colorScheme = AppColors, typography = Typography, content = content)
}
