package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MeterCheckMode
import com.example.data.MeterHistoryEntry
import com.example.data.VarianceStatus
import com.example.ui.Formatters
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.ChunkySegmentedControl
import com.example.ui.components.StepperControl
import com.example.ui.components.bouncingClickable
import com.example.ui.theme.LocalKuryenTipidColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MeterCheckScreen(
    uiState: KuryenTipidUiState,
    onModeChange: (MeterCheckMode) -> Unit,
    onPreviousChange: (String) -> Unit,
    onCurrentChange: (String) -> Unit,
    onConfirmRollover: (Boolean, Int?) -> Unit,
    onSwitchToMonthlyPrefilled: () -> Unit,
    onLastMonthChange: (String) -> Unit,
    onThisMonthChange: (String) -> Unit,
    onAdjustBillingDays: (Int) -> Unit,
    onSaveToHistory: () -> Unit,
    onDeleteHistoryEntry: (String) -> Unit,
    onCalibrateStandby: (Double) -> Unit,
    onBackToHome: () -> Unit,
    bottomOverlayPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToHome)

    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val mode = uiState.meterReading.mode

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp + bottomOverlayPadding
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "meter_form") {
                ChunkyElevatedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.meter_section_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = stringResource(R.string.meter_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Sliding iOS-style Segmented Control (uniform height)
                        ChunkySegmentedControl(
                            options = listOf(
                                stringResource(R.string.meter_tab_cumulative),
                                stringResource(R.string.meter_tab_monthly)
                            ),
                            selectedIndex = if (mode == MeterCheckMode.CUMULATIVE_DIAL) 0 else 1,
                            onSelect = { idx ->
                                onModeChange(if (idx == 0) MeterCheckMode.CUMULATIVE_DIAL else MeterCheckMode.MONTHLY_COMPARISON)
                            },
                            optionTestTags = listOf("meter_tab_cumulative", "meter_tab_monthly")
                        )

                        if (mode == MeterCheckMode.CUMULATIVE_DIAL) {
                            OutlinedTextField(
                                value = uiState.meterReading.previousKwhText,
                                onValueChange = onPreviousChange,
                                label = { Text(stringResource(R.string.field_previous_reading)) },
                                suffix = { Text("kWh") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("meter_previous_input")
                            )

                            OutlinedTextField(
                                value = uiState.meterReading.currentKwhText,
                                onValueChange = onCurrentChange,
                                label = { Text(stringResource(R.string.field_current_reading)) },
                                suffix = { Text("kWh") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("meter_current_input")
                            )

                            if (uiState.meterRolloverPrompt) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = extendedColors.accentHighContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("meter_rollover_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.meter_rollover_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = extendedColors.accentHigh
                                        )
                                        Text(
                                            text = stringResource(R.string.meter_rollover_body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(4, 5, 6).forEach { digits ->
                                                val selected = uiState.meterReading.rolloverDialDigits == digits
                                                val chipShape = RoundedCornerShape(10.dp)
                                                Surface(
                                                    shape = chipShape,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.surface
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .defaultMinSize(minHeight = 44.dp)
                                                        .clip(chipShape)
                                                        .bouncingClickable { onConfirmRollover(true, digits) }
                                                        .testTag("rollover_digits_$digits")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "$digits-digit",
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

                                        Button(
                                            onClick = { onConfirmRollover(true, uiState.meterReading.rolloverDialDigits) },
                                            shape = MaterialTheme.shapes.medium,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("confirm_rollover_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.meter_confirm_rollover),
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = onSwitchToMonthlyPrefilled,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("switch_to_monthly_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.meter_switch_to_monthly),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // Phase 1 fix: Short "Billing Cycle" label with "Days" caption so - and + keep symmetrical chunky squares
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.field_billing_days),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.field_billing_days_caption),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StepperControl(
                                    valueText = "${uiState.meterReading.billingDays}d",
                                    onDecrement = { onAdjustBillingDays(-1) },
                                    onIncrement = { onAdjustBillingDays(1) },
                                    decrementEnabled = uiState.meterReading.billingDays > 1,
                                    incrementEnabled = uiState.meterReading.billingDays < 60,
                                    decrementContentDescription = "Decrease billing days",
                                    incrementContentDescription = "Increase billing days",
                                    decrementTestTag = "meter_days_decrement",
                                    incrementTestTag = "meter_days_increment"
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = uiState.meterReading.lastMonthKwhText,
                                onValueChange = onLastMonthChange,
                                label = { Text(stringResource(R.string.field_last_month_kwh)) },
                                suffix = { Text("kWh") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("monthly_last_input")
                            )

                            OutlinedTextField(
                                value = uiState.meterReading.thisMonthKwhText,
                                onValueChange = onThisMonthChange,
                                label = { Text(stringResource(R.string.field_this_month_kwh)) },
                                suffix = { Text("kWh") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("monthly_this_input")
                            )
                        }
                    }
                }
            }

            // Results for Mode 1: Cumulative Dial
            if (mode == MeterCheckMode.CUMULATIVE_DIAL && uiState.meterComparison != null) {
                val meter = uiState.meterComparison
                item(key = "meter_results") {
                    ChunkyElevatedCard(
                        modifier = Modifier.testTag("meter_comparison_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.meter_actual_bill),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (meter.usedRollover) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = extendedColors.segmentedTrack
                                    ) {
                                        Text(
                                            text = "Rollover (${meter.rolloverDialMax?.toInt() ?: 10000} dial)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = Formatters.peso(meter.actualBill),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("meter_actual_bill_value")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.meter_actual_usage),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Formatters.kwh(meter.actualKwh),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = stringResource(R.string.meter_daily_average),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${Formatters.kwh(meter.dailyAverageKwh)} • ${Formatters.peso(meter.dailyAverageBill)}/d",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                            Text(
                                text = stringResource(R.string.meter_variance_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val maxKwh = max(max(meter.projectedPeriodKwh, meter.actualKwh), 1.0)
                            ComparisonBarRow(
                                label = stringResource(R.string.meter_projected_label),
                                valueText = "${Formatters.kwh(meter.projectedPeriodKwh)} (${Formatters.pesoCompact(meter.projectedPeriodBill)})",
                                fraction = (meter.projectedPeriodKwh / maxKwh).toFloat(),
                                fillColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ComparisonBarRow(
                                label = stringResource(R.string.meter_actual_label),
                                valueText = "${Formatters.kwh(meter.actualKwh)} (${Formatters.pesoCompact(meter.actualBill)})",
                                fraction = (meter.actualKwh / maxKwh).toFloat(),
                                fillColor = MaterialTheme.colorScheme.primary
                            )

                            val (badgeBg, badgeFg, varianceCopy) = when (meter.status) {
                                VarianceStatus.OVER -> Triple(
                                    extendedColors.accentHighContainer,
                                    extendedColors.accentHigh,
                                    stringResource(R.string.meter_variance_over)
                                )
                                VarianceStatus.UNDER -> Triple(
                                    extendedColors.accentLowContainer,
                                    extendedColors.accentLow,
                                    stringResource(R.string.meter_variance_under)
                                )
                                VarianceStatus.MATCHED -> Triple(
                                    extendedColors.segmentedTrack,
                                    MaterialTheme.colorScheme.onSurface,
                                    stringResource(R.string.meter_variance_matched)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = badgeBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${Formatters.signedKwh(meter.varianceKwh)} (${Formatters.signedPeso(meter.variancePesos)} • ${if (meter.variancePercent >= 0) "+" else ""}${meter.variancePercent.roundToInt()}%)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = badgeFg
                                    )
                                    Text(
                                        text = varianceCopy,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSaveToHistory()
                                },
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("meter_save_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.meter_save_history),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Results for Mode 2: Compare Monthly kWh
            if (mode == MeterCheckMode.MONTHLY_COMPARISON && uiState.monthlyComparison != null) {
                val monthly = uiState.monthlyComparison
                item(key = "monthly_comparison_card") {
                    val (badgeBg, badgeFg) = when (monthly.status) {
                        VarianceStatus.UNDER -> extendedColors.accentLowContainer to extendedColors.accentLow
                        VarianceStatus.OVER -> extendedColors.accentHighContainer to extendedColors.accentHigh
                        VarianceStatus.MATCHED -> extendedColors.segmentedTrack to MaterialTheme.colorScheme.onSurface
                    }
                    ChunkyElevatedCard(
                        modifier = Modifier.testTag("monthly_comparison_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Month-over-Month Change",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = Formatters.signedPercent(monthly.percentChange),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "${Formatters.signedKwh(monthly.deltaKwh)} (${Formatters.signedPeso(monthly.deltaPesos)})",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("monthly_delta_value")
                            )

                            val maxVal = max(max(monthly.lastMonthKwh, monthly.thisMonthKwh), 1.0)
                            ComparisonBarRow(
                                label = "Last Month",
                                valueText = "${Formatters.kwh(monthly.lastMonthKwh)} (${Formatters.pesoCompact(monthly.lastMonthBill)})",
                                fraction = (monthly.lastMonthKwh / maxVal).toFloat(),
                                fillColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ComparisonBarRow(
                                label = "This Month",
                                valueText = "${Formatters.kwh(monthly.thisMonthKwh)} (${Formatters.pesoCompact(monthly.thisMonthBill)})",
                                fraction = (monthly.thisMonthKwh / maxVal).toFloat(),
                                fillColor = MaterialTheme.colorScheme.primary
                            )

                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                            Text(
                                text = "Vs. Current Appliance List (${Formatters.kwh(monthly.projectedMonthlyKwh)}): ${Formatters.signedKwh(monthly.varianceVsListKwh)} (${Formatters.signedPeso(monthly.varianceVsListPesos)})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSaveToHistory()
                                },
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("meter_save_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.meter_save_history),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Standby Auto-Calibration Suggestion (when actual usage exceeds appliance estimate by >= 10 kWh)
            val unexplainedKwh = when {
                mode == MeterCheckMode.CUMULATIVE_DIAL && uiState.meterComparison != null ->
                    uiState.meterComparison.varianceKwh * (30.0 / uiState.meterComparison.billingDays.coerceAtLeast(1))
                mode == MeterCheckMode.MONTHLY_COMPARISON && uiState.monthlyComparison != null ->
                    uiState.monthlyComparison.varianceVsListKwh
                uiState.meterHistory.isNotEmpty() ->
                    uiState.meterHistory.takeLast(3).map { it.varianceKwh }.average()
                else -> 0.0
            }

            if (unexplainedKwh >= 10.0) {
                val recommendedStandby = ((if (uiState.standbyLoadEnabled) uiState.customStandbyKwh else 0.0) + unexplainedKwh)
                    .coerceIn(10.0, 90.0)
                item(key = "standby_auto_calibrate") {
                    ChunkyElevatedCard(
                        modifier = Modifier.testTag("standby_calibration_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.meter_calibrate_standby),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Your meter ran ~${Formatters.kwh(unexplainedKwh)} above your appliance list. Set standby phantom load to +${Formatters.kwh(recommendedStandby)}/mo to align future estimates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCalibrateStandby(recommendedStandby)
                                },
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("calibrate_standby_button")
                            ) {
                                Text(
                                    text = "Set Standby to +${Formatters.kwh(recommendedStandby)}/mo",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Meter Reading History Chart & Log (Phase 7)
            if (uiState.meterHistory.isNotEmpty()) {
                item(key = "meter_history_card") {
                    MeterHistoryCard(
                        entries = uiState.meterHistory,
                        onDeleteEntry = onDeleteHistoryEntry
                    )
                }
            }
        }
    }
}

@Composable
private fun MeterHistoryCard(
    entries: List<MeterHistoryEntry>,
    onDeleteEntry: (String) -> Unit
) {
    val extendedColors = LocalKuryenTipidColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = extendedColors.barTrack

    ChunkyElevatedCard(
        modifier = Modifier.testTag("meter_history_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.meter_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${entries.size} saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Minimalist Monochrome Monthly Bar Chart
            val chartItems = entries.takeLast(6)
            val maxKwh = (chartItems.maxOfOrNull { max(it.actualKwh, it.estimatedKwh) } ?: 1.0).coerceAtLeast(1.0)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val count = chartItems.size.coerceAtLeast(1)
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.34f).coerceIn(10f, 32f)
                    val gap = 6f
                    val radius = CornerRadius(8f, 8f)

                    chartItems.forEachIndexed { index, entry ->
                        val centerX = slotWidth * index + slotWidth / 2f
                        val estH = ((entry.estimatedKwh / maxKwh).toFloat().coerceIn(0.05f, 1f)) * (size.height - 8f)
                        val actH = ((entry.actualKwh / maxKwh).toFloat().coerceIn(0.05f, 1f)) * (size.height - 8f)

                        // Estimate bar (subtle grey)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(centerX - barWidth - gap / 2f, size.height - estH),
                            size = Size(barWidth, estH),
                            cornerRadius = radius
                        )
                        // Actual meter bar (primary ink)
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(centerX + gap / 2f, size.height - actH),
                            size = Size(barWidth, actH),
                            cornerRadius = radius
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    chartItems.forEach { entry ->
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(primaryColor)
                        )
                        Text(
                            text = "Actual Meter",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(trackColor)
                        )
                        Text(
                            text = "Appliance Est.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

            entries.reversed().take(5).forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${entry.label} • ${Formatters.kwh(entry.actualKwh)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${Formatters.peso(entry.actualBill)} • Variance ${Formatters.signedKwh(entry.varianceKwh)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteEntry(entry.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Delete history entry",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    fillColor: androidx.compose.ui.graphics.Color
) {
    val extendedColors = LocalKuryenTipidColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(extendedColors.barTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(fillColor)
            )
        }
    }
}
