package moe.shizuku.manager.ui

import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.home.HomeViewModel
import moe.shizuku.manager.management.AppsViewModel
import moe.shizuku.manager.model.ServiceStatus
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import moe.shizuku.manager.utils.AppIconCache
import moe.shizuku.manager.utils.UserHandleCompat
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SuperuserTab(
    homeModel: HomeViewModel,
    appsModel: AppsViewModel,
    bottomBarPadding: PaddingValues
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scrollBehavior = MiuixScrollBehavior()
    val serviceRes by homeModel.serviceStatus.observeAsState()
    val packagesRes by appsModel.packages.observeAsState()
    val isRefreshing by appsModel.isRefreshing.observeAsState(false)
    val status = serviceRes?.data ?: ServiceStatus()
    val allPackages = packagesRes?.data.orEmpty()

    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim()
    var refreshTick by remember { mutableIntStateOf(0) }
    val blurBackdrop = rememberBlurBackdrop(UiSettings.enableBlur)

    val hasFullAccess = status.isRunning
    val isAdbLimited = status.isRunning && !status.permission && status.uid != 0 && status.uid != 1000

    LaunchedEffect(hasFullAccess) {
        if (hasFullAccess) {
            appsModel.refreshIfNeeded()
        }
    }

    val filteredPackages = remember(allPackages, query) {
        if (query.isEmpty()) {
            allPackages
        } else {
            allPackages.filter { pi ->
                val label = appsModel.labelCache[pi.packageName] ?: pi.packageName
                label.contains(query, ignoreCase = true) ||
                    pi.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    Scaffold(
        topBar = {
            BlurredBar(blurBackdrop) {
                TopAppBar(
                    title = stringResource(R.string.nav_superuser),
                    subtitle = if (isRefreshing) stringResource(R.string.superuser_refreshing) else "",
                    color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        if (hasFullAccess) {
                            IconButton(
                                onClick = {
                                    appsModel.load(onlyCount = false, force = true)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.superuser_refresh),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        if (!hasFullAccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(bottom = 92.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (!status.isRunning) stringResource(R.string.superuser_service_not_running) else stringResource(R.string.superuser_adb_limited),
                        fontSize = 17.sp,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.superuser_start_first),
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        } else {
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "search_bar") {
                    TextField(
                        state = searchState,
                        label = stringResource(R.string.superuser_search),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                )
            }

            if (isAdbLimited) {
                item(key = "adb_limited_banner") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.superuser_adb_limited_banner),
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }

                if (filteredPackages.isEmpty()) {
                    item(key = "empty_hint") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (query.isEmpty()) stringResource(R.string.superuser_empty) else stringResource(R.string.superuser_no_match),
                                fontSize = 14.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredPackages,
                        key = { it.packageName }
                    ) { pi ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            SuperuserAppItem(
                                pi = pi,
                                cachedLabel = appsModel.labelCache[pi.packageName],
                                refreshTick = refreshTick,
                                onToggle = {
                                    val ai = pi.applicationInfo ?: return@SuperuserAppItem
                                    try {
                                        if (AuthorizationManager.granted(pi.packageName, ai.uid)) {
                                            AuthorizationManager.revoke(pi.packageName, ai.uid)
                                        } else {
                                            AuthorizationManager.grant(pi.packageName, ai.uid)
                                        }
                                        refreshTick++
                                        appsModel.load(onlyCount = true, force = false)
                                    } catch (e: SecurityException) {
                                        Toast.makeText(
                                            context,
                                            e.message ?: resources.getString(R.string.permission_denied),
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

@Composable
private fun SuperuserAppItem(
    pi: PackageInfo,
    cachedLabel: String?,
    refreshTick: Int,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    val ai = pi.applicationInfo ?: return
    val label = cachedLabel ?: pi.packageName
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
        summary = "${pi.packageName} (UID: ${ai.uid})",
        startAction = {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(38.dp)
                )
            }
        }
    )
}
