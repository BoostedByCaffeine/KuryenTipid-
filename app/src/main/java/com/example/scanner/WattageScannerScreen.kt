package com.example.scanner

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.ApplianceIcon
import com.example.data.ApplianceItem
import com.example.data.PowerProfile
import com.example.data.UsagePattern
import com.example.ui.Formatters
import com.example.ui.components.ChunkyElevatedCard
import com.example.ui.components.ChunkySwitch
import com.example.ui.components.bouncingClickable
import com.example.ui.theme.LocalKuryenTipidColors
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

private data class QuickScanPreset(
    val label: String,
    val name: String,
    val watts: Double,
    val iconKey: String,
    val inverter: Boolean,
    val profile: PowerProfile,
    val defaultHours: Double = 4.0,
    val prefersMinutes: Boolean = false
)

private val scannerQuickChips = listOf(
    QuickScanPreset(
        label = "Aircon",
        name = "Aircon (1.0HP Inverter)",
        watts = 800.0,
        iconKey = ApplianceIcon.WIND.key,
        inverter = true,
        profile = PowerProfile.InverterAircon(),
        defaultHours = 8.0
    ),
    QuickScanPreset(
        label = "Rice Cooker",
        name = "Rice Cooker",
        watts = 700.0,
        iconKey = ApplianceIcon.UTENSILS.key,
        inverter = false,
        profile = PowerProfile.TwoStageThermal(),
        defaultHours = 1.0
    ),
    QuickScanPreset(
        label = "Shower Heater",
        name = "Shower Water Heater",
        watts = 3500.0,
        iconKey = ApplianceIcon.DROPLETS.key,
        inverter = false,
        profile = PowerProfile.Steady(1.0),
        defaultHours = 0.25,
        prefersMinutes = true
    ),
    QuickScanPreset(
        label = "Stand Fan",
        name = "Stand / Desk Fan",
        watts = 65.0,
        iconKey = ApplianceIcon.FAN.key,
        inverter = false,
        profile = PowerProfile.Steady(0.85),
        defaultHours = 10.0
    )
)

@OptIn(ExperimentalGetImage::class)
@Composable
fun WattageScannerScreen(
    onClose: () -> Unit,
    onConfirmedCandidate: (ApplianceItem) -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var scanMode by remember { mutableStateOf(ScanMode.SPEC_LABEL) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var confirmedCandidate by remember { mutableStateOf<ScanConfirmationCandidate?>(null) }
    var showNoStickerEstimator by remember { mutableStateOf(false) }
    var showFallbackPill by remember { mutableStateOf(false) }

    val modelEntries = remember(context) { ModelNumberLookup.loadEntries(context) }
    val stabilizer = remember { ScannerStabilizer(requiredMatches = 2) }
    val scanModeRef = remember { mutableStateOf(scanMode) }
    val pausedRef = remember { AtomicBoolean(false) }

    // Slide up the No-Sticker fallback pill if nothing locks within 3.5 seconds
    LaunchedEffect(scanMode, confirmedCandidate, showNoStickerEstimator, hasCameraPermission) {
        if (confirmedCandidate != null || showNoStickerEstimator) {
            showFallbackPill = false
        } else if (!hasCameraPermission) {
            showFallbackPill = true
        } else {
            showFallbackPill = false
            delay(3500L)
            if (confirmedCandidate == null && !showNoStickerEstimator) {
                showFallbackPill = true
            }
        }
    }

    LaunchedEffect(scanMode) {
        scanModeRef.value = scanMode
        stabilizer.reset()
        statusMessage = null
    }

    LaunchedEffect(confirmedCandidate, showNoStickerEstimator) {
        val paused = confirmedCandidate != null || showNoStickerEstimator
        pausedRef.set(paused)
        if (confirmedCandidate != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (!paused) {
            stabilizer.reset()
        }
    }

    LaunchedEffect(torchEnabled, cameraRef) {
        cameraRef?.cameraControl?.enableTorch(torchEnabled)
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val textRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val applianceClassifier = remember { ApplianceClassifier(context) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
            runCatching { textRecognizer.close() }
            runCatching { barcodeScanner.close() }
            applianceClassifier.close()
            analysisExecutor.shutdown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .testTag("wattage_scanner_screen")
    ) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener(
                        {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }

                            val imageAnalysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            val analyzer = ThrottledAnalyzer(intervalMs = 500L) { imageProxy ->
                                if (pausedRef.get()) {
                                    imageProxy.close()
                                    return@ThrottledAnalyzer
                                }

                                when (scanModeRef.value) {
                                    ScanMode.SPEC_LABEL -> {
                                        val mediaImage = imageProxy.image
                                        if (mediaImage == null) {
                                            imageProxy.close()
                                            return@ThrottledAnalyzer
                                        }
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )

                                        barcodeScanner.process(inputImage)
                                            .addOnSuccessListener { barcodes ->
                                                val doeHit = barcodes.firstNotNullOfOrNull { barcode ->
                                                    barcode.rawValue?.let { WattageParser.parseDoeQr(it) }
                                                }
                                                if (doeHit != null && !pausedRef.get()) {
                                                    val watts = doeHit.watts ?: 120.0
                                                    val name = doeHit.suggestedName ?: "DOE Rated Appliance"
                                                    val (iconKey, profile) = WattageParser.inferIconAndProfile(name, watts, true)
                                                    pausedRef.set(true)
                                                    confirmedCandidate = ScanConfirmationCandidate(
                                                        suggestedName = name,
                                                        watts = watts,
                                                        sourceType = ScanSourceType.DOE_QR,
                                                        rawMatch = doeHit.rawPayload,
                                                        iconKey = iconKey,
                                                        supportsInverter = true,
                                                        isInverterDefault = true,
                                                        suggestedProfile = profile
                                                    )
                                                    imageProxy.close()
                                                    return@addOnSuccessListener
                                                }

                                                textRecognizer.process(inputImage)
                                                    .addOnSuccessListener { visionText ->
                                                        if (!pausedRef.get()) {
                                                            val parsed = WattageParser.extract(visionText.text)
                                                            if (parsed != null) {
                                                                val (locked, count) = stabilizer.submit(
                                                                    key = "ocr_${parsed.watts.toInt()}",
                                                                    watts = parsed.watts
                                                                )
                                                                if (locked) {
                                                                    pausedRef.set(true)
                                                                    statusMessage = "Locked ${Formatters.watts(parsed.watts)}"
                                                                    val (iconKey, profile) = WattageParser.inferIconAndProfile(
                                                                        "Scanned Appliance",
                                                                        parsed.watts,
                                                                        false
                                                                    )
                                                                    confirmedCandidate = ScanConfirmationCandidate(
                                                                        suggestedName = "Scanned Appliance",
                                                                        watts = parsed.watts,
                                                                        sourceType = ScanSourceType.RATING_PLATE,
                                                                        rawMatch = parsed.rawMatch,
                                                                        iconKey = iconKey,
                                                                        supportsInverter = true,
                                                                        isInverterDefault = false,
                                                                        suggestedProfile = profile
                                                                    )
                                                                } else {
                                                                    statusMessage = "Hold steady — verifying ${Formatters.watts(parsed.watts)} ($count/2)"
                                                                }
                                                            } else {
                                                                // Seamless fallback: try PH model lookup on spec text
                                                                val modelMatch = ModelNumberLookup.lookupInText(visionText.text, modelEntries)
                                                                if (modelMatch != null) {
                                                                    val (locked, count) = stabilizer.submit(
                                                                        key = "mdl_${modelMatch.rawMatch}",
                                                                        watts = modelMatch.watts
                                                                    )
                                                                    if (locked) {
                                                                        pausedRef.set(true)
                                                                        statusMessage = "Matched ${modelMatch.suggestedName}"
                                                                        confirmedCandidate = modelMatch
                                                                    } else {
                                                                        statusMessage = "Found ${modelMatch.rawMatch} — verifying ($count/2)"
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    .addOnCompleteListener {
                                                        imageProxy.close()
                                                    }
                                            }
                                            .addOnFailureListener {
                                                imageProxy.close()
                                            }
                                    }

                                    ScanMode.MODEL_NUMBER -> {
                                        val mediaImage = imageProxy.image
                                        if (mediaImage == null) {
                                            imageProxy.close()
                                            return@ThrottledAnalyzer
                                        }
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        textRecognizer.process(inputImage)
                                            .addOnSuccessListener { visionText ->
                                                if (!pausedRef.get()) {
                                                    val modelMatch = ModelNumberLookup.lookupInText(visionText.text, modelEntries)
                                                    if (modelMatch != null) {
                                                        val (locked, count) = stabilizer.submit(
                                                            key = "mdl_${modelMatch.rawMatch}",
                                                            watts = modelMatch.watts
                                                        )
                                                        if (locked) {
                                                            pausedRef.set(true)
                                                            statusMessage = "Matched ${modelMatch.suggestedName}"
                                                            confirmedCandidate = modelMatch
                                                        } else {
                                                            statusMessage = "Spotted ${modelMatch.rawMatch} — holding ($count/2)"
                                                        }
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    }

                                    ScanMode.APPLIANCE -> {
                                        val hit = applianceClassifier.classify(imageProxy)
                                        imageProxy.close()
                                        if (hit != null && !pausedRef.get()) {
                                            val (locked, count) = stabilizer.submit(
                                                key = "vis_${hit.entry.displayName}",
                                                watts = hit.entry.defaultWatts
                                            )
                                            if (locked) {
                                                pausedRef.set(true)
                                                statusMessage = "Detected ${hit.entry.displayName}"
                                                val (_, profile) = WattageParser.inferIconAndProfile(
                                                    hit.entry.displayName,
                                                    hit.entry.defaultWatts,
                                                    hit.entry.supportsInverter
                                                )
                                                confirmedCandidate = ScanConfirmationCandidate(
                                                    suggestedName = hit.entry.displayName,
                                                    watts = hit.entry.defaultWatts,
                                                    sourceType = ScanSourceType.VISUAL_ESTIMATE,
                                                    rawMatch = "${hit.matchedLabel} (${(hit.confidence * 100).toInt()}%)",
                                                    iconKey = hit.entry.iconKey,
                                                    supportsInverter = hit.entry.supportsInverter,
                                                    isInverterDefault = hit.entry.supportsInverter,
                                                    suggestedProfile = profile
                                                )
                                            } else {
                                                statusMessage = "Spotted ${hit.entry.displayName} — holding ($count/2)"
                                            }
                                        }
                                    }
                                }
                            }

                            imageAnalysis.setAnalyzer(analysisExecutor, analyzer)

                            runCatching {
                                cameraProvider.unbindAll()
                                cameraRef = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx)
                    )
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // Monochrome framing reticle overlay
            ScannerReticleOverlay(
                isWideLabel = scanMode != ScanMode.APPLIANCE,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Permission Denied / Prompt Fallback
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_scanner),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.scanner_permission_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.scanner_permission_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("scanner_grant_permission_button")
                ) {
                    Text(
                        text = stringResource(R.string.scanner_permission_grant),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Top Controls: Close + 3-Tier Mode Switcher + Torch Toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC111111)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scanner_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.scanner_cd_close),
                            tint = Color(0xFFFFFFFF)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (torchEnabled) Color(0xFFFFFFFF) else Color(0xCC111111)
                ) {
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        enabled = hasCameraPermission,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("scanner_torch_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            contentDescription = stringResource(R.string.scanner_cd_torch),
                            tint = if (torchEnabled) Color(0xFF000000) else Color(0xFFFFFFFF)
                        )
                    }
                }
            }

            // 3-Mode Chunky Switcher: Spec Label | Appliance | Model No.
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xD9111111),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ScannerModePill(
                        label = stringResource(R.string.scanner_mode_label),
                        selected = scanMode == ScanMode.SPEC_LABEL,
                        onClick = { scanMode = ScanMode.SPEC_LABEL },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scanner_mode_label")
                    )
                    ScannerModePill(
                        label = stringResource(R.string.scanner_mode_appliance),
                        selected = scanMode == ScanMode.APPLIANCE,
                        onClick = { scanMode = ScanMode.APPLIANCE },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scanner_mode_appliance")
                    )
                    ScannerModePill(
                        label = stringResource(R.string.scanner_mode_model),
                        selected = scanMode == ScanMode.MODEL_NUMBER,
                        onClick = { scanMode = ScanMode.MODEL_NUMBER },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scanner_mode_model")
                    )
                }
            }
        }

        // Bottom Guidance + Smart 3.5s No-Sticker Fallback Pill + Quick Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = showFallbackPill,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFFFFF),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .bouncingClickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showNoStickerEstimator = true
                        }
                        .testTag("scanner_no_sticker_fallback_pill")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.scanner_fallback_pill),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF000000),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xD9111111),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusMessage ?: stringResource(
                        when (scanMode) {
                            ScanMode.SPEC_LABEL -> R.string.scanner_hint_label
                            ScanMode.APPLIANCE -> R.string.scanner_hint_appliance
                            ScanMode.MODEL_NUMBER -> R.string.scanner_hint_model
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFFFFFF),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.scanner_quick_chips_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasCameraPermission) Color(0xFFD4D4D4) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scannerQuickChips.forEach { chip ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xE61C1C1E),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .bouncingClickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    confirmedCandidate = ScanConfirmationCandidate(
                                        suggestedName = chip.name,
                                        watts = chip.watts,
                                        sourceType = ScanSourceType.QUICK_PICK,
                                        rawMatch = "${Formatters.watts(chip.watts)} PH preset",
                                        iconKey = chip.iconKey,
                                        supportsInverter = true,
                                        isInverterDefault = chip.inverter,
                                        suggestedProfile = chip.profile,
                                        defaultHoursPerDay = chip.defaultHours,
                                        prefersMinutesInput = chip.prefersMinutes
                                    )
                                }
                                .testTag("scanner_quick_chip_${chip.label}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${chip.label} • ${Formatters.watts(chip.watts)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFFFFFF)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Guided No-Sticker Estimator Sheet
        if (showNoStickerEstimator) {
            NoStickerEstimatorSheet(
                onDismiss = { showNoStickerEstimator = false },
                onSelectCandidate = { guidedCandidate ->
                    showNoStickerEstimator = false
                    confirmedCandidate = guidedCandidate
                }
            )
        }

        // Confirmation Bottom Sheet
        confirmedCandidate?.let { candidate ->
            ScanConfirmationSheet(
                candidate = candidate,
                onRescan = {
                    confirmedCandidate = null
                    statusMessage = null
                },
                onContinue = { item ->
                    confirmedCandidate = null
                    onConfirmedCandidate(item)
                }
            )
        }
    }
}

@Composable
private fun ScannerModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFFFFFFFF) else Color.Transparent,
        modifier = modifier.defaultMinSize(minHeight = 44.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color(0xFF000000) else Color(0xFFD4D4D4),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScannerReticleOverlay(
    isWideLabel: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val boxWidth = if (isWideLabel) size.width * 0.82f else size.width * 0.72f
        val boxHeight = if (isWideLabel) size.height * 0.22f else size.width * 0.72f
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f
        val right = left + boxWidth
        val bottom = top + boxHeight
        val corner = 32.dp.toPx()
        val stroke = 3.dp.toPx()
        val color = Color(0xFFFFFFFF)

        // Top-left
        drawLine(color, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)
        drawLine(color, Offset(left, top), Offset(left, top + corner), stroke, StrokeCap.Round)
        // Top-right
        drawLine(color, Offset(right - corner, top), Offset(right, top), stroke, StrokeCap.Round)
        drawLine(color, Offset(right, top), Offset(right, top + corner), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(color, Offset(left, bottom - corner), Offset(left, bottom), stroke, StrokeCap.Round)
        drawLine(color, Offset(left, bottom), Offset(left + corner, bottom), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(color, Offset(right - corner, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
        drawLine(color, Offset(right, bottom - corner), Offset(right, bottom), stroke, StrokeCap.Round)
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanConfirmationSheet(
    candidate: ScanConfirmationCandidate,
    onRescan: () -> Unit,
    onContinue: (ApplianceItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalKuryenTipidColors.current
    val haptics = LocalHapticFeedback.current

    var name by remember(candidate) { mutableStateOf(candidate.suggestedName) }
    var wattsText by remember(candidate) {
        mutableStateOf(
            if (candidate.watts % 1.0 == 0.0) candidate.watts.toInt().toString()
            else candidate.watts.toString()
        )
    }
    var useInverterOrCycling by remember(candidate) { mutableStateOf(candidate.isInverterDefault) }
    var wattsError by remember { mutableStateOf(false) }

    val sourceBadgeText = when (candidate.sourceType) {
        ScanSourceType.RATING_PLATE -> stringResource(R.string.scanner_badge_rating_plate)
        ScanSourceType.DOE_QR -> stringResource(R.string.scanner_badge_doe_qr)
        ScanSourceType.VISUAL_ESTIMATE -> stringResource(R.string.scanner_badge_visual)
        ScanSourceType.MODEL_LOOKUP -> stringResource(R.string.scanner_badge_model_lookup)
        ScanSourceType.GUIDED_ESTIMATE -> stringResource(R.string.scanner_badge_guided)
        ScanSourceType.QUICK_PICK -> stringResource(R.string.scanner_badge_quick_pick)
    }

    ModalBottomSheet(
        onDismissRequest = onRescan,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.scanner_confirm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = extendedColors.accentLowContainer
                ) {
                    Text(
                        text = sourceBadgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = extendedColors.accentLow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (candidate.rawMatch.isNotBlank()) {
                Text(
                    text = "Matched: ${candidate.rawMatch}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_appliance_name)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scanner_confirm_name")
            )

            OutlinedTextField(
                value = wattsText,
                onValueChange = { raw ->
                    wattsText = raw.filter { it.isDigit() || it == '.' }
                    wattsError = false
                },
                label = { Text(stringResource(R.string.field_wattage)) },
                suffix = { Text("W") },
                isError = wattsError,
                supportingText = if (wattsError) {
                    { Text(stringResource(R.string.error_wattage_invalid)) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scanner_confirm_watts")
            )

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
                    ChunkySwitch(
                        checked = useInverterOrCycling,
                        onCheckedChange = { useInverterOrCycling = it }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRescan,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, extendedColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                ) {
                    Text(
                        text = stringResource(R.string.scanner_rescan),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Button(
                    onClick = {
                        val parsedWatts = wattsText.toDoubleOrNull()
                        if (parsedWatts == null || parsedWatts <= 0.0) {
                            wattsError = true
                            return@Button
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val finalName = name.trim().ifEmpty { candidate.suggestedName }
                        val (inferredIcon, inferredProfile) = WattageParser.inferIconAndProfile(
                            finalName,
                            parsedWatts,
                            useInverterOrCycling
                        )
                        val preserveCandidateProfile = (
                            candidate.sourceType == ScanSourceType.QUICK_PICK ||
                                candidate.sourceType == ScanSourceType.MODEL_LOOKUP ||
                                candidate.sourceType == ScanSourceType.GUIDED_ESTIMATE
                            ) && useInverterOrCycling == candidate.isInverterDefault
                        val finalProfile = if (preserveCandidateProfile) {
                            candidate.suggestedProfile
                        } else {
                            inferredProfile
                        }

                        onContinue(
                            ApplianceItem(
                                id = "scan_${UUID.randomUUID().toString().take(8)}",
                                name = finalName,
                                watts = parsedWatts,
                                quantity = 1,
                                hoursPerDay = candidate.defaultHoursPerDay,
                                daysPerWeek = 7,
                                isInverter = useInverterOrCycling,
                                dutyCycle = 1.0,
                                iconKey = if (candidate.iconKey != ApplianceIcon.PLUG.key) candidate.iconKey else inferredIcon,
                                isEnabled = true,
                                powerProfile = finalProfile,
                                usagePattern = UsagePattern.DailyAverage(
                                    hoursPerDay = candidate.defaultHoursPerDay,
                                    daysPerWeek = 7
                                ),
                                prefersMinutesInput = candidate.prefersMinutesInput
                            )
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(56.dp)
                        .testTag("scanner_continue_button")
                ) {
                    Text(
                        text = stringResource(R.string.scanner_add_to_estimator),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
