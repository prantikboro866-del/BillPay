package com.example.ui.products

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.ProductEntity
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RoseError
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val DEFAULT_CATEGORIES = listOf(
    "Groceries", "Dairy", "Snacks", "Beverages", "Cosmetics", "Medicine", "Personal Care", "General"
)
private val GST_RATES = listOf(0, 5, 12, 18, 28)
private val UNITS = listOf("pcs", "kg", "g", "L", "ml", "pack", "strip")

private fun copyPhotoToInternalStorage(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "product_photos").apply { mkdirs() }
        val file = File(dir, "img_${UUID.randomUUID().toString().take(12)}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output ->
                input.copyTo(output)
            }
        }
        file.absolutePath
    } catch (_: Exception) {
        uri.toString()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    products: List<ProductEntity>,
    language: AppLanguage,
    onSaveProduct: (
        existingId: String?,
        name: String,
        category: String,
        barcode: String,
        pricePaise: Long,
        gstRatePercent: Int,
        stockQty: Int,
        lowStockThreshold: Int,
        unit: String,
        photoUri: String?
    ) -> Unit,
    onArchiveProduct: (String) -> Unit
) {
    val strings = BilingualStrings.of(language)
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var lowStockOnly by remember { mutableStateOf(false) }

    var showEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val categories = remember(products) {
        (DEFAULT_CATEGORIES + products.map { it.category }).distinct()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory, lowStockOnly) {
        products.filter { prod ->
            val matchesSearch = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.barcode.contains(searchQuery, ignoreCase = true)
            val matchesCategory = selectedCategory == "ALL" || prod.category.equals(selectedCategory, ignoreCase = true)
            val matchesLowStock = !lowStockOnly || prod.stockQty <= prod.lowStockThreshold
            matchesSearch && matchesCategory && matchesLowStock
        }
    }

    val lowStockCount = remember(products) { products.count { it.stockQty <= it.lowStockThreshold } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.productsTitle, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addProduct)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchItemsOrBarcode) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("products_search_input")
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = !lowStockOnly && selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL"; lowStockOnly = false },
                        label = { Text("${strings.allCategories} (${products.size})") }
                    )
                }
                if (lowStockCount > 0) {
                    item {
                        FilterChip(
                            selected = lowStockOnly,
                            onClick = { lowStockOnly = !lowStockOnly },
                            leadingIcon = {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("${strings.lowStockBadge} ($lowStockCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        )
                    }
                }
                items(categories) { cat ->
                    FilterChip(
                        selected = !lowStockOnly && selectedCategory == cat,
                        onClick = { lowStockOnly = false; selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_catalog),
                            contentDescription = "Empty product catalog illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(220.dp, 165.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (language == AppLanguage.EN) {
                                "No products yet. Tap + to add Kirana, Cosmetic or Medical items."
                            } else {
                                "कोई सामान नहीं है। नया सामान जोड़ने के लिए + दबाएं।"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { prod ->
                        ProductRowCard(
                            product = prod,
                            lowStockBadgeText = strings.lowStockBadge,
                            outOfStockText = strings.outOfStock,
                            onClick = {
                                editingProduct = prod
                                showEditor = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        ProductEditorSheet(
            existing = editingProduct,
            allProducts = products,
            language = language,
            onDismiss = { showEditor = false },
            onSave = { id, name, category, barcode, pricePaise, gst, stock, lowThreshold, unit, photo ->
                onSaveProduct(id, name, category, barcode, pricePaise, gst, stock, lowThreshold, unit, photo)
                showEditor = false
            },
            onDelete = { id ->
                onArchiveProduct(id)
                showEditor = false
            }
        )
    }
}

@Composable
private fun ProductRowCard(
    product: ProductEntity,
    lowStockBadgeText: String,
    outOfStockText: String,
    onClick: () -> Unit
) {
    val isOut = product.stockQty <= 0
    val isLow = product.stockQty in 1..product.lowStockThreshold

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isOut || isLow) RoseError.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!product.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = File(product.photoUri).let { if (it.exists()) it else Uri.parse(product.photoUri) },
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        product.category,
                        "GST ${product.gstRatePercent}%",
                        product.barcode.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${product.stockQty} ${product.unit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOut || isLow) RoseError else MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                    if (isOut || isLow) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isOut) outOfStockText else lowStockBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyUtils.formatPaise(product.pricePaise, showZeroDecimals = true),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "/ ${product.unit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorSheet(
    existing: ProductEntity?,
    allProducts: List<ProductEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        category: String,
        barcode: String,
        pricePaise: Long,
        gstRatePercent: Int,
        stockQty: Int,
        lowStockThreshold: Int,
        unit: String,
        photoUri: String?
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = BilingualStrings.of(language)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Groceries") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: "") }
    var priceRupees by remember {
        mutableStateOf(
            if (existing != null) MoneyUtils.paiseToDecimalString(existing.pricePaise) else ""
        )
    }
    var gstRate by remember { mutableIntStateOf(existing?.gstRatePercent ?: 5) }
    var stockQty by remember { mutableStateOf((existing?.stockQty ?: 10).toString()) }
    var lowThreshold by remember { mutableStateOf((existing?.lowStockThreshold ?: 5).toString()) }
    var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
    var photoUri by remember { mutableStateOf(existing?.photoUri) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = copyPhotoToInternalStorage(context, uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) strings.addProduct else strings.editProduct,
                    style = MaterialTheme.typography.headlineMedium
                )
                if (existing != null) {
                    IconButton(onClick = { onDelete(existing.id) }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Photo picker row (Zero-permission Photo Picker)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = File(photoUri!!).let { if (it.exists()) it else Uri.parse(photoUri) },
                            contentDescription = "Product photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = strings.pickPhoto,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Text(strings.pickPhoto)
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("${strings.productName} *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            Spacer(Modifier.height(12.dp))
            Text(strings.category, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DEFAULT_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            val cleanedBarcode = MoneyUtils.cleanBarcode(barcode)
            val duplicateProduct = remember(cleanedBarcode, allProducts, existing?.id) {
                if (cleanedBarcode.isEmpty()) null
                else allProducts.firstOrNull {
                    it.id != existing?.id && MoneyUtils.barcodesMatch(it.barcode, cleanedBarcode)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text(strings.barcode) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_barcode_input")
                )
                Button(
                    onClick = { showBarcodeScanner = true },
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("product_scan_barcode_button")
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = strings.scanBarcode)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.scanBarcode)
                }
            }
            if (duplicateProduct != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Note: Barcode already assigned to \"${duplicateProduct.name}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = priceRupees,
                onValueChange = { priceRupees = it; errorMsg = null },
                label = { Text("${strings.sellingPriceGstIncl} *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_price_input")
            )

            Spacer(Modifier.height(12.dp))
            Text(strings.gstRate, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GST_RATES.forEach { rate ->
                    FilterChip(
                        selected = gstRate == rate,
                        onClick = { gstRate = rate },
                        label = { Text("$rate%") }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = stockQty,
                    onValueChange = { stockQty = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.stockQty) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = lowThreshold,
                    onValueChange = { lowThreshold = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.lowStockLimit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(strings.unit, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UNITS.forEach { u ->
                    FilterChip(
                        selected = unit == u,
                        onClick = { unit = u },
                        label = { Text(u) }
                    )
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(10.dp))
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    val paise = MoneyUtils.parseRupeesToPaise(priceRupees)
                    if (name.isBlank() || paise == null || paise <= 0L) {
                        errorMsg = "Enter a valid item name and selling price"
                        return@Button
                    }
                    onSave(
                        existing?.id,
                        name,
                        category,
                        MoneyUtils.cleanBarcode(barcode),
                        paise,
                        gstRate,
                        stockQty.toIntOrNull() ?: 0,
                        lowThreshold.toIntOrNull() ?: 5,
                        unit,
                        photoUri
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_product_button")
            ) {
                Text(strings.saveProduct, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            continuousMode = false,
            hintText = "Scan item barcode to fill automatically",
            lastStatusMessage = null,
            onBarcodeDetected = { code ->
                barcode = code
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }
}
