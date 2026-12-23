package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppliancePresets
import com.example.data.BillSplitMode
import com.example.data.DiscountType
import com.example.data.UtilityPreset
import com.example.ui.Formatters
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.ChunkySegmentedControl
import com.example.ui.components.ChunkySwitch
import com.example.ui.components.OdometerText
import com.example.ui.components.StepperControl
import com.example.ui.components.bouncingClickable
import com.example.ui.theme.LocalKuryenTipidColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RatesAndSplitScreen(
    uiState: KuryenTipidUiState,
    onSelectUtilityPreset: (UtilityPreset) -> Unit,
    onRateInputChange: (String) -> Unit,
    onApplyTrueRate: (Double, Double) -> Unit,
    onDismissTrueRateCoach: () -> Unit,
    onToggleStandbyLoad: (Boolean) -> Unit,
    onSelectDiscount: (DiscountType) -> Unit,
    onSplitModeChange: (BillSplitMode) -> Unit,
    onAdjustEvenSplitCount: (Int) -> Unit,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onAssignAppliance: (String, String?) -> Unit,
    onOpenShareSheet: () -> Unit,
    onBackToHome: () -> Unit,
    bottomOverlayPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToHome)

    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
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
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp + bottomOverlayPadding
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Utility Rate & Uniform 2-Column Presets Grid
            item(key = "utility_rate_section") {
                ChunkyElevatedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.rates_section_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = stringResource(R.string.rates_estimate_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = uiState.rateInputText,
                            onValueChange = onRateInputChange,
                            label = { Text(stringResource(R.string.field_rate_per_kwh)) },
                            prefix = { Text("₱ ") },
                            suffix = { Text("/kWh") },
                            isError = uiState.rateError,
                            supportingText = if (uiState.rateError) {
                                { Text(stringResource(R.string.error_rate_invalid)) }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rate_input_field")
                        )

                        if (uiState.utilityPresetId == AppliancePresets.MERALCO_UTILITY_ID) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = extendedColors.segmentedTrack,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val delta = uiState.billSummary.meralcoTierStepDelta
                                val effective = uiState.billSummary.effectiveRatePerKwh
                                val msg = if (delta > 0.0) {
                                    "MERALCO tier applied (+₱${String.format(java.util.Locale.US, "%.2f", delta)}/kWh for ${Formatters.kwh(uiState.billSummary.totalMonthlyKwh)}). Effective rate: ${Formatters.rate(effective)}."
                                } else {
                                    "MERALCO tiered pricing active: automatically steps up above 200, 300, and 400 kWh."
                                }
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Strict 2-column uniform preset grid (Phase 1 fix)
                        val rows = AppliancePresets.utilityPresets.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowPresets ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowPresets.forEach { preset ->
                                        val selected = uiState.utilityPresetId == preset.id
                                        val tileShape = RoundedCornerShape(14.dp)
                                        Surface(
                                            shape = tileShape,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                extendedColors.segmentedTrack
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .defaultMinSize(minHeight = 52.dp)
                                                .clip(tileShape)
                                                .bouncingClickable {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelectUtilityPreset(preset)
                                                }
                                                .testTag("utility_preset_${preset.id}")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = preset.name,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (preset.id != "custom") {
                                                    Text(
                                                        text = "₱${String.format(java.util.Locale.US, "%.2f", preset.estimatedRatePerKwh)}/kWh",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (selected) {
                                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        maxLines = 1
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Manual entry",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (selected) {
                                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowPresets.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Bill Adjustments & Discounts (True Rate Helper, Standby Load, Senior/Lifeline)
            item(key = "adjustments_and_discounts") {
                ChunkyElevatedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.adjustments_section_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // True Rate Helper + Contextual Coach Mark
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.true_rate_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.true_rate_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            AnimatedVisibility(visible = !uiState.seenTrueRateCoach) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = extendedColors.segmentedTrack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("true_rate_coach_mark")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lightbulb,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.coach_true_rate),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = onDismissTrueRateCoach) {
                                            Text(
                                                text = stringResource(R.string.coach_got_it),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Uniform height paired True Rate inputs (Phase 1 fix)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = lastBillText,
                                    onValueChange = { raw -> lastBillText = raw.filter { it.isDigit() || it == '.' } },
                                    label = { Text(stringResource(R.string.field_last_bill_peso), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    prefix = { Text("₱") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("true_rate_bill_input")
                                )
                                OutlinedTextField(
                                    value = lastKwhText,
                                    onValueChange = { raw -> lastKwhText = raw.filter { it.isDigit() || it == '.' } },
                                    label = { Text(stringResource(R.string.field_last_bill_kwh), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    suffix = { Text("kWh") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("true_rate_kwh_input")
                                )
                            }

                            Button(
                                onClick = {
                                    if (parsedLastBill != null && parsedLastKwh != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onApplyTrueRate(parsedLastBill, parsedLastKwh)
                                    }
                                },
                                enabled = computedTrueRate != null,
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("apply_true_rate_button")
                            ) {
                                val btnLabel = if (computedTrueRate != null) {
                                    "${stringResource(R.string.action_apply_true_rate)} (${Formatters.rate(computedTrueRate)})"
                                } else {
                                    stringResource(R.string.action_apply_true_rate)
                                }
                                Text(text = btnLabel, style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                        // Standby Phantom Load Toggle with high-contrast ChunkySwitch (Phase 1 fix)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val standbyTitle = if (uiState.customStandbyKwh == 15.0) {
                                    stringResource(R.string.standby_toggle_title)
                                } else {
                                    "Standby Phantom Load (+${Formatters.kwh(uiState.customStandbyKwh)}/mo)"
                                }
                                Text(
                                    text = standbyTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.standby_toggle_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ChunkySwitch(
                                checked = uiState.standbyLoadEnabled,
                                onCheckedChange = onToggleStandbyLoad,
                                contentDescriptionText = stringResource(R.string.standby_toggle_title),
                                modifier = Modifier.testTag("standby_load_switch")
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                        // Senior Citizen (5%) & ERC Lifeline 4Ps Discounts (<= 100 kWh)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.discounts_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val discountOptions = listOf(
                                DiscountType.NONE to stringResource(R.string.discount_none),
                                DiscountType.SENIOR_CITIZEN to stringResource(R.string.discount_senior),
                                DiscountType.LIFELINE_4PS to stringResource(R.string.discount_lifeline)
                            )

                            ChunkySegmentedControl(
                                options = discountOptions.map { it.second },
                                selectedIndex = discountOptions.indexOfFirst { it.first == uiState.discountType }.coerceAtLeast(0),
                                onSelect = { idx -> onSelectDiscount(discountOptions[idx].first) },
                                optionTestTags = discountOptions.map { "discount_option_${it.first.name.lowercase()}" }
                            )

                            if (uiState.discountType != DiscountType.NONE) {
                                val summary = uiState.billSummary
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (summary.discountEligible) {
                                        extendedColors.accentLowContainer
                                    } else {
                                        extendedColors.segmentedTrack
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val statusText = if (summary.discountEligible) {
                                        val pct = (summary.discountPercent * 100).toInt()
                                        "Applied: $pct% off (-${Formatters.peso(summary.discountAmount)}/mo) for ${Formatters.kwh(summary.totalMonthlyKwh)}."
                                    } else {
                                        "Not applied: current monthly usage (${Formatters.kwh(summary.totalMonthlyKwh)}) exceeds the 100 kWh statutory cap."
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (summary.discountEligible) {
                                            extendedColors.accentLow
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Household Bill Splitter
            item(key = "bill_splitter_section") {
                ChunkyElevatedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.split_section_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Sliding iOS-style Segmented Control (uniform height)
                        ChunkySegmentedControl(
                            options = listOf(
                                stringResource(R.string.split_mode_even),
                                stringResource(R.string.split_mode_shared_personal)
                            ),
                            selectedIndex = if (uiState.splitMode == BillSplitMode.EVEN) 0 else 1,
                            onSelect = { idx ->
                                onSplitModeChange(if (idx == 0) BillSplitMode.EVEN else BillSplitMode.SHARED_AND_PERSONAL)
                            },
                            optionTestTags = listOf("split_mode_even", "split_mode_shared_personal")
                        )

                        if (uiState.splitMode == BillSplitMode.EVEN) {
                            // Phase 1 fix: Short "Members" label with weight(1f) so chunky + stepper never clips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.split_people_count),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StepperControl(
                                    valueText = "${uiState.evenSplitCount}",
                                    onDecrement = { onAdjustEvenSplitCount(-1) },
                                    onIncrement = { onAdjustEvenSplitCount(1) },
                                    decrementEnabled = uiState.evenSplitCount > 1,
                                    incrementEnabled = uiState.evenSplitCount < 20,
                                    decrementContentDescription = "Decrease people count",
                                    incrementContentDescription = "Increase people count",
                                    decrementTestTag = "even_split_decrement",
                                    incrementTestTag = "even_split_increment"
                                )
                            }

                            HorizontalDivider(thickness = 1.dp, color = extendedColors.border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.split_per_person_monthly),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OdometerText(
                                        text = Formatters.peso(uiState.splitSummary.evenPerPersonMonthly),
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("even_split_monthly_result")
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
                            // Shared + Personal Member Management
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
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("new_member_name_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (newMemberName.isNotBlank()) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onAddMember(newMemberName)
                                                newMemberName = ""
                                            }
                                        },
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .height(56.dp)
                                            .testTag("add_member_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = stringResource(R.string.split_add_member)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = extendedColors.segmentedTrack,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.split_shared_pool),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${uiState.splitSummary.sharedApplianceCount} shared appliances split equally",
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
                                }

                                uiState.splitSummary.memberBreakdowns.forEach { memberShare ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("member_share_card_${memberShare.member.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = memberShare.member.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Shared ${Formatters.pesoCompact(memberShare.sharedPortionMonthly)} + Personal ${Formatters.pesoCompact(memberShare.personalMonthly)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Column(horizontalAlignment = Alignment.End) {
                                                    OdometerText(
                                                        text = Formatters.peso(memberShare.totalMonthly),
                                                        style = MaterialTheme.typography.titleLarge,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${Formatters.peso(memberShare.dailyCost)}/day",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (uiState.members.size > 1) {
                                                    IconButton(
                                                        onClick = { onRemoveMember(memberShare.member.id) },
                                                        modifier = Modifier.testTag("remove_member_${memberShare.member.id}")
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
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenShareSheet()
                            },
                            shape = MaterialTheme.shapes.medium, // 18.dp
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("rates_share_summary_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.share_sheet_title),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Section 4: Quick Appliance Assignments when Shared + Personal is active
            if (uiState.splitMode == BillSplitMode.SHARED_AND_PERSONAL && uiState.appliances.isNotEmpty()) {
                item(key = "assignments_header") {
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

                items(items = uiState.appliances, key = { "assign_${it.id}" }) { appliance ->
                    ChunkyElevatedCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = appliance.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val options: List<Pair<String?, String>> =
                                    listOf(null to stringResource(R.string.badge_shared)) +
                                        uiState.members.map { it.id to it.name }

                                options.forEach { (memberId, label) ->
                                    val selected = appliance.assignedMemberId == memberId
                                    val chipShape = RoundedCornerShape(12.dp)
                                    Surface(
                                        shape = chipShape,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            extendedColors.segmentedTrack
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clip(chipShape)
                                            .bouncingClickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onAssignAppliance(appliance.id, memberId)
                                            }
                                            .testTag("assign_${appliance.id}_${memberId ?: "shared"}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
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
                            }
                        }
                    }
                }
            }
        }
    }
}
