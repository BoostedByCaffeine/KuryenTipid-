package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BillSummary
import com.example.data.DiscountType
import com.example.ui.Formatters
import com.example.ui.theme.LocalKuryenTipidColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroBillCard(
    summary: BillSummary,
    utilityName: String,
    discountType: DiscountType,
    onRatePillClick: () -> Unit,
    onOpenTipidSimulator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(16.dp)

    ChunkyElevatedCard(
        shape = MaterialTheme.shapes.extraLarge,
        elevated = true,
        modifier = modifier.testTag("hero_bill_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            Text(
                text = stringResource(R.string.estimated_monthly_bill),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            OdometerText(
                text = Formatters.pesoRounded(summary.roundedMonthlyCost),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("hero_monthly_bill_value")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Est. range: ${Formatters.pesoRounded(summary.estimateLowCost)} – ${Formatters.pesoRounded(summary.estimateHighCost)} / mo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("hero_estimate_range")
            )

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = pillShape,
                    color = extendedColors.segmentedTrack,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(pillShape)
                        .bouncingClickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRatePillClick()
                        }
                        .testTag("hero_rate_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tierSuffix = if (summary.meralcoTierStepDelta > 0.0) {
                            " (+₱${String.format(java.util.Locale.US, "%.2f", summary.meralcoTierStepDelta)} tier)"
                        } else ""
                        Text(
                            text = "$utilityName • ${Formatters.rate(summary.effectiveRatePerKwh)}$tierSuffix",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_edit_rate),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Compact Tipid Simulator pill button directly on Hero Bill Card
                Surface(
                    shape = pillShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(pillShape)
                        .bouncingClickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenTipidSimulator()
                        }
                        .testTag("hero_tipid_simulator_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.tipid_simulator_cta),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            if (summary.standbyMonthlyKwh > 0.0 || (discountType != DiscountType.NONE && summary.discountEligible)) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (summary.standbyMonthlyKwh > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = extendedColors.segmentedTrack
                        ) {
                            Text(
                                text = "+${summary.standbyMonthlyKwh.toInt()} kWh standby",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (discountType != DiscountType.NONE && summary.discountEligible) {
                        val label = when (discountType) {
                            DiscountType.SENIOR_CITIZEN -> "Senior -5% (-${Formatters.pesoRounded(summary.discountAmount)})"
                            DiscountType.LIFELINE_4PS -> "Lifeline -${(summary.discountPercent * 100).toInt()}% (-${Formatters.pesoRounded(summary.discountAmount)})"
                            DiscountType.NONE -> ""
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = extendedColors.accentLowContainer
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = extendedColors.accentLow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.daily_cost_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${Formatters.peso(summary.totalDailyCost)}/day",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = stringResource(R.string.monthly_energy_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = Formatters.kwh(summary.totalMonthlyKwh),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
