package com.example.scanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceIcon
import com.example.data.AppliancePresets
import com.example.data.PowerProfile
import com.example.ui.Formatters
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.ChunkySegmentedControl
import com.example.ui.components.bouncingClickable

private enum class EstimatorCategory(val label: String) {
    CATALOG("All 24"),
    LIGHTING("Lights"),
    CEILING_FAN("Fans"),
    WATER_HEATER("Heater"),
    SPLIT_AC("Split AC")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoStickerEstimatorSheet(
    onDismiss: () -> Unit,
    onSelectCandidate: (ScanConfirmationCandidate) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current

    var category by remember { mutableStateOf(EstimatorCategory.CATALOG) }
    var catalogQuery by remember { mutableStateOf("") }

    // Lighting state
    var lightTypeIndex by remember { mutableIntStateOf(0) }
    var lightSizeIndex by remember { mutableIntStateOf(1) }

    // Ceiling/Exhaust Fan state
    var fanSizeIndex by remember { mutableIntStateOf(1) }
    var fanMotorIndex by remember { mutableIntStateOf(0) }

    // Water Heater state
    var heaterTypeIndex by remember { mutableIntStateOf(0) }

    // Split AC state
    var acHpIndex by remember { mutableIntStateOf(1) }
    var acInverterIndex by remember { mutableIntStateOf(0) }

    val candidate = remember(
        category,
        lightTypeIndex,
        lightSizeIndex,
        fanSizeIndex,
        fanMotorIndex,
        heaterTypeIndex,
        acHpIndex,
        acInverterIndex
    ) {
        buildGuidedCandidate(
            category = category,
            lightTypeIndex = lightTypeIndex,
            lightSizeIndex = lightSizeIndex,
            fanSizeIndex = fanSizeIndex,
            fanMotorIndex = fanMotorIndex,
            heaterTypeIndex = heaterTypeIndex,
            acHpIndex = acHpIndex,
            acInverterIndex = acInverterIndex
        )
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
                    text = stringResource(R.string.no_sticker_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.no_sticker_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ChunkySegmentedControl(
                options = EstimatorCategory.entries.map { it.label },
                selectedIndex = EstimatorCategory.entries.indexOf(category),
                onSelect = { idx -> category = EstimatorCategory.entries[idx] },
                optionTestTags = EstimatorCategory.entries.map { "guided_category_${it.name.lowercase()}" }
            )

            if (category == EstimatorCategory.CATALOG) {
                OutlinedTextField(
                    value = catalogQuery,
                    onValueChange = { catalogQuery = it },
                    placeholder = { Text("Search rice cooker, air fryer, videoke, heater…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guided_catalog_search")
                )

                val filteredPresets = remember(catalogQuery) {
                    val q = catalogQuery.trim().lowercase()
                    if (q.isEmpty()) AppliancePresets.applianceCatalog
                    else AppliancePresets.applianceCatalog.filter { it.name.lowercase().contains(q) }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredPresets.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .defaultMinSize(minHeight = 68.dp)
                                        .bouncingClickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSelectCandidate(
                                                ScanConfirmationCandidate(
                                                    suggestedName = preset.name,
                                                    watts = preset.defaultWatts,
                                                    sourceType = ScanSourceType.GUIDED_ESTIMATE,
                                                    rawMatch = "PH Appliance Catalog",
                                                    iconKey = preset.icon.key,
                                                    supportsInverter = true,
                                                    isInverterDefault = preset.isInverter,
                                                    suggestedProfile = preset.powerProfile,
                                                    defaultHoursPerDay = preset.defaultHoursPerDay,
                                                    prefersMinutesInput = preset.prefersMinutesInput
                                                )
                                            )
                                        }
                                        .testTag("guided_preset_${preset.name}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = preset.icon.drawableRes),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.name,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = Formatters.watts(preset.defaultWatts),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
            } else {
                ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (category) {
                            EstimatorCategory.LIGHTING -> {
                                Text(
                                    text = "Fixture Type",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ChunkySegmentedControl(
                                    options = listOf("LED Bulb", "LED Tube", "Fluorescent"),
                                    selectedIndex = lightTypeIndex,
                                    onSelect = { lightTypeIndex = it },
                                    optionTestTags = listOf("guided_light_bulb", "guided_light_tube", "guided_light_fl")
                                )

                                Text(
                                    text = "Brightness / Size",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val sizeLabels = listOf(
                                    "Warm / Small\n(5–7W)",
                                    "Room Std\n(9–12W)",
                                    "Bright\n(15–18W)",
                                    "Long Tube\n(18–36W)"
                                )
                                UniformOptionGrid(
                                    options = sizeLabels,
                                    selectedIndex = lightSizeIndex,
                                    onSelect = { lightSizeIndex = it }
                                )
                            }

                            EstimatorCategory.CEILING_FAN -> {
                                Text(
                                    text = "Blade Span / Type",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ChunkySegmentedControl(
                                    options = listOf("36\"–42\"", "48\"–52\"", "Exhaust"),
                                    selectedIndex = fanSizeIndex,
                                    onSelect = { fanSizeIndex = it },
                                    optionTestTags = listOf("guided_fan_42", "guided_fan_52", "guided_fan_exhaust")
                                )

                                Text(
                                    text = "Motor Type",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ChunkySegmentedControl(
                                    options = listOf("Standard AC (65–75W)", "DC Inverter (25–35W)"),
                                    selectedIndex = fanMotorIndex,
                                    onSelect = { fanMotorIndex = it },
                                    optionTestTags = listOf("guided_fan_ac", "guided_fan_dc")
                                )
                            }

                            EstimatorCategory.WATER_HEATER -> {
                                Text(
                                    text = "Water Heater Style",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val heaterLabels = listOf(
                                    "Single-Point Shower\n3,500W • Minutes mode",
                                    "Multi-Point Shower\n4,500–5,500W • Minutes mode",
                                    "Storage Tank\n1,500W • Thermostat"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    heaterLabels.forEachIndexed { idx, label ->
                                        SelectableOptionCard(
                                            label = label,
                                            selected = heaterTypeIndex == idx,
                                            onClick = { heaterTypeIndex = idx },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            EstimatorCategory.SPLIT_AC -> {
                                Text(
                                    text = "Horsepower Capacity",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val hpLabels = listOf("0.75 HP", "1.0 HP", "1.5 HP", "2.0 HP", "2.5 HP")
                                UniformOptionGrid(
                                    options = hpLabels,
                                    selectedIndex = acHpIndex,
                                    onSelect = { acHpIndex = it }
                                )

                                Text(
                                    text = "Compressor Type",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ChunkySegmentedControl(
                                    options = listOf("Inverter", "Non-Inverter"),
                                    selectedIndex = acInverterIndex,
                                    onSelect = { acInverterIndex = it },
                                    optionTestTags = listOf("guided_ac_inv", "guided_ac_noninv")
                                )
                            }

                            EstimatorCategory.CATALOG -> Unit
                        }
                    }
                }

                // Live estimated summary card
                ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = candidate.suggestedName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (candidate.prefersMinutesInput) {
                                    "Opens in Minutes mode • ${candidate.rawMatch}"
                                } else {
                                    candidate.rawMatch
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.watts(candidate.watts),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectCandidate(candidate)
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("guided_apply_estimate_button")
                ) {
                    Text(
                        text = "Use ${Formatters.watts(candidate.watts)} Estimate",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun UniformOptionGrid(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEachIndexed { rowIdx, rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEachIndexed { colIdx, label ->
                    val actualIndex = rowIdx * 2 + colIdx
                    SelectableOptionCard(
                        label = label,
                        selected = selectedIndex == actualIndex,
                        onClick = { onSelect(actualIndex) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .bouncingClickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun buildGuidedCandidate(
    category: EstimatorCategory,
    lightTypeIndex: Int,
    lightSizeIndex: Int,
    fanSizeIndex: Int,
    fanMotorIndex: Int,
    heaterTypeIndex: Int,
    acHpIndex: Int,
    acInverterIndex: Int
): ScanConfirmationCandidate {
    return when (category) {
        EstimatorCategory.LIGHTING, EstimatorCategory.CATALOG -> {
            val baseWatts = when (lightTypeIndex) {
                0 -> when (lightSizeIndex) {
                    0 -> 6.0
                    1 -> 10.0
                    2 -> 16.0
                    else -> 20.0
                }
                1 -> when (lightSizeIndex) {
                    0 -> 9.0
                    1 -> 14.0
                    2 -> 18.0
                    else -> 22.0
                }
                else -> when (lightSizeIndex) {
                    0 -> 14.0
                    1 -> 20.0
                    2 -> 28.0
                    else -> 36.0
                }
            }
            val typeLabel = when (lightTypeIndex) {
                0 -> "LED Bulb"
                1 -> "LED Tube"
                else -> "Fluorescent Light"
            }
            ScanConfirmationCandidate(
                suggestedName = "$typeLabel (${baseWatts.toInt()}W)",
                watts = baseWatts,
                sourceType = ScanSourceType.GUIDED_ESTIMATE,
                rawMatch = "Lighting estimator",
                iconKey = ApplianceIcon.LIGHTBULB.key,
                supportsInverter = false,
                isInverterDefault = false,
                suggestedProfile = PowerProfile.Steady(1.0),
                defaultHoursPerDay = 6.0,
                prefersMinutesInput = false
            )
        }

        EstimatorCategory.CEILING_FAN -> {
            val isDc = fanMotorIndex == 1
            val watts = when (fanSizeIndex) {
                0 -> if (isDc) 26.0 else 65.0
                1 -> if (isDc) 34.0 else 75.0
                else -> if (isDc) 18.0 else 35.0
            }
            val label = when (fanSizeIndex) {
                0 -> if (isDc) "Ceiling Fan 42\" (DC Inverter)" else "Ceiling Fan 42\" (AC)"
                1 -> if (isDc) "Ceiling Fan 52\" (DC Inverter)" else "Ceiling Fan 52\" (AC)"
                else -> if (isDc) "Exhaust Fan (DC)" else "Exhaust Fan (AC)"
            }
            ScanConfirmationCandidate(
                suggestedName = label,
                watts = watts,
                sourceType = ScanSourceType.GUIDED_ESTIMATE,
                rawMatch = if (isDc) "DC Inverter motor" else "Standard AC motor",
                iconKey = ApplianceIcon.FAN.key,
                supportsInverter = true,
                isInverterDefault = isDc,
                suggestedProfile = PowerProfile.Steady(if (isDc) 0.65 else 0.85),
                defaultHoursPerDay = 10.0,
                prefersMinutesInput = false
            )
        }

        EstimatorCategory.WATER_HEATER -> {
            when (heaterTypeIndex) {
                0 -> ScanConfirmationCandidate(
                    suggestedName = "Instant Shower Water Heater",
                    watts = 3500.0,
                    sourceType = ScanSourceType.GUIDED_ESTIMATE,
                    rawMatch = "Instant shower heater",
                    iconKey = ApplianceIcon.DROPLETS.key,
                    supportsInverter = false,
                    isInverterDefault = false,
                    suggestedProfile = PowerProfile.Steady(1.0),
                    defaultHoursPerDay = 0.25,
                    prefersMinutesInput = true
                )
                1 -> ScanConfirmationCandidate(
                    suggestedName = "Multi-Point Water Heater",
                    watts = 4800.0,
                    sourceType = ScanSourceType.GUIDED_ESTIMATE,
                    rawMatch = "Multi-point instant heater",
                    iconKey = ApplianceIcon.DROPLETS.key,
                    supportsInverter = false,
                    isInverterDefault = false,
                    suggestedProfile = PowerProfile.Steady(1.0),
                    defaultHoursPerDay = 0.25,
                    prefersMinutesInput = true
                )
                else -> ScanConfirmationCandidate(
                    suggestedName = "Storage Tank Water Heater",
                    watts = 1500.0,
                    sourceType = ScanSourceType.GUIDED_ESTIMATE,
                    rawMatch = "Thermostat cycling tank",
                    iconKey = ApplianceIcon.DROPLETS.key,
                    supportsInverter = true,
                    isInverterDefault = true,
                    suggestedProfile = PowerProfile.ThermostatCycling(0.55),
                    defaultHoursPerDay = 1.0,
                    prefersMinutesInput = false
                )
            }
        }

        EstimatorCategory.SPLIT_AC -> {
            val isInverter = acInverterIndex == 0
            val (hpText, watts) = when (acHpIndex) {
                0 -> "0.75HP" to if (isInverter) 650.0 else 720.0
                1 -> "1.0HP" to if (isInverter) 850.0 else 950.0
                2 -> "1.5HP" to if (isInverter) 1220.0 else 1380.0
                3 -> "2.0HP" to if (isInverter) 1720.0 else 1950.0
                else -> "2.5HP" to if (isInverter) 2150.0 else 2450.0
            }
            ScanConfirmationCandidate(
                suggestedName = "Split Aircon ($hpText ${if (isInverter) "Inverter" else "Non-Inverter"})",
                watts = watts,
                sourceType = ScanSourceType.GUIDED_ESTIMATE,
                rawMatch = "$hpText ${if (isInverter) "Inverter cooling" else "Cycling compressor"}",
                iconKey = ApplianceIcon.WIND.key,
                supportsInverter = true,
                isInverterDefault = isInverter,
                suggestedProfile = if (isInverter) PowerProfile.InverterAircon() else PowerProfile.ThermostatCycling(0.72),
                defaultHoursPerDay = 8.0,
                prefersMinutesInput = false
            )
        }
    }
}
