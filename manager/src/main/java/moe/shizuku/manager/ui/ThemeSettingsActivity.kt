package moe.shizuku.manager.ui

import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.ksu.util.BlurredBar
import moe.shizuku.manager.ui.ksu.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.roundToInt

class ThemeSettingsActivity : AppActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MiuixShizukuTheme {
                ThemeSettingsScreen(onBack = { finish() })
            }
        }
    }
}

@Composable
private fun ThemeSettingsScreen(onBack: () -> Unit) {
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val blurBackdrop = rememberBlurBackdrop(UiSettings.enableBlur)

    val systemDark = isSystemInDarkTheme()
    val followSystem = UiSettings.nightMode == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    val isDark = when (UiSettings.nightMode) {
        AppCompatDelegate.MODE_NIGHT_YES -> true
        AppCompatDelegate.MODE_NIGHT_NO -> false
        else -> systemDark
    }

    Scaffold(
        topBar = {
            BlurredBar(blurBackdrop) {
                TopAppBar(
                    title = stringResource(R.string.settings_theme),
                    color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                modifier = Modifier.graphicsLayer {
                                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                                },
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onBackground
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
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
                start = 12.dp,
                end = 12.dp
            ),
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePreviewTile(
                        label = stringResource(R.string.theme_light),
                        selected = !isDark,
                        isDarkPreview = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            UiSettings.updateNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                        }
                    )
                    ThemePreviewTile(
                        label = stringResource(R.string.theme_dark),
                        selected = isDark,
                        isDarkPreview = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            UiSettings.updateNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                        }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = followSystem,
                        onCheckedChange = { checked ->
                            UiSettings.updateNightMode(
                                if (checked) AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                                else if (isDark) AppCompatDelegate.MODE_NIGHT_YES
                                else AppCompatDelegate.MODE_NIGHT_NO
                            )
                        },
                        title = stringResource(R.string.follow_system)
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SwitchPreference(
                            checked = UiSettings.useSystemColor,
                            onCheckedChange = { UiSettings.updateUseSystemColor(it) },
                            title = stringResource(R.string.theme_enable_monet)
                        )
                    }
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.theme_section_interface))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = UiSettings.enableBlur,
                        onCheckedChange = { UiSettings.updateEnableBlur(it) },
                        title = stringResource(R.string.theme_blur),
                        summary = stringResource(R.string.theme_blur_summary)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.theme_ui_scale),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.theme_ui_scale_summary),
                                    fontSize = 13.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                            Text(
                                text = "${(UiSettings.pageScale * 100).roundToInt()}%",
                                fontSize = 14.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Slider(
                            value = UiSettings.pageScale,
                            onValueChange = { UiSettings.updatePageScale(it) },
                            valueRange = 0.8f..1.1f,
                            steps = 2
                        )
                    }
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.theme_section_navigation))
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = UiSettings.enableFloatingBottomBar,
                        onCheckedChange = { UiSettings.updateEnableFloatingBottomBar(it) },
                        title = stringResource(R.string.theme_floating_bar),
                        summary = stringResource(R.string.theme_floating_bar_summary)
                    )
                    SwitchPreference(
                        checked = UiSettings.enableNavBadge,
                        onCheckedChange = { UiSettings.updateEnableNavBadge(it) },
                        title = stringResource(R.string.theme_nav_badge),
                        summary = stringResource(R.string.theme_nav_badge_summary)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewTile(
    label: String,
    selected: Boolean,
    isDarkPreview: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val gradient = if (isDarkPreview) {
        Brush.verticalGradient(listOf(Color(0xFF2B6EF6), Color(0xFF42A5F5)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF3E7BFA), Color(0xFF6CC7FF)))
    }
    val cardColor = if (isDarkPreview) Color(0xFF1F3B6E).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.55f)
    val lineColor = if (isDarkPreview) Color.White.copy(alpha = 0.25f) else Color(0xFF1E3A5F).copy(alpha = 0.22f)
    val borderColor = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(2.5.dp, borderColor, RoundedCornerShape(22.dp))
                .padding(4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(gradient)
                .clickable(onClick = onClick)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardColor)
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(lineColor)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(lineColor)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}
