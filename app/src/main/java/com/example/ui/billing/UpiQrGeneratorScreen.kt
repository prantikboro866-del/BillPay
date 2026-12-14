package com.example.ui.billing

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.AppLanguage
import com.example.data.local.StoreProfileEntity
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UpiQrGeneratorScreen(
    storeProfile: StoreProfileEntity?,
    language: AppLanguage,
    onBack: () -> Unit,
    onSaveStoreVpa: (newVpa: String, onDone: () -> Unit) -> Unit
) {
    val strings = BilingualStrings.of(language)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler { onBack() }

    val savedVpa = storeProfile?.upiId?.trim().orEmpty()
    val defaultStoreName = storeProfile?.storeName?.trim().orEmpty().ifEmpty { "BillPay Store" }

    var vpaInput by remember(savedVpa) { mutableStateOf(savedVpa) }
    var payeeNameInput by remember(defaultStoreName) { mutableStateOf(defaultStoreName) }
    var amountInput by remember { mutableStateOf("") }
    var amountPaise by remember { mutableLongStateOf(0L) }
    var noteInput by remember { mutableStateOf("") }

    val cleanVpa = vpaInput.trim()
    val isVpaValid = MoneyUtils.isValidUpiVpa(cleanVpa)
    val canSaveAsDefaultVpa = isVpaValid && !cleanVpa.equals(savedVpa, ignoreCase = false)

    val upiUri = remember(cleanVpa, payeeNameInput, amountPaise, noteInput, isVpaValid) {
        if (isVpaValid) {
            MoneyUtils.buildCustomUpiUri(
                upiId = cleanVpa,
                payeeName = payeeNameInput,
                amountPaise = amountPaise.takeIf { it > 0L },
                note = noteInput
            )
        } else {
            ""
        }
    }

    val qrBitmap = remember(upiUri) {
        if (upiUri.isNotEmpty()) MoneyUtils.generateQrBitmap(upiUri, 560) else null
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.upiQrGeneratorTitle,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("upi_qr_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Branded Indigo & Amber Merchant QR Standee Card
                Card(
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top Indigo Banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(IndigoPrimary, IndigoBright)
                                    )
                                )
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    color = AmberBright,
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Text(
                                        text = if (amountPaise > 0L) strings.fixedAmountLabel else strings.anyAmountLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = payeeNameInput.trim().ifEmpty { defaultStoreName },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (amountPaise > 0L) {
                                        MoneyUtils.formatPaise(amountPaise, showZeroDecimals = amountPaise % 100L != 0L)
                                    } else {
                                        "₹ •••"
                                    },
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberBright,
                                    modifier = Modifier.testTag("upi_qr_display_amount")
                                )
                            }
                        }

                        // QR Code Surface
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (qrBitmap != null) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.testTag("upi_qr_bitmap_card")
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = if (amountPaise > 0L) {
                                            "UPI QR Code for ${MoneyUtils.formatPaise(amountPaise)} to $cleanVpa"
                                        } else {
                                            "UPI QR Code for $cleanVpa"
                                        },
                                        modifier = Modifier
                                            .size(236.dp)
                                            .padding(14.dp)
                                    )
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = cleanVpa,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }

                                if (noteInput.isNotBlank()) {
                                    Text(
                                        text = noteInput.trim(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Text(
                                    text = strings.acceptedAppsHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                            modifier = Modifier.size(56.dp)
                                        )
                                        Text(
                                            text = strings.enterValidVpaPrompt,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            // Primary QR Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val bmp = qrBitmap ?: return@Button
                                        shareUpiQrStandeePng(
                                            context = context,
                                            qrBitmap = bmp,
                                            payeeName = payeeNameInput.trim().ifEmpty { defaultStoreName },
                                            vpa = cleanVpa,
                                            amountPaise = amountPaise,
                                            note = noteInput.trim(),
                                            upiUri = upiUri,
                                            onNoShareTarget = {
                                                scope.launch { snackbarHostState.showSnackbar("No app available to share QR") }
                                            }
                                        )
                                    },
                                    enabled = qrBitmap != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("share_upi_qr_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.shareQrImage, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (upiUri.isNotEmpty()) {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("UPI Link", upiUri))
                                            scope.launch { snackbarHostState.showSnackbar(strings.upiLinkCopied) }
                                        }
                                    },
                                    enabled = upiUri.isNotEmpty(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("copy_upi_link_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.copyUpiLink, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    if (upiUri.isNotEmpty()) {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            scope.launch { snackbarHostState.showSnackbar(strings.noUpiAppFound) }
                                        }
                                    }
                                },
                                enabled = upiUri.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_upi_app_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.openInUpiApp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Customizable Payment & Store VPA Controls
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = vpaInput,
                            onValueChange = { vpaInput = it.replace(" ", "") },
                            label = { Text(strings.storeVpaLabel) },
                            placeholder = { Text("yourstore@okaxis") },
                            isError = vpaInput.isNotBlank() && !isVpaValid,
                            supportingText = if (vpaInput.isNotBlank() && !isVpaValid) {
                                { Text(strings.invalidVpaError) }
                            } else null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upi_qr_vpa_input")
                        )

                        if (canSaveAsDefaultVpa) {
                            OutlinedButton(
                                onClick = {
                                    onSaveStoreVpa(cleanVpa) {
                                        scope.launch { snackbarHostState.showSnackbar(strings.vpaSavedDefault) }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_default_vpa_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdded,
                                    contentDescription = null,
                                    tint = EmeraldAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(strings.saveDefaultVpa, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { raw ->
                                amountInput = raw
                                amountPaise = MoneyUtils.parseRupeesToPaise(raw) ?: 0L
                            },
                            label = { Text(strings.amountRs) },
                            placeholder = { Text("0.00") },
                            supportingText = { Text(strings.amountOptionalHint) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upi_qr_amount_input")
                        )

                        // Quick Rupee Preset Chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    amountPaise = 0L
                                    amountInput = ""
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upi_qr_clear_amount")
                            ) {
                                Text(strings.clearAmount, fontWeight = FontWeight.Bold)
                            }
                            listOf(50, 100, 200, 500, 1000).forEach { rupeeIncrement ->
                                Button(
                                    onClick = {
                                        amountPaise += rupeeIncrement * 100L
                                        amountInput = if (amountPaise % 100L == 0L) {
                                            (amountPaise / 100L).toString()
                                        } else {
                                            MoneyUtils.paiseToDecimalString(amountPaise)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("+₹$rupeeIncrement", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = payeeNameInput,
                            onValueChange = { payeeNameInput = it },
                            label = { Text(strings.payeeNameLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upi_qr_payee_input")
                        )

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text(strings.paymentNoteOptional) },
                            placeholder = { Text("Order / Counter payment") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upi_qr_note_input")
                        )
                    }
                }
                Spacer(Modifier.height(56.dp))
            }
        }
    }
}

private fun shareUpiQrStandeePng(
    context: Context,
    qrBitmap: Bitmap,
    payeeName: String,
    vpa: String,
    amountPaise: Long,
    note: String,
    upiUri: String,
    onNoShareTarget: () -> Unit
) {
    val width = 900
    val height = 1160
    val standee = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(standee)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val indigoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(49, 46, 129)
    }
    canvas.drawRect(0f, 0f, width.toFloat(), 240f, indigoPaint)

    val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(245, 158, 11)
    }
    canvas.drawRect(0f, 240f, width.toFloat(), 252f, amberPaint)

    val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(payeeName, width / 2f, 108f, headerTitlePaint)

    val amountLabel = if (amountPaise > 0L) {
        MoneyUtils.formatPaise(amountPaise, showZeroDecimals = amountPaise % 100L != 0L)
    } else {
        "Scan & Pay via UPI"
    }
    val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(245, 158, 11)
        textSize = 56f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(amountLabel, width / 2f, 192f, amountPaint)

    val qrSize = 580
    val qrLeft = (width - qrSize) / 2f
    val qrTop = 310f
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(49, 46, 129)
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    canvas.drawRoundRect(
        RectF(qrLeft - 24f, qrTop - 24f, qrLeft + qrSize + 24f, qrTop + qrSize + 24f),
        28f,
        28f,
        borderPaint
    )
    canvas.drawBitmap(
        qrBitmap,
        null,
        RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize),
        null
    )

    val vpaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(19, 21, 42)
        textSize = 36f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(vpa, width / 2f, 975f, vpaPaint)

    if (note.isNotBlank()) {
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(78, 84, 117)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(note, width / 2f, 1028f, notePaint)
    }

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(78, 84, 117)
        textSize = 26f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("GPay  •  PhonePe  •  Paytm  •  BHIM  •  All UPI Apps", width / 2f, 1105f, footerPaint)

    val qrDir = File(context.cacheDir, "upi_qr").apply { mkdirs() }
    val outFile = File(qrDir, "billpay_upi_qr.png")
    FileOutputStream(outFile).use { stream ->
        standee.compress(Bitmap.CompressFormat.PNG, 100, stream)
    }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val shareText = buildString {
        append("Pay $payeeName")
        if (amountPaise > 0L) append(" ${MoneyUtils.formatPaise(amountPaise, true)}")
        append(" via UPI ($vpa)")
        if (note.isNotBlank()) append(" — $note")
        append("\n$upiUri")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, shareText)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Share UPI QR"))
    } catch (_: ActivityNotFoundException) {
        onNoShareTarget()
    }
}
