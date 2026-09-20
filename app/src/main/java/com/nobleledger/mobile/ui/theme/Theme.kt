package com.nobleledger.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The Noble palette is the brand, so this deliberately does NOT opt into
 * Material You dynamic colour: an emerald ledger recoloured by the user's
 * wallpaper stops reading as the same product as the iOS app and the web.
 */
private val LightColors = lightColorScheme(
    primary = NobleEmerald,
    onPrimary = Color.White,
    primaryContainer = NobleEmeraldSoft,
    onPrimaryContainer = NobleEmeraldHighlight,
    secondary = NobleSlate,
    onSecondary = Color.White,
    tertiary = NobleBlue,
    onTertiary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6B7280),
    outline = Color(0xFFD1D5DB),
    outlineVariant = Color(0xFFE5E7EB),
    error = NobleWarn,
    onError = Color.White,
    errorContainer = NobleWarnSoft,
    onErrorContainer = NobleWarnText,
)

private val DarkColors = darkColorScheme(
    primary = NobleEmeraldOnDark,
    onPrimary = Color(0xFF00301F),
    primaryContainer = NobleEmeraldHighlight,
    onPrimaryContainer = NobleEmeraldSoft,
    secondary = NobleSlateMuted,
    onSecondary = Color(0xFF0B1220),
    tertiary = Color(0xFF93B4FF),
    onTertiary = Color(0xFF0B1220),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE5E7EB),
    surface = Color(0xFF151C2C),
    onSurface = Color(0xFFE5E7EB),
    surfaceVariant = Color(0xFF1E2636),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF3A4457),
    outlineVariant = Color(0xFF2A3346),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000),
    errorContainer = Color(0xFF5B1717),
    onErrorContainer = NobleWarnSoft,
)

@Composable
fun NBLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = NBTypography,
        content = content,
    )
}
