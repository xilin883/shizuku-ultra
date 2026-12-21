package moe.shizuku.manager.home

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.adb.AdbPairingTutorialActivity
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.authorization.SignatureVerifier
import moe.shizuku.manager.management.AppsViewModel
import moe.shizuku.manager.management.appsViewModel
import moe.shizuku.manager.module.ModuleManager
import moe.shizuku.manager.shell.ShellTutorialActivity
import moe.shizuku.manager.starter.StarterActivity
import moe.shizuku.manager.ui.HomeTab
import moe.shizuku.manager.ui.MiuixShizukuTheme
import moe.shizuku.manager.ui.ModuleTab
import moe.shizuku.manager.ui.SettingsTab
import moe.shizuku.manager.ui.SuperuserTab
import moe.shizuku.manager.ui.UiSettings
import moe.shizuku.manager.ui.ksu.component.FloatingBottomBar
import moe.shizuku.manager.ui.ksu.component.FloatingBottomBarItem
import moe.shizuku.manager.utils.EnvironmentUtils
import moe.shizuku.manager.utils.StatusNotificationHelper
import rikka.lifecycle.Status
import rikka.lifecycle.viewModels
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

abstract class HomeActivity : AppActivity() {

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        checkServerStatus()
        appsModel.load()
        ModuleManager.triggerEnabledServicesAsync(this)
        lifecycleScope.launch(Dispatchers.IO) {
            AuthorizationManager.setRestrictNewProcess(UiSettings.restrictNewProcess)
            if (UiSettings.verifyAppSignature) {
                SignatureVerifier.verifyAllGranted(this@HomeActivity)
            }
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        checkServerStatus()
    }

    private val homeModel by viewModels { HomeViewModel() }
    private val appsModel by appsViewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        homeModel.serviceStatus.observe(this) {
            if (it.status == Status.SUCCESS) {
                val status = it.data ?: return@observe
                ShizukuSettings.setLastLaunchMode(
                    if (status.uid == 0) ShizukuSettings.LaunchMethod.ROOT else ShizukuSettings.LaunchMethod.ADB
                )
                StatusNotificationHelper.update(this, status)
            }
        }

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)

        setContent {
            val sysDensity = LocalDensity.current
            val scaledDensity = remember(sysDensity, UiSettings.pageScale) {
                Density(sysDensity.density * UiSettings.pageScale, sysDensity.fontScale)
            }
            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                MiuixShizukuTheme {
                    MainRootScreen(
                    homeModel = homeModel,
                    appsModel = appsModel,
                    onStartWirelessAdb = { startWirelessAdb() },
                    onPairWirelessAdb = { pairWirelessAdb() },
                    onStartRoot = {
                        startActivity(
                            Intent(this, StarterActivity::class.java).apply {
                                putExtra(StarterActivity.EXTRA_IS_ROOT, true)
                            }
                        )
                    },
                    onOpenTerminal = {
                        startActivity(Intent(this, ShellTutorialActivity::class.java))
                    },
                    onStopService = {
                        lifecycleScope.launch(Dispatchers.IO) {
                            try {
                                Shizuku.exit()
                            } catch (_: Throwable) {
                            }
                            delay(300)
                            checkServerStatus()
                        }
                    },
                    onRecreate = { recreate() }
                )
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkServerStatus()
        appsModel.refreshIfNeeded()
    }

    private fun checkServerStatus() {
        homeModel.reload()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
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
private fun MainRootScreen(
    homeModel: HomeViewModel,
    appsModel: AppsViewModel,
    onStartWirelessAdb: () -> Unit,
    onPairWirelessAdb: () -> Unit,
    onStartRoot: () -> Unit,
    onOpenTerminal: () -> Unit,
    onStopService: () -> Unit,
    onRecreate: () -> Unit
) {
    var selectedPage by rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(initialPage = selectedPage, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var isNavigating by remember { mutableStateOf(false) }
    var navJob by remember { mutableStateOf<Job?>(null) }

    fun navigateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return
        navJob?.cancel()
        selectedPage = targetIndex
        isNavigating = true
        navJob = scope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.animateScrollToPage(
                    page = targetIndex,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }

    // Language changes recreate the activity. Keep the tab indicator on the
    // restored pager page even if composition state is rebuilt.
    LaunchedEffect(pagerState) {
        selectedPage = pagerState.currentPage
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val grantedRes by appsModel.grantedCount.observeAsState()
    val grantedCount = grantedRes?.data ?: 0
    val serviceRes by homeModel.serviceStatus.observeAsState()
    val isRunning = serviceRes?.data?.isRunning == true
    var enabledModuleCount by remember {
        mutableIntStateOf(ModuleManager.listModules(context).count { it.enabled })
    }

    val surfaceColor = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop {
        drawRect(surfaceColor)
        drawContent()
    }

    val navTabs = listOf(
        Triple(stringResource(R.string.nav_home), Icons.Rounded.Cottage, 0),
        Triple(
            stringResource(R.string.nav_superuser),
            Icons.Rounded.Security,
            if (isRunning && UiSettings.enableNavBadge) grantedCount else 0
        ),
        Triple(
            stringResource(R.string.nav_modules),
            Icons.Rounded.Extension,
            if (UiSettings.enableNavBadge) enabledModuleCount else 0
        ),
        Triple(stringResource(R.string.settings_title), Icons.Rounded.Settings, 0)
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!UiSettings.enableFloatingBottomBar) {
                NavigationBar {
                    navTabs.forEachIndexed { index, (label, icon, badgeCount) ->
                        NavigationBarItem(
                            modifier = Modifier.weight(1f),
                            selected = selectedPage == index,
                            onClick = { navigateToPage(index) },
                            icon = icon,
                            label = label,
                            badge = if (badgeCount > 0) {
                                { Badge { Text(badgeCount.toString(), color = Color.White) } }
                            } else null
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth()) {
                    FloatingBottomBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(
                                bottom = 12.dp + WindowInsets.navigationBars
                                    .asPaddingValues()
                                    .calculateBottomPadding()
                            ),
                        selectedIndex = { selectedPage },
                        onSelected = { idx -> navigateToPage(idx) },
                        backdrop = backdrop,
                        tabsCount = navTabs.size,
                        isBlurEnabled = UiSettings.enableBlur
                    ) {
                        navTabs.forEachIndexed { index, (label, icon, badgeCount) ->
                            val tintColor = LocalContentColor.current
                            FloatingBottomBarItem(
                                onClick = { navigateToPage(index) },
                                modifier = Modifier.defaultMinSize(minWidth = 76.dp)
                            ) {
                                Box {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = tintColor
                                    )
                                    if (badgeCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 8.dp, y = (-4).dp)
                                                .clip(CircleShape)
                                                .background(MiuixTheme.colorScheme.primary)
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = badgeCount.toString(),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = tintColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Visible
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { bottomBarPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 3,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties { canFocus = (selectedPage == 0) }
                    ) {
                        HomeTab(
                            homeModel = homeModel,
                            bottomBarPadding = bottomBarPadding,
                            onStartWirelessAdb = onStartWirelessAdb,
                            onPairWirelessAdb = onPairWirelessAdb,
                            onStartRoot = onStartRoot,
                            onOpenTerminal = onOpenTerminal,
                            onStopService = onStopService,
                            onRefreshStatus = {
                                homeModel.reload()
                                appsModel.refreshIfNeeded()
                            }
                        )
                    }
                    1 -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties { canFocus = (selectedPage == 1) }
                    ) {
                        SuperuserTab(
                            homeModel = homeModel,
                            appsModel = appsModel,
                            bottomBarPadding = bottomBarPadding
                        )
                    }
                    2 -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties { canFocus = (selectedPage == 2) }
                    ) {
                        ModuleTab(
                            bottomBarPadding = bottomBarPadding,
                            onModuleCountChanged = { enabledModuleCount = it }
                        )
                    }
                    else -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties { canFocus = (selectedPage == 3) }
                    ) {
                        SettingsTab(
                            homeModel = homeModel,
                            bottomBarPadding = bottomBarPadding,
                            onRecreate = onRecreate
                        )
                    }
                }
            }
        }
    }
}
