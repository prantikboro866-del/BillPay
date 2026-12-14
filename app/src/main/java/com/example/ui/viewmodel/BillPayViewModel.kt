package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppLanguage
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.HeldBillEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockPurchaseEntity
import com.example.data.local.StoreProfileEntity
import com.example.data.local.SyncState
import com.example.data.local.UdharEntryEntity
import com.example.data.repository.BillPayRepository
import com.example.data.repository.CartLineInput
import com.example.data.repository.PaymentSplitInput
import com.example.util.MoneyUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray

data class CartLine(
    val product: ProductEntity,
    val quantity: Int
) {
    val lineTotalPaise: Long get() = product.pricePaise * quantity.toLong()
}

data class CartUiState(
    val lines: List<CartLine> = emptyList(),
    val discountPaise: Long = 0L,
    val selectedCustomer: CustomerEntity? = null,
    val resumedHeldBillId: String? = null
) {
    val itemCount: Int get() = lines.sumOf { it.quantity }
    val subtotalPaise: Long get() = lines.sumOf { it.lineTotalPaise }
    val effectiveDiscountPaise: Long get() = discountPaise.coerceIn(0L, subtotalPaise)
    val grandTotalPaise: Long get() = (subtotalPaise - effectiveDiscountPaise).coerceAtLeast(0L)

    val gstBreakdown: Triple<Long, Long, Long>
        get() {
            if (lines.isEmpty() || grandTotalPaise <= 0L) return Triple(0L, 0L, 0L)
            var remainingDiscount = effectiveDiscountPaise
            var taxableSum = 0L
            var cgstSum = 0L
            var sgstSum = 0L
            lines.forEachIndexed { index, line ->
                val raw = line.lineTotalPaise
                val lineDisc = if (subtotalPaise <= 0L || effectiveDiscountPaise == 0L) {
                    0L
                } else if (index == lines.lastIndex) {
                    remainingDiscount
                } else {
                    ((effectiveDiscountPaise * raw) / subtotalPaise).also { remainingDiscount -= it }
                }
                val net = (raw - lineDisc).coerceAtLeast(0L)
                val split = MoneyUtils.calculateInclusiveGst(net, line.product.gstRatePercent)
                taxableSum += split.taxablePaise
                cgstSum += split.cgstPaise
                sgstSum += split.sgstPaise
            }
            return Triple(taxableSum, cgstSum, sgstSum)
        }
}

data class DashboardMetrics(
    val todaySalesPaise: Long = 0L,
    val todayBillCount: Int = 0,
    val todayAvgBillPaise: Long = 0L,
    val cashInHandPaise: Long = 0L,
    val pendingUdharPaise: Long = 0L,
    val lowStockCount: Int = 0,
    val pendingSyncCount: Int = 0
)

data class CompletedInvoiceState(
    val bill: BillEntity,
    val items: List<BillItemEntity>
)

class BillPayViewModel(
    private val repository: BillPayRepository,
    val userId: String,
    val userEmail: String
) : ViewModel() {

    val language: StateFlow<AppLanguage> = repository.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.EN)

    val storeProfile: StateFlow<StoreProfileEntity?> = repository.observeStoreProfile(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val products: StateFlow<List<ProductEntity>> = repository.observeProducts(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<ProductEntity>> = repository.observeLowStockProducts(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.observeCustomers(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bills: StateFlow<List<BillEntity>> = repository.observeBills(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val heldBills: StateFlow<List<HeldBillEntity>> = repository.observeHeldBills(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val udharEntries: StateFlow<List<UdharEntryEntity>> = repository.observeAllUdharEntries(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.observeExpenses(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockPurchases: StateFlow<List<StockPurchaseEntity>> = repository.observeStockPurchases(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthBillItems: StateFlow<List<BillItemEntity>> = repository.observeBillItemsSince(
        userId = userId,
        sinceEpochMs = MoneyUtils.startOfMonthEpochMs()
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastSyncEpochMs: StateFlow<Long> = repository.lastSyncEpochFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        bills,
        customers,
        products,
        udharEntries,
        expenses
    ) { allBills, allCustomers, allProducts, allUdhar, allExpenses ->
        val startToday = MoneyUtils.startOfTodayEpochMs()
        val todayBills = allBills.filter { it.billedAtEpochMs >= startToday }
        val todaySales = todayBills.sumOf { it.grandTotalPaise }
        val billCount = todayBills.size
        val avgBill = if (billCount > 0) todaySales / billCount else 0L

        val todayCashSales = todayBills.sumOf { it.cashPaise }
        val todayCashRepayments = allUdhar
            .filter { it.occurredAtEpochMs >= startToday && it.entryType == "REPAYMENT" && it.paymentMode == "CASH" }
            .sumOf { it.amountPaise }
        val todayCashExpenses = allExpenses
            .filter { it.occurredAtEpochMs >= startToday && it.paymentMode == "CASH" }
            .sumOf { it.amountPaise }
        val cashInHand = todayCashSales + todayCashRepayments - todayCashExpenses

        val pendingUdhar = allCustomers.sumOf { it.udharBalancePaise }
        val lowStock = allProducts.count { it.stockQty <= it.lowStockThreshold }
        val pendingSync = allBills.count { it.syncStatus == SyncState.PENDING } +
            allProducts.count { it.syncStatus == SyncState.PENDING } +
            allCustomers.count { it.syncStatus == SyncState.PENDING } +
            allExpenses.count { it.syncStatus == SyncState.PENDING }

        DashboardMetrics(
            todaySalesPaise = todaySales,
            todayBillCount = billCount,
            todayAvgBillPaise = avgBill,
            cashInHandPaise = cashInHand,
            pendingUdharPaise = pendingUdhar,
            lowStockCount = lowStock,
            pendingSyncCount = pendingSync
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    private val _cart = MutableStateFlow(CartUiState())
    val cart: StateFlow<CartUiState> = _cart.asStateFlow()

    private val _lastCompletedInvoice = MutableStateFlow<CompletedInvoiceState?>(null)
    val lastCompletedInvoice: StateFlow<CompletedInvoiceState?> = _lastCompletedInvoice.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _storeSetupLoaded = MutableStateFlow(false)
    val storeSetupLoaded: StateFlow<Boolean> = _storeSetupLoaded.asStateFlow()

    init {
        viewModelScope.launch {
            // Perform initial sync on login (restores existing store profile/catalog on new devices)
            syncNow(silent = true)
            _storeSetupLoaded.value = true
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (language.value == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
            repository.setLanguage(next)
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncWithCloud(userId)
            _isSyncing.value = false
            if (!silent) {
                _syncMessage.value = result.errorMessage
                    ?: "Synced (${result.pushedCount} up, ${result.pulledCount} down)"
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun saveStoreProfile(
        storeName: String,
        storeType: String,
        phone: String,
        email: String,
        address: String,
        stateName: String,
        gstin: String,
        upiId: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveStoreProfile(
                userId = userId,
                storeName = storeName,
                storeType = storeType,
                phone = phone,
                email = email,
                address = address,
                stateName = stateName,
                gstin = gstin,
                upiId = upiId
            )
            onDone()
            syncNow(silent = true)
        }
    }

    fun saveProduct(
        existingId: String?,
        name: String,
        category: String,
        barcode: String,
        pricePaise: Long,
        gstRatePercent: Int,
        stockQty: Int,
        lowStockThreshold: Int,
        unit: String,
        photoUri: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveProduct(
                userId = userId,
                existingId = existingId,
                name = name,
                category = category,
                barcode = barcode,
                pricePaise = pricePaise,
                gstRatePercent = gstRatePercent,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold,
                unit = unit,
                photoUri = photoUri
            )
            onDone()
            syncNow(silent = true)
        }
    }

    fun archiveProduct(productId: String) {
        viewModelScope.launch {
            repository.archiveProduct(userId, productId)
            syncNow(silent = true)
        }
    }

    fun addToCart(product: ProductEntity) {
        _cart.update { state ->
            val existing = state.lines.find { it.product.id == product.id }
            val updatedLines = if (existing != null) {
                state.lines.map {
                    if (it.product.id == product.id) it.copy(product = product, quantity = it.quantity + 1) else it
                }
            } else {
                state.lines + CartLine(product = product, quantity = 1)
            }
            state.copy(lines = updatedLines)
        }
    }

    suspend fun scanAndAddBarcode(barcode: String): ProductEntity? {
        val cleaned = MoneyUtils.cleanBarcode(barcode)
        if (cleaned.isEmpty()) return null
        val product = repository.findProductByBarcode(userId, cleaned)
            ?: MoneyUtils.findMatchingProductByBarcode(products.value, cleaned)
            ?: return null
        addToCart(product)
        return product
    }

    fun updateCartQty(productId: String, delta: Int) {
        _cart.update { state ->
            val updated = state.lines.mapNotNull { line ->
                if (line.product.id != productId) line
                else {
                    val newQty = line.quantity + delta
                    if (newQty <= 0) null else line.copy(quantity = newQty)
                }
            }
            state.copy(lines = updated)
        }
    }

    fun setCartDiscountPaise(discountPaise: Long) {
        _cart.update { it.copy(discountPaise = discountPaise.coerceAtLeast(0L)) }
    }

    fun selectCartCustomer(customer: CustomerEntity?) {
        _cart.update { it.copy(selectedCustomer = customer) }
    }

    fun clearCart() {
        _cart.value = CartUiState()
    }

    fun holdCurrentBill(label: String, onDone: () -> Unit = {}) {
        val current = _cart.value
        if (current.lines.isEmpty()) return
        viewModelScope.launch {
            repository.holdCurrentBill(
                userId = userId,
                label = label,
                customer = current.selectedCustomer,
                discountPaise = current.effectiveDiscountPaise,
                lines = current.lines.map { CartLineInput(it.product, it.quantity) }
            )
            _cart.value = CartUiState()
            onDone()
        }
    }

    fun resumeHeldBill(held: HeldBillEntity) {
        viewModelScope.launch {
            val allProducts = products.value.associateBy { it.id }
            val restoredLines = mutableListOf<CartLine>()
            try {
                val arr = JSONArray(held.itemsJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val prod = allProducts[obj.getString("productId")]
                    val qty = obj.optInt("qty", 1)
                    if (prod != null && qty > 0) {
                        restoredLines.add(CartLine(prod, qty))
                    }
                }
            } catch (_: Exception) {
            }
            val cust = held.customerId?.let { cid -> customers.value.find { it.id == cid } }
            _cart.value = CartUiState(
                lines = restoredLines,
                discountPaise = held.discountPaise,
                selectedCustomer = cust,
                resumedHeldBillId = held.id
            )
        }
    }

    fun deleteHeldBill(heldId: String) {
        viewModelScope.launch {
            repository.deleteHeldBill(userId, heldId)
        }
    }

    fun completeBill(
        payment: PaymentSplitInput,
        onCompleted: (BillEntity) -> Unit
    ) {
        val current = _cart.value
        if (current.lines.isEmpty()) return
        viewModelScope.launch {
            val (bill, items) = repository.completeBill(
                userId = userId,
                lines = current.lines.map { CartLineInput(it.product, it.quantity) },
                discountPaise = current.effectiveDiscountPaise,
                customer = current.selectedCustomer,
                payment = payment,
                resumedHeldBillId = current.resumedHeldBillId
            )
            _lastCompletedInvoice.value = CompletedInvoiceState(bill, items)
            _cart.value = CartUiState()
            onCompleted(bill)
            syncNow(silent = true)
        }
    }

    fun loadInvoiceForView(billId: String, onLoaded: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.getBillWithItems(userId, billId)
            if (result != null) {
                _lastCompletedInvoice.value = CompletedInvoiceState(result.first, result.second)
                onLoaded()
            }
        }
    }

    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        notes: String,
        onSaved: (CustomerEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveCustomer(userId, existingId, name, phone, notes)
            onSaved(saved)
            syncNow(silent = true)
        }
    }

    fun observeCustomerLedger(customerId: String): Flow<List<UdharEntryEntity>> =
        repository.observeCustomerUdharEntries(userId, customerId)

    fun recordUdharRepayment(
        customerId: String,
        amountPaise: Long,
        paymentMode: String,
        note: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordUdharRepayment(userId, customerId, amountPaise, paymentMode, note)
            onDone()
            syncNow(silent = true)
        }
    }

    fun addExpense(
        title: String,
        category: String,
        amountPaise: Long,
        paymentMode: String,
        note: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addExpense(userId, title, category, amountPaise, paymentMode, note)
            onDone()
            syncNow(silent = true)
        }
    }

    fun recordStockPurchase(
        product: ProductEntity,
        quantityAdded: Int,
        costPaise: Long,
        supplierName: String,
        paymentMode: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordStockPurchase(
                userId = userId,
                product = product,
                quantityAdded = quantityAdded,
                costPaise = costPaise,
                supplierName = supplierName,
                paymentMode = paymentMode
            )
            onDone()
            syncNow(silent = true)
        }
    }
}
