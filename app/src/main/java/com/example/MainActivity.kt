package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppDatabase
import com.example.data.local.AppLanguage
import com.example.data.local.AppPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.BillPayRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.StoreSetupScreen
import com.example.ui.auth.signOutUser
import com.example.ui.billing.CartScreen
import com.example.ui.billing.HeldBillsSheet
import com.example.ui.billing.InvoiceSuccessScreen
import com.example.ui.billing.NewBillScreen
import com.example.ui.billing.PaymentScreen
import com.example.ui.billing.UpiQrGeneratorScreen
import com.example.ui.customers.CustomersScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.expenses.ExpensesAndStockScreen
import com.example.ui.products.ProductsScreen
import com.example.ui.reports.ReportsScreen
import com.example.ui.theme.BillPayTheme
import com.example.ui.viewmodel.BillPayViewModel
import com.example.util.BilingualStrings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private object Routes {
    const val DASHBOARD = "dashboard"
    const val NEW_BILL = "new_bill"
    const val PRODUCTS = "products"
    const val CUSTOMERS = "customers"
    const val REPORTS = "reports"
    const val CART = "cart"
    const val PAYMENT = "payment"
    const val INVOICE_SUCCESS = "invoice_success"
    const val EXPENSES_STOCK = "expenses_stock"
    const val STORE_SETTINGS = "store_settings"
    const val UPI_QR = "upi_qr"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BillPayTheme {
                BillPayRoot()
            }
        }
    }
}

@Composable
fun BillPayRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context.applicationContext) }
    val preAuthLanguage by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val scope = rememberCoroutineScope()

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(
            language = preAuthLanguage,
            onToggleLanguage = {
                scope.launch {
                    prefs.setLanguage(if (preAuthLanguage == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN)
                }
            },
            onAuthSuccess = {}
        )
    } else {
        key(user.uid) {
            AuthenticatedBillPayApp(
                currentUserId = user.uid,
                userEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun AuthenticatedBillPayApp(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: BillPayViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = AppDatabase.getInstance(app)
                val remote = FirestoreSyncRepository(app)
                val prefs = AppPreferences(app)
                val repo = BillPayRepository(db, remote, prefs)
                BillPayViewModel(repo, currentUserId, userEmail)
            }
        }
    )

    val language by viewModel.language.collectAsStateWithLifecycle()
    val storeProfile by viewModel.storeProfile.collectAsStateWithLifecycle()
    val storeSetupLoaded by viewModel.storeSetupLoaded.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val heldBills by viewModel.heldBills.collectAsStateWithLifecycle()
    val monthBillItems by viewModel.monthBillItems.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val stockPurchases by viewModel.stockPurchases.collectAsStateWithLifecycle()
    val cartState by viewModel.cart.collectAsStateWithLifecycle()
    val lastCompletedInvoice by viewModel.lastCompletedInvoice.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncEpochMs by viewModel.lastSyncEpochMs.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    val strings = BilingualStrings.of(language)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(syncMessage) {
        val msg = syncMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncMessage()
        }
    }

    if (!storeSetupLoaded && storeProfile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (storeProfile == null) {
        StoreSetupScreen(
            existingProfile = null,
            defaultEmail = userEmail,
            language = language,
            isEditMode = false,
            onBack = null,
            onSignOut = { signOutUser(credentialManager, scope) },
            onSave = { name, type, phone, email, address, stateName, gstin, upiId ->
                viewModel.saveStoreProfile(name, type, phone, email, address, stateName, gstin, upiId)
            }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: Routes.DASHBOARD

    var showHeldBillsSheet by remember { mutableStateOf(false) }

    val topTabs = listOf(
        NavTabItem(Routes.DASHBOARD, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
        NavTabItem(Routes.NEW_BILL, strings.navBill, Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
        NavTabItem(Routes.PRODUCTS, strings.navItems, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
        NavTabItem(Routes.CUSTOMERS, strings.navUdhar, Icons.Rounded.People, Icons.Outlined.People),
        NavTabItem(Routes.REPORTS, strings.navReports, Icons.Rounded.Assessment, Icons.Outlined.Assessment)
    )
    val showNavigationChrome = currentRoute in topTabs.map { it.route }
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showNavigationChrome && !isWideScreen) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showNavigationChrome && isWideScreen) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    topTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD,
                modifier = Modifier.weight(1f)
            ) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        storeProfile = storeProfile,
                        metrics = metrics,
                        recentBills = bills,
                        customers = customers,
                        language = language,
                        isSyncing = isSyncing,
                        lastSyncEpochMs = lastSyncEpochMs,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onSyncNow = { viewModel.syncNow(silent = false) },
                        onOpenStoreSettings = { navController.navigate(Routes.STORE_SETTINGS) },
                        onStartNewBill = { navController.navigate(Routes.NEW_BILL) },
                        onOpenProducts = { navController.navigate(Routes.PRODUCTS) },
                        onOpenCustomers = { navController.navigate(Routes.CUSTOMERS) },
                        onOpenExpenses = { navController.navigate(Routes.EXPENSES_STOCK) },
                        onOpenUpiQr = { navController.navigate(Routes.UPI_QR) },
                        onOpenBillDetail = { billId ->
                            viewModel.loadInvoiceForView(billId) {
                                navController.navigate(Routes.INVOICE_SUCCESS)
                            }
                        }
                    )
                }

                composable(Routes.NEW_BILL) {
                    NewBillScreen(
                        products = products,
                        cartState = cartState,
                        heldBills = heldBills,
                        language = language,
                        onAddToCart = viewModel::addToCart,
                        onUpdateCartQty = viewModel::updateCartQty,
                        onScanBarcode = { code -> viewModel.scanAndAddBarcode(code) },
                        onOpenCart = { navController.navigate(Routes.CART) },
                        onOpenHeldBills = { showHeldBillsSheet = true },
                        onGoToProducts = { navController.navigate(Routes.PRODUCTS) }
                    )
                }

                composable(Routes.PRODUCTS) {
                    ProductsScreen(
                        products = products,
                        language = language,
                        onSaveProduct = { id, name, cat, barcode, pricePaise, gst, stock, low, unit, photo ->
                            viewModel.saveProduct(id, name, cat, barcode, pricePaise, gst, stock, low, unit, photo)
                        },
                        onArchiveProduct = viewModel::archiveProduct
                    )
                }

                composable(Routes.CUSTOMERS) {
                    CustomersScreen(
                        customers = customers,
                        storeName = storeProfile?.storeName ?: "BillPay Store",
                        language = language,
                        observeLedger = viewModel::observeCustomerLedger,
                        onSaveCustomer = { id, name, phone, notes ->
                            viewModel.saveCustomer(id, name, phone, notes)
                        },
                        onRecordRepayment = { cid, amount, mode, note ->
                            viewModel.recordUdharRepayment(cid, amount, mode, note)
                        }
                    )
                }

                composable(Routes.REPORTS) {
                    ReportsScreen(
                        bills = bills,
                        monthBillItems = monthBillItems,
                        expenses = expenses,
                        language = language,
                        onOpenExpenses = { navController.navigate(Routes.EXPENSES_STOCK) }
                    )
                }

                composable(Routes.CART) {
                    CartScreen(
                        cartState = cartState,
                        customers = customers,
                        language = language,
                        onBack = { navController.popBackStack() },
                        onUpdateQty = viewModel::updateCartQty,
                        onSetDiscountPaise = viewModel::setCartDiscountPaise,
                        onSelectCustomer = viewModel::selectCartCustomer,
                        onQuickAddCustomer = { name, phone, onCreated ->
                            viewModel.saveCustomer(null, name, phone, "", onCreated)
                        },
                        onHoldBill = { label ->
                            viewModel.holdCurrentBill(label) {
                                navController.popBackStack()
                            }
                        },
                        onProceedToPayment = { navController.navigate(Routes.PAYMENT) }
                    )
                }

                composable(Routes.PAYMENT) {
                    PaymentScreen(
                        cartState = cartState,
                        storeProfile = storeProfile,
                        customers = customers,
                        language = language,
                        onBack = { navController.popBackStack() },
                        onSelectCustomer = viewModel::selectCartCustomer,
                        onQuickAddCustomer = { name, phone, onCreated ->
                            viewModel.saveCustomer(null, name, phone, "", onCreated)
                        },
                        onCompletePayment = { split ->
                            viewModel.completeBill(split) {
                                navController.navigate(Routes.INVOICE_SUCCESS) {
                                    popUpTo(Routes.NEW_BILL) { inclusive = false }
                                }
                            }
                        }
                    )
                }

                composable(Routes.INVOICE_SUCCESS) {
                    val invoice = lastCompletedInvoice
                    if (invoice != null) {
                        InvoiceSuccessScreen(
                            invoiceState = invoice,
                            storeProfile = storeProfile,
                            customers = customers,
                            language = language,
                            onSaveStoreVpa = { newVpa, onDone ->
                                val current = storeProfile
                                if (current != null) {
                                    viewModel.saveStoreProfile(
                                        storeName = current.storeName,
                                        storeType = current.storeType,
                                        phone = current.phone,
                                        email = current.email,
                                        address = current.address,
                                        stateName = current.stateName,
                                        gstin = current.gstin,
                                        upiId = newVpa,
                                        onDone = onDone
                                    )
                                }
                            },
                            onStartNextBill = {
                                navController.navigate(Routes.NEW_BILL) {
                                    popUpTo(Routes.DASHBOARD) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            onGoHome = {
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.DASHBOARD) { inclusive = true }
                                }
                            }
                        )
                    }
                }

                composable(Routes.EXPENSES_STOCK) {
                    ExpensesAndStockScreen(
                        expenses = expenses,
                        stockPurchases = stockPurchases,
                        products = products,
                        language = language,
                        onBack = { navController.popBackStack() },
                        onAddExpense = { title, cat, amountPaise, mode, note ->
                            viewModel.addExpense(title, cat, amountPaise, mode, note)
                        },
                        onAddStockPurchase = { prod, qty, cost, supplier, mode ->
                            viewModel.recordStockPurchase(prod, qty, cost, supplier, mode)
                        }
                    )
                }

                composable(Routes.STORE_SETTINGS) {
                    StoreSetupScreen(
                        existingProfile = storeProfile,
                        defaultEmail = userEmail,
                        language = language,
                        isEditMode = true,
                        onBack = { navController.popBackStack() },
                        onSignOut = { signOutUser(credentialManager, scope) },
                        onSave = { name, type, phone, email, address, stateName, gstin, upiId ->
                            viewModel.saveStoreProfile(name, type, phone, email, address, stateName, gstin, upiId) {
                                navController.popBackStack()
                            }
                        }
                    )
                }

                composable(Routes.UPI_QR) {
                    UpiQrGeneratorScreen(
                        storeProfile = storeProfile,
                        language = language,
                        onBack = { navController.popBackStack() },
                        onSaveStoreVpa = { newVpa, onDone ->
                            val current = storeProfile
                            if (current != null) {
                                viewModel.saveStoreProfile(
                                    storeName = current.storeName,
                                    storeType = current.storeType,
                                    phone = current.phone,
                                    email = current.email,
                                    address = current.address,
                                    stateName = current.stateName,
                                    gstin = current.gstin,
                                    upiId = newVpa,
                                    onDone = onDone
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    if (showHeldBillsSheet) {
        HeldBillsSheet(
            heldBills = heldBills,
            language = language,
            onResume = { held -> viewModel.resumeHeldBill(held) },
            onDelete = viewModel::deleteHeldBill,
            onDismiss = { showHeldBillsSheet = false }
        )
    }
}
