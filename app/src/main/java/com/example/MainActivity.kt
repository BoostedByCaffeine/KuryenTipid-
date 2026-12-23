package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ApplianceItem
import com.example.data.ThemeMode
import com.example.scanner.WattageScannerScreen
import com.example.ui.AppDestination
import com.example.ui.KuryenTipidViewModel
import com.example.ui.components.FloatingNavIcon
import com.example.ui.components.FloatingNavTabItem
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassFloatingNavBar
import com.example.ui.screens.AddApplianceSheet
import com.example.ui.screens.HelpAndAiSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MeterCheckScreen
import com.example.ui.screens.OnboardingSheet
import com.example.ui.screens.RatesAndSplitScreen
import com.example.ui.screens.ShareSummarySheet
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TipidSimulatorSheet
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

private sealed class NavTabIcon {
    data class Vector(val selected: ImageVector, val unselected: ImageVector) : NavTabIcon()
    data class Drawable(val selectedRes: Int, val unselectedRes: Int) : NavTabIcon()
}

private data class NavTabSpec(
    val destination: AppDestination,
    val labelRes: Int,
    val icon: NavTabIcon,
    val testTag: String
)

private val navTabs = listOf(
    NavTabSpec(
        destination = AppDestination.HOME,
        labelRes = R.string.nav_home,
        icon = NavTabIcon.Drawable(
            selectedRes = R.drawable.ic_nav_home_filled,
            unselectedRes = R.drawable.ic_nav_home_outlined
        ),
        testTag = "nav_home"
    ),
    NavTabSpec(
        destination = AppDestination.RATES_AND_SPLIT,
        labelRes = R.string.nav_rates_split,
        icon = NavTabIcon.Vector(
            selected = Icons.Filled.Group,
            unselected = Icons.Outlined.Group
        ),
        testTag = "nav_rates_split"
    ),
    NavTabSpec(
        destination = AppDestination.METER_CHECK,
        labelRes = R.string.nav_meter_check,
        icon = NavTabIcon.Vector(
            selected = Icons.Filled.Speed,
            unselected = Icons.Outlined.Speed
        ),
        testTag = "nav_meter_check"
    )
)

@Composable
private fun NavTabIconView(
    tab: NavTabSpec,
    selected: Boolean
) {
    val label = stringResource(tab.labelRes)
    when (val icon = tab.icon) {
        is NavTabIcon.Drawable -> Icon(
            painter = painterResource(id = if (selected) icon.selectedRes else icon.unselectedRes),
            contentDescription = label,
            modifier = Modifier.size(22.dp)
        )
        is NavTabIcon.Vector -> Icon(
            imageVector = if (selected) icon.selected else icon.unselected,
            contentDescription = label
        )
    }
}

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
    var showTipidSimulator by rememberSaveable { mutableStateOf(false) }
    var showHelpAndAi by rememberSaveable { mutableStateOf(false) }

    val undoLabel = stringResource(R.string.snackbar_undo)
    val removedPrefix = stringResource(R.string.snackbar_removed_prefix)

    val editingAppliance: ApplianceItem? = editingApplianceId?.let { id ->
        uiState.appliances.firstOrNull { it.id == id }
    }
    val activeGeminiApiKey = uiState.customGeminiApiKey.trim().ifEmpty {
        BuildConfig.GEMINI_API_KEY.trim()
    }

    KuryenTipidTheme(themeMode = uiState.themeMode) {
        val extendedColors = LocalKuryenTipidColors.current
        val navBarInsetsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp
            // Clearance for detached floating Liquid Glass nav pill (54dp bar + 10dp padding + 20dp vertical margins + nav insets)
            val floatingNavOverlayPadding = if (useNavigationRail) 0.dp else navBarInsetsBottom + 86.dp

            val floatingNavItems = navTabs.map { tab ->
                FloatingNavTabItem(
                    id = tab.destination.name,
                    label = stringResource(tab.labelRes),
                    icon = when (val icon = tab.icon) {
                        is NavTabIcon.Drawable -> FloatingNavIcon.Drawable(icon.selectedRes, icon.unselectedRes)
                        is NavTabIcon.Vector -> FloatingNavIcon.Vector(icon.selected, icon.unselected)
                    },
                    testTag = tab.testTag
                )
            }
            val selectedTabIndex = navTabs.indexOfFirst { it.destination == currentDestination }.coerceAtLeast(0)

            LiquidGlassBackground {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = floatingNavOverlayPadding)
                        ) { data ->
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
                                    containerColor = extendedColors.glassDockSurface,
                                    titleContentColor = MaterialTheme.colorScheme.onBackground
                                ),
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        KuryenTipidBrandMark()
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                actions = {
                                    val themeIcon = when (uiState.themeMode) {
                                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                                        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                    }

                                    IconButton(
                                        onClick = viewModel::cycleThemeMode,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("theme_toggle_button")
                                    ) {
                                        Icon(
                                            imageVector = themeIcon,
                                            contentDescription = stringResource(R.string.cd_toggle_theme),
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }

                                    // Dedicated minimalist monochrome Lightning-Spark Orb AI top-bar icon
                                    IconButton(
                                        onClick = { showHelpAndAi = true },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("top_help_ai_button")
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            border = BorderStroke(1.dp, extendedColors.border),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_ai_orb),
                                                    contentDescription = stringResource(R.string.cd_open_help_ai),
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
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
                            HorizontalDivider(thickness = 0.75.dp, color = extendedColors.border)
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
                                containerColor = extendedColors.glassDockSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentDestination == tab.destination
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentDestination = tab.destination },
                                        icon = { NavTabIconView(tab = tab, selected = selected) },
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
                                thickness = 0.75.dp,
                                color = extendedColors.border,
                                modifier = Modifier.fillMaxHeight()
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            when (currentDestination) {
                                AppDestination.HOME -> HomeScreen(
                                    uiState = uiState,
                                    onRatePillClick = { currentDestination = AppDestination.RATES_AND_SPLIT },
                                    onOpenTipidSimulator = { showTipidSimulator = true },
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
                                    onRestoreStarterHousehold = viewModel::restoreStarterHousehold,
                                    bottomOverlayPadding = floatingNavOverlayPadding
                                )

                                AppDestination.RATES_AND_SPLIT -> RatesAndSplitScreen(
                                    uiState = uiState,
                                    onSelectUtilityPreset = viewModel::selectUtilityPreset,
                                    onRateInputChange = viewModel::updateRateInput,
                                    onApplyTrueRate = { lastBill, lastKwh ->
                                        viewModel.applyTrueRate(lastBill, lastKwh)
                                    },
                                    onDismissTrueRateCoach = viewModel::dismissTrueRateCoach,
                                    onToggleStandbyLoad = viewModel::toggleStandbyLoad,
                                    onSelectDiscount = viewModel::setDiscountType,
                                    onSplitModeChange = viewModel::setSplitMode,
                                    onAdjustEvenSplitCount = viewModel::adjustEvenSplitCount,
                                    onAddMember = viewModel::addMember,
                                    onRemoveMember = viewModel::removeMember,
                                    onAssignAppliance = viewModel::assignApplianceToMember,
                                    onOpenShareSheet = { showShareSheet = true },
                                    onBackToHome = { currentDestination = AppDestination.HOME },
                                    bottomOverlayPadding = floatingNavOverlayPadding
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
                                    onSaveToHistory = { viewModel.saveCurrentMeterCheckToHistory() },
                                    onDeleteHistoryEntry = viewModel::deleteMeterHistoryEntry,
                                    onCalibrateStandby = { recommended ->
                                        viewModel.calibrateStandbyFromVariance(recommended)
                                        coroutineScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                message = "Standby load calibrated to ${recommended.toInt()} kWh/mo",
                                                duration = SnackbarDuration.Short
                                            )
                                        }
                                    },
                                    onBackToHome = { currentDestination = AppDestination.HOME },
                                    bottomOverlayPadding = floatingNavOverlayPadding
                                )
                            }

                            // Detached floating iOS 27 Liquid Glass pill dock with sliding capsule
                            if (!useNavigationRail) {
                                LiquidGlassFloatingNavBar(
                                    items = floatingNavItems,
                                    selectedIndex = selectedTabIndex,
                                    onSelect = { index ->
                                        currentDestination = navTabs[index].destination
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }

            if (showScanner) {
                WattageScannerScreen(
                    activeGeminiApiKey = activeGeminiApiKey,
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
                    seenPowerBehaviorCoach = uiState.seenPowerBehaviorCoach,
                    onDismissPowerBehaviorCoach = viewModel::dismissPowerBehaviorCoach,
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

            if (showTipidSimulator) {
                TipidSimulatorSheet(
                    appliances = uiState.appliances,
                    ratePerKwh = uiState.ratePerKwh,
                    utilityPresetId = uiState.utilityPresetId,
                    standbyLoadEnabled = uiState.standbyLoadEnabled,
                    customStandbyKwh = uiState.customStandbyKwh,
                    discountType = uiState.discountType,
                    currentMonthlyBill = uiState.billSummary.totalMonthlyCost,
                    onDismiss = { showTipidSimulator = false },
                    onApplySimulation = { updatedHours ->
                        viewModel.applyTipidSimulation(updatedHours)
                    }
                )
            }

            if (showHelpAndAi) {
                HelpAndAiSheet(
                    uiState = uiState,
                    onDismiss = { showHelpAndAi = false },
                    onAddSuggestedAppliance = { suggestedItem ->
                        showHelpAndAi = false
                        editingApplianceId = null
                        scannedPrefillItem = suggestedItem
                        showApplianceSheet = true
                    },
                    onReplayTutorial = {
                        showHelpAndAi = false
                        viewModel.replayOnboarding()
                    },
                    onSaveCustomApiKey = viewModel::saveCustomGeminiApiKey
                )
            }

            // Skippable 3-step first-time onboarding sheet (shown once after splash)
            if (splashElapsed && uiState.isHydrated && !uiState.hasCompletedOnboarding) {
                OnboardingSheet(
                    currentUtilityId = uiState.utilityPresetId,
                    currentRate = uiState.ratePerKwh,
                    onSkip = viewModel::skipOnboarding,
                    onFinish = { preset, customRate, starterAppliances ->
                        viewModel.completeOnboarding(preset, customRate, starterAppliances)
                    }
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
private fun KuryenTipidBrandMark() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = R.drawable.ic_kuryentipid_logo),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
