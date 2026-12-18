package moe.shizuku.manager.ui

import android.app.Activity
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
fun isShizukuDarkTheme(): Boolean {
    return when (UiSettings.nightMode) {
        AppCompatDelegate.MODE_NIGHT_YES -> true
        AppCompatDelegate.MODE_NIGHT_NO -> false
        else -> isSystemInDarkTheme()
    }
}

@Composable
fun MiuixShizukuTheme(
    darkTheme: Boolean = isShizukuDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useSystemColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && UiSettings.useSystemColor
    val nightMode = UiSettings.nightMode

    val mode = when {
        useSystemColor && nightMode == AppCompatDelegate.MODE_NIGHT_YES -> ColorSchemeMode.MonetDark
        useSystemColor && nightMode == AppCompatDelegate.MODE_NIGHT_NO -> ColorSchemeMode.MonetLight
        useSystemColor -> ColorSchemeMode.MonetSystem
        nightMode == AppCompatDelegate.MODE_NIGHT_YES -> ColorSchemeMode.Dark
        nightMode == AppCompatDelegate.MODE_NIGHT_NO -> ColorSchemeMode.Light
        else -> ColorSchemeMode.System
    }

    val controller = ThemeController(
        colorSchemeMode = mode,
        isDark = darkTheme,
    )

    val navEventOwner = remember {
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = NavigationEventDispatcher()
        }
    }

    MiuixTheme(
        controller = controller,
        content = {
            LaunchedEffect(darkTheme) {
                val window = (context as? Activity)?.window ?: return@LaunchedEffect
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            CompositionLocalProvider(
                LocalContentColor provides MiuixTheme.colorScheme.onBackground,
                LocalNavigationEventDispatcherOwner provides navEventOwner,
            ) {
                content()
            }
        }
    )
}
