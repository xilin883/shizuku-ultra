package moe.shizuku.manager.home

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.ui.UiSettings
import rikka.shizuku.Shizuku
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.shizuku.manager.Helps
import moe.shizuku.manager.R
import moe.shizuku.manager.adb.AdbPairingTutorialActivity
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.starter.Starter
import moe.shizuku.manager.starter.StarterActivity
import moe.shizuku.manager.ui.MiuixShizukuTheme
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import moe.shizuku.manager.utils.CustomTabsHelper
import moe.shizuku.manager.utils.EnvironmentUtils
import rikka.core.util.ClipboardUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowDialog

class StartShizukuActivity : AppActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MiuixShizukuTheme {
                StartShizukuScreen(
                    onBack = { finish() },
                    onStartWirelessAdb = { startWirelessAdb() },
                    onPairWirelessAdb = { pairWirelessAdb() },
                    onStartRoot = {
                        startActivity(
                            Intent(this, StarterActivity::class.java).apply {
                                putExtra(StarterActivity.EXTRA_IS_ROOT, true)
                            }
                        )
                    }
                )
            }
        }
    }

    private fun startWirelessAdb() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AdbDialogFragment().show(supportFragmentManager)
            return
        }

        val port = EnvironmentUtils.getAdbTcpPort()
        if (port > 0) {
            val intent = Intent(this, StarterActivity::class.java).apply {
                putExtra(StarterActivity.EXTRA_IS_ROOT, false)
                putExtra(StarterActivity.EXTRA_HOST, "127.0.0.1")
                putExtra(StarterActivity.EXTRA_PORT, port)
            }
            startActivity(intent)
        } else {
            WadbNotEnabledDialogFragment().show(supportFragmentManager)
        }
    }

    private fun pairWirelessAdb() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if ((display?.displayId ?: -1) > 0) {
                AdbPairDialogFragment().show(supportFragmentManager)
            } else {
                startActivity(Intent(this, AdbPairingTutorialActivity::class.java))
            }
        }
    }
}

@Composable
private fun StartShizukuScreen(
    onBack: () -> Unit,
    onStartWirelessAdb: () -> Unit,
    onPairWirelessAdb: () -> Unit,
    onStartRoot: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val blurBackdrop = rememberBlurBackdrop(UiSettings.enableBlur)
    val isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    val isRooted = remember { EnvironmentUtils.isRooted() }
    val isRunning = remember { Shizuku.pingBinder() }

    // 0: wireless debugging, 1: wireless pairing, 2: computer ADB, 3: root
    var selectedMethod by remember { mutableIntStateOf(if (isRooted) 3 else 0) }
    var showAdbCommandDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlurredBar(blurBackdrop) {
                TopAppBar(
                    title = stringResource(R.string.home_root_button_start),
                    color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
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
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                start = 12.dp,
                end = 12.dp
            ),
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (isAndroid11Plus || EnvironmentUtils.getAdbTcpPort() > 0) {
                        RadioButtonPreference(
                            title = stringResource(R.string.home_wireless_adb_title),
                            summary = stringResource(R.string.start_wireless_summary),
                            selected = selectedMethod == 0,
                            radioButtonLocation = RadioButtonLocation.Start,
                            onClick = { selectedMethod = 0 }
                        )
                    }
                    if (isAndroid11Plus) {
                        RadioButtonPreference(
                            title = stringResource(R.string.start_pair_title),
                            summary = stringResource(R.string.start_pair_summary),
                            selected = selectedMethod == 1,
                            radioButtonLocation = RadioButtonLocation.Start,
                            onClick = { selectedMethod = 1 }
                        )
                    }
                    RadioButtonPreference(
                        title = stringResource(R.string.start_adb_title),
                        summary = stringResource(R.string.start_adb_summary),
                        selected = selectedMethod == 2,
                        radioButtonLocation = RadioButtonLocation.Start,
                        onClick = { selectedMethod = 2 }
                    )
                    RadioButtonPreference(
                        title = stringResource(R.string.start_root_title),
                        summary = stringResource(R.string.start_root_summary),
                        selected = selectedMethod == 3,
                        radioButtonLocation = RadioButtonLocation.Start,
                        onClick = { selectedMethod = 3 }
                    )
                }
            }

            if (isAndroid11Plus) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.home_wireless_adb_view_guide_button),
                            summary = stringResource(R.string.start_guide_summary),
                            startAction = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .size(22.dp)
                                )
                            },
                            onClick = {
                                CustomTabsHelper.launchUrlOrCopy(context, Helps.ADB_ANDROID11.get())
                            }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        when (selectedMethod) {
                            0 -> onStartWirelessAdb()
                            1 -> onPairWirelessAdb()
                            2 -> showAdbCommandDialog = true
                            3 -> onStartRoot()
                        }
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.action_next),
                        color = MiuixTheme.colorScheme.onPrimary
                    )
                }
                if (isRunning) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    try {
                                        Shizuku.exit()
                                    } catch (_: Throwable) {
                                    }
                                    delay(250)
                                }
                                onBack()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.action_stop),
                            color = Color(0xFFE53935)
                        )
                    }
                }
            }
        }
    }

    WindowDialog(
        show = showAdbCommandDialog,
        title = stringResource(R.string.home_adb_button_view_command),
        onDismissRequest = { showAdbCommandDialog = false }
    ) {
        Column {
            Text(
                text = Starter.adbCommand,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MiuixTheme.colorScheme.surfaceContainer,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(12.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    text = stringResource(R.string.home_adb_dialog_view_command_button_send),
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, Starter.adbCommand)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                sendIntent,
                                resources.getString(R.string.home_adb_dialog_view_command_button_send)
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    text = stringResource(R.string.home_adb_dialog_view_command_copy_button),
                    onClick = {
                        if (ClipboardUtils.put(context, Starter.adbCommand)) {
                            Toast.makeText(
                                context,
                                resources.getString(R.string.toast_copied_to_clipboard, Starter.adbCommand),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        showAdbCommandDialog = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
