package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ApplianceItem
import com.example.data.ThemeMode
import com.example.scanner.WattageScannerScreen
import com.example.ui.AppDestination
import com.example.ui.KuryenTipidViewModel
import com.example.ui.screens.AddApplianceSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MeterCheckScreen
import com.example.ui.screens.RatesAndSplitScreen
import com.example.ui.screens.ShareSummarySheet
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.KuryenTipidTheme
import com.example.ui.theme.LocalKuryenTipidColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KuryenTipidApp()
        }
    }
}

private data class NavTabSpec(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navTabs = listOf(
    NavTabSpec(
        destination = AppDestination.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        testTag = "nav_home"
    ),
    NavTabSpec(
        destination = AppDestination.RATES_AND_SPLIT,
        labelRes = R.string.nav_rates_split,
        selectedIcon = Icons.Filled.Group,
        unselectedIcon = Icons.Outlined.Group,
        testTag = "nav_rates_split"
    ),
    NavTabSpec(
        destination = AppDestination.METER_CHECK,
        labelRes = R.string.nav_meter_check,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_meter_check"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KuryenTipidApp(
    viewModel: KuryenTipidViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var splashElapsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1200L)
        splashElapsed = true
    }

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var showApplianceSheet by rememberSaveable { mutableStateOf(false) }
    var editingApplianceId by rememberSaveable { mutableStateOf<String?>(null) }
    var scannedPrefillItem by remember { mutableStateOf<ApplianceItem?>(null) }
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var showShareSheet by rememberSaveable { mutableStateOf(false) }

    val undoLabel = stringResource(R.string.snackbar_undo)
    val removedPrefix = stringResource(R.string.snackbar_removed_prefix)

    val editingAppliance: ApplianceItem? = editingApplianceId?.let { id ->
        uiState.appliances.firstOrNull { it.id == id }
    }

    KuryenTipidTheme(themeMode = uiState.themeMode) {
        val extendedColors = LocalKuryenTipidColors.current

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            actionColor = MaterialTheme.colorScheme.onPrimary,
                            shape = MaterialTheme.shapes.medium
                        )
                    }
                },
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LightningPercentMark()
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            },
                            actions = {
                                val (themeIcon, themeLabelRes) = when (uiState.themeMode) {
                                    ThemeMode.LIGHT -> Icons.Outlined.LightMode to R.string.theme_light
                                    ThemeMode.DARK -> Icons.Outlined.DarkMode to R.string.theme_dark
                                    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto to R.string.theme_system
                                }

                                Surface(
                                    onClick = viewModel::cycleThemeMode,
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, extendedColors.border),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("theme_toggle_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = themeIcon,
                                            contentDescription = stringResource(R.string.cd_toggle_theme),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(themeLabelRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { showShareSheet = true },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("top_share_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = stringResource(R.string.cd_share_summary),
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        )
                        HorizontalDivider(thickness = 1.dp, color = extendedColors.border)
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        Column {
                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentDestination == tab.destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentDestination = tab.destination },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentDestination == tab.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDestination = tab.destination },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                        VerticalDivider(
                            thickness = 1.dp,
                            color = extendedColors.border,
                            modifier = Modifier.fillMaxHeight()
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (currentDestination) {
                            AppDestination.HOME -> HomeScreen(
                                uiState = uiState,
                                onRatePillClick = { currentDestination = AppDestination.RATES_AND_SPLIT },
                                onToggleEnabled = viewModel::toggleApplianceEnabled,
                                onAdjustHours = viewModel::adjustApplianceHours,
                                onSetHoursExact = viewModel::setApplianceHoursExact,
                                onSwipeDelete = { item ->
                                    val removed = viewModel.deleteAppliance(item.id)
                                    if (removed != null) {
                                        coroutineScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = withTimeoutOrNull(4000L) {
                                                snackbarHostState.showSnackbar(
                                                    message = "$removedPrefix ${removed.name}",
                                                    actionLabel = undoLabel,
                                                    duration = SnackbarDuration.Indefinite
                                                )
                                            }
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.undoLastDelete()
                                            } else {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                            }
                                        }
                                    }
                                },
                                onEditAppliance = { item ->
                                    scannedPrefillItem = null
                                    editingApplianceId = item.id
                                    showApplianceSheet = true
                                },
                                onScanWattageClick = {
                                    showScanner = true
                                },
                                onAddApplianceClick = {
                                    scannedPrefillItem = null
                                    editingApplianceId = null
                                    showApplianceSheet = true
                                },
                                onRestoreStarterHousehold = viewModel::restoreStarterHousehold
                            )

                            AppDestination.RATES_AND_SPLIT -> RatesAndSplitScreen(
                                uiState = uiState,
                                onSelectUtilityPreset = viewModel::selectUtilityPreset,
                                onRateInputChange = viewModel::updateRateInput,
                                onApplyTrueRate = { lastBill, lastKwh ->
                                    viewModel.applyTrueRate(lastBill, lastKwh)
                                },
                                onToggleStandbyLoad = viewModel::toggleStandbyLoad,
                                onSelectDiscount = viewModel::setDiscountType,
                                onSplitModeChange = viewModel::setSplitMode,
                                onAdjustEvenSplitCount = viewModel::adjustEvenSplitCount,
                                onAddMember = viewModel::addMember,
                                onRemoveMember = viewModel::removeMember,
                                onAssignAppliance = viewModel::assignApplianceToMember,
                                onOpenShareSheet = { showShareSheet = true },
                                onBackToHome = { currentDestination = AppDestination.HOME }
                            )

                            AppDestination.METER_CHECK -> MeterCheckScreen(
                                uiState = uiState,
                                onModeChange = viewModel::setMeterCheckMode,
                                onPreviousChange = viewModel::updateMeterPrevious,
                                onCurrentChange = viewModel::updateMeterCurrent,
                                onConfirmRollover = viewModel::confirmMeterRollover,
                                onSwitchToMonthlyPrefilled = viewModel::switchToMonthlyComparisonPrefilled,
                                onLastMonthChange = viewModel::updateLastMonthKwh,
                                onThisMonthChange = viewModel::updateThisMonthKwh,
                                onAdjustBillingDays = viewModel::adjustMeterBillingDays,
                                onBackToHome = { currentDestination = AppDestination.HOME }
                            )
                        }
                    }
                }
            }

            if (showScanner) {
                WattageScannerScreen(
                    onClose = { showScanner = false },
                    onConfirmedCandidate = { candidateItem ->
                        showScanner = false
                        editingApplianceId = null
                        scannedPrefillItem = candidateItem
                        showApplianceSheet = true
                    }
                )
            }

            if (showApplianceSheet) {
                AddApplianceSheet(
                    editingItem = editingAppliance,
                    prefillItem = scannedPrefillItem,
                    members = uiState.members,
                    onDismiss = {
                        showApplianceSheet = false
                        editingApplianceId = null
                        scannedPrefillItem = null
                    },
                    onSave = { item ->
                        viewModel.upsertAppliance(item)
                        showApplianceSheet = false
                        editingApplianceId = null
                        scannedPrefillItem = null
                    },
                    onDelete = { id ->
                        val removed = viewModel.deleteAppliance(id)
                        showApplianceSheet = false
                        editingApplianceId = null
                        scannedPrefillItem = null
                        if (removed != null) {
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = withTimeoutOrNull(4000L) {
                                    snackbarHostState.showSnackbar(
                                        message = "$removedPrefix ${removed.name}",
                                        actionLabel = undoLabel,
                                        duration = SnackbarDuration.Indefinite
                                    )
                                }
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.undoLastDelete()
                                } else {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                }
                            }
                        }
                    }
                )
            }

            if (showShareSheet) {
                ShareSummarySheet(
                    uiState = uiState,
                    onDismiss = { showShareSheet = false }
                )
            }

            AnimatedVisibility(
                visible = !splashElapsed || !uiState.isHydrated,
                exit = fadeOut(animationSpec = tween(durationMillis = 260))
            ) {
                SplashScreen()
            }
        }
    }
}

@Composable
private fun LightningPercentMark() {
    val bgColor = MaterialTheme.colorScheme.primary
    val fgColor = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = Modifier.size(30.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = fgColor,
                radius = w * 0.11f,
                center = Offset(w * 0.28f, h * 0.28f)
            )
            drawCircle(
                color = fgColor,
                radius = w * 0.11f,
                center = Offset(w * 0.72f, h * 0.72f)
            )
            val bolt = Path().apply {
                moveTo(w * 0.68f, h * 0.18f)
                lineTo(w * 0.34f, h * 0.52f)
                lineTo(w * 0.49f, h * 0.52f)
                lineTo(w * 0.32f, h * 0.82f)
                lineTo(w * 0.66f, h * 0.48f)
                lineTo(w * 0.51f, h * 0.48f)
                close()
            }
            drawPath(path = bolt, color = fgColor)
        }
    }
}
