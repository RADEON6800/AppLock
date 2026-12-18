package app.hanage.AppLock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import app.hanage.AppLock.ui.miuix.MiuixTheme

@Composable
fun AppLockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MiuixTheme(
        darkTheme = darkTheme,
        content = content
    )
}
