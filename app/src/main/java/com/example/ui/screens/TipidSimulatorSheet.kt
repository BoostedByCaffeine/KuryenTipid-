package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceItem
import com.example.data.BillCalculator
import com.example.data.DiscountType
import com.example.data.UsagePattern
import com.example.ui.Formatters
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.OdometerText
import com.example.ui.theme.LocalKuryenTipidColors
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipidSimulatorSheet(
    appliances: List<ApplianceItem>,
    ratePerKwh: Double,
    utilityPresetId: String,
    standbyLoadEnabled: Boolean,
    customStandbyKwh: Double,
    discountType: DiscountType,
    currentMonthlyBill: Double,
    onDismiss: () -> Unit,
    onApplySimulation: (Map<String, Double>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current

    // Top 3 enabled energy-consuming appliances
    val topAppliances = remember(appliances) {
        appliances
            .filter { it.isEnabled && BillCalculator.monthlyKwh(it) > 0.0 }
            .sortedByDescending { BillCalculator.monthlyKwh(it) }
            .take(3)
    }

    val simulatedHours = remember(topAppliances) {
        mutableStateMapOf<String, Double>().apply {
            topAppliances.forEach { item ->
                put(item.id, item.resolvedUsagePattern().effectiveDailyAverage())
            }
        }
    }

    val simulatedAppliances = appliances.map { item ->
        val overrideHours = simulatedHours[item.id]
        if (overrideHours != null) {
            item.copy(
                hoursPerDay = overrideHours,
                daysPerWeek = 7,
                usagePattern = UsagePattern.DailyAverage(hoursPerDay = overrideHours, daysPerWeek = 7)
            )
        } else {
            item
        }
    }

    val simulatedSummary = BillCalculator.calculateSummary(
        appliances = simulatedAppliances,
        ratePerKwh = ratePerKwh,
        utilityPresetId = utilityPresetId,
        standbyLoadEnabled = standbyLoadEnabled,
        discountType = discountType,
        standbyKwhOverride = customStandbyKwh
    )

    val savingsDelta = currentMonthlyBill - simulatedSummary.totalMonthlyCost
    val hasChanges = topAppliances.any { item ->
        val orig = item.resolvedUsagePattern().effectiveDailyAverage()
        val next = simulatedHours[item.id] ?: orig
        abs(orig - next) >= 0.05
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.tipid_simulator_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.tipid_simulator_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Projected Bill + Savings Pill Card
            ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "PROJECTED MONTHLY BILL",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val pillContainer = when {
                            savingsDelta >= 1.0 -> extendedColors.accentLowContainer
                            savingsDelta <= -1.0 -> extendedColors.accentHighContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val pillTextColor = when {
                            savingsDelta >= 1.0 -> extendedColors.accentLow
                            savingsDelta <= -1.0 -> extendedColors.accentHigh
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val pillText = when {
                            savingsDelta >= 1.0 -> "Save ${Formatters.peso(savingsDelta)}/mo"
                            savingsDelta <= -1.0 -> "+${Formatters.peso(abs(savingsDelta))}/mo"
                            else -> "No change"
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = pillContainer
                        ) {
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = pillTextColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    OdometerText(
                        text = Formatters.peso(simulatedSummary.totalMonthlyCost),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Current: ${Formatters.peso(currentMonthlyBill)} • Projected usage: ${Formatters.kwh(simulatedSummary.totalMonthlyKwh)} kWh",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (topAppliances.isEmpty()) {
                ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Turn on or add at least one appliance with daily usage to run a savings simulation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    topAppliances.forEach { item ->
                        val originalHours = item.resolvedUsagePattern().effectiveDailyAverage()
                        val simHours = simulatedHours[item.id] ?: originalHours
                        val simItem = item.copy(
                            hoursPerDay = simHours,
                            daysPerWeek = 7,
                            usagePattern = UsagePattern.DailyAverage(hoursPerDay = simHours, daysPerWeek = 7)
                        )
                        val simKwh = BillCalculator.monthlyKwh(simItem)
                        val simPeso = simKwh * simulatedSummary.effectiveRatePerKwh

                        ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "${Formatters.peso(simPeso)}/mo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Simulated: ${Formatters.hours(simHours)} / day",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Now: ${Formatters.hours(originalHours)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Slider(
                                    value = simHours.toFloat().coerceIn(0f, 24f),
                                    onValueChange = { raw ->
                                        val snapped = (raw * 2f).roundToInt() / 2.0
                                        if (snapped != simulatedHours[item.id]) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            simulatedHours[item.id] = snapped
                                        }
                                    },
                                    valueRange = 0f..24f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier.testTag("tipid_slider_${item.id}")
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        topAppliances.forEach { item ->
                            simulatedHours[item.id] = item.resolvedUsagePattern().effectiveDailyAverage()
                        }
                    },
                    enabled = hasChanges,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, extendedColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onApplySimulation(simulatedHours.toMap())
                        onDismiss()
                    },
                    enabled = hasChanges,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.5f)
                        .height(56.dp)
                        .testTag("tipid_apply_button")
                ) {
                    Text(
                        text = stringResource(R.string.tipid_simulator_apply),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
