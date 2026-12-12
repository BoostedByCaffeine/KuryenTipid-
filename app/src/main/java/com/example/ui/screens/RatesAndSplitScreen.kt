package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppliancePresets
import com.example.data.BillSplitMode
import com.example.data.DiscountType
import com.example.data.UtilityPreset
import com.example.ui.Formatters
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.StepperControl
import com.example.ui.theme.LocalKuryenTipidColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RatesAndSplitScreen(
    uiState: KuryenTipidUiState,
    onSelectUtilityPreset: (UtilityPreset) -> Unit,
    onRateInputChange: (String) -> Unit,
    onApplyTrueRate: (Double, Double) -> Unit,
    onToggleStandbyLoad: (Boolean) -> Unit,
    onSelectDiscount: (DiscountType) -> Unit,
    onSplitModeChange: (BillSplitMode) -> Unit,
    onAdjustEvenSplitCount: (Int) -> Unit,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onAssignAppliance: (String, String?) -> Unit,
    onOpenShareSheet: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToHome)

    val extendedColors = LocalKuryenTipidColors.current
    var newMemberName by remember { mutableStateOf("") }
    var lastBillText by remember { mutableStateOf("") }
    var lastKwhText by remember { mutableStateOf("") }

    val parsedLastBill = lastBillText.toDoubleOrNull()
    val parsedLastKwh = lastKwhText.toDoubleOrNull()
    val computedTrueRate = if (parsedLastBill != null && parsedLastKwh != null && parsedLastBill > 0.0 && parsedLastKwh > 0.0) {
        parsedLastBill / parsedLastKwh
    } else null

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
            // Section 1: Late-2026 Utility Rate Selector
            item(key = "rates_card") {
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
                        Text(
                            text = stringResource(R.string.rates_section_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        OutlinedTextField(
                            value = uiState.rateInputText,
                            onValueChange = onRateInputChange,
                            label = { Text(stringResource(R.string.field_rate_per_kwh)) },
                            prefix = { Text("₱") },
                            suffix = { Text("/kWh") },
                            isError = uiState.rateError,
                            supportingText = {
                                Text(
                                    text = if (uiState.rateError) {
                                        stringResource(R.string.error_rate_invalid)
                                    } else if (uiState.billSummary.meralcoTierStepDelta > 0.0) {
                                        "MERALCO tiered step active: ${Formatters.rate(uiState.billSummary.effectiveRatePerKwh)} for ${Formatters.kwh(uiState.billSummary.totalMonthlyKwh)}."
                                    } else {
                                        stringResource(R.string.rates_estimate_notice)
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rate_per_kwh_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppliancePresets.utilityPresets.forEach { preset ->
                                val selected = uiState.utilityPresetId == preset.id
                                Surface(
                                    onClick = { onSelectUtilityPreset(preset) },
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
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("utility_preset_${preset.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        if (preset.id != "custom") {
                                            val suffix = if (preset.supportsTieredPricing) "+" else ""
                                            Text(
                                                text = "${Formatters.rate(preset.estimatedRatePerKwh)}$suffix",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Dedicated Bill Adjustments & Discounts (True Rate Helper, Standby, <=100 kWh Discounts)
            item(key = "adjustments_card") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extendedColors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_adjustments_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.adjustments_section_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // True Rate Helper
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.true_rate_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.true_rate_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = lastBillText,
                                    onValueChange = { raw -> lastBillText = raw.filter { it.isDigit() || it == '.' } },
                                    label = { Text(stringResource(R.string.field_last_bill_peso)) },
                                    prefix = { Text("₱") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("true_rate_bill_input")
                                )
                                OutlinedTextField(
                                    value = lastKwhText,
                                    onValueChange = { raw -> lastKwhText = raw.filter { it.isDigit() || it == '.' } },
                                    label = { Text(stringResource(R.string.field_last_bill_kwh)) },
                                    suffix = { Text("kWh") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("true_rate_kwh_input")
                                )
                            }
                            if (computedTrueRate != null) {
                                OutlinedButton(
                                    onClick = {
                                        onApplyTrueRate(parsedLastBill!!, parsedLastKwh!!)
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("apply_true_rate_button")
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.action_apply_true_rate)}: ${Formatters.rate(computedTrueRate)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                        // Standby Phantom Load Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = stringResource(R.string.standby_toggle_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.standby_toggle_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.standbyLoadEnabled,
                                onCheckedChange = onToggleStandbyLoad,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("standby_load_toggle")
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                        // Optional <= 100 kWh Discounts (Senior Citizen 5% / ERC Lifeline 4Ps)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.discounts_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SplitModeTab(
                                    label = stringResource(R.string.discount_none),
                                    selected = uiState.discountType == DiscountType.NONE,
                                    onClick = { onSelectDiscount(DiscountType.NONE) },
                                    modifier = Modifier.weight(1f).testTag("discount_none")
                                )
                                SplitModeTab(
                                    label = stringResource(R.string.discount_senior),
                                    selected = uiState.discountType == DiscountType.SENIOR_CITIZEN,
                                    onClick = { onSelectDiscount(DiscountType.SENIOR_CITIZEN) },
                                    modifier = Modifier.weight(1f).testTag("discount_senior")
                                )
                                SplitModeTab(
                                    label = stringResource(R.string.discount_lifeline),
                                    selected = uiState.discountType == DiscountType.LIFELINE_4PS,
                                    onClick = { onSelectDiscount(DiscountType.LIFELINE_4PS) },
                                    modifier = Modifier.weight(1f).testTag("discount_lifeline")
                                )
                            }

                            if (uiState.discountType != DiscountType.NONE) {
                                val statusText = if (uiState.billSummary.discountEligible) {
                                    val pct = (uiState.billSummary.discountPercent * 100).toInt()
                                    "Applied ($pct% off): saving ${Formatters.peso(uiState.billSummary.discountAmount)}/mo."
                                } else {
                                    "Not applied — monthly usage (${Formatters.kwh(uiState.billSummary.totalMonthlyKwh)}) exceeds the 100 kWh residential cap."
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.billSummary.discountEligible) {
                                        extendedColors.accentLow
                                    } else {
                                        extendedColors.accentHigh
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: Household / Dorm Bill Splitter
            item(key = "split_header") {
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
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.split_section_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = Formatters.pesoRounded(uiState.billSummary.roundedMonthlyCost),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SplitModeTab(
                                label = stringResource(R.string.split_mode_even),
                                selected = uiState.splitMode == BillSplitMode.EVEN,
                                onClick = { onSplitModeChange(BillSplitMode.EVEN) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("split_mode_even_tab")
                            )
                            SplitModeTab(
                                label = stringResource(R.string.split_mode_shared_personal),
                                selected = uiState.splitMode == BillSplitMode.SHARED_AND_PERSONAL,
                                onClick = { onSplitModeChange(BillSplitMode.SHARED_AND_PERSONAL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("split_mode_shared_personal_tab")
                            )
                        }

                        if (uiState.splitMode == BillSplitMode.EVEN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.split_people_count),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StepperControl(
                                    valueText = "${uiState.evenSplitCount}",
                                    onDecrement = { onAdjustEvenSplitCount(-1) },
                                    onIncrement = { onAdjustEvenSplitCount(1) },
                                    decrementEnabled = uiState.evenSplitCount > 1,
                                    incrementEnabled = uiState.evenSplitCount < 20,
                                    decrementContentDescription = "Decrease people count",
                                    incrementContentDescription = "Increase people count",
                                    decrementTestTag = "even_split_dec",
                                    incrementTestTag = "even_split_inc"
                                )
                            }

                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.split_per_person_monthly),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = Formatters.peso(uiState.splitSummary.evenPerPersonMonthly),
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("even_split_monthly_value")
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = stringResource(R.string.split_per_person_daily),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${Formatters.peso(uiState.splitSummary.evenPerPersonDaily)}/day",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = newMemberName,
                                        onValueChange = { newMemberName = it },
                                        placeholder = { Text(stringResource(R.string.split_member_name_hint)) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("add_member_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (newMemberName.isNotBlank()) {
                                                onAddMember(newMemberName)
                                                newMemberName = ""
                                            }
                                        },
                                        shape = MaterialTheme.shapes.small,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("add_member_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = stringResource(R.string.split_add_member),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.split_shared_pool),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${uiState.splitSummary.sharedApplianceCount} shared items split by ${uiState.members.size}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = Formatters.peso(uiState.splitSummary.sharedPoolMonthly),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                                uiState.splitSummary.memberBreakdowns.forEach { memberShare ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .testTag("member_share_${memberShare.member.id}"),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = memberShare.member.name,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = Formatters.peso(memberShare.totalMonthly),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (uiState.members.size > 1) {
                                                    IconButton(
                                                        onClick = { onRemoveMember(memberShare.member.id) }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Close,
                                                            contentDescription = "Remove ${memberShare.member.name}",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Shared ${Formatters.peso(memberShare.sharedPortionMonthly)} + Personal ${Formatters.peso(memberShare.personalMonthly)} (${Formatters.peso(memberShare.dailyCost)}/day)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenShareSheet,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extendedColors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_from_split_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.share_sheet_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (uiState.splitMode == BillSplitMode.SHARED_AND_PERSONAL && uiState.billSummary.breakdowns.isNotEmpty()) {
                item(key = "assignments_title") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.split_appliance_assignments),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.split_assign_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(
                    items = uiState.billSummary.breakdowns,
                    key = { "assign_${it.item.id}" }
                ) { breakdown ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extendedColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = breakdown.item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${Formatters.pesoCompact(breakdown.monthlyCost)}/mo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OwnerSelectPill(
                                    label = stringResource(R.string.badge_shared),
                                    selected = breakdown.item.assignedMemberId == null,
                                    onClick = { onAssignAppliance(breakdown.item.id, null) }
                                )
                                uiState.members.forEach { member ->
                                    OwnerSelectPill(
                                        label = member.name,
                                        selected = breakdown.item.assignedMemberId == member.id,
                                        onClick = { onAssignAppliance(breakdown.item.id, member.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitModeTab(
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
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OwnerSelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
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
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
