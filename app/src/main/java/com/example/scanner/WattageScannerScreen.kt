package com.example.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ai.GeminiHydrogenClient
import com.example.ai.VisionScanResult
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
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        name = "Instant Shower Water Heater",
        watts = 3500.0,
        iconKey = ApplianceIcon.DROPLETS.key,
        inverter = false,
        profile = PowerProfile.Steady(1.0),
        defaultHours = 0.25,
        prefersMinutes = true
    ),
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
        label = "Air Fryer",
        name = "Air Fryer",
        watts = 1400.0,
        iconKey = ApplianceIcon.UTENSILS.key,
        inverter = false,
        profile = PowerProfile.ThermostatCycling(0.65),
        defaultHours = 0.5,
        prefersMinutes = true
    ),
    QuickScanPreset(
        label = "Kettle",
        name = "Electric Kettle",
        watts = 1500.0,
        iconKey = ApplianceIcon.DROPLETS.key,
        inverter = false,
        profile = PowerProfile.Steady(1.0),
        defaultHours = 0.25,
        prefersMinutes = true
    ),
    QuickScanPreset(
        label = "LED Bulb",
        name = "LED Light Bulb",
        watts = 9.0,
        iconKey = ApplianceIcon.LIGHTBULB.key,
        inverter = false,
        profile = PowerProfile.Steady(1.0),
        defaultHours = 6.0
    ),
    QuickScanPreset(
        label = "Stand Fan",
        name = "Stand / Desk Fan",
        watts = 65.0,
        iconKey = ApplianceIcon.FAN.key,
        inverter = false,
        profile = PowerProfile.Steady(0.85),
        defaultHours = 10.0
    ),
    QuickScanPreset(
        label = "Induction",
        name = "Induction Cooker",
        watts = 1800.0,
        iconKey = ApplianceIcon.UTENSILS.key,
        inverter = false,
        profile = PowerProfile.ThermostatCycling(0.70),
        defaultHours = 1.0,
        prefersMinutes = true
    )
)

@OptIn(ExperimentalGetImage::class)
@Composable
fun WattageScannerScreen(
    activeGeminiApiKey: String = "",
    onClose: () -> Unit,
    onConfirmedCandidate: (ApplianceItem) -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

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
    var selectedZoom by remember { mutableFloatStateOf(1f) }
    // Exposure steps: -1 (anti-glare), 0 (auto), +1 (bright)
    var exposureMode by remember { mutableIntStateOf(0) }
    var focusRingPoint by remember { mutableStateOf<Offset?>(null) }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isProcessingCapture by remember { mutableStateOf(false) }
    var confirmedCandidate by remember { mutableStateOf<ScanConfirmationCandidate?>(null) }
    var showNoStickerEstimator by remember { mutableStateOf(false) }
    var showFallbackPill by remember { mutableStateOf(false) }

    val modelEntries = remember(context) { ModelNumberLookup.loadEntries(context) }
    val stabilizer = remember { ScannerStabilizer(requiredMatches = 2) }
    val scanModeRef = remember { mutableStateOf(scanMode) }
    val pausedRef = remember { AtomicBoolean(false) }
    val visionClient = remember { GeminiHydrogenClient() }

    // Slide up the No-Sticker / All-24 fallback pill if nothing locks within 3 seconds
    LaunchedEffect(scanMode, confirmedCandidate, showNoStickerEstimator, hasCameraPermission) {
        if (confirmedCandidate != null || showNoStickerEstimator) {
            showFallbackPill = false
        } else if (!hasCameraPermission) {
            showFallbackPill = true
        } else {
            showFallbackPill = false
            delay(3000L)
            if (confirmedCandidate == null && !showNoStickerEstimator) {
                showFallbackPill = true
            }
        }
    }

    // Auto-clear focus indicator after 1.1s
    LaunchedEffect(focusRingPoint) {
        if (focusRingPoint != null) {
            delay(1100L)
            focusRingPoint = null
        }
    }

    LaunchedEffect(scanMode) {
        scanModeRef.value = scanMode
        stabilizer.reset()
        statusMessage = null
        // Default to 2x macro zoom when switching to Spec Label for sharper small print
        if (scanMode == ScanMode.SPEC_LABEL && selectedZoom == 1f) {
            selectedZoom = 2f
        } else if (scanMode == ScanMode.APPLIANCE && selectedZoom > 1.5f) {
            selectedZoom = 1f
        }
    }

    LaunchedEffect(confirmedCandidate, showNoStickerEstimator, isProcessingCapture) {
        val paused = confirmedCandidate != null || showNoStickerEstimator || isProcessingCapture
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

    LaunchedEffect(selectedZoom, cameraRef) {
        val cam = cameraRef ?: return@LaunchedEffect
        val maxZoom = cam.cameraInfo.zoomState.value?.maxZoomRatio ?: 3f
        val minZoom = cam.cameraInfo.zoomState.value?.minZoomRatio ?: 1f
        cam.cameraControl.setZoomRatio(selectedZoom.coerceIn(minZoom, maxZoom))
    }

    LaunchedEffect(exposureMode, cameraRef) {
        val cam = cameraRef ?: return@LaunchedEffect
        val state = cam.cameraInfo.exposureState
        if (state.isExposureCompensationSupported) {
            val range = state.exposureCompensationRange
            val targetIndex = when {
                exposureMode < 0 -> (range.lower / 2).coerceIn(range.lower, 0)
                exposureMode > 0 -> (range.upper / 2).coerceIn(0, range.upper)
                else -> 0
            }
            cam.cameraControl.setExposureCompensationIndex(targetIndex)
        }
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

    fun triggerHdOfflineCapture() {
        val capture = imageCaptureRef ?: return
        if (isProcessingCapture) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        isProcessingCapture = true
        statusMessage = "Capturing HD frame & boosting contrast…"

        capture.takePicture(
            analysisExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val modeAtCapture = scanModeRef.value
                    coroutineScope.launch {
                        try {
                            val enhancedBitmap = withContext(Dispatchers.Default) {
                                val raw = imageProxyToRotatedBitmap(image)
                                val cropped = cropReticleRegion(
                                    source = raw,
                                    isWideLabel = modeAtCapture != ScanMode.APPLIANCE
                                )
                                if (cropped !== raw) raw.recycle()
                                if (modeAtCapture == ScanMode.APPLIANCE) {
                                    cropped
                                } else {
                                    val boosted = enhanceSpecLabelContrast(cropped)
                                    cropped.recycle()
                                    boosted
                                }
                            }
                            image.close()

                            if (modeAtCapture == ScanMode.APPLIANCE) {
                                // Dual-pass offline: visual classifier + front-panel OCR
                                val visualHit = withContext(Dispatchers.Default) {
                                    applianceClassifier.classifyBitmap(enhancedBitmap)
                                }
                                if (visualHit != null) {
                                    val (_, profile) = WattageParser.inferIconAndProfile(
                                        visualHit.entry.displayName,
                                        visualHit.entry.defaultWatts,
                                        visualHit.entry.supportsInverter
                                    )
                                    confirmedCandidate = ScanConfirmationCandidate(
                                        suggestedName = visualHit.entry.displayName,
                                        watts = visualHit.entry.defaultWatts,
                                        sourceType = ScanSourceType.VISUAL_ESTIMATE,
                                        rawMatch = "${visualHit.matchedLabel} (${(visualHit.confidence * 100).toInt()}%)",
                                        iconKey = visualHit.entry.iconKey,
                                        supportsInverter = visualHit.entry.supportsInverter,
                                        isInverterDefault = visualHit.entry.supportsInverter,
                                        suggestedProfile = profile
                                    )
                                    enhancedBitmap.recycle()
                                    isProcessingCapture = false
                                    return@launch
                                }

                                val inputImg = InputImage.fromBitmap(enhancedBitmap, 0)
                                textRecognizer.process(inputImg)
                                    .addOnSuccessListener { visionText ->
                                        val panelHit = FrontPanelApplianceMatcher.matchText(visionText.text)
                                            ?: ModelNumberLookup.lookupInText(visionText.text, modelEntries)
                                        if (panelHit != null) {
                                            confirmedCandidate = panelHit
                                            statusMessage = "Detected ${panelHit.suggestedName}"
                                        } else {
                                            statusMessage = "Not recognized offline — try AI Vision Snap or Estimate by Type"
                                            showFallbackPill = true
                                        }
                                    }
                                    .addOnFailureListener {
                                        statusMessage = "HD scan failed — try AI Vision Snap or Estimate by Type"
                                        showFallbackPill = true
                                    }
                                    .addOnCompleteListener {
                                        enhancedBitmap.recycle()
                                        isProcessingCapture = false
                                    }
                            } else {
                                val inputImg = InputImage.fromBitmap(enhancedBitmap, 0)
                                textRecognizer.process(inputImg)
                                    .addOnSuccessListener { visionText ->
                                        val parsed = WattageParser.extract(visionText.text)
                                        if (parsed != null) {
                                            val panelHint = FrontPanelApplianceMatcher.matchText(visionText.text)
                                            val suggestedName = panelHint?.suggestedName ?: "Scanned Appliance"
                                            val (iconKey, profile) = WattageParser.inferIconAndProfile(
                                                suggestedName,
                                                parsed.watts,
                                                panelHint?.isInverterDefault ?: false
                                            )
                                            confirmedCandidate = ScanConfirmationCandidate(
                                                suggestedName = suggestedName,
                                                watts = parsed.watts,
                                                sourceType = ScanSourceType.RATING_PLATE,
                                                rawMatch = "HD OCR: ${parsed.rawMatch}",
                                                iconKey = panelHint?.iconKey ?: iconKey,
                                                supportsInverter = true,
                                                isInverterDefault = panelHint?.isInverterDefault ?: false,
                                                suggestedProfile = panelHint?.suggestedProfile ?: profile,
                                                defaultHoursPerDay = panelHint?.defaultHoursPerDay ?: 4.0,
                                                prefersMinutesInput = panelHint?.prefersMinutesInput ?: false
                                            )
                                            statusMessage = "Locked ${Formatters.watts(parsed.watts)}"
                                        } else {
                                            val modelHit = ModelNumberLookup.lookupInText(visionText.text, modelEntries)
                                            if (modelHit != null) {
                                                confirmedCandidate = modelHit
                                                statusMessage = "Matched ${modelHit.suggestedName}"
                                            } else {
                                                statusMessage = "Label text unclear — try 3× zoom, EV -1 glare cut, or AI Vision Snap"
                                                showFallbackPill = true
                                            }
                                        }
                                    }
                                    .addOnFailureListener {
                                        statusMessage = "HD OCR failed — try AI Vision Snap"
                                        showFallbackPill = true
                                    }
                                    .addOnCompleteListener {
                                        enhancedBitmap.recycle()
                                        isProcessingCapture = false
                                    }
                            }
                        } catch (_: Exception) {
                            runCatching { image.close() }
                            statusMessage = "Capture failed — please try again"
                            isProcessingCapture = false
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    coroutineScope.launch {
                        statusMessage = "Camera busy — please tap HD Scan again"
                        isProcessingCapture = false
                    }
                }
            }
        )
    }

    fun triggerGeminiVisionSnap() {
        val capture = imageCaptureRef ?: return
        if (isProcessingCapture) return
        val key = activeGeminiApiKey.trim()
        if (key.isEmpty()) {
            statusMessage = "Add a Gemini API key in Ask AI → API Key Settings to enable AI Vision Snap."
            showFallbackPill = true
            return
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        isProcessingCapture = true
        statusMessage = "Analyzing with Gemini Vision…"

        capture.takePicture(
            analysisExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val modeAtCapture = scanModeRef.value
                    coroutineScope.launch {
                        try {
                            val jpegBytes = withContext(Dispatchers.Default) {
                                val raw = imageProxyToRotatedBitmap(image)
                                val cropped = if (modeAtCapture == ScanMode.SPEC_LABEL) {
                                    cropReticleRegion(raw, isWideLabel = true)
                                } else {
                                    raw
                                }
                                if (cropped !== raw) raw.recycle()
                                val scaled = scaleDownMaxDimension(cropped, maxDim = 1024)
                                if (scaled !== cropped) cropped.recycle()
                                val out = ByteArrayOutputStream()
                                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                                scaled.recycle()
                                out.toByteArray()
                            }
                            image.close()

                            when (
                                val visionResult = visionClient.analyzeApplianceImage(
                                    apiKey = key,
                                    jpegBytes = jpegBytes,
                                    scanMode = modeAtCapture
                                )
                            ) {
                                is VisionScanResult.Success -> {
                                    confirmedCandidate = visionResult.candidate
                                    statusMessage = "AI Vision identified ${visionResult.candidate.suggestedName}"
                                }
                                VisionScanResult.MissingApiKey -> {
                                    statusMessage = "Set a Gemini API key in Ask AI to use AI Vision Snap."
                                }
                                VisionScanResult.Offline -> {
                                    statusMessage = "Offline — use HD Scan or Estimate by Type (All 24 catalog)."
                                    showFallbackPill = true
                                }
                                VisionScanResult.RateLimited -> {
                                    statusMessage = "AI Vision rate-limited (HTTP 429). Try HD Scan or paste your own key in Ask AI."
                                    showFallbackPill = true
                                }
                                is VisionScanResult.Error -> {
                                    statusMessage = visionResult.message
                                    showFallbackPill = true
                                }
                            }
                        } catch (_: Exception) {
                            runCatching { image.close() }
                            statusMessage = "Could not process photo for AI Vision."
                        } finally {
                            isProcessingCapture = false
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    coroutineScope.launch {
                        statusMessage = "Camera capture error — try again."
                        isProcessingCapture = false
                    }
                }
            }
        )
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
                    previewViewRef = previewView
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener(
                        {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }

                            val hdResolutionSelector = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(1280, 720),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()

                            val imageAnalysis = ImageAnalysis.Builder()
                                .setResolutionSelector(hdResolutionSelector)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            val imageCapture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                            imageCaptureRef = imageCapture

                            val analyzer = ThrottledAnalyzer(intervalMs = 450L) { imageProxy ->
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
                                                                    val panelHint = FrontPanelApplianceMatcher.matchText(visionText.text)
                                                                    val suggestedName = panelHint?.suggestedName ?: "Scanned Appliance"
                                                                    statusMessage = "Locked ${Formatters.watts(parsed.watts)}"
                                                                    val (iconKey, profile) = WattageParser.inferIconAndProfile(
                                                                        suggestedName,
                                                                        parsed.watts,
                                                                        panelHint?.isInverterDefault ?: false
                                                                    )
                                                                    confirmedCandidate = ScanConfirmationCandidate(
                                                                        suggestedName = suggestedName,
                                                                        watts = parsed.watts,
                                                                        sourceType = ScanSourceType.RATING_PLATE,
                                                                        rawMatch = parsed.rawMatch,
                                                                        iconKey = panelHint?.iconKey ?: iconKey,
                                                                        supportsInverter = true,
                                                                        isInverterDefault = panelHint?.isInverterDefault ?: false,
                                                                        suggestedProfile = panelHint?.suggestedProfile ?: profile,
                                                                        defaultHoursPerDay = panelHint?.defaultHoursPerDay ?: 4.0,
                                                                        prefersMinutesInput = panelHint?.prefersMinutesInput ?: false
                                                                    )
                                                                } else {
                                                                    statusMessage = "Hold steady — verifying ${Formatters.watts(parsed.watts)} ($count/2)"
                                                                }
                                                            } else {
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
                                        // Dual-pass fusion: Visual EfficientNet + Front-Panel OCR cues
                                        val visualHit = applianceClassifier.classify(imageProxy)
                                        if (visualHit != null && !pausedRef.get()) {
                                            imageProxy.close()
                                            val (locked, count) = stabilizer.submit(
                                                key = "vis_${visualHit.entry.displayName}",
                                                watts = visualHit.entry.defaultWatts
                                            )
                                            if (locked) {
                                                pausedRef.set(true)
                                                statusMessage = "Detected ${visualHit.entry.displayName}"
                                                val (_, profile) = WattageParser.inferIconAndProfile(
                                                    visualHit.entry.displayName,
                                                    visualHit.entry.defaultWatts,
                                                    visualHit.entry.supportsInverter
                                                )
                                                confirmedCandidate = ScanConfirmationCandidate(
                                                    suggestedName = visualHit.entry.displayName,
                                                    watts = visualHit.entry.defaultWatts,
                                                    sourceType = ScanSourceType.VISUAL_ESTIMATE,
                                                    rawMatch = "${visualHit.matchedLabel} (${(visualHit.confidence * 100).toInt()}%)",
                                                    iconKey = visualHit.entry.iconKey,
                                                    supportsInverter = visualHit.entry.supportsInverter,
                                                    isInverterDefault = visualHit.entry.supportsInverter,
                                                    suggestedProfile = profile
                                                )
                                            } else {
                                                statusMessage = "Spotted ${visualHit.entry.displayName} — holding ($count/2)"
                                            }
                                        } else {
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
                                                        val panelHit = FrontPanelApplianceMatcher.matchText(visionText.text)
                                                            ?: ModelNumberLookup.lookupInText(visionText.text, modelEntries)
                                                        if (panelHit != null) {
                                                            val (locked, count) = stabilizer.submit(
                                                                key = "pnl_${panelHit.suggestedName}",
                                                                watts = panelHit.watts
                                                            )
                                                            if (locked) {
                                                                pausedRef.set(true)
                                                                statusMessage = "Detected ${panelHit.suggestedName}"
                                                                confirmedCandidate = panelHit
                                                            } else {
                                                                statusMessage = "Spotted ${panelHit.suggestedName} — holding ($count/2)"
                                                            }
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener {
                                                    imageProxy.close()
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
                                    imageAnalysis,
                                    imageCapture
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx)
                    )
                    previewView
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val previewView = previewViewRef ?: return@detectTapGestures
                            val camera = cameraRef ?: return@detectTapGestures
                            focusRingPoint = tapOffset
                            val meteringPoint = previewView.meteringPointFactory.createPoint(
                                tapOffset.x,
                                tapOffset.y
                            )
                            val action = FocusMeteringAction.Builder(
                                meteringPoint,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            )
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            camera.cameraControl.startFocusAndMetering(action)
                        }
                    }
            )

            // Monochrome framing reticle + tap-to-focus ring overlay
            ScannerReticleOverlay(
                isWideLabel = scanMode != ScanMode.APPLIANCE,
                focusPoint = focusRingPoint,
                modifier = Modifier.fillMaxSize()
            )
        } else {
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

        // Top Controls: Close + Zoom/Exposure Glass Pills + Torch + 3-Tier Mode Switcher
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
                    shape = CircleShape,
                    color = Color(0xCC111111),
                    border = BorderStroke(1.dp, Color(0x38FFFFFF))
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

                if (hasCameraPermission) {
                    // Macro zoom & anti-glare exposure glass capsule
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xCC111111),
                        border = BorderStroke(1.dp, Color(0x38FFFFFF))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(1f, 2f, 3f).forEach { z ->
                                val selected = selectedZoom == z
                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedZoom = z
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) Color(0xFFFFFFFF) else Color.Transparent,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 42.dp, minHeight = 40.dp)
                                        .testTag("scanner_zoom_${z.toInt()}x")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "${z.toInt()}×",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) Color(0xFF000000) else Color(0xFFE5E5EA)
                                        )
                                    }
                                }
                            }

                            val evLabel = when {
                                exposureMode < 0 -> "EV-1"
                                exposureMode > 0 -> "EV+1"
                                else -> "EV 0"
                            }
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    exposureMode = when (exposureMode) {
                                        0 -> -1
                                        -1 -> 1
                                        else -> 0
                                    }
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (exposureMode != 0) Color(0x33FFFFFF) else Color.Transparent,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                    .testTag("scanner_exposure_pill")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = evLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFFFFF)
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (torchEnabled) Color(0xFFFFFFFF) else Color(0xCC111111),
                    border = BorderStroke(1.dp, Color(0x38FFFFFF))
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

            // 3-Mode Chunky Liquid Glass Switcher: Spec Label | Appliance | Model No.
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xD9111111),
                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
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

        // Bottom Controls: HD Offline Scan + AI Vision Snap + Fallback Pill + Guidance + Quick Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = showFallbackPill,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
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

            if (hasCameraPermission) {
                // Chunky Frosted Shutter Dock: HD Scan (Offline) + AI Vision Snap (Optional)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { triggerHdOfflineCapture() },
                        enabled = !isProcessingCapture,
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xE6FFFFFF),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("scanner_hd_capture_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isProcessingCapture) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF000000),
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = null,
                                    tint = Color(0xFF000000),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.scanner_snap_hd_ocr),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF000000),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { triggerGeminiVisionSnap() },
                        enabled = !isProcessingCapture,
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xD918181B),
                        border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(52.dp)
                            .testTag("scanner_ai_vision_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isProcessingCapture) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_ai_orb),
                                    contentDescription = null,
                                    tint = Color(0xFFFFFFFF),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.scanner_snap_ai_vision),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xD9111111),
                border = BorderStroke(1.dp, Color(0x2BFFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                        textAlign = TextAlign.Center
                    )
                    if (hasCameraPermission && statusMessage == null) {
                        Text(
                            text = stringResource(R.string.scanner_tap_focus_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB4B4BC),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xE61C1C1E),
                            border = BorderStroke(1.dp, Color(0x29FFFFFF)),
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

        // Guided No-Sticker + All 24 Appliances Catalog Sheet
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

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap {
    val raw = image.toBitmap()
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return raw
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    if (rotated !== raw) raw.recycle()
    return rotated
}

private fun cropReticleRegion(source: Bitmap, isWideLabel: Boolean): Bitmap {
    val widthFrac = if (isWideLabel) 0.86f else 0.78f
    val heightFrac = if (isWideLabel) 0.34f else 0.65f
    val cropW = (source.width * widthFrac).roundToInt().coerceIn(64, source.width)
    val cropH = (source.height * heightFrac).roundToInt().coerceIn(64, source.height)
    val x = ((source.width - cropW) / 2).coerceAtLeast(0)
    val y = ((source.height - cropH) / 2).coerceAtLeast(0)
    return Bitmap.createBitmap(source, x, y, cropW, cropH)
}

private fun enhanceSpecLabelContrast(source: Bitmap): Bitmap {
    val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val contrast = 1.38f
    val translate = (-0.5f * contrast + 0.5f) * 255f
    val contrastMatrix = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
    paint.colorFilter = ColorMatrixColorFilter(contrastMatrix)
    canvas.drawBitmap(source, 0f, 0f, paint)
    return output
}

private fun scaleDownMaxDimension(source: Bitmap, maxDim: Int): Bitmap {
    val largest = maxOf(source.width, source.height)
    if (largest <= maxDim) return source
    val scale = maxDim.toFloat() / largest.toFloat()
    val w = (source.width * scale).roundToInt().coerceAtLeast(1)
    val h = (source.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, w, h, true)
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
        shape = RoundedCornerShape(14.dp),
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
    focusPoint: Offset?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val boxWidth = if (isWideLabel) size.width * 0.84f else min(size.width * 0.74f, size.height * 0.42f)
        val boxHeight = if (isWideLabel) size.height * 0.22f else boxWidth
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f - size.height * 0.04f
        val right = left + boxWidth
        val bottom = top + boxHeight
        val corner = 30.dp.toPx()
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

        focusPoint?.let { pt ->
            drawCircle(
                color = Color(0xE6FFFFFF),
                radius = 30.dp.toPx(),
                center = pt,
                style = Stroke(width = 2.dp.toPx())
            )
        }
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
        ScanSourceType.GEMINI_VISION -> stringResource(R.string.scanner_badge_ai_vision)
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
                    shape = RoundedCornerShape(10.dp),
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
                                candidate.sourceType == ScanSourceType.GUIDED_ESTIMATE ||
                                candidate.sourceType == ScanSourceType.GEMINI_VISION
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
