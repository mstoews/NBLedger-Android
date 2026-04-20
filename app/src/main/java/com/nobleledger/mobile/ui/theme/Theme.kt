package com.nobleledger.mobile.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = BrandAccent,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = BrandMid,
    onPrimaryContainer = androidx.compose.ui.graphics.Color.White,
    surface = NeutralSurface,
    onSurface = NeutralOnSurface,
    error = DangerRed,
)

private val DarkColors = darkColorScheme(
    primary = BrandAccent,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = BrandDeep,
    onPrimaryContainer = androidx.compose.ui.graphics.Color.White,
    error = DangerRed,
)

@Composable
fun NBLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true, // respect Material You on API 31+
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NBTypography,
        content = content,
    )
}
