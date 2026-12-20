package moe.shizuku.manager.ui

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HighlightOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.home.HomeViewModel
import moe.shizuku.manager.home.StartShizukuActivity
import moe.shizuku.manager.ktx.toHtml
import moe.shizuku.manager.model.ServiceStatus
import moe.shizuku.manager.module.ModuleManager
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import moe.shizuku.manager.utils.CustomTabsHelper
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun HomeTab(
    homeModel: HomeViewModel,
    bottomBarPadding: PaddingValues,
    onStartWirelessAdb: () -> Unit,
    onPairWirelessAdb: () -> Unit,
    onStartRoot: () -> Unit,
    onOpenTerminal: () -> Unit,
    onStopService: () -> Unit,
    onRefreshStatus: () -> Unit = {}
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val serviceRes by homeModel.serviceStatus.observeAsState()
    val status = serviceRes?.data ?: ServiceStatus()
    val isRunning = status.isRunning
    val adbPermission = status.permission
    val isAdbLimited = isRunning && !adbPermission && status.uid != 0 && status.uid != 1000
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    var showStopDialog by remember { mutableStateOf(false) }
    val blurBackdrop = rememberBlurBackdrop(UiSettings.enableBlur)
    var selinuxStatus by remember { mutableStateOf(SelinuxState.UNKNOWN) }
    var seccompStatus by remember { mutableStateOf(SeccompState.UNKNOWN) }

    LaunchedEffect(isRunning) {
        if (!isRunning) {
            while (!Shizuku.pingBinder()) {
                kotlinx.coroutines.delay(1500)
            }
            onRefreshStatus()
        }
    }

    LaunchedEffect(isRunning) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val seccomp = runCatching {
                val statusText = java.io.File("/proc/self/status").readText()
                val match = Regex("""Seccomp:\s*(\d+)""").find(statusText)
                when (match?.groupValues?.getOrNull(1)) {
                    "0" -> SeccompState.DISABLED
                    "1" -> SeccompState.LOCKED
                    "2" -> SeccompState.FILTERED
                    else -> SeccompState.UNKNOWN
                }
            }.getOrDefault(SeccompState.UNKNOWN)

            val direct = runCatching {
                java.io.File("/sys/fs/selinux/enforce").readText().trim()
            }.getOrNull()
            val selinux = when (direct) {
                "1" -> SelinuxState.ENFORCING
                "0" -> SelinuxState.PERMISSIVE
                else -> {
                    if (isRunning) {
                        val res = ModuleManager.runUid2000Command("getenforce")
                        when {
                            res.stdout.contains("Enforcing", ignoreCase = true) -> SelinuxState.ENFORCING
                            res.stdout.contains("Permissive", ignoreCase = true) -> SelinuxState.PERMISSIVE
                            res.stdout.contains("Disabled", ignoreCase = true) -> SelinuxState.DISABLED
                            else -> SelinuxState.UNKNOWN
                        }
                    } else {
                        SelinuxState.UNKNOWN
                    }
                }
            }
            seccompStatus = seccomp
            selinuxStatus = selinux
        }
    }

    Scaffold(
        topBar = {
            BlurredBar(blurBackdrop) {
                TopAppBar(
                    title = stringResource(R.string.app_name),
                    color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        if (isRunning) {
                            IconButton(onClick = { showStopDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.PowerSettingsNew,
                                    contentDescription = stringResource(R.string.action_stop),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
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
                KsuStyleHeroCard(
                    status = status,
                    onClick = {
                        context.startActivity(Intent(context, StartShizukuActivity::class.java))
                    }
                )
            }

            item {
                AnimatedVisibility(
                    visible = isAdbLimited,
                    enter = fadeIn() + expandVertically(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.defaultColors(
                            color = Color(0xFFFFF4D6).let { if (isShizukuDarkTheme()) Color(0xFF3A2E14) else it }
                        ),
                        onClick = {
                            CustomTabsHelper.launchUrlOrCopy(context, Helps.ADB_PERMISSION.get())
                        },
                        showIndication = true
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = Color(0xFFFFB300),
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.home_adb_is_limited_title),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = MiuixTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.home_adb_is_limited_description)
                                    .toHtml().toString(),
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            top.yukonga.miuix.kmp.basic.Button(
                                onClick = {
                                    CustomTabsHelper.launchUrlOrCopy(context, Helps.ADB_PERMISSION.get())
                                },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.home_adb_button_view_help),
                                    color = MiuixTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        val kernelVersion = remember {
                            runCatching { android.system.Os.uname().release }.getOrNull()
                                ?: System.getProperty("os.version")
                                ?: ""
                        }
                        InfoRowItem(
                            icon = Icons.Filled.LocalOffer,
                            title = stringResource(R.string.home_info_manager_version),
                            value = if (isRunning) {
                                "v$versionName (API ${status.apiVersion}.${status.patchVersion})"
                            } else {
                                "v$versionName"
                            },
                            bottomPadding = 18.dp
                        )
                        InfoRowItem(
                            icon = Icons.Filled.Memory,
                            title = stringResource(R.string.home_info_kernel_version),
                            value = kernelVersion,
                            bottomPadding = 18.dp
                        )
                        InfoRowItem(
                            icon = Icons.Filled.Smartphone,
                            title = stringResource(R.string.home_info_device_model),
                            value = "${Build.MANUFACTURER} ${Build.MODEL}",
                            bottomPadding = 18.dp
                        )
                        InfoRowItem(
                            icon = Icons.Filled.Android,
                            title = stringResource(R.string.home_info_android_version),
                            value = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                            bottomPadding = 18.dp
                        )
                        InfoRowItem(
                            icon = Icons.Filled.Fingerprint,
                            title = stringResource(R.string.home_info_fingerprint),
                            value = Build.FINGERPRINT,
                            bottomPadding = 0.dp
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        InfoRowItem(
                            icon = Icons.Filled.Security,
                            title = stringResource(R.string.home_info_selinux),
                            value = stringResource(selinuxStatus.labelRes),
                            bottomPadding = 18.dp
                        )
                        InfoRowItem(
                            icon = Icons.Filled.FilterList,
                            title = stringResource(R.string.home_info_seccomp),
                            value = stringResource(seccompStatus.labelRes),
                            bottomPadding = 0.dp
                        )
                    }
                }
            }

            if (isRunning) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.home_terminal_title),
                            summary = stringResource(R.string.home_terminal_description),
                            onClick = onOpenTerminal
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.home_learn_more_title),
                        summary = stringResource(R.string.home_learn_more_description),
                        startAction = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(24.dp),
                                tint = MiuixTheme.colorScheme.onBackground,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            CustomTabsHelper.launchUrlOrCopy(context, Helps.HOME.get())
                        }
                    )
                }
            }
        }
    }

    WindowDialog(
        show = showStopDialog,
        title = stringResource(R.string.action_stop),
        summary = stringResource(R.string.dialog_stop_message),
        onDismissRequest = { showStopDialog = false }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(
                text = stringResource(android.R.string.cancel),
                onClick = { showStopDialog = false },
                modifier = Modifier.weight(1f)
            )
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = {
                    showStopDialog = false
                    onStopService()
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KsuStyleHeroCard(
    status: ServiceStatus,
    onClick: () -> Unit
) {
    val ok = status.isRunning
    val limited = ok && !status.permission && status.uid != 0 && status.uid != 1000
    val dark = isShizukuDarkTheme()
    val modeLabel = if (ok) {
        when (status.uid) {
            0 -> "ROOT"
            1000 -> "SYSTEM"
            else -> if (status.permission) "ADB" else stringResource(R.string.home_mode_adb_limited)
        }
    } else {
        ""
    }

    val containerColor = when {
        ok && !limited && dark -> Color(0xFF193524)
        ok && !limited && !dark -> Color(0xFFDFFAE4)
        limited && dark -> Color(0xFF3A2E14)
        limited && !dark -> Color(0xFFFFF4D6)
        !ok && dark -> Color(0xFF3A1D1D)
        else -> Color(0xFFF8E2E2)
    }
    val iconColor = when {
        ok && !limited -> Color(0xFF36D167)
        limited -> Color(0xFFFFB300)
        else -> Color(0xFFF72727)
    }
    val heroIcon = when {
        ok && !limited -> Icons.Rounded.CheckCircleOutline
        limited -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.HighlightOff
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.defaultColors(color = containerColor),
            onClick = onClick,
            showIndication = true,
            pressFeedbackType = PressFeedbackType.Tilt
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(27.dp, 31.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Icon(
                        modifier = Modifier.size(110.dp),
                        imageVector = heroIcon,
                        tint = iconColor,
                        contentDescription = null
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp, 14.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    Column {
                        Text(
                            text = when {
                                ok && !limited -> stringResource(R.string.home_status_working)
                                limited -> stringResource(R.string.home_status_working_limited)
                                else -> stringResource(R.string.home_status_not_running)
                            },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (ok) {
                                stringResource(
                                    R.string.home_status_version,
                                    status.apiVersion,
                                    status.patchVersion
                                )
                            } else {
                                stringResource(R.string.home_tap_card_to_start)
                            },
                            fontSize = 15.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        if (modeLabel.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = modeLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                        } else {
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private enum class SelinuxState(val labelRes: Int) {
    UNKNOWN(R.string.home_status_unknown),
    ENFORCING(R.string.home_selinux_enforcing),
    PERMISSIVE(R.string.home_selinux_permissive),
    DISABLED(R.string.home_status_disabled)
}

private enum class SeccompState(val labelRes: Int) {
    UNKNOWN(R.string.home_status_unknown),
    DISABLED(R.string.home_status_disabled),
    LOCKED(R.string.home_seccomp_locked),
    FILTERED(R.string.home_seccomp_filtered)
}

@Composable
private fun InfoRowItem(
    icon: ImageVector,
    title: String,
    value: String,
    bottomPadding: Dp = 24.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 12.dp)
                .size(24.dp),
            tint = MiuixTheme.colorScheme.onSurface
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
