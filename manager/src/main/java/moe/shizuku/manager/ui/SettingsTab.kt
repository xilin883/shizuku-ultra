package moe.shizuku.manager.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.home.HomeViewModel
import moe.shizuku.manager.ktx.isComponentEnabled
import moe.shizuku.manager.ktx.setComponentEnabled
import moe.shizuku.manager.receiver.BootCompleteReceiver
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import moe.shizuku.manager.utils.CustomTabsHelper
import moe.shizuku.manager.utils.EnvironmentUtils
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SettingsTab(
    homeModel: HomeViewModel,
    bottomBarPadding: PaddingValues,
    onRecreate: () -> Unit
) {
    val context = LocalContext.current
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
                    ArrowPreference(
                        title = "主题设置",
                        summary = "浅色/深色模式、Monet 取色、模糊、缩放与底栏",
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
                SmallTitle(text = "高级选项")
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
                            "当前运行模式不支持此特性"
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
                                        if (checked) "已开启 ADB Root" else "已关闭 ADB Root",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(context, "切换失败：未授予 su 权限", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = isRootMode,
                        title = "ADB Root",
                        summary = if (isRootMode) {
                            "以 Root 权限运行 adbd 守护进程"
                        } else {
                            "当前运行模式不支持此特性"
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
                        title = "WebView 调试",
                        summary = "可用于调试模块 WebUI，请仅在需要时启用",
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
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "发送日志",
                        summary = "导出并分享 Shizuku 运行日志",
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
                                    runCatching {
                                        val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "200"))
                                        p.inputStream.bufferedReader().readText()
                                    }.getOrDefault("无法读取日志")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, logText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "发送日志"))
                            }
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.settings_translation),
                        summary = context.getString(
                            R.string.settings_translation_summary,
                            context.getString(R.string.app_name)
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
                                context.getString(R.string.translation_url)
                            )
                        }
                    )
                    ArrowPreference(
                        title = stringResource(R.string.action_about),
                        summary = "查看版本信息与开源地址",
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
}
