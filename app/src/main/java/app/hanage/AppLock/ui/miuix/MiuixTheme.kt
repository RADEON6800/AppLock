package app.hanage.AppLock.ui.miuix

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * HyperOS / MIUIX の設計思想に沿った純 Jetpack Compose 製デザインシステム。
 * 外部の top.yukonga.miuix.kmp ライブラリ依存を持たずに安定ビルドできるよう、
 * このパッケージに集約しています。
 */
@Immutable
data class MiuixColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceSecondary: Color,
    val onSurfaceTertiary: Color,
    val outline: Color,
    val divider: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val secondaryButton: Color,
    val onSecondaryButton: Color,
    val disabled: Color,
    val onDisabled: Color,
    val isDark: Boolean
)

val MiuixLightColors = MiuixColors(
    primary = Color(0xFF3482FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5F0FF),
    onPrimaryContainer = Color(0xFF1558C0),
    background = Color(0xFFF7F7F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEEEEE),
    surfaceElevated = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    onSurface = Color(0xFF111111),
    onSurfaceSecondary = Color(0xFF666666),
    onSurfaceTertiary = Color(0xFF999999),
    outline = Color(0x1A000000),
    divider = Color(0x14000000),
    error = Color(0xFFE53935),
    errorContainer = Color(0xFFFFECEC),
    onErrorContainer = Color(0xFFB71C1C),
    success = Color(0xFF16A34A),
    successContainer = Color(0xFFE8F6EC),
    onSuccessContainer = Color(0xFF0F6B32),
    warningContainer = Color(0xFFFFF4E5),
    onWarningContainer = Color(0xFF8A4B00),
    secondaryButton = Color(0xFFEDEDED),
    onSecondaryButton = Color(0xFF1A1A1A),
    disabled = Color(0xFFE0E0E0),
    onDisabled = Color(0xFF9E9E9E),
    isDark = false
)

val MiuixDarkColors = MiuixColors(
    primary = Color(0xFF478BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1A2F52),
    onPrimaryContainer = Color(0xFF91BCFF),
    background = Color(0xFF000000),
    surface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFF2C2C2E),
    surfaceElevated = Color(0xFF242426),
    onBackground = Color(0xFFF2F2F7),
    onSurface = Color(0xFFF2F2F7),
    onSurfaceSecondary = Color(0xFF9A9AA1),
    onSurfaceTertiary = Color(0xFF6E6E73),
    outline = Color(0x26FFFFFF),
    divider = Color(0x22FFFFFF),
    error = Color(0xFFFF5A5F),
    errorContainer = Color(0xFF3E1C1E),
    onErrorContainer = Color(0xFFFF9E9E),
    success = Color(0xFF34C759),
    successContainer = Color(0xFF163521),
    onSuccessContainer = Color(0xFF8AE7A1),
    warningContainer = Color(0xFF3B2B14),
    onWarningContainer = Color(0xFFFFC97A),
    secondaryButton = Color(0xFF2C2C2E),
    onSecondaryButton = Color(0xFFF2F2F7),
    disabled = Color(0xFF2A2A2D),
    onDisabled = Color(0xFF6E6E73),
    isDark = true
)

val LocalMiuixColors = staticCompositionLocalOf { MiuixLightColors }

object MiuixTheme {
    val colors: MiuixColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMiuixColors.current
}

private fun MiuixColors.toMaterialColorScheme(): ColorScheme {
    return if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = onSurface,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceSecondary,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceVariant,
            surfaceContainerHighest = surfaceElevated,
            outline = outline,
            outlineVariant = divider,
            error = error,
            onError = onPrimary,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = onSurface,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceSecondary,
            surfaceContainerLowest = surface,
            surfaceContainerLow = surface,
            surfaceContainer = background,
            surfaceContainerHigh = surfaceVariant,
            surfaceContainerHighest = surfaceVariant,
            outline = outline,
            outlineVariant = divider,
            error = error,
            onError = onPrimary,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer
        )
    }
}

@Composable
fun MiuixTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) MiuixDarkColors else MiuixLightColors
    CompositionLocalProvider(LocalMiuixColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterialColorScheme(),
            content = content
        )
    }
}
