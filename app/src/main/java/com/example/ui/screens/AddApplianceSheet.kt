package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceIcon
import com.example.data.ApplianceItem
import com.example.data.AppliancePresets
import com.example.data.HouseholdMember
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.ui.Formatters
import com.example.ui.components.ManualHoursDialog
import com.example.ui.components.StepperControl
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
    onDismiss: () -> Unit,
    onSave: (ApplianceItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalKuryenTipidColors.current
    val seedItem = editingItem ?: prefillItem

    var name by remember(seedItem) { mutableStateOf(seedItem?.name ?: "") }
    var wattsText by remember(seedItem) {
        mutableStateOf(
            seedItem?.watts?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var quantity by remember(seedItem) { mutableIntStateOf(seedItem?.quantity ?: 1) }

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
            (initialPattern as? UsagePattern.DailyAverage)?.hoursPerDay ?: initialPattern.effectiveDailyAverage()
        )
    }
    var daysPerWeek by remember(seedItem) {
        mutableIntStateOf((initialPattern as? UsagePattern.DailyAverage)?.daysPerWeek ?: 7)
    }
    var weekdayHours by remember(seedItem) {
        mutableDoubleStateOf((initialPattern as? UsagePattern.WeekdayWeekend)?.weekdayHours ?: hoursPerDay)
    }
    var weekendHours by remember(seedItem) {
        mutableDoubleStateOf((initialPattern as? UsagePattern.WeekdayWeekend)?.weekendHours ?: hoursPerDay)
    }
    var custom7Days by remember(seedItem) {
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
    var inverterMaintenance by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.InverterAircon)?.maintenanceFactor ?: 0.35)
    }
    var riceUsesPerDay by remember(seedItem) {
        mutableIntStateOf((initialProfile as? PowerProfile.TwoStageThermal)?.usesPerDay ?: 2)
    }
    var riceWarmHours by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.TwoStageThermal)?.warmHoursPerDay ?: 2.0)
    }
    var directKwhPerCycleText by remember(seedItem) {
        mutableStateOf(
            String.format(
                Locale.US,
                "%.2f",
                (initialProfile as? PowerProfile.DirectEnergyPerCycle)?.kwhPerCycle ?: 0.85
            )
        )
    }
    var directCyclesPerWeek by remember(seedItem) {
        mutableDoubleStateOf((initialProfile as? PowerProfile.DirectEnergyPerCycle)?.cyclesPerWeek ?: 7.0)
    }

    var selectedIcon by remember(seedItem) {
        mutableStateOf(ApplianceIcon.fromKey(seedItem?.iconKey ?: ApplianceIcon.PLUG.key))
    }
    var assignedMemberId by remember(seedItem) { mutableStateOf(seedItem?.assignedMemberId) }

    var nameError by remember { mutableStateOf(false) }
    var wattsError by remember { mutableStateOf(false) }
    var activeHoursDialog by remember { mutableStateOf<SheetHoursTarget?>(null) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (editingItem == null) R.string.sheet_add_appliance else R.string.sheet_edit_appliance
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_appliance_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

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
                            Surface(
                                onClick = {
                                    name = preset.name
                                    wattsText = preset.defaultWatts.toInt().toString()
                                    hoursPerDay = preset.defaultHoursPerDay
                                    weekdayHours = preset.defaultHoursPerDay
                                    weekendHours = preset.defaultHoursPerDay
                                    custom7Days = List(7) { preset.defaultHoursPerDay }
                                    selectedIcon = preset.icon
                                    nameError = false
                                    wattsError = false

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
                                            inverterMaintenance = p.maintenanceFactor
                                        }
                                        is PowerProfile.TwoStageThermal -> {
                                            profileKind = ProfileKind.TWO_STAGE
                                            riceUsesPerDay = p.usesPerDay
                                            riceWarmHours = p.warmHoursPerDay
                                        }
                                        is PowerProfile.DirectEnergyPerCycle -> {
                                            profileKind = ProfileKind.DIRECT_CYCLE
                                            directKwhPerCycleText = String.format(Locale.US, "%.2f", p.kwhPerCycle)
                                            directCyclesPerWeek = p.cyclesPerWeek
                                        }
                                    }
                                },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extendedColors.border),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("preset_${preset.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = preset.icon.drawableRes),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${Formatters.watts(preset.defaultWatts)} • ${Formatters.hours(preset.defaultHoursPerDay)}/day",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = extendedColors.border)
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = false
                },
                label = { Text(stringResource(R.string.field_appliance_name)) },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.error_name_required)) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appliance_name_input")
            )

            OutlinedTextField(
                value = wattsText,
                onValueChange = { raw ->
                    wattsText = raw.filter { it.isDigit() || it == '.' }
                    wattsError = false
                },
                label = { Text(stringResource(R.string.field_wattage)) },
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appliance_wattage_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.field_quantity),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StepperControl(
                    valueText = "×$quantity",
                    onDecrement = { if (quantity > 1) quantity -= 1 },
                    onIncrement = { if (quantity < 50) quantity += 1 },
                    decrementEnabled = quantity > 1,
                    incrementEnabled = quantity < 50,
                    decrementContentDescription = "Decrease quantity",
                    incrementContentDescription = "Increase quantity",
                    decrementTestTag = "sheet_qty_dec",
                    incrementTestTag = "sheet_qty_inc"
                )
            }

            // Usage Pattern Section (hidden only when DirectEnergyPerCycle is selected)
            if (profileKind != ProfileKind.DIRECT_CYCLE) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.field_usage_pattern),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SheetSelectChip(
                            label = stringResource(R.string.usage_pattern_daily),
                            selected = usageMode == UsageModeTab.DAILY,
                            onClick = { usageMode = UsageModeTab.DAILY },
                            modifier = Modifier.weight(1f).testTag("usage_tab_daily")
                        )
                        SheetSelectChip(
                            label = stringResource(R.string.usage_pattern_weekday_weekend),
                            selected = usageMode == UsageModeTab.WEEKDAY_WEEKEND,
                            onClick = { usageMode = UsageModeTab.WEEKDAY_WEEKEND },
                            modifier = Modifier.weight(1.2f).testTag("usage_tab_wkday_wkend")
                        )
                        SheetSelectChip(
                            label = stringResource(R.string.usage_pattern_custom_7_day),
                            selected = usageMode == UsageModeTab.CUSTOM_7_DAY,
                            onClick = { usageMode = UsageModeTab.CUSTOM_7_DAY },
                            modifier = Modifier.weight(0.9f).testTag("usage_tab_7day")
                        )
                    }

                    when (usageMode) {
                        UsageModeTab.DAILY -> {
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
                                StepperControl(
                                    valueText = Formatters.hours(hoursPerDay),
                                    onDecrement = {
                                        hoursPerDay = (((hoursPerDay - 0.5).coerceAtLeast(0.0)) * 2.0).roundToInt() / 2.0
                                    },
                                    onIncrement = {
                                        hoursPerDay = (((hoursPerDay + 0.5).coerceAtMost(24.0)) * 2.0).roundToInt() / 2.0
                                    },
                                    onValueClick = { activeHoursDialog = SheetHoursTarget.DAILY },
                                    decrementEnabled = hoursPerDay > 0.0,
                                    incrementEnabled = hoursPerDay < 24.0,
                                    decrementContentDescription = stringResource(R.string.cd_decrease_hours),
                                    incrementContentDescription = stringResource(R.string.cd_increase_hours),
                                    valueTestTag = "sheet_hours_manual_tap",
                                    decrementTestTag = "sheet_hours_dec",
                                    incrementTestTag = "sheet_hours_inc"
                                )
                            }

                            Text(
                                text = stringResource(R.string.usage_pattern_tip),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..7).forEach { day ->
                                    SheetSelectChip(
                                        label = "${day}d",
                                        selected = daysPerWeek == day,
                                        onClick = { daysPerWeek = day },
                                        modifier = Modifier.weight(1f).testTag("days_per_week_$day")
                                    )
                                }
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
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = Formatters.hours(weekdayHours),
                                    onDecrement = {
                                        weekdayHours = (((weekdayHours - 0.5).coerceAtLeast(0.0)) * 2.0).roundToInt() / 2.0
                                    },
                                    onIncrement = {
                                        weekdayHours = (((weekdayHours + 0.5).coerceAtMost(24.0)) * 2.0).roundToInt() / 2.0
                                    },
                                    onValueClick = { activeHoursDialog = SheetHoursTarget.WEEKDAY },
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
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = Formatters.hours(weekendHours),
                                    onDecrement = {
                                        weekendHours = (((weekendHours - 0.5).coerceAtLeast(0.0)) * 2.0).roundToInt() / 2.0
                                    },
                                    onIncrement = {
                                        weekendHours = (((weekendHours + 0.5).coerceAtMost(24.0)) * 2.0).roundToInt() / 2.0
                                    },
                                    onValueClick = { activeHoursDialog = SheetHoursTarget.WEEKEND },
                                    decrementEnabled = weekendHours > 0.0,
                                    incrementEnabled = weekendHours < 24.0,
                                    decrementContentDescription = "Decrease weekend hours",
                                    incrementContentDescription = "Increase weekend hours"
                                )
                            }

                            val wkTotal = weekdayHours * 5.0 + weekendHours * 2.0
                            Text(
                                text = "Weekly total: ${Formatters.hours(wkTotal)} (avg ${Formatters.hours(wkTotal / 7.0)}/day)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        UsageModeTab.CUSTOM_7_DAY -> {
                            Text(
                                text = "Tap any day to type exact hours used:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val targets = listOf(
                                    SheetHoursTarget.DAY_0, SheetHoursTarget.DAY_1, SheetHoursTarget.DAY_2,
                                    SheetHoursTarget.DAY_3, SheetHoursTarget.DAY_4, SheetHoursTarget.DAY_5,
                                    SheetHoursTarget.DAY_6
                                )
                                (0..6).forEach { idx ->
                                    val dayHrs = custom7Days.getOrElse(idx) { 0.0 }
                                    Surface(
                                        onClick = { activeHoursDialog = targets[idx] },
                                        shape = MaterialTheme.shapes.small,
                                        color = if (dayHrs > 0.0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        border = BorderStroke(1.dp, extendedColors.border),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 56.dp)
                                            .testTag("custom_day_pill_$idx")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = dayShortLabels[idx],
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (dayHrs > 0.0) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Text(
                                                text = Formatters.hours(dayHrs),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (dayHrs > 0.0) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            val wkTotal = custom7Days.sum()
                            Text(
                                text = "Weekly total: ${Formatters.hours(wkTotal)} • Monthly eq: ${Formatters.hours(wkTotal * (30.0 / 7.0))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Physics-Grounded PowerProfile Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.field_power_profile),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SheetSelectChip(
                        label = stringResource(R.string.profile_steady),
                        selected = profileKind == ProfileKind.STEADY,
                        onClick = { profileKind = ProfileKind.STEADY }
                    )
                    SheetSelectChip(
                        label = stringResource(R.string.profile_inverter_ac),
                        selected = profileKind == ProfileKind.INVERTER_AC,
                        onClick = { profileKind = ProfileKind.INVERTER_AC }
                    )
                    SheetSelectChip(
                        label = stringResource(R.string.profile_thermostat),
                        selected = profileKind == ProfileKind.THERMOSTAT,
                        onClick = { profileKind = ProfileKind.THERMOSTAT }
                    )
                    SheetSelectChip(
                        label = stringResource(R.string.profile_rice_cooker),
                        selected = profileKind == ProfileKind.TWO_STAGE,
                        onClick = { profileKind = ProfileKind.TWO_STAGE }
                    )
                    SheetSelectChip(
                        label = stringResource(R.string.profile_direct_cycle),
                        selected = profileKind == ProfileKind.DIRECT_CYCLE,
                        onClick = { profileKind = ProfileKind.DIRECT_CYCLE }
                    )
                }

                // Tailored Physics Controls
                when (profileKind) {
                    ProfileKind.STEADY -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.60 to "Eco 60%", 0.85 to "Normal 85%", 1.0 to "Max 100%").forEach { (f, lbl) ->
                                SheetSelectChip(
                                    label = lbl,
                                    selected = abs(steadyLoadFactor - f) < 0.03,
                                    onClick = { steadyLoadFactor = f },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    ProfileKind.THERMOSTAT -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.55 to "Ref 55%", 0.65 to "Iron 65%", 0.72 to "AC 72%").forEach { (r, lbl) ->
                                SheetSelectChip(
                                    label = lbl,
                                    selected = abs(thermostatOnRatio - r) < 0.03,
                                    onClick = { thermostatOnRatio = r },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    ProfileKind.INVERTER_AC -> {
                        Text(
                            text = "Pull-down (45m @ 95%) + throttled maintenance mode:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                0.30 to "Night (30%)",
                                0.45 to "Mixed (45%)",
                                0.60 to "Day (60%)"
                            ).forEach { (m, lbl) ->
                                SheetSelectChip(
                                    label = lbl,
                                    selected = abs(inverterMaintenance - m) < 0.06,
                                    onClick = { inverterMaintenance = m },
                                    modifier = Modifier.weight(1f)
                                )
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
                                text = "Cooking cycles/day",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StepperControl(
                                valueText = "${riceUsesPerDay}×",
                                onDecrement = { if (riceUsesPerDay > 1) riceUsesPerDay -= 1 },
                                onIncrement = { if (riceUsesPerDay < 6) riceUsesPerDay += 1 },
                                decrementEnabled = riceUsesPerDay > 1,
                                incrementEnabled = riceUsesPerDay < 6,
                                decrementContentDescription = "Decrease cooking cycles",
                                incrementContentDescription = "Increase cooking cycles"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Keep-warm hrs/day",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StepperControl(
                                valueText = Formatters.hours(riceWarmHours),
                                onDecrement = { riceWarmHours = (riceWarmHours - 0.5).coerceAtLeast(0.0) },
                                onIncrement = { riceWarmHours = (riceWarmHours + 0.5).coerceAtMost(12.0) },
                                decrementEnabled = riceWarmHours > 0.0,
                                incrementEnabled = riceWarmHours < 12.0,
                                decrementContentDescription = "Decrease keep-warm hours",
                                incrementContentDescription = "Increase keep-warm hours"
                            )
                        }
                    }

                    ProfileKind.DIRECT_CYCLE -> {
                        OutlinedTextField(
                            value = directKwhPerCycleText,
                            onValueChange = { raw -> directKwhPerCycleText = raw.filter { it.isDigit() || it == '.' } },
                            label = { Text("Energy per cycle / day (kWh)") },
                            suffix = { Text("kWh") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Cycles / days per week",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StepperControl(
                                valueText = "${directCyclesPerWeek.toInt()}/wk",
                                onDecrement = { if (directCyclesPerWeek > 1.0) directCyclesPerWeek -= 1.0 },
                                onIncrement = { if (directCyclesPerWeek < 14.0) directCyclesPerWeek += 1.0 },
                                decrementEnabled = directCyclesPerWeek > 1.0,
                                incrementEnabled = directCyclesPerWeek < 14.0,
                                decrementContentDescription = "Decrease cycles per week",
                                incrementContentDescription = "Increase cycles per week"
                            )
                        }
                    }
                }
            }

            // Icon Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_icon),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ApplianceIcon.entries.forEach { icon ->
                        val selected = selectedIcon == icon
                        Surface(
                            onClick = { selectedIcon = icon },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else extendedColors.border
                            ),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = icon.drawableRes),
                                    contentDescription = icon.label,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = icon.label,
                                    style = MaterialTheme.typography.bodySmall,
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

            // Bill Assignment
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_bill_assignment),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SheetSelectChip(
                        label = stringResource(R.string.badge_shared),
                        selected = assignedMemberId == null,
                        onClick = { assignedMemberId = null }
                    )
                    members.forEach { member ->
                        SheetSelectChip(
                            label = member.name,
                            selected = assignedMemberId == member.id,
                            onClick = { assignedMemberId = member.id }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val parsedWatts = wattsText.toDoubleOrNull()
                    nameError = trimmedName.isEmpty()
                    wattsError = parsedWatts == null || parsedWatts <= 0.0

                    if (!nameError && !wattsError && parsedWatts != null) {
                        val finalPattern = when (usageMode) {
                            UsageModeTab.DAILY -> UsagePattern.DailyAverage(hoursPerDay, daysPerWeek)
                            UsageModeTab.WEEKDAY_WEEKEND -> UsagePattern.WeekdayWeekend(weekdayHours, weekendHours)
                            UsageModeTab.CUSTOM_7_DAY -> UsagePattern.Custom7Day(custom7Days)
                        }
                        val finalProfile = when (profileKind) {
                            ProfileKind.STEADY -> PowerProfile.Steady(loadFactor = steadyLoadFactor)
                            ProfileKind.THERMOSTAT -> PowerProfile.ThermostatCycling(onRatio = thermostatOnRatio)
                            ProfileKind.INVERTER_AC -> PowerProfile.InverterAircon(maintenanceFactor = inverterMaintenance)
                            ProfileKind.TWO_STAGE -> PowerProfile.TwoStageThermal(
                                usesPerDay = riceUsesPerDay,
                                warmHoursPerDay = riceWarmHours
                            )
                            ProfileKind.DIRECT_CYCLE -> PowerProfile.DirectEnergyPerCycle(
                                kwhPerCycle = (directKwhPerCycleText.toDoubleOrNull() ?: 0.85).coerceAtLeast(0.05),
                                cyclesPerWeek = directCyclesPerWeek
                            )
                        }

                        onSave(
                            ApplianceItem(
                                id = editingItem?.id ?: "app_${UUID.randomUUID().toString().take(8)}",
                                name = trimmedName,
                                watts = parsedWatts,
                                quantity = quantity,
                                hoursPerDay = finalPattern.effectiveDailyAverage(),
                                daysPerWeek = if (finalPattern is UsagePattern.DailyAverage) finalPattern.daysPerWeek else 7,
                                isInverter = profileKind == ProfileKind.INVERTER_AC ||
                                    (profileKind == ProfileKind.DIRECT_CYCLE && selectedIcon == ApplianceIcon.SNOWFLAKE),
                                dutyCycle = 1.0,
                                iconKey = selectedIcon.key,
                                assignedMemberId = assignedMemberId,
                                isEnabled = editingItem?.isEnabled ?: true,
                                powerProfile = finalProfile,
                                usagePattern = finalPattern
                            )
                        )
                    }
                },
                shape = MaterialTheme.shapes.medium,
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
                        modifier = Modifier.size(18.dp)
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

    activeHoursDialog?.let { target ->
        val (title, initVal) = when (target) {
            SheetHoursTarget.DAILY -> stringResource(R.string.field_hours_per_day) to hoursPerDay
            SheetHoursTarget.WEEKDAY -> stringResource(R.string.field_weekday_hours) to weekdayHours
            SheetHoursTarget.WEEKEND -> stringResource(R.string.field_weekend_hours) to weekendHours
            SheetHoursTarget.DAY_0 -> dayFullLabels[0] to custom7Days[0]
            SheetHoursTarget.DAY_1 -> dayFullLabels[1] to custom7Days[1]
            SheetHoursTarget.DAY_2 -> dayFullLabels[2] to custom7Days[2]
            SheetHoursTarget.DAY_3 -> dayFullLabels[3] to custom7Days[3]
            SheetHoursTarget.DAY_4 -> dayFullLabels[4] to custom7Days[4]
            SheetHoursTarget.DAY_5 -> dayFullLabels[5] to custom7Days[5]
            SheetHoursTarget.DAY_6 -> dayFullLabels[6] to custom7Days[6]
        }
        ManualHoursDialog(
            title = title,
            initialHours = initVal,
            onDismiss = { activeHoursDialog = null },
            onConfirm = { value ->
                when (target) {
                    SheetHoursTarget.DAILY -> hoursPerDay = value
                    SheetHoursTarget.WEEKDAY -> weekdayHours = value
                    SheetHoursTarget.WEEKEND -> weekendHours = value
                    else -> {
                        val dayIndex = target.ordinal - SheetHoursTarget.DAY_0.ordinal
                        custom7Days = custom7Days.toMutableList().apply { this[dayIndex] = value }
                    }
                }
                activeHoursDialog = null
            }
        )
    }
}

@Composable
private fun SheetSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalKuryenTipidColors.current
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else extendedColors.border
        ),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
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
