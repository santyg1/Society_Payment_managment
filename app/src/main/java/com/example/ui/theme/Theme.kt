package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DuesStatusColors(
    val paidContainer: Color,
    val paidContent: Color,
    val pendingContainer: Color,
    val pendingContent: Color,
    val unpaidContainer: Color,
    val unpaidContent: Color,
)

val LocalDuesStatusColors = staticCompositionLocalOf {
    DuesStatusColors(
        paidContainer = StatusPaidBgLight,
        paidContent = StatusPaidTextLight,
        pendingContainer = StatusPendingBgLight,
        pendingContent = StatusPendingTextLight,
        unpaidContainer = StatusUnpaidBgLight,
        unpaidContent = StatusUnpaidTextLight,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldInk,
    secondary = GoldBurnished,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldInk,
    tertiary = EmeraldMedium,
    onTertiary = Color.White,
    background = IvorySurface,
    onBackground = SlateInk,
    surface = CardWhite,
    onSurface = SlateInk,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = HairlineBorder,
    outlineVariant = IvorySurfaceVariant,
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorRedLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = MintAccent,
    onPrimary = EmeraldInk,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = EmeraldSoft,
    secondary = GoldAccentDark,
    onSecondary = GoldInk,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldContainer,
    tertiary = GoldBright,
    onTertiary = GoldInk,
    background = ObsidianBackground,
    onBackground = DarkInk,
    surface = ObsidianSurface,
    onSurface = DarkInk,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = DarkMuted,
    outline = DarkBorder,
    outlineVariant = ObsidianSurfaceHigh,
    error = ErrorRedDark,
    onError = ErrorContainerDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorRedDark,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DuesLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) {
        DuesStatusColors(
            paidContainer = StatusPaidBgDark,
            paidContent = StatusPaidTextDark,
            pendingContainer = StatusPendingBgDark,
            pendingContent = StatusPendingTextDark,
            unpaidContainer = StatusUnpaidBgDark,
            unpaidContent = StatusUnpaidTextDark,
        )
    } else {
        DuesStatusColors(
            paidContainer = StatusPaidBgLight,
            paidContent = StatusPaidTextLight,
            pendingContainer = StatusPendingBgLight,
            pendingContent = StatusPendingTextLight,
            unpaidContainer = StatusUnpaidBgLight,
            unpaidContent = StatusUnpaidTextLight,
        )
    }

    CompositionLocalProvider(LocalDuesStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
