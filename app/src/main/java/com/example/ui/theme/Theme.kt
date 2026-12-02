package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CarLiveDarkColorScheme =
  darkColorScheme(
    primary = NeonMint,
    onPrimary = DarkMintInk,
    primaryContainer = ElevatedPit,
    onPrimaryContainer = NeonMint,
    secondary = ElectricCyan,
    onSecondary = DeepCyanInk,
    secondaryContainer = DeepSlate,
    onSecondaryContainer = ElectricCyan,
    tertiary = AmberCar,
    onTertiary = MidnightAsphalt,
    background = MidnightAsphalt,
    onBackground = Color.White,
    surface = DeepSlate,
    onSurface = Color.White,
    surfaceVariant = ElevatedPit,
    onSurfaceVariant = MintTextMuted,
    error = CrimsonCar,
    onError = Color.White,
    outline = SubtleOutline,
  )

private val CarLiveShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
  )

@Composable
fun CarLiveTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = CarLiveDarkColorScheme,
    typography = CarLiveTypography,
    shapes = CarLiveShapes,
    content = content,
  )
}
