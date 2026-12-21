package moe.shizuku.manager.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.authorization.SignatureVerifier
import moe.shizuku.manager.home.HomeViewModel
import moe.shizuku.manager.ktx.isComponentEnabled
import moe.shizuku.manager.ktx.setComponentEnabled
import moe.shizuku.manager.receiver.BootCompleteReceiver
import moe.shizuku.manager.shell.RishLogManager
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import moe.shizuku.manager.utils.BackupManager
import moe.shizuku.manager.utils.CustomTabsHelper
import moe.shizuku.manager.utils.LocaleController
import moe.shizuku.manager.utils.StatusNotificationHelper
import rikka.shizuku.manager.ShizukuLocales
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowDialog
import java.util.Locale

@Composable
fun SettingsTab(
    homeModel: HomeViewModel,
    bottomBarPadding: PaddingValues,
    onRecreate: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val bootComponent = remember {
        ComponentName(context.packageName, BootCompleteReceiver::class.java.name)
    }

    var startOnBoot by remember {
        mutableStateOf(context.packageManager.isComponentEnabled(bootComponent))
    }
    val serviceRes by homeModel.serviceStatus.observeAsState()
    val status = serviceRes?.data
    val isRootMode = status?.isRunning == true && status.uid == 0
    val blurBackdrop = rememberBlurBackdrop(UiSettings.enableBlur)

    var showRishLogDialog by remember { mutableStateOf(false) }
    var rishLogContent by remember { mutableStateOf("") }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = BackupManager.exportJson(context)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(json)
                    } ?: error("Cannot open output stream")
                }
            }
            val msg = result.fold(
                onSuccess = { resources.getString(R.string.settings_backup_success) },
                onFailure = { resources.getString(R.string.settings_backup_failed, it.message ?: it.toString()) }
            )
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Cannot open input stream")
                    BackupManager.importJson(context, text).getOrThrow()
                }
            }
            val msg = result.fold(
                onSuccess = {
                    StatusNotificationHelper.update(context, status)
                    resources.getString(R.string.settings_restore_success, it.modulesRestored, it.appsRestored)
                },
                onFailure = { resources.getString(R.string.settings_restore_failed, it.message ?: it.toString()) }
            )
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val localeTags = remember { ShizukuLocales.LOCALES.map { it.toString() } }
    val followSystemLabel = stringResource(R.string.follow_system)
    val languageLabels = remember(localeTags, followSystemLabel) {
        localeTags.mapIndexed { index, tag ->
            if (index == 0 || tag == LocaleController.SYSTEM) {
                followSystemLabel
            } else {
                displayLanguageName(tag)
            }
        }
    }
    var languageIndex by remember {
        mutableIntStateOf(localeTags.indexOf(LocaleController.currentTag()).coerceAtLeast(0))
    }

    Scaffold(
        topBar = {
            BlurredBar(blurBackdrop) {
                TopAppBar(
                    title = stringResource(R.string.settings_title),
                    color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scrollBehavior
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .let { if (blurBackdrop != null) it.layerBackdrop(blurBackdrop) else it }
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomBarPadding.calculateBottomPadding() + 92.dp,
                start = 12.dp,
                end = 12.dp
            ),
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SmallTitle(text = stringResource(R.string.settings_user_interface))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    WindowDropdownPreference(
                        items = languageLabels,
                        selectedIndex = languageIndex,
                        title = stringResource(R.string.settings_language),
                        summary = stringResource(R.string.settings_language_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onSelectedIndexChange = { index ->
                            if (index == languageIndex) return@WindowDropdownPreference
                            languageIndex = index
                            LocaleController.applyLocale(localeTags[index])
                            onRecreate()
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.settings_theme),
                        summary = stringResource(R.string.settings_theme_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.ColorLens,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            context.startActivity(Intent(context, ThemeSettingsActivity::class.java))
                        }
                    )
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.settings_advanced))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = startOnBoot,
                        onCheckedChange = { checked ->
                            context.packageManager.setComponentEnabled(bootComponent, checked)
                            startOnBoot = context.packageManager.isComponentEnabled(bootComponent)
                            if (checked) {
                                val pm = context.getSystemService(PowerManager::class.java)
                                if (pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        enabled = isRootMode,
                        title = stringResource(R.string.settings_start_on_boot),
                        summary = if (isRootMode) {
                            stringResource(R.string.settings_start_on_boot_summary)
                        } else {
                            stringResource(R.string.settings_feature_unsupported)
                        },
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.adbRootEnabled,
                        onCheckedChange = { checked ->
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val v = if (checked) "1" else "0"
                                        val p = Runtime.getRuntime().exec(
                                            arrayOf("su", "-c", "setprop service.adb.root $v && stop adbd && start adbd")
                                        )
                                        p.waitFor() == 0
                                    }.getOrDefault(false)
                                }
                                if (ok) {
                                    UiSettings.updateAdbRootEnabled(checked)
                                    Toast.makeText(
                                        context,
                                        resources.getString(
                                            if (checked) R.string.settings_adb_root_enabled
                                            else R.string.settings_adb_root_disabled
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.settings_adb_root_failed),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        enabled = isRootMode,
                        title = stringResource(R.string.settings_adb_root),
                        summary = if (isRootMode) {
                            stringResource(R.string.settings_adb_root_summary)
                        } else {
                            stringResource(R.string.settings_feature_unsupported)
                        },
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.webViewDebug,
                        onCheckedChange = { UiSettings.updateWebViewDebug(it) },
                        title = stringResource(R.string.settings_webview_debug),
                        summary = stringResource(R.string.settings_webview_debug_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.legacyRishEnabled,
                        onCheckedChange = { UiSettings.updateLegacyRishEnabled(it) },
                        title = stringResource(R.string.settings_legacy_rish),
                        summary = stringResource(R.string.settings_legacy_rish_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.rishLogEnabled,
                        onCheckedChange = { UiSettings.updateRishLogEnabled(it) },
                        title = stringResource(R.string.settings_rish_log),
                        summary = stringResource(R.string.settings_rish_log_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.settings_view_rish_log),
                        summary = stringResource(R.string.settings_view_rish_log_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            scope.launch {
                                rishLogContent = withContext(Dispatchers.IO) {
                                    RishLogManager.read(context)
                                }
                                showRishLogDialog = true
                            }
                        }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = UiSettings.tapjackingProtection,
                        onCheckedChange = { UiSettings.updateTapjackingProtection(it) },
                        title = stringResource(R.string.settings_tapjacking_protection),
                        summary = stringResource(R.string.settings_tapjacking_protection_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.restrictNewProcess,
                        onCheckedChange = { checked ->
                            UiSettings.updateRestrictNewProcess(checked)
                            scope.launch(Dispatchers.IO) {
                                AuthorizationManager.setRestrictNewProcess(checked)
                            }
                        },
                        title = stringResource(R.string.settings_restrict_new_process),
                        summary = stringResource(R.string.settings_restrict_new_process_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.verifyAppSignature,
                        onCheckedChange = { checked ->
                            UiSettings.updateVerifyAppSignature(checked)
                            if (checked) {
                                scope.launch(Dispatchers.IO) {
                                    SignatureVerifier.verifyAllGranted(context)
                                }
                            }
                        },
                        title = stringResource(R.string.settings_verify_app_signature),
                        summary = stringResource(R.string.settings_verify_app_signature_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.developerMode,
                        onCheckedChange = { UiSettings.updateDeveloperMode(it) },
                        title = stringResource(R.string.settings_developer_mode),
                        summary = stringResource(R.string.settings_developer_mode_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    SwitchPreference(
                        checked = UiSettings.statusNotification,
                        onCheckedChange = { checked ->
                            UiSettings.updateStatusNotification(checked)
                            StatusNotificationHelper.update(context, status)
                        },
                        title = stringResource(R.string.settings_status_notification),
                        summary = stringResource(R.string.settings_status_notification_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.settings_backup),
                        summary = stringResource(R.string.settings_backup_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Backup,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            backupLauncher.launch("shizuku-ultra-backup.json")
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.settings_restore),
                        summary = stringResource(R.string.settings_restore_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            restoreLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = UiSettings.verboseLogEnabled,
                        onCheckedChange = { UiSettings.updateVerboseLogEnabled(it) },
                        title = stringResource(R.string.settings_verbose_log),
                        summary = stringResource(R.string.settings_verbose_log_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.settings_send_logs),
                        summary = stringResource(R.string.settings_send_logs_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            scope.launch {
                                val logText = withContext(Dispatchers.IO) {
                                    val lineCount = if (UiSettings.verboseLogEnabled) "1000" else "250"
                                    val logcat = runCatching {
                                        val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", lineCount))
                                        p.inputStream.bufferedReader().readText()
                                    }.getOrDefault(resources.getString(R.string.settings_logs_unreadable))
                                    val rish = RishLogManager.read(context)
                                    val ver = runCatching {
                                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                                    }.getOrNull() ?: "unknown"
                                    buildString {
                                        appendLine("Shizuku Ultra v$ver | Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})")
                                        appendLine("Running=${status?.isRunning == true} UID=${status?.uid ?: -1} restrictNewProcess=${UiSettings.restrictNewProcess}")
                                        if (rish.isNotEmpty()) {
                                            appendLine("\n=== rish.log ===")
                                            appendLine(rish)
                                        }
                                        appendLine("\n=== logcat (last $lineCount) ===")
                                        append(logcat)
                                    }
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, logText)
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        sendIntent,
                                        resources.getString(R.string.settings_send_logs)
                                    )
                                )
                            }
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.settings_translation),
                        summary = stringResource(
                            R.string.settings_translation_summary,
                            stringResource(R.string.app_name)
                        ),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            CustomTabsHelper.launchUrlOrCopy(
                                context,
                                resources.getString(R.string.translation_url)
                            )
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.action_about),
                        summary = stringResource(R.string.settings_about_summary),
                        startAction = {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(22.dp)
                            )
                        },
                        onClick = {
                            context.startActivity(Intent(context, AboutActivity::class.java))
                        }
                    )
                }
            }
        }
    }

    WindowDialog(
        show = showRishLogDialog,
        title = stringResource(R.string.settings_view_rish_log),
        onDismissRequest = { showRishLogDialog = false }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = rishLogContent.ifEmpty { stringResource(R.string.settings_rish_log_empty) },
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 80.dp, max = 280.dp)
                    .verticalScroll(rememberScrollState())
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    text = stringResource(R.string.settings_clear),
                    onClick = {
                        RishLogManager.clear(context)
                        rishLogContent = ""
                    },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = { showRishLogDialog = false },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun displayLanguageName(tag: String): String {
    val locale = Locale.forLanguageTag(tag.replace('_', '-'))
    val name = if (locale.script.isNotEmpty()) {
        locale.getDisplayScript(locale)
    } else {
        locale.getDisplayName(locale)
    }
    return name.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
    }
}
