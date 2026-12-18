package moe.shizuku.manager.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.module.ModuleManager
import moe.shizuku.manager.module.ModuleType
import moe.shizuku.manager.module.ModuleWebUiActivity
import moe.shizuku.manager.module.ShizukuModule
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun ModuleTab(
    bottomBarPadding: PaddingValues,
    onModuleCountChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val blurBackdrop = rememberBlurBackdrop(UiSettings.enableBlur)

    var modules by remember { mutableStateOf<List<ShizukuModule>>(emptyList()) }
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim()

    var showInstallSheet by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    val urlInputState = rememberTextFieldState()
    var isInstalling by remember { mutableStateOf(false) }

    var actionOutputTitle by remember { mutableStateOf<String?>(null) }
    var actionOutputText by remember { mutableStateOf("") }

    fun reloadModules() {
        val list = ModuleManager.listModules(context)
        modules = list
        onModuleCountChanged(list.count { it.enabled })
    }

    LaunchedEffect(Unit) {
        reloadModules()
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isInstalling = true
            val res = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ModuleManager.installFromZip(context, stream)
                } ?: Result.failure(IllegalStateException("无法读取选中的文件"))
            }
            isInstalling = false
            res.onSuccess { mod ->
                reloadModules()
                Toast.makeText(context, "已安装模块: ${mod.name}", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "安装失败", Toast.LENGTH_LONG).show()
            }
        }
    }

    val filtered = remember(modules, query) {
        if (query.isEmpty()) modules
        else modules.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.id.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            BlurredBar(blurBackdrop) {
                TopAppBar(
                    title = "模块",
                    color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        IconButton(onClick = { showInstallSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "安装模块",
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
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomBarPadding.calculateBottomPadding() + 92.dp,
                start = 12.dp,
                end = 12.dp
            ),
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TextField(
                    state = searchState,
                    label = "搜索模块名称或描述",
                    useLabelAsPlaceholder = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchState.clearText() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (modules.isEmpty()) "尚未安装任何 Shizuku 模块" else "没有匹配的模块",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "支持导入兼容 Shizuku 的 zip 模块",
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                            if (modules.isEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        ModuleManager.installDemoModule(context)
                                        reloadModules()
                                        Toast.makeText(context, "已安装示例模块", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColorsPrimary()
                                ) {
                                    Text(
                                        text = "安装内置示例模块",
                                        color = MiuixTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { mod ->
                    ModuleCard(
                        module = mod,
                        onToggle = { checked ->
                            ModuleManager.setModuleEnabled(mod, checked)
                            reloadModules()
                        },
                        onRunAction = {
                            actionOutputTitle = mod.name
                            actionOutputText = "正在以 UID 2000 执行 ${mod.id}/action.sh ..."
                            scope.launch {
                                val res = ModuleManager.runModuleAction(mod)
                                val combined = buildString {
                                    appendLine("exitCode = ${res.exitCode}")
                                    if (res.stdout.isNotEmpty()) {
                                        appendLine()
                                        appendLine(res.stdout)
                                    }
                                    if (res.stderr.isNotEmpty()) {
                                        appendLine()
                                        appendLine("[stderr]")
                                        appendLine(res.stderr)
                                    }
                                }
                                actionOutputText = combined.trim()
                            }
                        },
                        onOpenWebUi = {
                            context.startActivity(
                                Intent(context, ModuleWebUiActivity::class.java).apply {
                                    putExtra(ModuleWebUiActivity.EXTRA_MODULE_DIR, mod.dirPath)
                                    putExtra(ModuleWebUiActivity.EXTRA_MODULE_NAME, mod.name)
                                }
                            )
                        },
                        onUninstall = {
                            ModuleManager.removeModule(mod)
                            reloadModules()
                            Toast.makeText(context, "已卸载: ${mod.name}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    WindowDialog(
        show = showInstallSheet,
        title = "安装模块",
        summary = "选择要加载到 Shizuku Ultra 的模块包",
        onDismissRequest = { showInstallSheet = false }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    showInstallSheet = false
                    zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "从本地 .zip 文件安装",
                    color = MiuixTheme.colorScheme.onPrimary
                )
            }
            Button(
                onClick = {
                    showInstallSheet = false
                    showUrlDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "从 URL 下载安装（热更包）")
            }
            Button(
                onClick = {
                    showInstallSheet = false
                    ModuleManager.installDemoModule(context)
                    reloadModules()
                    Toast.makeText(context, "已安装示例模块", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "安装示例模块 (Shizuku 工具箱)")
            }
            TextButton(
                text = "取消",
                onClick = { showInstallSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    WindowDialog(
        show = showUrlDialog,
        title = "从 URL 下载模块",
        summary = "输入标准模块 .zip 下载地址",
        onDismissRequest = { if (!isInstalling) showUrlDialog = false }
    ) {
        Column {
            TextField(
                state = urlInputState,
                label = "https://.../module.zip",
                useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    text = "取消",
                    onClick = { if (!isInstalling) showUrlDialog = false },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    text = if (isInstalling) "下载中..." else "下载并安装",
                    onClick = {
                        val url = urlInputState.text.toString().trim()
                        if (url.isEmpty() || isInstalling) return@TextButton
                        scope.launch {
                            isInstalling = true
                            val res = ModuleManager.installFromUrl(context, url)
                            isInstalling = false
                            res.onSuccess { mod ->
                                showUrlDialog = false
                                urlInputState.clearText()
                                reloadModules()
                                Toast.makeText(context, "已安装: ${mod.name}", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "下载失败", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    WindowDialog(
        show = actionOutputTitle != null,
        title = actionOutputTitle ?: "模块输出",
        onDismissRequest = { actionOutputTitle = null }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        MiuixTheme.colorScheme.surfaceContainer,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = actionOutputText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                text = "关闭",
                onClick = { actionOutputTitle = null },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ModuleCard(
    module: ShizukuModule,
    onToggle: (Boolean) -> Unit,
    onRunAction: () -> Unit,
    onOpenWebUi: () -> Unit,
    onUninstall: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = module.name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        val isShizuku = module.moduleType == ModuleType.SHIZUKU
                        val badgeBg = if (isShizuku) {
                            MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            Color(0xFFFFB300).copy(alpha = 0.18f)
                        }
                        val badgeFg = if (isShizuku) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            Color(0xFFFF9800)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isShizuku) "Shizuku 模块" else "KSU 兼容",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeFg
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${module.version} · by ${module.author}",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Switch(
                    checked = module.enabled,
                    onCheckedChange = onToggle
                )
            }

            if (module.hasKsuOverlay) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "注：检测到系统挂载目录，Shizuku 下仅脚本与 WebUI 生效",
                    fontSize = 12.sp,
                    color = Color(0xFFFF9800)
                )
            }

            if (module.description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = module.description,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (module.hasWebUi) {
                    Button(
                        onClick = onOpenWebUi,
                        enabled = module.enabled
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "WebUI")
                    }
                }
                if (module.hasAction) {
                    Button(
                        onClick = onRunAction,
                        enabled = module.enabled,
                        colors = ButtonDefaults.buttonColorsPrimary()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "运行",
                            color = MiuixTheme.colorScheme.onPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onUninstall) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "卸载",
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }
    }
}
