package moe.shizuku.manager.management

import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.ui.MiuixShizukuTheme
import moe.shizuku.manager.utils.AppIconCache
import moe.shizuku.manager.utils.UserHandleCompat
import rikka.lifecycle.Status
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

class ApplicationManagementActivity : AppActivity() {

    private val viewModel by appsViewModel()

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        if (!isFinishing) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (!Shizuku.pingBinder()) {
            finish()
            return
        }

        viewModel.packages.observe(this) {
            if (it.status == Status.ERROR) {
                finish()
                val tr = it.error
                Toast.makeText(this, tr?.toString() ?: "unknown", Toast.LENGTH_SHORT).show()
                tr?.printStackTrace()
            }
        }
        if (viewModel.packages.value == null) {
            viewModel.load()
        }

        Shizuku.addBinderDeadListener(binderDeadListener)

        setContent {
            MiuixShizukuTheme {
                ApplicationManagementScreen(
                    viewModel = viewModel,
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderDeadListener(binderDeadListener)
    }
}

@Composable
private fun ApplicationManagementScreen(
    viewModel: AppsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val packagesRes by viewModel.packages.observeAsState()
    val packages = packagesRes?.data.orEmpty()
    var refreshTick by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.home_app_management_title),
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
        if (packages.isEmpty() && packagesRes?.status == Status.SUCCESS) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No apps",
                    fontSize = 15.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        } else {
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (packages.isNotEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            packages.forEach { pi ->
                                AppPermissionItem(
                                    pi = pi,
                                    refreshTick = refreshTick,
                                    onToggle = {
                                        val ai = pi.applicationInfo ?: return@AppPermissionItem
                                        try {
                                            if (AuthorizationManager.granted(pi.packageName, ai.uid)) {
                                                AuthorizationManager.revoke(pi.packageName, ai.uid)
                                            } else {
                                                AuthorizationManager.grant(pi.packageName, ai.uid)
                                            }
                                            refreshTick++
                                            viewModel.load(true)
                                        } catch (e: SecurityException) {
                                            Toast.makeText(
                                                context,
                                                e.message ?: "Permission denied",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPermissionItem(
    pi: PackageInfo,
    refreshTick: Int,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    val ai = pi.applicationInfo ?: return
    val pm = context.packageManager
    val label = remember(pi.packageName) {
        ai.loadLabel(pm).toString()
    }
    val granted = remember(pi.packageName, refreshTick) {
        AuthorizationManager.granted(pi.packageName, ai.uid)
    }
    var iconBitmap by remember(pi.packageName) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pi.packageName) {
        iconBitmap = withContext(Dispatchers.IO) {
            try {
                val size = context.resources.getDimensionPixelSize(R.dimen.default_app_icon_size)
                AppIconCache.getOrLoadBitmap(
                    context,
                    ai,
                    UserHandleCompat.getUserId(ai.uid),
                    size
                )
            } catch (_: Throwable) {
                null
            }
        }
    }

    SwitchPreference(
        checked = granted,
        onCheckedChange = { onToggle() },
        title = label,
        summary = pi.packageName,
        startAction = {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(36.dp)
                )
            }
        }
    )
}
