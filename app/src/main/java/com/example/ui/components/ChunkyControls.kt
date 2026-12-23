package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalKuryenTipidColors

fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncing_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Clean monochrome ambient light-well backdrop that gives translucent Liquid Glass surfaces
 * authentic depth without rainbow blobs or noisy gradients.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extendedColors = LocalKuryenTipidColors.current
    val backdropBrush = remember(extendedColors.ambientWashTop, extendedColors.ambientWashBottom) {
        Brush.verticalGradient(
            0.0f to extendedColors.ambientWashTop,
            0.35f to extendedColors.ambientWashBottom,
            1.0f to extendedColors.ambientWashBottom
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropBrush),
        content = content
    )
}

/**
 * Chunky iOS 27 Liquid Glass card surface featuring translucent fill, crisp top-to-bottom
 * specular rim border, and soft floating ambient elevation.
 */
@Composable
fun ChunkyElevatedCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large, // 26.dp chunky squircle
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extendedColors = LocalKuryenTipidColors.current
    val rimBrush = remember(extendedColors.glassRimTop, extendedColors.glassRimBottom) {
        Brush.verticalGradient(
            listOf(extendedColors.glassRimTop, extendedColors.glassRimBottom)
        )
    }
    val containerColor = if (elevated) extendedColors.glassElevated else extendedColors.glassSurface
    val cardShadow = if (extendedColors.isDark) 0.dp else if (elevated) 10.dp else 6.dp

    val baseModifier = modifier
        .fillMaxWidth()
        .shadow(
            elevation = cardShadow,
            shape = shape,
            ambientColor = Color(0x16000000),
            spotColor = Color(0x1E000000),
            clip = false
        )
        .clip(shape)
        .background(containerColor)
        .border(BorderStroke(1.dp, rimBrush), shape)

    if (onClick != null) {
        Column(
            modifier = baseModifier.bouncingClickable(onClick = onClick),
            content = content
        )
    } else {
        Column(
            modifier = baseModifier,
            content = content
        )
    }
}

sealed class FloatingNavIcon {
    data class Vector(val selected: ImageVector, val unselected: ImageVector) : FloatingNavIcon()
    data class Drawable(val selectedRes: Int, val unselectedRes: Int) : FloatingNavIcon()
}

data class FloatingNavTabItem(
    val id: String,
    val label: String,
    val icon: FloatingNavIcon,
    val testTag: String
)

/**
 * Detached iOS 27 Liquid Glass floating pill navigation dock with a spring-sliding active capsule.
 */
@Composable
fun LiquidGlassFloatingNavBar(
    items: List<FloatingNavTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val clampedIndex = selectedIndex.coerceIn(0, items.lastIndex)

    val dockShape = RoundedCornerShape(30.dp)
    val capsuleShape = RoundedCornerShape(24.dp)
    val rimBrush = remember(extendedColors.glassRimTop, extendedColors.glassRimBottom) {
        Brush.verticalGradient(
            listOf(extendedColors.glassRimTop, extendedColors.glassRimBottom)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = if (extendedColors.isDark) 14.dp else 16.dp,
                    shape = dockShape,
                    ambientColor = Color(0x28000000),
                    spotColor = Color(0x33000000),
                    clip = false
                )
                .clip(dockShape)
                .background(extendedColors.glassDockSurface)
                .border(BorderStroke(1.dp, rimBrush), dockShape)
                .padding(5.dp)
                .testTag("liquid_glass_floating_nav_bar")
        ) {
            val slotWidth: Dp = maxWidth / items.size
            val capsuleOffset by animateDpAsState(
                targetValue = slotWidth * clampedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "floating_nav_capsule_offset"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                // Spring-sliding active capsule pill
                Box(
                    modifier = Modifier
                        .offset(x = capsuleOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .shadow(
                            elevation = if (extendedColors.isDark) 0.dp else 3.dp,
                            shape = capsuleShape,
                            clip = false
                        )
                        .clip(capsuleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == clampedIndex
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "floating_nav_item_color"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(capsuleShape)
                                .testTag(item.testTag)
                                .clickable(
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isSelected) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelect(index)
                                        }
                                    }
                                )
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            when (val icon = item.icon) {
                                is FloatingNavIcon.Drawable -> Icon(
                                    painter = painterResource(
                                        id = if (isSelected) icon.selectedRes else icon.unselectedRes
                                    ),
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                is FloatingNavIcon.Vector -> Icon(
                                    imageVector = if (isSelected) icon.selected else icon.unselected,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChunkySegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    optionTestTags: List<String> = emptyList()
) {
    if (options.isEmpty()) return
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current
    val clampedIndex = selectedIndex.coerceIn(0, options.lastIndex)

    val trackShape = RoundedCornerShape(16.dp)
    val thumbShape = RoundedCornerShape(12.dp)
    val thumbColor = if (extendedColors.isDark) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val selectedTextColor = if (extendedColors.isDark) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(extendedColors.segmentedTrack)
            .border(BorderStroke(0.75.dp, extendedColors.border), trackShape)
            .padding(4.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * clampedIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "segmented_thumb_offset"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Sliding solid thumb behind labels
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .shadow(
                        elevation = if (extendedColors.isDark) 0.dp else 3.dp,
                        shape = thumbShape,
                        clip = false
                    )
                    .clip(thumbShape)
                    .background(thumbColor)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                options.forEachIndexed { index, label ->
                    val isSelected = index == clampedIndex
                    val tag = optionTestTags.getOrNull(index)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(thumbShape)
                            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                            .clickable(
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(index)
                                    }
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) selectedTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChunkySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptionText: String? = null
) {
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current

    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else {
            extendedColors.switchUncheckedTrack
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "chunky_switch_track"
    )

    val thumbColor = if (checked && extendedColors.isDark) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        extendedColors.switchThumb
    }

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chunky_switch_thumb_offset"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
            .semantics {
                if (contentDescriptionText != null) {
                    contentDescription = contentDescriptionText
                }
            }
            .clickable(
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(trackColor),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(26.dp)
                    .shadow(elevation = 2.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

@Composable
fun OdometerText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) { height -> height / 3 } + fadeIn()) togetherWith
                (slideOutVertically { height -> -height / 3 } + fadeOut())
        },
        label = "odometer_text_transition"
    ) { targetText ->
        Text(
            text = targetText,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    }
}
