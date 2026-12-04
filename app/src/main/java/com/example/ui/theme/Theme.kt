package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = NeonSakura,
    onPrimary = OnNeonSakura,
    primaryContainer = DarkSakuraContainer,
    onPrimaryContainer = OnDarkSakuraContainer,
    secondary = PeriwinkleGlow,
    onSecondary = OnPeriwinkleGlow,
    secondaryContainer = DarkIndigoContainer,
    onSecondaryContainer = OnDarkIndigoContainer,
    tertiary = AquaLuminous,
    onTertiary = OnAquaLuminous,
    tertiaryContainer = DarkSkyContainer,
    onTertiaryContainer = OnDarkSkyContainer,
    background = SumiBackground,
    onBackground = OnSumi,
    surface = SlateSurface,
    onSurface = OnSumi,
    surfaceVariant = ElevatedSlateSurface,
    onSurfaceVariant = MutedSilver,
    outline = DarkHairline,
    outlineVariant = DarkHairline
)

private val LightColorScheme = lightColorScheme(
    primary = SakuraRose,
    onPrimary = OnSakuraRose,
    primaryContainer = SakuraContainer,
    onPrimaryContainer = OnSakuraContainer,
    secondary = IndigoInk,
    onSecondary = OnIndigoInk,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = OnIndigoContainer,
    tertiary = SkyAtelier,
    onTertiary = OnSkyAtelier,
    tertiaryContainer = SkyContainer,
    onTertiaryContainer = OnSkyContainer,
    background = WashiBackground,
    onBackground = OnWashi,
    surface = AlabasterSurface,
    onSurface = OnWashi,
    surfaceVariant = SoftStoneSurface,
    onSurfaceVariant = MutedSlate,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder
)

val AnimeColorShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AnimeColorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AnimeColorTypography,
        shapes = AnimeColorShapes,
        content = content
    )
}
