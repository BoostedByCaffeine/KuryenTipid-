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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.ui.theme.LocalKuryenTipidColors
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private data class QuickScanPreset(
    val label: String,
    val name: String,
    val watts: Double,
    val iconKey: String,
    val inverter: Boolean,
    val profile: PowerProfile
)

private val scannerQuickChips = listOf(
    QuickScanPreset(
        label = "Aircon",
        name = "Aircon (1.0HP Inverter)",
        watts = 800.0,
        iconKey = ApplianceIcon.WIND.key,
        inverter = true,
        profile = PowerProfile.InverterAircon()
    ),
    QuickScanPreset(
        label = "Rice Cooker",
        name = "Rice Cooker",
        watts = 700.0,
        iconKey = ApplianceIcon.UTENSILS.key,
        inverter = false,
        profile = PowerProfile.TwoStageThermal()
    ),
    QuickScanPreset(
        label = "Kettle",
        name = "Electric Kettle",
        watts = 1500.0,
        iconKey = ApplianceIcon.DROPLETS.key,
        inverter = false,
        profile = PowerProfile.Steady(1.0)
    ),
    QuickScanPreset(
        label = "Stand Fan",
        name = "Stand / Desk Fan",
        watts = 65.0,
        iconKey = ApplianceIcon.FAN.key,
        inverter = false,
        profile = PowerProfile.Steady(0.85)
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
    val extendedColors = LocalKuryenTipidColors.current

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

    val stabilizer = remember { ScannerStabilizer(requiredMatches = 2) }
    val scanModeRef = remember { mutableStateOf(scanMode) }
    val pausedRef = remember { AtomicBoolean(false) }

    LaunchedEffect(scanMode) {
        scanModeRef.value = scanMode
        stabilizer.reset()
        statusMessage = null
    }

    LaunchedEffect(confirmedCandidate) {
        pausedRef.set(confirmedCandidate != null)
        if (confirmedCandidate == null) {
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
            .background(Color(0xFF0A0A0A))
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
                isLabelMode = scanMode == ScanMode.SPEC_LABEL,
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
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("scanner_grant_permission_button")
                ) {
                    Text(
                        text = stringResource(R.string.scanner_permission_grant),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Top Controls: Close + Mode Switcher + Torch Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xCC0A0A0A),
                border = BorderStroke(1.dp, Color(0xFF333333))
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
                        tint = Color(0xFFFAFAFA)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xCC0A0A0A),
                border = BorderStroke(1.dp, Color(0xFF333333))
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ScannerModePill(
                        label = stringResource(R.string.scanner_mode_label),
                        selected = scanMode == ScanMode.SPEC_LABEL,
                        onClick = { scanMode = ScanMode.SPEC_LABEL },
                        modifier = Modifier.testTag("scanner_mode_label")
                    )
                    ScannerModePill(
                        label = stringResource(R.string.scanner_mode_appliance),
                        selected = scanMode == ScanMode.APPLIANCE,
                        onClick = { scanMode = ScanMode.APPLIANCE },
                        modifier = Modifier.testTag("scanner_mode_appliance")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (torchEnabled) Color(0xFFFAFAFA) else Color(0xCC0A0A0A),
                border = BorderStroke(1.dp, Color(0xFF333333))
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
                        tint = if (torchEnabled) Color(0xFF0A0A0A) else Color(0xFFFAFAFA)
                    )
                }
            }
        }

        // Bottom Guidance + 1-Tap Quick Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = Color(0xD90A0A0A),
                border = BorderStroke(1.dp, Color(0xFF333333)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusMessage ?: stringResource(
                        if (scanMode == ScanMode.SPEC_LABEL) R.string.scanner_hint_label
                        else R.string.scanner_hint_appliance
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFAFAFA),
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
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                confirmedCandidate = ScanConfirmationCandidate(
                                    suggestedName = chip.name,
                                    watts = chip.watts,
                                    sourceType = ScanSourceType.QUICK_PICK,
                                    rawMatch = "${Formatters.watts(chip.watts)} PH preset",
                                    iconKey = chip.iconKey,
                                    supportsInverter = true,
                                    isInverterDefault = chip.inverter,
                                    suggestedProfile = chip.profile
                                )
                            },
                            shape = MaterialTheme.shapes.small,
                            color = Color(0xE6141414),
                            border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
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
                                    color = Color(0xFFFAFAFA)
                                )
                            }
                        }
                    }
                }
            }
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
        shape = RoundedCornerShape(8.dp),
        color = if (selected) Color(0xFFFAFAFA) else Color.Transparent,
        modifier = modifier.defaultMinSize(minHeight = 44.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color(0xFF0A0A0A) else Color(0xFFD4D4D4)
            )
        }
    }
}

@Composable
private fun ScannerReticleOverlay(
    isLabelMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val boxWidth = if (isLabelMode) size.width * 0.80f else size.width * 0.72f
        val boxHeight = if (isLabelMode) size.height * 0.24f else size.width * 0.72f
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f
        val right = left + boxWidth
        val bottom = top + boxHeight
        val corner = 32.dp.toPx()
        val stroke = 2.5.dp.toPx()
        val color = Color(0xFFFAFAFA)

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
        ScanSourceType.QUICK_PICK -> stringResource(R.string.scanner_badge_quick_pick)
    }

    ModalBottomSheet(
        onDismissRequest = onRescan,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = extendedColors.accentLowContainer
                ) {
                    Text(
                        text = sourceBadgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = extendedColors.accentLow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scanner_confirm_watts")
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, extendedColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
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
                        checked = useInverterOrCycling,
                        onCheckedChange = { useInverterOrCycling = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRescan,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extendedColors.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text(
                        text = stringResource(R.string.scanner_rescan),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = {
                        val parsedWatts = wattsText.toDoubleOrNull()
                        if (parsedWatts == null || parsedWatts <= 0.0) {
                            wattsError = true
                            return@Button
                        }
                        val finalName = name.trim().ifEmpty { candidate.suggestedName }
                        val (inferredIcon, inferredProfile) = WattageParser.inferIconAndProfile(
                            finalName,
                            parsedWatts,
                            useInverterOrCycling
                        )
                        val finalProfile = if (
                            candidate.sourceType == ScanSourceType.QUICK_PICK &&
                            useInverterOrCycling == candidate.isInverterDefault
                        ) {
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
                                hoursPerDay = 4.0,
                                daysPerWeek = 7,
                                isInverter = useInverterOrCycling,
                                dutyCycle = 1.0,
                                iconKey = if (candidate.iconKey != ApplianceIcon.PLUG.key) candidate.iconKey else inferredIcon,
                                isEnabled = true,
                                powerProfile = finalProfile,
                                usagePattern = UsagePattern.DailyAverage(hoursPerDay = 4.0, daysPerWeek = 7)
                            )
                        )
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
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
