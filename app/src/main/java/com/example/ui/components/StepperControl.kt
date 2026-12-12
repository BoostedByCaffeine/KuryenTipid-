package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalKuryenTipidColors

/**
 * Unified chunky iOS-style pill stepper housing fixed 44.dp square - and + controls
 * and a tappable center value readout inside a cohesive capsule.
 */
@Composable
fun StepperControl(
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementContentDescription: String,
    incrementContentDescription: String,
    modifier: Modifier = Modifier,
    decrementEnabled: Boolean = true,
    incrementEnabled: Boolean = true,
    onValueClick: (() -> Unit)? = null,
    valueTestTag: String = "stepper_value",
    decrementTestTag: String = "stepper_decrement",
    incrementTestTag: String = "stepper_increment"
) {
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(16.dp)
    val buttonShape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(extendedColors.segmentedTrack)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Fixed 44.dp chunky square Decrement button
        Surface(
            shape = buttonShape,
            color = if (decrementEnabled) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
            },
            modifier = Modifier
                .size(44.dp)
                .clip(buttonShape)
                .bouncingClickable(enabled = decrementEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDecrement()
                }
                .testTag(decrementTestTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = decrementContentDescription,
                    tint = if (decrementEnabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Center value readout (tappable for exact manual entry when onValueClick != null)
        if (onValueClick != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 68.dp, minHeight = 44.dp)
                    .clip(buttonShape)
                    .bouncingClickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onValueClick()
                    }
                    .padding(horizontal = 10.dp)
                    .testTag(valueTestTag),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(min = 44.dp)
                    .padding(horizontal = 8.dp)
                    .testTag(valueTestTag)
            )
        }

        // Fixed 44.dp chunky square Increment button
        Surface(
            shape = buttonShape,
            color = if (incrementEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
            },
            modifier = Modifier
                .size(44.dp)
                .clip(buttonShape)
                .bouncingClickable(enabled = incrementEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrement()
                }
                .testTag(incrementTestTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = incrementContentDescription,
                    tint = if (incrementEnabled) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
