package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceItem
import com.example.data.BillSplitMode
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.ApplianceCard
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.HeroBillCard
import com.example.ui.components.ManualHoursDialog
import com.example.ui.theme.LocalKuryenTipidColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: KuryenTipidUiState,
    onRatePillClick: () -> Unit,
    onOpenTipidSimulator: () -> Unit,
    onToggleEnabled: (String) -> Unit,
    onAdjustHours: (String, Double) -> Unit,
    onSetHoursExact: (String, Double) -> Unit,
    onSwipeDelete: (ApplianceItem) -> Unit,
    onEditAppliance: (ApplianceItem) -> Unit,
    onScanWattageClick: () -> Unit,
    onAddApplianceClick: () -> Unit,
    onRestoreStarterHousehold: () -> Unit,
    bottomOverlayPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val memberNameById = uiState.members.associate { it.id to it.name }
    val sharedLabel = stringResource(R.string.badge_shared)

    var manualHoursTarget by remember { mutableStateOf<ApplianceItem?>(null) }
    val rimBrush = remember(extendedColors.glassRimTop, extendedColors.glassRimBottom) {
        Brush.verticalGradient(listOf(extendedColors.glassRimTop, extendedColors.glassRimBottom))
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomOverlayPadding + 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "hero_bill") {
                    HeroBillCard(
                        summary = uiState.billSummary,
                        utilityName = uiState.utilityName,
                        discountType = uiState.discountType,
                        onRatePillClick = onRatePillClick,
                        onOpenTipidSimulator = onOpenTipidSimulator
                    )
                }

                item(key = "appliances_header") {
                    val activeCount = uiState.appliances.count { it.isEnabled }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.appliances_section_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "$activeCount/${uiState.appliances.size} active • Swipe to remove",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (uiState.billSummary.breakdowns.isEmpty()) {
                    item(key = "empty_state") {
                        ChunkyElevatedCard(
                            modifier = Modifier.testTag("empty_appliances_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_plug),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.empty_appliances_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.empty_appliances_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                OutlinedButton(
                                    onClick = onRestoreStarterHousehold,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, extendedColors.border),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("restore_starter_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.restore_starter_household),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.billSummary.breakdowns,
                        key = { it.item.id }
                    ) { breakdown ->
                        val ownerLabel = if (uiState.splitMode == BillSplitMode.SHARED_AND_PERSONAL) {
                            val assignedId = breakdown.item.assignedMemberId
                            if (assignedId == null) sharedLabel else (memberNameById[assignedId] ?: sharedLabel)
                        } else {
                            null
                        }

                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwipeDelete(breakdown.item)
                                    true
                                } else {
                                    false
                                }
                            }
                        )

                        LaunchedEffect(dismissState.targetValue) {
                            if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = true,
                            modifier = Modifier.animateItem(),
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(MaterialTheme.shapes.large)
                                        .background(MaterialTheme.colorScheme.error)
                                        .padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.cd_delete_appliance),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onError
                                        )
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_delete),
                                            contentDescription = stringResource(R.string.cd_delete_appliance),
                                            tint = MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        ) {
                            ApplianceCard(
                                breakdown = breakdown,
                                ownerLabel = ownerLabel,
                                onToggleEnabled = { onToggleEnabled(breakdown.item.id) },
                                onDecrementHours = { onAdjustHours(breakdown.item.id, -0.5) },
                                onIncrementHours = { onAdjustHours(breakdown.item.id, 0.5) },
                                onTapHours = { manualHoursTarget = breakdown.item },
                                onCardClick = { onEditAppliance(breakdown.item) }
                            )
                        }
                    }
                }
            }

            // Floating iOS 27 Liquid Glass action capsule dock: Scan Wattage + Add Appliance
            val actionDockShape = RoundedCornerShape(26.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = bottomOverlayPadding + 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (extendedColors.isDark) 10.dp else 12.dp,
                            shape = actionDockShape,
                            ambientColor = Color(0x22000000),
                            spotColor = Color(0x2B000000),
                            clip = false
                        )
                        .clip(actionDockShape)
                        .background(extendedColors.glassDockSurface)
                        .border(BorderStroke(1.dp, rimBrush), actionDockShape)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onScanWattageClick()
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = extendedColors.segmentedTrack,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("scan_wattage_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_scanner),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.scan_wattage_cta),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddApplianceClick()
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(52.dp)
                            .testTag("add_appliance_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.add_appliance_cta),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    manualHoursTarget?.let { target ->
        ManualHoursDialog(
            title = "${target.name} — ${stringResource(R.string.manual_hours_dialog_title)}",
            initialHours = target.resolvedUsagePattern().effectiveDailyAverage(),
            onDismiss = { manualHoursTarget = null },
            onConfirm = { newHours ->
                onSetHoursExact(target.id, newHours)
                manualHoursTarget = null
            }
        )
    }
}
