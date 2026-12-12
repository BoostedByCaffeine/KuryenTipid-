package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceBreakdown
import com.example.data.ApplianceIcon
import com.example.data.DrawTier
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.ui.Formatters
import com.example.ui.theme.LocalKuryenTipidColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApplianceCard(
    breakdown: ApplianceBreakdown,
    ownerLabel: String?,
    onToggleEnabled: () -> Unit,
    onDecrementHours: () -> Unit,
    onIncrementHours: () -> Unit,
    onTapHours: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalKuryenTipidColors.current
    val item = breakdown.item
    val iconSpec = ApplianceIcon.fromKey(item.iconKey)
    val pattern = item.resolvedUsagePattern()
    val profile = item.resolvedPowerProfile()
    val effectiveHours = pattern.effectiveDailyAverage()
    val isWeeklyCustom = pattern !is UsagePattern.DailyAverage
    val toggleDesc = stringResource(R.string.cd_toggle_appliance)

    val animatedShare by animateFloatAsState(
        targetValue = if (item.isEnabled) breakdown.shareFraction.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "appliance_share_bar"
    )

    Surface(
        onClick = onCardClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extendedColors.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("appliance_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (item.isEnabled) 1f else 0.52f)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    painter = painterResource(id = iconSpec.drawableRes),
                    contentDescription = item.name,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    // Combined single-line metadata: "65W × 2 • 27.3 kWh"
                    val qtyPart = if (item.quantity > 1) " × ${item.quantity}" else ""
                    Text(
                        text = "${Formatters.watts(item.watts)}$qtyPart • ${Formatters.kwh(breakdown.monthlyKwh)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (item.isEnabled) "${Formatters.pesoCompact(breakdown.monthlyCost)}/mo" else "₱0/mo",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (item.isEnabled) Formatters.percent(breakdown.shareFraction) else stringResource(R.string.badge_off),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Concise semantic tags only when relevant (zero clutter)
            val showBadges = breakdown.isHighDraw ||
                breakdown.drawTier == DrawTier.LOW ||
                isWeeklyCustom ||
                ownerLabel != null ||
                profile is PowerProfile.InverterAircon ||
                profile is PowerProfile.DirectEnergyPerCycle

            if (showBadges) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (breakdown.isHighDraw) {
                        MetadataPill(
                            text = stringResource(R.string.tier_high_draw),
                            containerColor = extendedColors.accentHighContainer,
                            contentColor = extendedColors.accentHigh
                        )
                    } else if (breakdown.drawTier == DrawTier.LOW) {
                        MetadataPill(
                            text = stringResource(R.string.tier_low_draw),
                            containerColor = extendedColors.accentLowContainer,
                            contentColor = extendedColors.accentLow
                        )
                    }
                    if (profile is PowerProfile.InverterAircon || item.isInverter) {
                        MetadataPill(
                            text = stringResource(R.string.badge_inverter),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isWeeklyCustom) {
                        MetadataPill(
                            text = stringResource(R.string.badge_weekly),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (ownerLabel != null) {
                        MetadataPill(
                            text = ownerLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Monochrome proportion bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(extendedColors.barTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedShare.coerceAtLeast(if (item.isEnabled && breakdown.monthlyCost > 0) 0.02f else 0f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(extendedColors.barFill)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Control Row: Quick On/Off Switch + Tappable Hours Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Switch(
                    checked = item.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .semantics { contentDescription = "$toggleDesc: ${item.name}" }
                        .testTag("toggle_appliance_${item.id}")
                )

                if (profile is PowerProfile.DirectEnergyPerCycle) {
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.1f", profile.cyclesPerWeek)} cycles/wk",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    StepperControl(
                        valueText = "${Formatters.hours(effectiveHours)}/day",
                        onDecrement = onDecrementHours,
                        onIncrement = onIncrementHours,
                        onValueClick = onTapHours,
                        decrementEnabled = item.isEnabled && effectiveHours > 0.0,
                        incrementEnabled = item.isEnabled && effectiveHours < 24.0,
                        decrementContentDescription = stringResource(R.string.cd_decrease_hours),
                        incrementContentDescription = stringResource(R.string.cd_increase_hours),
                        valueTestTag = "manual_hours_${item.id}",
                        decrementTestTag = "decrement_hours_${item.id}",
                        incrementTestTag = "increment_hours_${item.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
