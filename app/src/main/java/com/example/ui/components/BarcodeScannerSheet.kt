package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.CartLine
import com.example.util.MoneyUtils
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerDialog(
    continuousMode: Boolean,
    hintText: String,
    lastStatusMessage: String?,
    lastStatusIsError: Boolean = false,
    cartLines: List<CartLine> = emptyList(),
    cartCount: Int = 0,
    cartTotalPaise: Long = 0L,
    lastAddedProductId: String? = null,
    onUpdateCartQty: ((productId: String, delta: Int) -> Unit)? = null,
    onViewCart: (() -> Unit)? = null,
    onBarcodeDetected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnBarcodeDetected by rememberUpdatedState(onBarcodeDetected)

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

    var manualCode by remember { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val lastScannedCodeRef = remember { AtomicReference<String?>(null) }
    val lastScannedAtMsRef = remember { AtomicLong(0L) }

    fun submitManualCode() {
        val cleaned = MoneyUtils.cleanBarcode(manualCode)
        if (cleaned.isNotEmpty()) {
            currentOnBarcodeDetected(cleaned)
            manualCode = ""
        }
    }

    val orderedScannerLines = remember(cartLines, lastAddedProductId) {
        if (cartLines.isEmpty()) emptyList()
        else {
            val reversed = cartLines.asReversed()
            if (lastAddedProductId != null) {
                val newest = reversed.firstOrNull { it.product.id == lastAddedProductId }
                if (newest != null) {
                    listOf(newest) + reversed.filterNot { it.product.id == lastAddedProductId }
                } else reversed
            } else reversed
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Dark Camera Header + Viewfinder Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF141624))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("barcode_scanner_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = Color.White)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = AmberBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (continuousMode) "Scan items" else "Scan Barcode",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = {
                                val cam = boundCamera
                                if (cam != null && cam.cameraInfo.hasFlashUnit()) {
                                    torchEnabled = !torchEnabled
                                    cam.cameraControl.enableTorch(torchEnabled)
                                }
                            },
                            enabled = boundCamera?.cameraInfo?.hasFlashUnit() == true,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("barcode_scanner_torch_button")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = "Toggle flashlight",
                                tint = if (torchEnabled) AmberBright else Color.White
                            )
                        }
                    }

                    val cameraBoxModifier = if (continuousMode) {
                        Modifier
                            .fillMaxWidth()
                            .height(116.dp)
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black)
                    }

                    Box(
                        modifier = cameraBoxModifier,
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasCameraPermission) {
                            val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                            val scanner = remember { BarcodeScanning.getClient() }
                            val cameraProviderRef = remember { AtomicReference<ProcessCameraProvider?>(null) }
                            val isDisposed = remember { AtomicBoolean(false) }

                            DisposableEffect(Unit) {
                                onDispose {
                                    isDisposed.set(true)
                                    try {
                                        cameraProviderRef.get()?.unbindAll()
                                    } catch (_: Exception) {
                                    }
                                    try {
                                        scanner.close()
                                    } catch (_: Exception) {
                                    }
                                    cameraExecutor.shutdownNow()
                                }
                            }

                            AndroidView(
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    }
                                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                    providerFuture.addListener({
                                        if (isDisposed.get()) return@addListener
                                        try {
                                            val provider = providerFuture.get()
                                            cameraProviderRef.set(provider)

                                            val selector = when {
                                                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                                                    CameraSelector.DEFAULT_BACK_CAMERA
                                                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                                else -> null
                                            }
                                            if (selector == null) {
                                                cameraError = "No camera found. Enter barcode below."
                                                return@addListener
                                            }

                                            val preview = Preview.Builder().build().apply {
                                                surfaceProvider = previewView.surfaceProvider
                                            }
                                            val analysis = ImageAnalysis.Builder()
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build()

                                            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                                if (isDisposed.get()) {
                                                    imageProxy.close()
                                                    return@setAnalyzer
                                                }
                                                val mediaImage = imageProxy.image
                                                if (mediaImage != null) {
                                                    val image = InputImage.fromMediaImage(
                                                        mediaImage,
                                                        imageProxy.imageInfo.rotationDegrees
                                                    )
                                                    scanner.process(image)
                                                        .addOnSuccessListener { barcodes ->
                                                            if (isDisposed.get()) return@addOnSuccessListener
                                                            val detected = barcodes.firstNotNullOfOrNull { bc ->
                                                                val candidate = bc.rawValue ?: bc.displayValue
                                                                candidate?.let { MoneyUtils.cleanBarcode(it) }
                                                                    ?.takeIf { it.isNotEmpty() }
                                                            }
                                                            if (!detected.isNullOrBlank()) {
                                                                val now = System.currentTimeMillis()
                                                                val prev = lastScannedCodeRef.get()
                                                                val prevAt = lastScannedAtMsRef.get()
                                                                val isDuplicateBurst = detected == prev && (now - prevAt) < 1400L
                                                                if (!isDuplicateBurst) {
                                                                    lastScannedCodeRef.set(detected)
                                                                    lastScannedAtMsRef.set(now)
                                                                    currentOnBarcodeDetected(detected)
                                                                }
                                                            }
                                                        }
                                                        .addOnCompleteListener {
                                                            imageProxy.close()
                                                        }
                                                } else {
                                                    imageProxy.close()
                                                }
                                            }

                                            provider.unbindAll()
                                            boundCamera = provider.bindToLifecycle(
                                                lifecycleOwner,
                                                selector,
                                                preview,
                                                analysis
                                            )
                                            cameraError = null
                                        } catch (e: Exception) {
                                            Log.e("BarcodeScanner", "Camera bind failed", e)
                                            cameraError = "Camera unavailable. Use manual code below."
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                    previewView
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            if (cameraError != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .align(Alignment.Center)
                                ) {
                                    Text(
                                        text = cameraError!!,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                // Scan Frame + Laser Line
                                Box(
                                    modifier = Modifier.size(width = 230.dp, height = 108.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        color = Color.Transparent,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(2.5.dp, EmeraldAccent)
                                    ) {}
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp)
                                            .height(2.dp)
                                            .background(EmeraldAccent.copy(alpha = 0.9f))
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = AmberBright,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Allow camera permission to scan barcodes",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberBright, contentColor = Color.Black),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("Allow Camera", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        if (!lastStatusMessage.isNullOrBlank()) {
                            Surface(
                                color = if (lastStatusIsError) {
                                    RoseError.copy(alpha = 0.95f)
                                } else {
                                    EmeraldAccent.copy(alpha = 0.95f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp)
                                    .testTag("barcode_status_banner")
                            ) {
                                Text(
                                    text = lastStatusMessage,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (continuousMode) {
                            "Point at the barcode • keeps scanning"
                        } else {
                            hintText
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }

                // Bottom Live Bill Section (continuousMode) or Single Scan Controls
                if (continuousMode) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bill • $cartCount ${if (cartCount == 1) "item" else "items"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Newest on top",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        if (orderedScannerLines.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = hintText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("scanner_bill_list"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(orderedScannerLines, key = { it.product.id }) { line ->
                                    val isNewest = line.product.id == lastAddedProductId
                                    ScannedBillLineRow(
                                        line = line,
                                        isJustAdded = isNewest,
                                        onDecrease = { onUpdateCartQty?.invoke(line.product.id, -1) },
                                        onIncrease = { onUpdateCartQty?.invoke(line.product.id, 1) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Bottom Summary + Done Scanning + Manual Code Entry
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = manualCode,
                                    onValueChange = { manualCode = it },
                                    placeholder = { Text("Type code instead") },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitManualCode() }),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("barcode_manual_input")
                                )
                                Button(
                                    onClick = { submitManualCode() },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("barcode_manual_add_button")
                                ) {
                                    Text("Add")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = EmeraldContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .semantics(mergeDescendants = true) {}
                                        .testTag("barcode_scanner_summary_pill")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            text = "$cartCount ${if (cartCount == 1) "item" else "items"} • ${MoneyUtils.formatPaise(cartTotalPaise, showZeroDecimals = true)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = OnEmeraldContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (cartCount > 0 && onViewCart != null) {
                                            onViewCart()
                                        } else {
                                            onDismiss()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldAccent,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("barcode_scanner_cart_button")
                                ) {
                                    Text(
                                        text = if (cartCount > 0) "Done scanning" else "Close",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    if (cartCount > 0) {
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualCode,
                                onValueChange = { manualCode = it },
                                label = { Text("Enter barcode manually") },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitManualCode() }),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("barcode_manual_input")
                            )
                            Button(
                                onClick = { submitManualCode() },
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("barcode_manual_add_button")
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedBillLineRow(
    line: CartLine,
    isJustAdded: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Surface(
        color = if (isJustAdded) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isJustAdded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanner_item_row_${line.product.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${MoneyUtils.formatPaise(line.product.pricePaise, showZeroDecimals = false)} / ${line.product.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isJustAdded) {
                        Text(
                            text = "• just added",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldAccent
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrease,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = "Decrease ${line.product.name}",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "${line.quantity}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                IconButton(
                    onClick = onIncrease,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Increase ${line.product.name}",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = MoneyUtils.formatPaise(line.lineTotalPaise, showZeroDecimals = false),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
