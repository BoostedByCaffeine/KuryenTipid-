package com.example.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ai.AiChatMessage
import com.example.ai.AiGuardrail
import com.example.ai.AiRepository
import com.example.ai.AiResult
import com.example.ai.GeminiHydrogenClient
import com.example.ai.HouseholdContextBuilder
import com.example.ai.OfflineFaqCatalog
import com.example.data.ApplianceItem
import com.example.ui.KuryenTipidUiState
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.ChunkySegmentedControl
import com.example.ui.components.bouncingClickable
import com.example.ui.theme.LocalKuryenTipidColors
import kotlinx.coroutines.launch

private val starterPrompts = listOf(
    "Why is my bill high?",
    "Ceiling fan watts?",
    "Shower heater watts?",
    "Explain True Rate"
)

private enum class AiBannerState {
    NONE,
    OFFLINE,
    NO_KEY,
    RATE_LIMITED,
    SERVER_ERROR,
    INVALID_KEY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpAndAiSheet(
    uiState: KuryenTipidUiState,
    onDismiss: () -> Unit,
    onAddSuggestedAppliance: (ApplianceItem) -> Unit,
    onReplayTutorial: () -> Unit,
    onSaveCustomApiKey: (String) -> Unit,
    aiRepository: AiRepository = remember { GeminiHydrogenClient() }
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val extendedColors = LocalKuryenTipidColors.current
    val coroutineScope = rememberCoroutineScope()

    // Opens on Ask AI tab first (index 0), with Offline FAQ beside it (index 1)
    var selectedTab by remember { mutableIntStateOf(0) }
    var isOffline by remember(context) { mutableStateOf(!isDeviceOnline(context)) }

    val customKey = uiState.customGeminiApiKey.trim()
    val bundledKey = BuildConfig.GEMINI_API_KEY.trim()
    val activeKey = customKey.ifEmpty { bundledKey }

    var showApiKeyPanel by remember { mutableStateOf(false) }
    var apiKeyDraft by remember(customKey) { mutableStateOf(customKey) }
    var revealApiKey by remember { mutableStateOf(false) }
    var lastErrorBanner by remember { mutableStateOf(AiBannerState.NONE) }

    val activeBanner: AiBannerState = when {
        isOffline -> AiBannerState.OFFLINE
        activeKey.isEmpty() -> AiBannerState.NO_KEY
        lastErrorBanner != AiBannerState.NONE -> lastErrorBanner
        else -> AiBannerState.NONE
    }

    val messages = remember {
        mutableStateListOf(
            AiChatMessage(
                isUser = false,
                text = "Hi! Ask me about appliance wattages, your current bill estimate, or Philippine electric billing rules. Tap any prompt below to get started.",
                isGreeting = true
            )
        )
    }
    var promptInput by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    val chatListState = rememberLazyListState()

    var faqSearchQuery by remember { mutableStateOf("") }
    var expandedFaqId by remember { mutableStateOf<String?>(OfflineFaqCatalog.entries.first().id) }

    val householdContextJson = remember(
        uiState.appliances,
        uiState.utilityName,
        uiState.billSummary,
        uiState.standbyLoadEnabled,
        uiState.meterComparison,
        uiState.monthlyComparison,
        uiState.meterHistory
    ) {
        HouseholdContextBuilder.buildJson(uiState)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            chatListState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun submitPrompt(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || isSending) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

        // Instant zero-token domain guardrail: strictly refuse coding & off-topic prompts
        AiGuardrail.checkPrompt(cleaned)?.let { refusal ->
            promptInput = ""
            messages.add(AiChatMessage(isUser = true, text = cleaned))
            messages.add(AiChatMessage(isUser = false, text = refusal))
            return
        }

        val onlineNow = isDeviceOnline(context)
        isOffline = !onlineNow
        if (!onlineNow) {
            lastErrorBanner = AiBannerState.OFFLINE
            return
        }
        if (activeKey.isEmpty()) {
            lastErrorBanner = AiBannerState.NO_KEY
            showApiKeyPanel = true
            return
        }

        val priorHistory = messages.toList()
        promptInput = ""
        lastErrorBanner = AiBannerState.NONE
        messages.add(AiChatMessage(isUser = true, text = cleaned))
        isSending = true

        coroutineScope.launch {
            when (
                val result = aiRepository.sendMessage(
                    apiKey = activeKey,
                    userMessage = cleaned,
                    householdContextJson = householdContextJson,
                    history = priorHistory
                )
            ) {
                is AiResult.Success -> {
                    messages.add(
                        AiChatMessage(
                            isUser = false,
                            text = result.text,
                            suggestedAction = result.suggestedAction
                        )
                    )
                }

                AiResult.MissingApiKey -> {
                    lastErrorBanner = AiBannerState.NO_KEY
                    showApiKeyPanel = true
                }

                AiResult.Offline -> {
                    isOffline = true
                    lastErrorBanner = AiBannerState.OFFLINE
                }

                AiResult.RateLimited -> {
                    lastErrorBanner = AiBannerState.RATE_LIMITED
                }

                is AiResult.InvalidApiKey -> {
                    lastErrorBanner = AiBannerState.INVALID_KEY
                }

                is AiResult.ServerUnavailable -> {
                    lastErrorBanner = AiBannerState.SERVER_ERROR
                }

                is AiResult.NetworkError -> {
                    messages.add(
                        AiChatMessage(
                            isUser = false,
                            text = result.detail ?: "Unable to reach Gemini right now. Please try again or check the Offline FAQ tab."
                        )
                    )
                }
            }
            isSending = false
        }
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
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("ai_header_orb_avatar")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_ai_orb),
                            contentDescription = stringResource(R.string.ai_avatar_cd),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.help_ai_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Electricity & Philippine Bill Specialist",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ChunkySegmentedControl(
                options = listOf(
                    stringResource(R.string.help_tab_ask_ai),
                    stringResource(R.string.help_tab_faq)
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                optionTestTags = listOf("help_ai_tab_chat", "help_ai_tab_faq")
            )

            if (selectedTab == 0) {
                // Collapsible "API Key Settings (Optional)" BYOK row
                val keyStatusLabel = when {
                    customKey.isNotEmpty() -> stringResource(R.string.ai_key_status_custom)
                    bundledKey.isNotEmpty() -> stringResource(R.string.ai_key_status_bundled)
                    else -> stringResource(R.string.ai_key_status_none)
                }

                ChunkyElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .bouncingClickable { showApiKeyPanel = !showApiKeyPanel }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("ai_api_key_settings_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_api_key_settings_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = keyStatusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Icon(
                                    imageVector = if (showApiKeyPanel) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = showApiKeyPanel) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
                                    .padding(bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ai_api_key_settings_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    label = { Text(stringResource(R.string.ai_api_key_field_label)) },
                                    singleLine = true,
                                    visualTransformation = if (revealApiKey) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { revealApiKey = !revealApiKey }) {
                                            Icon(
                                                imageVector = if (revealApiKey) {
                                                    Icons.Outlined.VisibilityOff
                                                } else {
                                                    Icons.Outlined.Visibility
                                                },
                                                contentDescription = "Toggle key visibility"
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_api_key_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            apiKeyDraft = ""
                                            onSaveCustomApiKey("")
                                            lastErrorBanner = AiBannerState.NONE
                                        },
                                        enabled = customKey.isNotEmpty() || apiKeyDraft.isNotEmpty(),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, extendedColors.border),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("ai_api_key_clear_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ai_api_key_clear),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSaveCustomApiKey(apiKeyDraft)
                                            lastErrorBanner = AiBannerState.NONE
                                            showApiKeyPanel = false
                                        },
                                        enabled = apiKeyDraft.trim().isNotEmpty(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .height(48.dp)
                                            .testTag("ai_api_key_save_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ai_api_key_save),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Monochrome Status Banner for Offline, Missing Key, Rate Limit (429), 5xx, or Invalid Key
                if (activeBanner != AiBannerState.NONE) {
                    val bannerMessage = when (activeBanner) {
                        AiBannerState.OFFLINE -> stringResource(R.string.ai_offline_banner)
                        AiBannerState.NO_KEY -> stringResource(R.string.ai_banner_no_key)
                        AiBannerState.RATE_LIMITED -> stringResource(R.string.ai_banner_rate_limited)
                        AiBannerState.SERVER_ERROR -> stringResource(R.string.ai_banner_server_error)
                        AiBannerState.INVALID_KEY -> stringResource(R.string.ai_banner_invalid_key)
                        AiBannerState.NONE -> ""
                    }
                    val bannerIcon = if (activeBanner == AiBannerState.OFFLINE) {
                        Icons.Outlined.CloudOff
                    } else {
                        Icons.Outlined.Info
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extendedColors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_status_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = bannerIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bannerMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activeBanner != AiBannerState.OFFLINE) {
                                    TextButton(
                                        onClick = { showApiKeyPanel = true },
                                        modifier = Modifier.testTag("ai_banner_set_key_action")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ai_banner_action_key),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { selectedTab = 1 },
                                    modifier = Modifier.testTag("ai_banner_open_faq_action")
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_banner_action_faq),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Suggested starter prompt chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    starterPrompts.forEach { prompt ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .bouncingClickable { submitPrompt(prompt) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Chat Thread
                LazyColumn(
                    state = chatListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Top
                        ) {
                            if (!msg.isUser) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 2.dp, end = 8.dp)
                                        .size(30.dp)
                                        .testTag("ai_message_orb_avatar")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ai_orb),
                                            contentDescription = stringResource(R.string.ai_avatar_cd),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = if (msg.isUser) null else BorderStroke(1.dp, extendedColors.border),
                                modifier = Modifier.fillMaxWidth(if (msg.isUser) 0.84f else 0.88f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (msg.isUser) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )

                                    msg.suggestedAction?.let { action ->
                                        Button(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onAddSuggestedAppliance(action.toApplianceItem())
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("ai_suggested_add_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text(
                                                text = action.buttonLabel,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isSending) {
                        item(key = "typing") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_ai_orb),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, extendedColors.border)
                                ) {
                                    Text(
                                        text = "Thinking…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Input bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        placeholder = { Text(stringResource(R.string.ai_input_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        IconButton(
                            onClick = { submitPrompt(promptInput) },
                            enabled = promptInput.isNotBlank() && !isSending,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("ai_chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send question",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            } else {
                // Offline FAQ Tab (always 100% available without key or network)
                OutlinedTextField(
                    value = faqSearchQuery,
                    onValueChange = { faqSearchQuery = it },
                    placeholder = { Text(stringResource(R.string.help_search_faq_hint)) },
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
                        .testTag("faq_search_input")
                )

                val filteredFaqs = remember(faqSearchQuery) {
                    OfflineFaqCatalog.search(faqSearchQuery)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredFaqs, key = { it.id }) { faq ->
                        val expanded = expandedFaqId == faq.id
                        ChunkyElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncingClickable {
                                    expandedFaqId = if (expanded) null else faq.id
                                }
                                .testTag("faq_item_${faq.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = faq.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = faq.question,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Icon(
                                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        text = faq.answer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item(key = "replay_tutorial_footer") {
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onReplayTutorial()
                            },
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, extendedColors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("faq_replay_tutorial_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Replay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.help_replay_tutorial),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isDeviceOnline(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching true
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)
}
