package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceItem
import com.example.data.BillSplitMode
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.ApplianceCard
import com.example.ui.components.HeroBillCard
import com.example.ui.theme.LocalKuryenTipidColors

@Composable
fun HomeScreen(
    uiState: KuryenTipidUiState,
    onRatePillClick: () -> Unit,
    onAdjustHours: (String, Double) -> Unit,
    onEditAppliance: (ApplianceItem) -> Unit,
    onAddApplianceClick: () -> Unit,
    onRestoreStarterHousehold: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalKuryenTipidColors.current
    val memberNameById = uiState.members.associate { it.id to it.name }
    val sharedLabel = stringResource(R.string.badge_shared)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "hero_bill") {
                    HeroBillCard(
                        summary = uiState.billSummary,
                        utilityName = uiState.utilityName,
                        ratePerKwh = uiState.ratePerKwh,
                        onRatePillClick = onRatePillClick
                    )
                }

                item(key = "appliances_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.appliances_section_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.appliances.size} items",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.billSummary.breakdowns.isEmpty()) {
                    item(key = "empty_state") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extendedColors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_appliances_state")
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
                                        .height(48.dp)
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

                        ApplianceCard(
                            breakdown = breakdown,
                            ownerLabel = ownerLabel,
                            onDecrementHours = { onAdjustHours(breakdown.item.id, -0.5) },
                            onIncrementHours = { onAdjustHours(breakdown.item.id, 0.5) },
                            onCardClick = { onEditAppliance(breakdown.item) }
                        )
                    }
                }
            }

            // Full-width 56dp primary bottom CTA
            Surface(
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, extendedColors.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onAddApplianceClick,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("add_appliance_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.add_appliance_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
