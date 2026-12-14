package com.example.ui.billing

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.HeldBillEntity
import com.example.data.local.ProductEntity
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.theme.AmberBright
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.CartUiState
import com.example.util.BilingualStrings
import com.example.util.MoneyUtils
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewBillScreen(
    products: List<ProductEntity>,
    cartState: CartUiState,
    heldBills: List<HeldBillEntity>,
    language: AppLanguage,
    onAddToCart: (ProductEntity) -> Unit,
    onUpdateCartQty: (productId: String, delta: Int) -> Unit = { _, _ -> },
    onScanBarcode: suspend (String) -> ProductEntity?,
    onOpenCart: () -> Unit,
    onOpenHeldBills: () -> Unit,
    onGoToProducts: () -> Unit
) {
    val strings = BilingualStrings.of(language)
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showScanner by remember { mutableStateOf(false) }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var scanIsError by remember { mutableStateOf(false) }
    var lastScannedProductId by remember { mutableStateOf<String?>(null) }

    val categories = remember(products) {
        products.map { it.category }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { prod ->
            val matchesQuery = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.barcode.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == "ALL" || prod.category == selectedCategory
            matchesQuery && matchesCat
        }
    }

    val cartQtyByProductId = remember(cartState.lines) {
        cartState.lines.associate { it.product.id to it.quantity }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.newBill, fontWeight = FontWeight.Bold) },
                actions = {
                    if (heldBills.isNotEmpty()) {
                        IconButton(
                            onClick = onOpenHeldBills,
                            modifier = Modifier.testTag("held_bills_button")
                        ) {
                            BadgedBox(badge = {
                                Badge(containerColor = AmberBright, contentColor = Color.Black) {
                                    Text("${heldBills.size}")
                                }
                            }) {
                                Icon(
                                    Icons.Rounded.PauseCircleOutline,
                                    contentDescription = strings.heldBills,
                                    tint = Color.White
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            scanStatus = null
                            showScanner = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberBright,
                            contentColor = Color.Black
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("continuous_scan_button")
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = strings.scanBarcode, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.scanBarcode, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchItemsOrBarcode) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val trimmed = MoneyUtils.cleanBarcode(searchQuery)
                            if (trimmed.isNotEmpty()) {
                                scope.launch {
                                    val found = onScanBarcode(trimmed)
                                    if (found != null) {
                                        searchQuery = ""
                                    }
                                }
                            }
                        }
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("pos_search_input")
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == "ALL",
                            onClick = { selectedCategory = "ALL" },
                            label = { Text(strings.allCategories) }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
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
                                contentDescription = "Empty catalog",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(200.dp, 150.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (products.isEmpty()) {
                                    if (language == AppLanguage.EN) "Add products first to start billing." else "बिलिंग शुरू करने के लिए पहले सामान जोड़ें।"
                                } else {
                                    "No matching items"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (products.isEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = onGoToProducts) {
                                    Text(strings.addProduct)
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 8.dp,
                            bottom = if (cartState.itemCount > 0) 96.dp else 18.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredProducts, key = { it.id }) { prod ->
                            PosProductTile(
                                product = prod,
                                qtyInCart = cartQtyByProductId[prod.id] ?: 0,
                                onAdd = { onAddToCart(prod) }
                            )
                        }
                    }
                }
            }

            if (cartState.itemCount > 0) {
                Surface(
                    onClick = onOpenCart,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("floating_cart_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${cartState.itemCount} ${strings.itemsInCart}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = MoneyUtils.formatPaise(cartState.grandTotalPaise, showZeroDecimals = true),
                                style = MaterialTheme.typography.headlineMedium,
                                color = AmberBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = AmberBright,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.viewCart,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    Icons.Rounded.ShoppingCartCheckout,
                                    contentDescription = strings.viewCart,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            continuousMode = true,
            hintText = strings.continuousScanHint,
            lastStatusMessage = scanStatus,
            lastStatusIsError = scanIsError,
            cartLines = cartState.lines,
            cartCount = cartState.itemCount,
            cartTotalPaise = cartState.grandTotalPaise,
            lastAddedProductId = lastScannedProductId,
            onUpdateCartQty = onUpdateCartQty,
            onViewCart = {
                showScanner = false
                onOpenCart()
            },
            onBarcodeDetected = { code ->
                scope.launch {
                    val found = onScanBarcode(code)
                    if (found != null) {
                        lastScannedProductId = found.id
                        val newQty = (cartQtyByProductId[found.id] ?: 0) + 1
                        val stockSuffix = if (found.stockQty <= 0) " • 0 in stock" else ""
                        scanIsError = false
                        scanStatus = "Added: ${found.name} (×$newQty) • ${MoneyUtils.formatPaise(found.pricePaise)}$stockSuffix"
                    } else {
                        scanIsError = true
                        scanStatus = "No product found for barcode \"$code\""
                    }
                }
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun PosProductTile(
    product: ProductEntity,
    qtyInCart: Int,
    onAdd: () -> Unit
) {
    val isLow = product.stockQty <= product.lowStockThreshold

    Card(
        onClick = onAdd,
        colors = CardDefaults.cardColors(
            containerColor = if (qtyInCart > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (qtyInCart > 0) 2.dp else 1.dp,
            color = if (qtyInCart > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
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
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    )
                }

                if (qtyInCart > 0) {
                    Surface(
                        color = AmberBright,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "×$qtyInCart",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = MoneyUtils.formatPaise(product.pricePaise, showZeroDecimals = true),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${product.stockQty} ${product.unit} • ${product.gstRatePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLow) RoseError else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondary,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add ${product.name}",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
