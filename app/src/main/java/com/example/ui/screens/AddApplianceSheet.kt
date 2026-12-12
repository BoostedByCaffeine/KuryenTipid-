package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceIcon
import com.example.data.ApplianceItem
import com.example.data.AppliancePresets
import com.example.data.HouseholdMember
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.ui.Formatters
import com.example.ui.components.ChunkySegmentedControl
import com.example.ui.components.ManualHoursDialog
import com.example.ui.components.StepperControl
import com.example.ui.components.bouncingClickable
import com.example.ui.theme.LocalKuryenTipidColors
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class UsageModeTab { DAILY, WEEKDAY_WEEKEND, CUSTOM_7_DAY }
private enum class ProfileKind { STEADY, THERMOSTAT, INVERTER_AC, TWO_STAGE, DIRECT_CYCLE }
private enum class SheetHoursTarget { DAILY, WEEKDAY, WEEKEND, DAY_0, DAY_1, DAY_2, DAY_3, DAY_4, DAY_5, DAY_6 }

private val dayShortLabels = listOf("M", "T", "W", "T", "F", "S", "S")
private val dayFullLabels = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddApplianceSheet(
    editingItem: ApplianceItem?,
    prefillItem: ApplianceItem? = null,
    members: List<HouseholdMember>,
    seenPowerBehaviorCoach: Boolean = true,
    onDismissPowerBehaviorCoach: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (ApplianceItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val seedItem = editingItem ?: prefillItem

    var name by remember(seedItem) { mutableStateOf(seedItem?.name ?: "") }
    var wattsText by remember(seedItem) {
        mutableStateOf(
            seedItem?.watts?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var quantity by remember(seedItem) { mutableIntStateOf(seedItem?.quantity ?: 1) }

    // Minutes Mode toggle (Phase 7)
    var useMinutesMode by remember(seedItem) {
        mutableStateOf(
            seedItem?.prefersMinutesInput == true ||
                (seedItem != null && seedItem.hoursPerDay > 0.0 && seedItem.hoursPerDay < 1.0)
        )
    }
    var dailyMinutesText by remember(seedItem) {
        val initMins = ((seedItem?.hoursPerDay ?: 0.5) * 60.0).roundToInt().coerceIn(1, 1440)
        mutableStateOf(initMins.toString())
    }

    // Usage pattern states
    val initialPattern = remember(seedItem) { seedItem?.resolvedUsagePattern() ?: UsagePattern.DailyAverage(4.0, 7) }
    var usageMode by remember(seedItem) {
        mutableStateOf(
            when (initialPattern) {
                is UsagePattern.DailyAverage -> UsageModeTab.DAILY
                is UsagePattern.WeekdayWeekend -> UsageModeTab.WEEKDAY_WEEKEND
                is UsagePattern.Custom7Day -> UsageModeTab.CUSTOM_7_DAY
            }
        )
    }
    var hoursPerDay by remember(seedItem) {
        mutableDoubleStateOf(
            when (initialPattern) {
                is UsagePattern.DailyAverage -> initialPattern.hoursPerDay
                else -> initialPattern.effectiveDailyAverage()
            }
        )
    }
    var daysPerWeek by remember(seedItem) {
        mutableIntStateOf(
            when (initialPattern) {
                is UsagePattern.DailyAverage -> initialPattern.daysPerWeek
                else -> 7
            }
        )
    }
    var weekdayHours by remember(seedItem) {
        mutableDoubleStateOf(
            (initialPattern as? UsagePattern.WeekdayWeekend)?.weekdayHours ?: hoursPerDay
        )
    }
    var weekendHours by remember(seedItem) {
        mutableDoubleStateOf(
            (initialPattern as? UsagePattern.WeekdayWeekend)?.weekendHours ?: hoursPerDay
        )
    }
    var custom7Hours by remember(seedItem) {
        mutableStateOf(
            (initialPattern as? UsagePattern.Custom7Day)?.dailyHours
                ?: List(7) { hoursPerDay }
        )
    }

    // PowerProfile states
    val initialProfile = remember(seedItem) { seedItem?.resolvedPowerProfile() ?: PowerProfile.Steady(1.0) }
    var profileKind by remember(seedItem) {
        mutableStateOf(
            when (initialProfile) {
                is PowerProfile.Steady -> ProfileKind.STEADY
                is PowerProfile.ThermostatCycling -> ProfileKind.THERMOSTAT
                is PowerProfile.InverterAircon -> ProfileKind.INVERTER_AC
                is PowerProfile.TwoStageThermal -> ProfileKind.TWO_STAGE
                is PowerProfile.DirectEnergyPerCycle -> ProfileKind.DIRECT_CYCLE
            }
        )
    }
    var steadyLoadFactor by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.Steady)?.loadFactor ?: 1.0)
    }
    var thermostatOnRatio by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.ThermostatCycling)?.onRatio ?: 0.72)
    }
    var acMaintenanceFactor by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.InverterAircon)?.maintenanceFactor ?: 0.35)
    }
    var riceUsesPerDay by remember(seedItem) {
        mutableIntStateOf((initialProfile as? PowerProfile.TwoStageThermal)?.usesPerDay ?: 2)
    }
    var riceWarmHours by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.TwoStageThermal)?.warmHoursPerDay ?: 2.0)
    }
    var directKwhPerCycle by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.DirectEnergyPerCycle)?.kwhPerCycle ?: 0.85)
    }
    var directCyclesPerWeek by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.DirectEnergyPerCycle)?.cyclesPerWeek ?: 7.0)
    }

    var selectedIconKey by remember(seedItem) { mutableStateOf(seedItem?.iconKey ?: ApplianceIcon.PLUG.key) }
    var assignedMemberId by remember(seedItem) { mutableStateOf(seedItem?.assignedMemberId) }

    // Collapsible Advanced Sections (Phase 7)
    var expandPowerBehavior by remember { mutableStateOf(false) }
    var expandSchedule by remember { mutableStateOf(usageMode != UsageModeTab.DAILY) }
    var expandAssignment by remember { mutableStateOf(false) }

    var nameError by remember { mutableStateOf(false) }
    var wattsError by remember { mutableStateOf(false) }
    var dialogTarget by remember { mutableStateOf<SheetHoursTarget?>(null) }

    val profileSummaryLabel = when (profileKind) {
        ProfileKind.STEADY -> "Steady (${(steadyLoadFactor * 100).roundToInt()}%)"
        ProfileKind.THERMOSTAT -> "Cycling (${(thermostatOnRatio * 100).roundToInt()}%)"
        ProfileKind.INVERTER_AC -> "Inverter AC (${(acMaintenanceFactor * 100).roundToInt()}%)"
        ProfileKind.TWO_STAGE -> "Rice Cooker (${riceUsesPerDay}x/day)"
        ProfileKind.DIRECT_CYCLE -> "Per-Cycle (${String.format(Locale.US, "%.2f", directKwhPerCycle)} kWh)"
    }
    val scheduleSummaryLabel = when (usageMode) {
        UsageModeTab.DAILY -> "Daily Avg (${daysPerWeek}d/wk)"
        UsageModeTab.WEEKDAY_WEEKEND -> "Wkday ${Formatters.hours(weekdayHours)} / Wkend ${Formatters.hours(weekendHours)}"
        UsageModeTab.CUSTOM_7_DAY -> "7-Day Custom"
    }
    val assignmentSummaryLabel = assignedMemberId?.let { id ->
        members.firstOrNull { it.id == id }?.name
    } ?: stringResource(R.string.badge_shared)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (editingItem == null) {
                        stringResource(R.string.sheet_add_appliance)
                    } else {
                        stringResource(R.string.sheet_edit_appliance)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Quick-Pick Philippine Presets
            if (editingItem == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.quick_pick_presets),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppliancePresets.applianceCatalog.forEach { preset ->
                            val chipShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = chipShape,
                                color = extendedColors.segmentedTrack,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 46.dp)
                                    .clip(chipShape)
                                    .bouncingClickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        name = preset.name
                                        wattsText = preset.defaultWatts.toInt().toString()
                                        hoursPerDay = preset.defaultHoursPerDay
                                        useMinutesMode = preset.prefersMinutesInput
                                        dailyMinutesText = (preset.defaultHoursPerDay * 60.0).roundToInt().coerceAtLeast(1).toString()
                                        daysPerWeek = 7
                                        usageMode = UsageModeTab.DAILY
                                        selectedIconKey = preset.icon.key
                                        when (val p = preset.powerProfile) {
                                            is PowerProfile.Steady -> {
                                                profileKind = ProfileKind.STEADY
                                                steadyLoadFactor = p.loadFactor
                                            }
                                            is PowerProfile.ThermostatCycling -> {
                                                profileKind = ProfileKind.THERMOSTAT
                                                thermostatOnRatio = p.onRatio
                                            }
                                            is PowerProfile.InverterAircon -> {
                                                profileKind = ProfileKind.INVERTER_AC
                                                acMaintenanceFactor = p.maintenanceFactor
                                            }
                                            is PowerProfile.TwoStageThermal -> {
                                                profileKind = ProfileKind.TWO_STAGE
                                                riceUsesPerDay = p.usesPerDay
                                                riceWarmHours = p.warmHoursPerDay
                                            }
                                            is PowerProfile.DirectEnergyPerCycle -> {
                                                profileKind = ProfileKind.DIRECT_CYCLE
                                                directKwhPerCycle = p.kwhPerCycle
                                                directCyclesPerWeek = p.cyclesPerWeek
                                            }
                                        }
                                        nameError = false
                                        wattsError = false
                                    }
                                    .testTag("preset_${preset.name.lowercase().replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = preset.icon.drawableRes),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${preset.name} (${preset.defaultWatts.toInt()}W)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Core Upfront Fields: Name, Wattage, Quantity, Daily Usage (Hours or Minutes)
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (nameError && it.isNotBlank()) nameError = false
                },
                label = { Text(stringResource(R.string.field_appliance_name)) },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.error_name_required)) }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appliance_name_input")
            )

            OutlinedTextField(
                value = wattsText,
                onValueChange = { raw ->
                    wattsText = raw.filter { it.isDigit() || it == '.' }
                    if (wattsError) wattsError = false
                },
                label = { Text(stringResource(R.string.field_wattage)) },
                suffix = { Text("W") },
                isError = wattsError,
                supportingText = {
                    Text(
                        text = if (wattsError) {
                            stringResource(R.string.error_wattage_invalid)
                        } else {
                            stringResource(R.string.wattage_helper_caption)
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appliance_watts_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.field_quantity),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StepperControl(
                    valueText = "$quantity",
                    onDecrement = { quantity = (quantity - 1).coerceAtLeast(1) },
                    onIncrement = { quantity = (quantity + 1).coerceAtMost(50) },
                    decrementEnabled = quantity > 1,
                    incrementEnabled = quantity < 50,
                    decrementContentDescription = "Decrease quantity",
                    incrementContentDescription = "Increase quantity",
                    decrementTestTag = "sheet_qty_decrement",
                    incrementTestTag = "sheet_qty_increment"
                )
            }

            // Daily Duration with Hours / Minutes Toggle (Phase 7)
            if (profileKind != ProfileKind.DIRECT_CYCLE && usageMode == UsageModeTab.DAILY) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.field_hours_per_day),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(modifier = Modifier.width(176.dp)) {
                            ChunkySegmentedControl(
                                options = listOf(
                                    stringResource(R.string.unit_hours),
                                    stringResource(R.string.unit_minutes)
                                ),
                                selectedIndex = if (useMinutesMode) 1 else 0,
                                onSelect = { idx ->
                                    val nextMinutes = idx == 1
                                    if (nextMinutes != useMinutesMode) {
                                        useMinutesMode = nextMinutes
                                        if (nextMinutes) {
                                            dailyMinutesText = (hoursPerDay * 60.0).roundToInt().coerceIn(1, 1440).toString()
                                        }
                                    }
                                },
                                optionTestTags = listOf("unit_toggle_hours", "unit_toggle_minutes")
                            )
                        }
                    }

                    if (useMinutesMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = dailyMinutesText,
                                onValueChange = { raw ->
                                    val cleaned = raw.filter { it.isDigit() }
                                    dailyMinutesText = cleaned
                                    val mins = cleaned.toDoubleOrNull()
                                    if (mins != null) {
                                        hoursPerDay = (mins / 60.0).coerceIn(0.0, 24.0)
                                    }
                                },
                                label = { Text("Minutes per day") },
                                suffix = { Text("min") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sheet_minutes_input")
                            )
                            Text(
                                text = "= ${String.format(Locale.US, "%.2f", hoursPerDay)}h",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // Quick minute burst chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(10, 15, 30, 45).forEach { mins ->
                                val selected = dailyMinutesText.toIntOrNull() == mins
                                val chipShape = RoundedCornerShape(12.dp)
                                Surface(
                                    shape = chipShape,
                                    color = if (selected) MaterialTheme.colorScheme.primary else extendedColors.segmentedTrack,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(chipShape)
                                        .bouncingClickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            dailyMinutesText = mins.toString()
                                            hoursPerDay = mins / 60.0
                                        }
                                        .testTag("minutes_preset_$mins")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${mins}m",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End
                        ) {
                            StepperControl(
                                valueText = Formatters.hours(hoursPerDay),
                                onDecrement = { hoursPerDay = (hoursPerDay - 0.5).coerceAtLeast(0.0) },
                                onIncrement = { hoursPerDay = (hoursPerDay + 0.5).coerceAtMost(24.0) },
                                onValueClick = { dialogTarget = SheetHoursTarget.DAILY },
                                decrementEnabled = hoursPerDay > 0.0,
                                incrementEnabled = hoursPerDay < 24.0,
                                decrementContentDescription = "Decrease hours per day",
                                incrementContentDescription = "Increase hours per day",
                                valueTestTag = "sheet_hours_value",
                                decrementTestTag = "sheet_hours_decrement",
                                incrementTestTag = "sheet_hours_increment"
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

            // Collapsible Row 1: Power Behavior (+ Contextual Coach Mark)
            CollapsibleSectionRow(
                title = stringResource(R.string.field_power_profile),
                summary = profileSummaryLabel,
                expanded = expandPowerBehavior,
                onToggle = { expandPowerBehavior = !expandPowerBehavior },
                testTag = "collapsible_power_behavior"
            )

            AnimatedVisibility(visible = expandPowerBehavior) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedVisibility(visible = !seenPowerBehaviorCoach) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = extendedColors.segmentedTrack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("power_behavior_coach_mark")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.coach_power_behavior),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissPowerBehaviorCoach) {
                                    Text(
                                        text = stringResource(R.string.coach_got_it),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    val profileChips = listOf(
                        ProfileKind.STEADY to stringResource(R.string.profile_steady),
                        ProfileKind.THERMOSTAT to stringResource(R.string.profile_thermostat),
                        ProfileKind.INVERTER_AC to stringResource(R.string.profile_inverter_ac),
                        ProfileKind.TWO_STAGE to stringResource(R.string.profile_rice_cooker),
                        ProfileKind.DIRECT_CYCLE to stringResource(R.string.profile_direct_cycle)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        profileChips.forEach { (kind, label) ->
                            val selected = profileKind == kind
                            val chipShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = chipShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else extendedColors.segmentedTrack,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(chipShape)
                                    .bouncingClickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        profileKind = kind
                                    }
                                    .testTag("profile_${kind.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Profile-specific tuning with uniform IntrinsicSize.Min heights (Phase 1 fix)
                    when (profileKind) {
                        ProfileKind.STEADY -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0.60 to "Eco 60%", 0.85 to "Normal 85%", 1.0 to "Max 100%").forEach { (factor, label) ->
                                    val selected = abs(steadyLoadFactor - factor) < 0.05
                                    val chipShape = RoundedCornerShape(12.dp)
                                    Surface(
                                        shape = chipShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary else extendedColors.segmentedTrack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .clip(chipShape)
                                            .bouncingClickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                steadyLoadFactor = factor
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ProfileKind.THERMOSTAT -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0.55 to "55% Cycle", 0.65 to "65% Cycle", 0.72 to "72% Cycle").forEach { (ratio, label) ->
                                    val selected = abs(thermostatOnRatio - ratio) < 0.04
                                    val chipShape = RoundedCornerShape(12.dp)
                                    Surface(
                                        shape = chipShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary else extendedColors.segmentedTrack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .clip(chipShape)
                                            .bouncingClickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                thermostatOnRatio = ratio
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ProfileKind.INVERTER_AC -> {
                            Text(
                                text = "45 min cool-down at 95%, then steady maintenance draw:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0.28 to "Cool 28%", 0.35 to "Balanced 35%", 0.45 to "Hot 45%").forEach { (factor, label) ->
                                    val selected = abs(acMaintenanceFactor - factor) < 0.04
                                    val chipShape = RoundedCornerShape(12.dp)
                                    Surface(
                                        shape = chipShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary else extendedColors.segmentedTrack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .clip(chipShape)
                                            .bouncingClickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                acMaintenanceFactor = factor
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ProfileKind.TWO_STAGE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Cook cycles / day",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = "${riceUsesPerDay}x",
                                    onDecrement = { riceUsesPerDay = (riceUsesPerDay - 1).coerceAtLeast(1) },
                                    onIncrement = { riceUsesPerDay = (riceUsesPerDay + 1).coerceAtMost(6) },
                                    decrementEnabled = riceUsesPerDay > 1,
                                    incrementEnabled = riceUsesPerDay < 6,
                                    decrementContentDescription = "Decrease cook cycles",
                                    incrementContentDescription = "Increase cook cycles"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Keep-warm hours / day",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = Formatters.hours(riceWarmHours),
                                    onDecrement = { riceWarmHours = (riceWarmHours - 0.5).coerceAtLeast(0.0) },
                                    onIncrement = { riceWarmHours = (riceWarmHours + 0.5).coerceAtMost(12.0) },
                                    decrementEnabled = riceWarmHours > 0.0,
                                    incrementEnabled = riceWarmHours < 12.0,
                                    decrementContentDescription = "Decrease warm hours",
                                    incrementContentDescription = "Increase warm hours"
                                )
                            }
                        }

                        ProfileKind.DIRECT_CYCLE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "kWh per cycle / day",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = String.format(Locale.US, "%.2f", directKwhPerCycle),
                                    onDecrement = { directKwhPerCycle = (directKwhPerCycle - 0.05).coerceAtLeast(0.10) },
                                    onIncrement = { directKwhPerCycle = (directKwhPerCycle + 0.05).coerceAtMost(5.0) },
                                    decrementEnabled = directKwhPerCycle > 0.10,
                                    incrementEnabled = directKwhPerCycle < 5.0,
                                    decrementContentDescription = "Decrease kWh per cycle",
                                    incrementContentDescription = "Increase kWh per cycle"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Cycles per week",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = "${directCyclesPerWeek.toInt()}/wk",
                                    onDecrement = { directCyclesPerWeek = (directCyclesPerWeek - 1.0).coerceAtLeast(1.0) },
                                    onIncrement = { directCyclesPerWeek = (directCyclesPerWeek + 1.0).coerceAtMost(14.0) },
                                    decrementEnabled = directCyclesPerWeek > 1.0,
                                    incrementEnabled = directCyclesPerWeek < 14.0,
                                    decrementContentDescription = "Decrease cycles per week",
                                    incrementContentDescription = "Increase cycles per week"
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Row 2: Weekly Usage Schedule
            if (profileKind != ProfileKind.DIRECT_CYCLE) {
                CollapsibleSectionRow(
                    title = stringResource(R.string.field_usage_pattern),
                    summary = scheduleSummaryLabel,
                    expanded = expandSchedule,
                    onToggle = { expandSchedule = !expandSchedule },
                    testTag = "collapsible_usage_schedule"
                )

                AnimatedVisibility(visible = expandSchedule) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChunkySegmentedControl(
                            options = listOf(
                                stringResource(R.string.usage_pattern_daily),
                                stringResource(R.string.usage_pattern_weekday_weekend),
                                stringResource(R.string.usage_pattern_custom_7_day)
                            ),
                            selectedIndex = when (usageMode) {
                                UsageModeTab.DAILY -> 0
                                UsageModeTab.WEEKDAY_WEEKEND -> 1
                                UsageModeTab.CUSTOM_7_DAY -> 2
                            },
                            onSelect = { idx ->
                                usageMode = when (idx) {
                                    0 -> UsageModeTab.DAILY
                                    1 -> UsageModeTab.WEEKDAY_WEEKEND
                                    else -> UsageModeTab.CUSTOM_7_DAY
                                }
                            },
                            optionTestTags = listOf("usage_tab_daily", "usage_tab_weekday_weekend", "usage_tab_custom_7_day")
                        )

                        when (usageMode) {
                            UsageModeTab.DAILY -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.field_days_per_week),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StepperControl(
                                        valueText = "${daysPerWeek}d",
                                        onDecrement = { daysPerWeek = (daysPerWeek - 1).coerceAtLeast(1) },
                                        onIncrement = { daysPerWeek = (daysPerWeek + 1).coerceAtMost(7) },
                                        decrementEnabled = daysPerWeek > 1,
                                        incrementEnabled = daysPerWeek < 7,
                                        decrementContentDescription = "Decrease days per week",
                                        incrementContentDescription = "Increase days per week",
                                        decrementTestTag = "sheet_days_decrement",
                                        incrementTestTag = "sheet_days_increment"
                                    )
                                }
                            }

                            UsageModeTab.WEEKDAY_WEEKEND -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.field_weekday_hours),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StepperControl(
                                        valueText = Formatters.hours(weekdayHours),
                                        onDecrement = { weekdayHours = (weekdayHours - 0.5).coerceAtLeast(0.0) },
                                        onIncrement = { weekdayHours = (weekdayHours + 0.5).coerceAtMost(24.0) },
                                        onValueClick = { dialogTarget = SheetHoursTarget.WEEKDAY },
                                        decrementEnabled = weekdayHours > 0.0,
                                        incrementEnabled = weekdayHours < 24.0,
                                        decrementContentDescription = "Decrease weekday hours",
                                        incrementContentDescription = "Increase weekday hours"
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.field_weekend_hours),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StepperControl(
                                        valueText = Formatters.hours(weekendHours),
                                        onDecrement = { weekendHours = (weekendHours - 0.5).coerceAtLeast(0.0) },
                                        onIncrement = { weekendHours = (weekendHours + 0.5).coerceAtMost(24.0) },
                                        onValueClick = { dialogTarget = SheetHoursTarget.WEEKEND },
                                        decrementEnabled = weekendHours > 0.0,
                                        incrementEnabled = weekendHours < 24.0,
                                        decrementContentDescription = "Decrease weekend hours",
                                        incrementContentDescription = "Increase weekend hours"
                                    )
                                }
                            }

                            UsageModeTab.CUSTOM_7_DAY -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    custom7Hours.forEachIndexed { dayIndex, hrs ->
                                        val isActive = hrs > 0.0
                                        val dayTarget = SheetHoursTarget.entries[SheetHoursTarget.DAY_0.ordinal + dayIndex]
                                        val pillShape = RoundedCornerShape(12.dp)
                                        Surface(
                                            shape = pillShape,
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                extendedColors.segmentedTrack
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 56.dp)
                                                .clip(pillShape)
                                                .bouncingClickable { dialogTarget = dayTarget }
                                                .testTag("custom_day_$dayIndex")
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp)
                                            ) {
                                                Text(
                                                    text = dayShortLabels[dayIndex],
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isActive) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Text(
                                                    text = if (hrs == 0.0) "0" else Formatters.hours(hrs).removeSuffix("h"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isActive) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.usage_pattern_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Collapsible Row 3: Icon & Bill Assignment
            CollapsibleSectionRow(
                title = "${stringResource(R.string.field_icon)} & ${stringResource(R.string.field_bill_assignment)}",
                summary = assignmentSummaryLabel,
                expanded = expandAssignment,
                onToggle = { expandAssignment = !expandAssignment },
                testTag = "collapsible_assignment"
            )

            AnimatedVisibility(visible = expandAssignment) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ApplianceIcon.entries.forEach { iconSpec ->
                            val selected = selectedIconKey == iconSpec.key
                            val iconShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = iconShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extendedColors.segmentedTrack
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(iconShape)
                                    .bouncingClickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedIconKey = iconSpec.key
                                    }
                                    .testTag("icon_pick_${iconSpec.key}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = iconSpec.drawableRes),
                                        contentDescription = iconSpec.label,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val assignmentOptions: List<Pair<String?, String>> =
                            listOf(null to stringResource(R.string.badge_shared)) +
                                members.map { it.id to it.name }

                        assignmentOptions.forEach { (memberId, label) ->
                            val selected = assignedMemberId == memberId
                            val chipShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = chipShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extendedColors.segmentedTrack
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(chipShape)
                                    .bouncingClickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        assignedMemberId = memberId
                                    }
                                    .testTag("sheet_assign_${memberId ?: "shared"}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Save Button (56.dp height, 18.dp radius, LongPress confirmation haptic)
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val parsedWatts = wattsText.toDoubleOrNull()
                    nameError = trimmedName.isEmpty()
                    wattsError = parsedWatts == null || parsedWatts <= 0.0 || parsedWatts > 50000.0
                    if (!nameError && !wattsError && parsedWatts != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val resolvedProfile: PowerProfile = when (profileKind) {
                            ProfileKind.STEADY -> PowerProfile.Steady(loadFactor = steadyLoadFactor)
                            ProfileKind.THERMOSTAT -> PowerProfile.ThermostatCycling(onRatio = thermostatOnRatio)
                            ProfileKind.INVERTER_AC -> PowerProfile.InverterAircon(maintenanceFactor = acMaintenanceFactor)
                            ProfileKind.TWO_STAGE -> PowerProfile.TwoStageThermal(
                                usesPerDay = riceUsesPerDay,
                                warmHoursPerDay = riceWarmHours
                            )
                            ProfileKind.DIRECT_CYCLE -> PowerProfile.DirectEnergyPerCycle(
                                kwhPerCycle = directKwhPerCycle,
                                cyclesPerWeek = directCyclesPerWeek
                            )
                        }

                        val resolvedPattern: UsagePattern = when (usageMode) {
                            UsageModeTab.DAILY -> UsagePattern.DailyAverage(hoursPerDay = hoursPerDay, daysPerWeek = daysPerWeek)
                            UsageModeTab.WEEKDAY_WEEKEND -> UsagePattern.WeekdayWeekend(
                                weekdayHours = weekdayHours,
                                weekendHours = weekendHours
                            )
                            UsageModeTab.CUSTOM_7_DAY -> UsagePattern.Custom7Day(dailyHours = custom7Hours)
                        }

                        val isInverterFlag = resolvedProfile is PowerProfile.InverterAircon ||
                            (resolvedProfile is PowerProfile.DirectEnergyPerCycle && selectedIconKey == ApplianceIcon.SNOWFLAKE.key)
                        val legacyDuty = when (resolvedProfile) {
                            is PowerProfile.Steady -> resolvedProfile.loadFactor
                            is PowerProfile.ThermostatCycling -> resolvedProfile.onRatio
                            is PowerProfile.InverterAircon -> resolvedProfile.maintenanceFactor
                            else -> 1.0
                        }

                        val item = ApplianceItem(
                            id = editingItem?.id ?: "appliance_${UUID.randomUUID().toString().take(8)}",
                            name = trimmedName,
                            watts = parsedWatts,
                            quantity = quantity,
                            hoursPerDay = resolvedPattern.effectiveDailyAverage(),
                            daysPerWeek = if (resolvedPattern is UsagePattern.DailyAverage) resolvedPattern.daysPerWeek else 7,
                            isInverter = isInverterFlag,
                            dutyCycle = legacyDuty,
                            iconKey = selectedIconKey,
                            assignedMemberId = assignedMemberId,
                            isEnabled = editingItem?.isEnabled ?: true,
                            powerProfile = resolvedProfile,
                            usagePattern = resolvedPattern,
                            prefersMinutesInput = useMinutesMode
                        )
                        onSave(item)
                    }
                },
                shape = MaterialTheme.shapes.medium, // 18.dp
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_appliance_button")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (editingItem != null) {
                OutlinedButton(
                    onClick = { onDelete(editingItem.id) },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("delete_appliance_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_delete),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    dialogTarget?.let { target ->
        val (title, initial) = when (target) {
            SheetHoursTarget.DAILY -> stringResource(R.string.field_hours_per_day) to hoursPerDay
            SheetHoursTarget.WEEKDAY -> stringResource(R.string.field_weekday_hours) to weekdayHours
            SheetHoursTarget.WEEKEND -> stringResource(R.string.field_weekend_hours) to weekendHours
            else -> {
                val idx = target.ordinal - SheetHoursTarget.DAY_0.ordinal
                "${dayFullLabels[idx]} Hours" to custom7Hours[idx]
            }
        }
        ManualHoursDialog(
            title = title,
            initialHours = initial,
            onDismiss = { dialogTarget = null },
            onConfirm = { value ->
                when (target) {
                    SheetHoursTarget.DAILY -> hoursPerDay = value
                    SheetHoursTarget.WEEKDAY -> weekdayHours = value
                    SheetHoursTarget.WEEKEND -> weekendHours = value
                    else -> {
                        val idx = target.ordinal - SheetHoursTarget.DAY_0.ordinal
                        custom7Hours = custom7Hours.toMutableList().also { it[idx] = value }
                    }
                }
                dialogTarget = null
            }
        )
    }
}

@Composable
private fun CollapsibleSectionRow(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = extendedColors.segmentedTrack,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(shape)
            .bouncingClickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
