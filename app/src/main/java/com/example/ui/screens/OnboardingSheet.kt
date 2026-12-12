package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceIcon
import com.example.data.ApplianceItem
import com.example.data.AppliancePresets
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.data.UtilityPreset
import com.example.ui.Formatters
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.bouncingClickable
import com.example.ui.theme.LocalKuryenTipidColors
import java.util.UUID

private data class OnboardingStarterChip(
    val id: String,
    val label: String,
    val subtitle: String,
    val icon: ApplianceIcon,
    val watts: Double,
    val quantity: Int,
    val hoursPerDay: Double,
    val isInverter: Boolean,
    val profile: PowerProfile,
    val preselected: Boolean
)

private val onboardingStarters = listOf(
    OnboardingStarterChip(
        id = "fan",
        label = "Electric Fan",
        subtitle = "65W • 2x • 8h/day",
        icon = ApplianceIcon.FAN,
        watts = 65.0,
        quantity = 2,
        hoursPerDay = 8.0,
        isInverter = false,
        profile = PowerProfile.Steady(0.85),
        preselected = true
    ),
    OnboardingStarterChip(
        id = "ref",
        label = "Refrigerator",
        subtitle = "120W • Inverter • 24h",
        icon = ApplianceIcon.SNOWFLAKE,
        watts = 120.0,
        quantity = 1,
        hoursPerDay = 24.0,
        isInverter = true,
        profile = PowerProfile.DirectEnergyPerCycle(0.85, 7.0),
        preselected = true
    ),
    OnboardingStarterChip(
        id = "rice",
        label = "Rice Cooker",
        subtitle = "700W • Cook + Warm",
        icon = ApplianceIcon.UTENSILS,
        watts = 700.0,
        quantity = 1,
        hoursPerDay = 1.0,
        isInverter = false,
        profile = PowerProfile.TwoStageThermal(),
        preselected = true
    ),
    OnboardingStarterChip(
        id = "aircon",
        label = "Aircon (1.0HP)",
        subtitle = "800W • Inverter • 8h",
        icon = ApplianceIcon.WIND,
        watts = 800.0,
        quantity = 1,
        hoursPerDay = 8.0,
        isInverter = true,
        profile = PowerProfile.InverterAircon(),
        preselected = false
    ),
    OnboardingStarterChip(
        id = "router",
        label = "Wi-Fi Router",
        subtitle = "12W • Always On",
        icon = ApplianceIcon.PLUG,
        watts = 12.0,
        quantity = 1,
        hoursPerDay = 24.0,
        isInverter = false,
        profile = PowerProfile.Steady(1.0),
        preselected = true
    ),
    OnboardingStarterChip(
        id = "led",
        label = "LED Bulbs",
        subtitle = "9W • 4x • 6h/day",
        icon = ApplianceIcon.LIGHTBULB,
        watts = 9.0,
        quantity = 4,
        hoursPerDay = 6.0,
        isInverter = false,
        profile = PowerProfile.Steady(1.0),
        preselected = true
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingSheet(
    currentUtilityId: String,
    currentRate: Double,
    onSkip: () -> Unit,
    onFinish: (UtilityPreset?, Double?, List<ApplianceItem>?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val extendedColors = LocalKuryenTipidColors.current

    var step by remember { mutableIntStateOf(0) }
    var selectedPreset by remember {
        mutableStateOf(
            AppliancePresets.utilityPresets.firstOrNull { it.id == currentUtilityId }
                ?: AppliancePresets.defaultUtility
        )
    }
    var customRateText by remember { mutableStateOf(String.format(java.util.Locale.US, "%.2f", currentRate)) }
    var selectedStarterIds by remember {
        mutableStateOf(onboardingStarters.filter { it.preselected }.map { it.id }.toSet())
    }

    ModalBottomSheet(
        onDismissRequest = onSkip,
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
            // Header row with progress dots and Skip action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(3) { idx ->
                        Surface(
                            shape = CircleShape,
                            color = if (idx == step) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extendedColors.border
                            },
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (idx == step) 24.dp else 8.dp)
                        ) {}
                    }
                }

                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (step) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "1. Pick Your Utility",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Choose your electric cooperative or enter your exact ₱/kWh rate.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val quickUtilities = remember { AppliancePresets.utilityPresets.take(8) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickUtilities.chunked(2).forEach { rowPresets ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPresets.forEach { preset ->
                                    val selected = selectedPreset.id == preset.id
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .defaultMinSize(minHeight = 56.dp)
                                            .bouncingClickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedPreset = preset
                                                customRateText = String.format(
                                                    java.util.Locale.US,
                                                    "%.2f",
                                                    preset.estimatedRatePerKwh
                                                )
                                            }
                                            .testTag("onboarding_utility_${preset.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                                            Text(
                                                text = Formatters.rate(preset.estimatedRatePerKwh),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customRateText,
                        onValueChange = { raw ->
                            customRateText = raw.filter { it.isDigit() || it == '.' }
                            val customPreset = AppliancePresets.utilityPresets.first { it.id == "custom" }
                            if (selectedPreset.id != "custom") {
                                selectedPreset = customPreset
                            }
                        },
                        label = { Text(stringResource(R.string.field_rate_per_kwh)) },
                        prefix = { Text("₱") },
                        suffix = { Text("/kWh") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_custom_rate_input")
                    )
                }

                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "2. Starter Appliances",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tap the devices in your home. You can scan stickers or fine-tune hours anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        onboardingStarters.chunked(2).forEach { rowChips ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowChips.forEach { starter ->
                                    val selected = selectedStarterIds.contains(starter.id)
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .defaultMinSize(minHeight = 68.dp)
                                            .bouncingClickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedStarterIds = if (selected) {
                                                    selectedStarterIds - starter.id
                                                } else {
                                                    selectedStarterIds + starter.id
                                                }
                                            }
                                            .testTag("onboarding_starter_${starter.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = starter.icon.drawableRes),
                                                contentDescription = null,
                                                tint = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = starter.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = starter.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "3. Verify with Meter Check",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Your electric meter tells the ground truth. Use Meter Check once a month to calibrate phantom standby loads.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_kuryentipid_logo),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Built for Philippine Homes",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Physics-calibrated • 100% offline capable",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OnboardingBullet(
                                title = "Scan or Estimate Any Appliance",
                                body = "Read rating stickers, DOE QR codes, brand model numbers, or estimate fixtures without stickers."
                            )
                            OnboardingBullet(
                                title = "Simulate Savings Before Changing Habits",
                                body = "Tap Tipid Simulator on the bill card to see how trimming AC or heater hours lowers your peso bill."
                            )
                            OnboardingBullet(
                                title = "Split Bills Fairly",
                                body = "Use Rates & Split for boarding houses or families sharing common appliances."
                            )
                        }
                    }
                }
            }

            // Bottom Navigation Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, extendedColors.border),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                    ) {
                        Text(
                            text = "Back",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Button(
                    onClick = {
                        if (step < 2) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            step += 1
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val parsedCustomRate = customRateText.toDoubleOrNull()
                            val chosenAppliances = onboardingStarters
                                .filter { selectedStarterIds.contains(it.id) }
                                .map { s ->
                                    ApplianceItem(
                                        id = "onb_${s.id}_${UUID.randomUUID().toString().take(4)}",
                                        name = s.label,
                                        watts = s.watts,
                                        quantity = s.quantity,
                                        hoursPerDay = s.hoursPerDay,
                                        daysPerWeek = 7,
                                        isInverter = s.isInverter,
                                        dutyCycle = 1.0,
                                        iconKey = s.icon.key,
                                        isEnabled = true,
                                        powerProfile = s.profile,
                                        usagePattern = UsagePattern.DailyAverage(
                                            hoursPerDay = s.hoursPerDay,
                                            daysPerWeek = 7
                                        )
                                    )
                                }
                            onFinish(
                                selectedPreset,
                                parsedCustomRate,
                                chosenAppliances.takeIf { it.isNotEmpty() }
                            )
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.5f)
                        .height(56.dp)
                        .testTag(if (step < 2) "onboarding_next_button" else "onboarding_finish_button")
                ) {
                    Text(
                        text = stringResource(
                            if (step < 2) R.string.onboarding_next else R.string.onboarding_finish
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingBullet(
    title: String,
    body: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
