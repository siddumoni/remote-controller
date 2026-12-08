package com.siddu.remote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = IndigoSoft,
    onPrimaryContainer = Ink,
    secondary = Indigo,
    onSecondary = Color.White,
    background = Canvas,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEEF0F7),
    onSurfaceVariant = Muted,
    outline = Hairline,
    error = PowerRed,
    onError = Color.White,
)

private val base = Typography()

private val AppTypography = base.copy(
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = 3.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
)

/** Light theme only, by design: there is deliberately no dark color scheme. */
@Composable
fun SidduRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content,
    )
}

/** Orange theme for the Fire TV screens only. */
@Composable
fun FireTheme(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAccent provides FireOrange,
        LocalAccentSoft provides FireOrangeSoft,
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                primary = FireOrange,
                onPrimary = Ink,
                primaryContainer = FireOrangeSoft,
                secondary = FireOrange,
                onSecondary = Ink,
                background = FireCanvas,
            ),
            typography = MaterialTheme.typography,
            content = content,
        )
    }
}
