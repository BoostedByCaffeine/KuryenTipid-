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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceBreakdown
import com.example.data.ApplianceIcon
import com.example.data.DrawTier
import com.example.ui.Formatters
import com.example.ui.theme.LocalKuryenTipidColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApplianceCard(
    breakdown: ApplianceBreakdown,
    ownerLabel: String?,
    onDecrementHours: () -> Unit,
    onIncrementHours: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalKuryenTipidColors.current
    val item = breakdown.item
    val iconSpec = ApplianceIcon.fromKey(item.iconKey)

    val animatedShare by animateFloatAsState(
        targetValue = breakdown.shareFraction.coerceIn(0f, 1f),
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
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, extendedColors.border),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconSpec.drawableRes),
                            contentDescription = item.name,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val qtyText = if (item.quantity > 1) " ×${item.quantity}" else ""
                        val daysText = if (item.daysPerWeek < 7) " • ${item.daysPerWeek}d/wk" else ""
                        Text(
                            text = "${Formatters.watts(item.watts)}$qtyText$daysText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (item.isInverter) {
                            MetadataPill(
                                text = stringResource(R.string.badge_inverter),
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

                        when (breakdown.drawTier) {
                            DrawTier.HIGH -> MetadataPill(
                                text = stringResource(R.string.tier_high_draw),
                                containerColor = extendedColors.accentHighContainer,
                                contentColor = extendedColors.accentHigh
                            )
                            DrawTier.LOW -> MetadataPill(
                                text = stringResource(R.string.tier_low_draw),
                                containerColor = extendedColors.accentLowContainer,
                                contentColor = extendedColors.accentLow
                            )
                            DrawTier.MODERATE -> Unit
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${Formatters.pesoCompact(breakdown.monthlyCost)}/mo",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = Formatters.percent(breakdown.shareFraction),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Monochrome editorial proportion bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(extendedColors.barTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedShare.coerceAtLeast(if (breakdown.monthlyCost > 0) 0.02f else 0f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(extendedColors.barFill)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.kwh(breakdown.monthlyKwh),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StepperControl(
                    valueText = "${Formatters.hours(item.hoursPerDay)}/day",
                    onDecrement = onDecrementHours,
                    onIncrement = onIncrementHours,
                    decrementEnabled = item.hoursPerDay > 0.0,
                    incrementEnabled = item.hoursPerDay < 24.0,
                    decrementContentDescription = stringResource(R.string.cd_decrease_hours),
                    incrementContentDescription = stringResource(R.string.cd_increase_hours),
                    decrementTestTag = "decrement_hours_${item.id}",
                    incrementTestTag = "increment_hours_${item.id}"
                )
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
