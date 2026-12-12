package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApplianceIcon
import com.example.data.ApplianceItem
import com.example.data.AppliancePresets
import com.example.data.HouseholdMember
import com.example.ui.Formatters
import com.example.ui.components.StepperControl
import com.example.ui.theme.LocalKuryenTipidColors
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddApplianceSheet(
    editingItem: ApplianceItem?,
    members: List<HouseholdMember>,
    onDismiss: () -> Unit,
    onSave: (ApplianceItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalKuryenTipidColors.current

    var name by remember(editingItem) { mutableStateOf(editingItem?.name ?: "") }
    var wattsText by remember(editingItem) {
        mutableStateOf(
            editingItem?.watts?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var quantity by remember(editingItem) { mutableIntStateOf(editingItem?.quantity ?: 1) }
    var hoursPerDay by remember(editingItem) { mutableDoubleStateOf(editingItem?.hoursPerDay ?: 4.0) }
    var daysPerWeek by remember(editingItem) { mutableIntStateOf(editingItem?.daysPerWeek ?: 7) }
    var isInverter by remember(editingItem) { mutableStateOf(editingItem?.isInverter ?: false) }
    var dutyCycle by remember(editingItem) { mutableDoubleStateOf(editingItem?.dutyCycle ?: 1.0) }
    var selectedIcon by remember(editingItem) {
        mutableStateOf(ApplianceIcon.fromKey(editingItem?.iconKey ?: ApplianceIcon.PLUG.key))
    }
    var assignedMemberId by remember(editingItem) { mutableStateOf(editingItem?.assignedMemberId) }

    var nameError by remember { mutableStateOf(false) }
    var wattsError by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (editingItem == null) R.string.sheet_add_appliance else R.string.sheet_edit_appliance
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_appliance_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (editingItem == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.quick_pick_presets),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppliancePresets.applianceCatalog.forEach { preset ->
                            Surface(
                                onClick = {
                                    name = preset.name
                                    wattsText = preset.defaultWatts.toInt().toString()
                                    hoursPerDay = preset.defaultHoursPerDay
                                    isInverter = preset.isInverter
                                    dutyCycle = preset.defaultDutyCycle
                                    selectedIcon = preset.icon
                                    nameError = false
                                    wattsError = false
                                },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extendedColors.border),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("preset_${preset.name}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = preset.icon.drawableRes),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${Formatters.watts(preset.defaultWatts)} • ${Formatters.hours(preset.defaultHoursPerDay)}/day",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = extendedColors.border)
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = false
                },
                label = { Text(stringResource(R.string.field_appliance_name)) },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.error_name_required)) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appliance_name_input")
            )

            OutlinedTextField(
                value = wattsText,
                onValueChange = { raw ->
                    wattsText = raw.filter { it.isDigit() || it == '.' }
                    wattsError = false
                },
                label = { Text(stringResource(R.string.field_wattage)) },
                isError = wattsError,
                supportingText = {
                    Text(
                        text = if (wattsError) {
                            stringResource(R.string.error_wattage_invalid)
                        } else {
                            stringResource(R.string.wattage_helper_caption)
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appliance_wattage_input")
            )

            // Quantity & Daily Hours Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.field_quantity),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StepperControl(
                    valueText = "×$quantity",
                    onDecrement = { if (quantity > 1) quantity -= 1 },
                    onIncrement = { if (quantity < 50) quantity += 1 },
                    decrementEnabled = quantity > 1,
                    incrementEnabled = quantity < 50,
                    decrementContentDescription = "Decrease quantity",
                    incrementContentDescription = "Increase quantity",
                    decrementTestTag = "sheet_qty_dec",
                    incrementTestTag = "sheet_qty_inc"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.field_hours_per_day),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StepperControl(
                    valueText = Formatters.hours(hoursPerDay),
                    onDecrement = {
                        hoursPerDay = (((hoursPerDay - 0.5).coerceAtLeast(0.5)) * 2.0).roundToInt() / 2.0
                    },
                    onIncrement = {
                        hoursPerDay = (((hoursPerDay + 0.5).coerceAtMost(24.0)) * 2.0).roundToInt() / 2.0
                    },
                    decrementEnabled = hoursPerDay > 0.5,
                    incrementEnabled = hoursPerDay < 24.0,
                    decrementContentDescription = stringResource(R.string.cd_decrease_hours),
                    incrementContentDescription = stringResource(R.string.cd_increase_hours),
                    decrementTestTag = "sheet_hours_dec",
                    incrementTestTag = "sheet_hours_inc"
                )
            }

            // Days per week selector (1-7)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_days_per_week),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..7).forEach { day ->
                        val selected = daysPerWeek == day
                        Surface(
                            onClick = { daysPerWeek = day },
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
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("days_per_week_$day")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "${day}d",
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

            // Inverter Compressor Toggle + Duty Cycle choices
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, extendedColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.field_inverter_toggle),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.field_inverter_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isInverter,
                            onCheckedChange = { checked ->
                                isInverter = checked
                                dutyCycle = if (checked) {
                                    if (dutyCycle < 0.99) dutyCycle else 0.65
                                } else {
                                    1.0
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("inverter_toggle")
                        )
                    }

                    if (isInverter) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                0.50 to "Ref (50%)",
                                0.65 to "AC (65%)",
                                0.80 to "Light (80%)"
                            ).forEach { (factor, label) ->
                                val selected = kotlin.math.abs(dutyCycle - factor) < 0.02
                                Surface(
                                    onClick = { dutyCycle = factor },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(1.dp, extendedColors.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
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

            // Icon Picker (10 monochrome vector icons)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_icon),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ApplianceIcon.entries.forEach { icon ->
                        val selected = selectedIcon == icon
                        Surface(
                            onClick = { selectedIcon = icon },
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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = icon.drawableRes),
                                    contentDescription = icon.label,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = icon.label,
                                    style = MaterialTheme.typography.bodySmall,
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

            // Bill Assignment (Shared vs. Member)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_bill_assignment),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isShared = assignedMemberId == null
                    AssignmentChip(
                        label = stringResource(R.string.badge_shared),
                        selected = isShared,
                        onClick = { assignedMemberId = null }
                    )
                    members.forEach { member ->
                        AssignmentChip(
                            label = member.name,
                            selected = assignedMemberId == member.id,
                            onClick = { assignedMemberId = member.id }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val parsedWatts = wattsText.toDoubleOrNull()
                    nameError = trimmedName.isEmpty()
                    wattsError = parsedWatts == null || parsedWatts <= 0.0

                    if (!nameError && !wattsError && parsedWatts != null) {
                        val effectiveDuty = if (isInverter) dutyCycle.coerceIn(0.3, 0.95) else {
                            if (editingItem != null && !editingItem.isInverter && editingItem.dutyCycle < 1.0) {
                                editingItem.dutyCycle
                            } else {
                                1.0
                            }
                        }
                        onSave(
                            ApplianceItem(
                                id = editingItem?.id ?: "app_${UUID.randomUUID().toString().take(8)}",
                                name = trimmedName,
                                watts = parsedWatts,
                                quantity = quantity,
                                hoursPerDay = hoursPerDay,
                                daysPerWeek = daysPerWeek,
                                isInverter = isInverter,
                                dutyCycle = effectiveDuty,
                                iconKey = selectedIcon.key,
                                assignedMemberId = assignedMemberId
                            )
                        )
                    }
                },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_appliance_button")
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (editingItem != null) {
                OutlinedButton(
                    onClick = { onDelete(editingItem.id) },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("delete_appliance_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_delete),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignmentChip(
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
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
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
