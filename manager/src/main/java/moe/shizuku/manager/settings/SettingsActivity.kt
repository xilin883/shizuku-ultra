package moe.shizuku.manager.settings

import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.app.ThemeHelper
import moe.shizuku.manager.ktx.isComponentEnabled
import moe.shizuku.manager.ktx.setComponentEnabled
import moe.shizuku.manager.receiver.BootCompleteReceiver
import moe.shizuku.manager.ui.MiuixShizukuTheme
import moe.shizuku.manager.utils.CustomTabsHelper
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

class SettingsActivity : AppActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MiuixShizukuTheme {
                SettingsScreen(
                    onBack = { finish() },
                    onRecreate = { recreate() }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    onRecreate: () -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val prefs = remember { ShizukuSettings.getPreferences() }
    val bootComponent = remember {
        ComponentName(context.packageName, BootCompleteReceiver::class.java.name)
    }

    var startOnBoot by remember {
        mutableStateOf(context.packageManager.isComponentEnabled(bootComponent))
    }

    val nightModeValues = remember {
        listOf(
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES,
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
    }
    val nightModeLabels = remember {
        context.resources.getStringArray(R.array.night_mode).toList()
    }
    var nightModeIndex by remember {
        mutableIntStateOf(
            nightModeValues.indexOf(ShizukuSettings.getNightMode()).coerceAtLeast(0)
        )
    }

    var blackNightTheme by remember {
        mutableStateOf(ThemeHelper.isBlackNightTheme(context))
    }

    var useSystemColor by remember {
        mutableStateOf(ThemeHelper.isUsingSystemColor())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.settings_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                start = 12.dp,
                end = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SmallTitle(text = stringResource(R.string.settings_startup))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = startOnBoot,
                        onCheckedChange = { checked ->
                            context.packageManager.setComponentEnabled(bootComponent, checked)
                            startOnBoot = context.packageManager.isComponentEnabled(bootComponent)
                        },
                        title = stringResource(R.string.settings_start_on_boot),
                        summary = stringResource(R.string.settings_start_on_boot_summary)
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_user_interface))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    WindowDropdownPreference(
                        items = nightModeLabels,
                        selectedIndex = nightModeIndex,
                        title = stringResource(R.string.dark_theme),
                        onSelectedIndexChange = { index ->
                            nightModeIndex = index
                            val newMode = nightModeValues[index]
                            if (ShizukuSettings.getNightMode() != newMode) {
                                prefs.edit().putInt(ShizukuSettings.NIGHT_MODE, newMode).apply()
                                AppCompatDelegate.setDefaultNightMode(newMode)
                                onRecreate()
                            }
                        }
                    )

                    if (nightModeValues[nightModeIndex] != AppCompatDelegate.MODE_NIGHT_NO) {
                        SwitchPreference(
                            checked = blackNightTheme,
                            onCheckedChange = { checked ->
                                blackNightTheme = checked
                                prefs.edit().putBoolean(ThemeHelper.KEY_BLACK_NIGHT_THEME, checked).apply()
                                onRecreate()
                            },
                            title = stringResource(R.string.settings_black_night_theme),
                            summary = stringResource(R.string.settings_black_night_theme_summary)
                        )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SwitchPreference(
                            checked = useSystemColor,
                            onCheckedChange = { checked ->
                                useSystemColor = checked
                                prefs.edit().putBoolean(ThemeHelper.KEY_USE_SYSTEM_COLOR, checked).apply()
                                onRecreate()
                            },
                            title = stringResource(R.string.settings_use_system_color)
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_translation),
                        summary = context.getString(
                            R.string.settings_translation_summary,
                            context.getString(R.string.app_name)
                        ),
                        onClick = {
                            CustomTabsHelper.launchUrlOrCopy(
                                context,
                                context.getString(R.string.translation_url)
                            )
                        }
                    )
                }
            }
        }
    }
}
