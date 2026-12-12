package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VarianceStatus
import com.example.ui.Formatters
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.StepperControl
import com.example.ui.theme.LocalKuryenTipidColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MeterCheckScreen(
    uiState: KuryenTipidUiState,
    onPreviousChange: (String) -> Unit,
    onCurrentChange: (String) -> Unit,
    onAdjustBillingDays: (Int) -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToHome)

    val extendedColors = LocalKuryenTipidColors.current
    val comparison = uiState.meterComparison

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "meter_form") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extendedColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.meter_section_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.meter_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = uiState.meterReading.previousKwhText,
                            onValueChange = onPreviousChange,
                            label = { Text(stringResource(R.string.field_previous_reading)) },
                            placeholder = { Text("e.g. 1420.5") },
                            suffix = { Text("kWh") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meter_previous_input")
                        )

                        OutlinedTextField(
                            value = uiState.meterReading.currentKwhText,
                            onValueChange = onCurrentChange,
                            label = { Text(stringResource(R.string.field_current_reading)) },
                            placeholder = { Text("e.g. 1545.0") },
                            suffix = { Text("kWh") },
                            isError = uiState.meterOrderError,
                            supportingText = if (uiState.meterOrderError) {
                                { Text(stringResource(R.string.error_meter_order)) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meter_current_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.field_billing_days),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StepperControl(
                                valueText = "${uiState.meterReading.billingDays}d",
                                onDecrement = { onAdjustBillingDays(-1) },
                                onIncrement = { onAdjustBillingDays(1) },
                                decrementEnabled = uiState.meterReading.billingDays > 1,
                                incrementEnabled = uiState.meterReading.billingDays < 60,
                                decrementContentDescription = "Decrease billing days",
                                incrementContentDescription = "Increase billing days",
                                decrementTestTag = "meter_days_dec",
                                incrementTestTag = "meter_days_inc"
                            )
                        }
                    }
                }
            }

            if (comparison != null) {
                item(key = "meter_results") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extendedColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meter_results_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.meter_actual_bill).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = Formatters.peso(comparison.actualBill),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("meter_actual_bill_value")
                                )
                                Text(
                                    text = "${uiState.utilityName} • ${Formatters.rate(uiState.ratePerKwh)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.meter_actual_usage),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Formatters.kwh(comparison.actualKwh),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = stringResource(R.string.meter_daily_average),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${Formatters.kwh(comparison.dailyAverageKwh)}/day",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "meter_variance") {
                    val (badgeBg, badgeFg, insightRes) = when (comparison.status) {
                        VarianceStatus.OVER -> Triple(
                            extendedColors.accentHighContainer,
                            extendedColors.accentHigh,
                            R.string.meter_variance_over
                        )
                        VarianceStatus.UNDER -> Triple(
                            extendedColors.accentLowContainer,
                            extendedColors.accentLow,
                            R.string.meter_variance_under
                        )
                        VarianceStatus.MATCHED -> Triple(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurface,
                            R.string.meter_variance_matched
                        )
                    }

                    val maxKwh = max(comparison.actualKwh, comparison.projectedPeriodKwh).coerceAtLeast(1.0)
                    val actualFraction = (comparison.actualKwh / maxKwh).toFloat().coerceIn(0f, 1f)
                    val projectedFraction = (comparison.projectedPeriodKwh / maxKwh).toFloat().coerceIn(0f, 1f)

                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extendedColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meter_variance_card")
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
                                    text = stringResource(R.string.meter_variance_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = "${Formatters.signedKwh(comparison.varianceKwh)} (${comparison.variancePercent.roundToInt()}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            ComparisonBarRow(
                                label = stringResource(R.string.meter_actual_label),
                                valueText = "${Formatters.kwh(comparison.actualKwh)} • ${Formatters.peso(comparison.actualBill)}",
                                fraction = actualFraction,
                                fillColor = extendedColors.barFill,
                                trackColor = extendedColors.barTrack
                            )

                            ComparisonBarRow(
                                label = "${stringResource(R.string.meter_projected_label)} (${comparison.billingDays}d)",
                                valueText = "${Formatters.kwh(comparison.projectedPeriodKwh)} • ${Formatters.peso(comparison.projectedPeriodBill)}",
                                fraction = projectedFraction,
                                fillColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                trackColor = extendedColors.barTrack
                            )

                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                            Text(
                                text = "Difference: ${Formatters.signedPeso(comparison.variancePesos)} (${Formatters.signedKwh(comparison.varianceKwh)})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(insightRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
    fillColor: androidx.compose.ui.graphics.Color,
    trackColor: androidx.compose.ui.graphics.Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(fillColor)
            )
        }
    }
}
