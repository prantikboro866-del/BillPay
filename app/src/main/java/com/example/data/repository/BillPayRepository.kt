package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.AppLanguage
import com.example.data.local.AppPreferences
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
import com.example.data.remote.FirestoreSyncRepository
import com.example.util.MoneyUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CartLineInput(
    val product: ProductEntity,
    val quantity: Int
)

data class PaymentSplitInput(
    val cashPaise: Long = 0L,
    val upiPaise: Long = 0L,
    val cardPaise: Long = 0L,
    val udharPaise: Long = 0L,
    val cashTenderedPaise: Long = 0L
)

data class SyncSummary(
    val pushedCount: Int,
    val pulledCount: Int,
    val errorMessage: String? = null
)

class BillPayRepository(
    private val db: AppDatabase,
    private val remote: FirestoreSyncRepository,
    private val prefs: AppPreferences
) {
    private val storeProfileDao = db.storeProfileDao()
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val billDao = db.billDao()
    private val heldBillDao = db.heldBillDao()
    private val udharDao = db.udharDao()
    private val expenseDao = db.expenseDao()
    private val stockPurchaseDao = db.stockPurchaseDao()
    private val txDao = db.billingTransactionDao()

    val languageFlow: Flow<AppLanguage> = prefs.languageFlow
    val lastSyncEpochFlow: Flow<Long> = prefs.lastSyncEpochFlow

    suspend fun setLanguage(language: AppLanguage) = prefs.setLanguage(language)

    fun observeStoreProfile(userId: String): Flow<StoreProfileEntity?> =
        storeProfileDao.observeProfile(userId)

    fun observeProducts(userId: String): Flow<List<ProductEntity>> =
        productDao.observeActiveProducts(userId)

    fun observeLowStockProducts(userId: String): Flow<List<ProductEntity>> =
        productDao.observeLowStockProducts(userId)

    fun observeCustomers(userId: String): Flow<List<CustomerEntity>> =
        customerDao.observeCustomers(userId)

    fun observeBills(userId: String): Flow<List<BillEntity>> =
        billDao.observeBills(userId)

    fun observeBillItemsSince(userId: String, sinceEpochMs: Long): Flow<List<BillItemEntity>> =
        billDao.observeBillItemsSince(userId, sinceEpochMs)

    fun observeHeldBills(userId: String): Flow<List<HeldBillEntity>> =
        heldBillDao.observeHeldBills(userId)

    fun observeAllUdharEntries(userId: String): Flow<List<UdharEntryEntity>> =
        udharDao.observeAllEntries(userId)

    fun observeCustomerUdharEntries(userId: String, customerId: String): Flow<List<UdharEntryEntity>> =
        udharDao.observeCustomerEntries(userId, customerId)

    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>> =
        expenseDao.observeExpenses(userId)

    fun observeStockPurchases(userId: String): Flow<List<StockPurchaseEntity>> =
        stockPurchaseDao.observePurchases(userId)

    suspend fun getBillWithItems(userId: String, billId: String): Pair<BillEntity, List<BillItemEntity>>? {
        val bill = billDao.getBillById(userId, billId) ?: return null
        val items = billDao.getBillItems(billId)
        return bill to items
    }

    suspend fun findProductByBarcode(userId: String, barcode: String): ProductEntity? {
        val cleaned = MoneyUtils.cleanBarcode(barcode)
        if (cleaned.isEmpty()) return null
        productDao.findByBarcode(userId, cleaned)?.let { return it }
        val activeProducts = productDao.getActiveProductsList(userId)
        return MoneyUtils.findMatchingProductByBarcode(activeProducts, cleaned)
    }

    suspend fun saveStoreProfile(
        userId: String,
        storeName: String,
        storeType: String,
        phone: String,
        email: String,
        address: String,
        stateName: String,
        gstin: String,
        upiId: String
    ): StoreProfileEntity {
        val existing = storeProfileDao.getProfile(userId)
        val deviceCode = existing?.deviceCode?.takeIf { it.isNotBlank() } ?: prefs.getOrCreateDeviceCode()
        val now = System.currentTimeMillis()
        val entity = StoreProfileEntity(
            id = "main",
            userId = userId,
            storeName = storeName.trim(),
            storeType = storeType,
            phone = phone.trim(),
            email = email.trim(),
            address = address.trim(),
            stateName = stateName.trim(),
            gstin = gstin.trim().uppercase(),
            upiId = upiId.trim(),
            deviceCode = deviceCode,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
            syncStatus = SyncState.PENDING
        )
        storeProfileDao.upsertProfile(entity)
        return entity
    }

    suspend fun saveProduct(
        userId: String,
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
    ): ProductEntity {
        val existing = existingId?.let { productDao.getById(userId, it) }
        val now = System.currentTimeMillis()
        val id = existing?.id ?: "prd_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val entity = ProductEntity(
            id = id,
            userId = userId,
            name = name.trim(),
            category = category.trim().ifEmpty { "General" },
            barcode = MoneyUtils.cleanBarcode(barcode),
            pricePaise = pricePaise.coerceAtLeast(100L),
            gstRatePercent = gstRatePercent,
            stockQty = stockQty.coerceAtLeast(0),
            lowStockThreshold = lowStockThreshold.coerceAtLeast(0),
            unit = unit.trim().ifEmpty { "pcs" },
            photoUri = photoUri?.takeIf { it.isNotBlank() },
            active = true,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
            syncStatus = SyncState.PENDING
        )
        productDao.upsert(entity)
        return entity
    }

    suspend fun archiveProduct(userId: String, productId: String) {
        val existing = productDao.getById(userId, productId) ?: return
        productDao.upsert(
            existing.copy(
                active = false,
                updatedAtEpochMs = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING
            )
        )
    }

    suspend fun saveCustomer(
        userId: String,
        existingId: String?,
        name: String,
        phone: String,
        notes: String
    ): CustomerEntity {
        val existing = existingId?.let { customerDao.getById(userId, it) }
        val now = System.currentTimeMillis()
        val id = existing?.id ?: "cst_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val entity = CustomerEntity(
            id = id,
            userId = userId,
            name = name.trim(),
            phone = phone.trim(),
            notes = notes.trim(),
            udharBalancePaise = existing?.udharBalancePaise ?: 0L,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
            syncStatus = SyncState.PENDING
        )
        customerDao.upsert(entity)
        return entity
    }

    suspend fun holdCurrentBill(
        userId: String,
        label: String,
        customer: CustomerEntity?,
        discountPaise: Long,
        lines: List<CartLineInput>
    ) {
        if (lines.isEmpty()) return
        val arr = JSONArray()
        var subtotal = 0L
        var itemCount = 0
        for (line in lines) {
            val lineTotal = line.product.pricePaise * line.quantity.toLong()
            subtotal += lineTotal
            itemCount += line.quantity
            arr.put(
                JSONObject().apply {
                    put("productId", line.product.id)
                    put("qty", line.quantity)
                }
            )
        }
        val total = (subtotal - discountPaise).coerceAtLeast(0L)
        val held = HeldBillEntity(
            id = "hld_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            userId = userId,
            label = label.ifBlank { customer?.name ?: "Walk-in Hold" },
            customerId = customer?.id,
            customerName = customer?.name,
            discountPaise = discountPaise.coerceAtLeast(0L),
            itemsJson = arr.toString(),
            totalPaise = total,
            itemCount = itemCount,
            createdAtEpochMs = System.currentTimeMillis()
        )
        heldBillDao.upsert(held)
    }

    suspend fun deleteHeldBill(userId: String, heldId: String) {
        heldBillDao.deleteById(userId, heldId)
    }

    /**
     * Atomically completes billing:
     * - Calculates inclusive GST per line item (discount distributed proportionally)
     * - Assigns unique offline-safe invoice number (device code + date + atomic SQLite counter)
     * - Persists bill, items, stock decrements, and udhar credit in a single Room transaction
     */
    suspend fun completeBill(
        userId: String,
        lines: List<CartLineInput>,
        discountPaise: Long,
        customer: CustomerEntity?,
        payment: PaymentSplitInput,
        resumedHeldBillId: String?
    ): Pair<BillEntity, List<BillItemEntity>> {
        require(lines.isNotEmpty()) { "Cart is empty" }
        val now = System.currentTimeMillis()
        val billId = "bil_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val rawSubtotal = lines.sumOf { it.product.pricePaise * it.quantity.toLong() }
        val safeDiscount = discountPaise.coerceIn(0L, rawSubtotal)
        val grandTotal = (rawSubtotal - safeDiscount).coerceAtLeast(0L)

        // Distribute bill discount proportionally across lines so GST is exact on discounted value
        var remainingDiscount = safeDiscount
        val billItems = mutableListOf<BillItemEntity>()
        var totalTaxable = 0L
        var totalCgst = 0L
        var totalSgst = 0L

        lines.forEachIndexed { index, line ->
            val lineRaw = line.product.pricePaise * line.quantity.toLong()
            val lineDiscount = if (rawSubtotal <= 0L || safeDiscount == 0L) {
                0L
            } else if (index == lines.lastIndex) {
                remainingDiscount
            } else {
                ((safeDiscount * lineRaw) / rawSubtotal).also { remainingDiscount -= it }
            }
            val netLineTotal = (lineRaw - lineDiscount).coerceAtLeast(0L)
            val gst = MoneyUtils.calculateInclusiveGst(netLineTotal, line.product.gstRatePercent)
            totalTaxable += gst.taxablePaise
            totalCgst += gst.cgstPaise
            totalSgst += gst.sgstPaise

            billItems.add(
                BillItemEntity(
                    id = "bit_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    billId = billId,
                    userId = userId,
                    productId = line.product.id,
                    productName = line.product.name,
                    unit = line.product.unit,
                    quantity = line.quantity,
                    unitPricePaise = line.product.pricePaise,
                    gstRatePercent = line.product.gstRatePercent,
                    lineTotalPaise = netLineTotal,
                    taxablePaise = gst.taxablePaise,
                    cgstPaise = gst.cgstPaise,
                    sgstPaise = gst.sgstPaise
                )
            )
        }

        val itemsSummaryArr = JSONArray()
        for (bi in billItems) {
            itemsSummaryArr.put(
                JSONObject().apply {
                    put("productId", bi.productId)
                    put("name", bi.productName)
                    put("unit", bi.unit)
                    put("qty", bi.quantity)
                    put("unitPricePaise", bi.unitPricePaise)
                    put("gstRate", bi.gstRatePercent)
                    put("totalPaise", bi.lineTotalPaise)
                    put("taxablePaise", bi.taxablePaise)
                    put("cgstPaise", bi.cgstPaise)
                    put("sgstPaise", bi.sgstPaise)
                }
            )
        }

        val activeModes = listOfNotNull(
            if (payment.cashPaise > 0L) "CASH" else null,
            if (payment.upiPaise > 0L) "UPI" else null,
            if (payment.cardPaise > 0L) "CARD" else null,
            if (payment.udharPaise > 0L) "UDHAR" else null
        )
        val paymentSummary = when {
            activeModes.size > 1 -> "SPLIT"
            activeModes.size == 1 -> activeModes.first()
            else -> "CASH"
        }

        val changeReturned = if (payment.cashPaise > 0L && payment.cashTenderedPaise > payment.cashPaise) {
            payment.cashTenderedPaise - payment.cashPaise
        } else 0L

        val deviceCode = storeProfileDao.getProfile(userId)?.deviceCode?.takeIf { it.isNotBlank() }
            ?: prefs.getOrCreateDeviceCode()
        val dateKey = MoneyUtils.todayDateKey(now)

        val stubBill = BillEntity(
            id = billId,
            userId = userId,
            invoiceNumber = "",
            customerId = customer?.id,
            customerName = customer?.name,
            subtotalPaise = rawSubtotal,
            discountPaise = safeDiscount,
            taxablePaise = totalTaxable,
            cgstPaise = totalCgst,
            sgstPaise = totalSgst,
            totalTaxPaise = totalCgst + totalSgst,
            grandTotalPaise = grandTotal,
            cashPaise = payment.cashPaise,
            upiPaise = payment.upiPaise,
            cardPaise = payment.cardPaise,
            udharPaise = payment.udharPaise,
            cashTenderedPaise = payment.cashTenderedPaise,
            changeReturnedPaise = changeReturned,
            paymentSummary = paymentSummary,
            itemsSummaryJson = itemsSummaryArr.toString(),
            billedAtEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            syncStatus = SyncState.PENDING
        )

        val savedBill = txDao.saveBillAtomically(
            billDao = billDao,
            productDao = productDao,
            customerDao = customerDao,
            udharDao = udharDao,
            heldBillDao = heldBillDao,
            dateKey = dateKey,
            deviceCode = deviceCode,
            billWithoutInvoice = stubBill,
            items = billItems,
            resumedHeldBillId = resumedHeldBillId
        )

        return savedBill to billItems
    }

    suspend fun recordUdharRepayment(
        userId: String,
        customerId: String,
        amountPaise: Long,
        paymentMode: String,
        note: String
    ) {
        txDao.recordUdharRepaymentAtomically(
            customerDao = customerDao,
            udharDao = udharDao,
            userId = userId,
            customerId = customerId,
            amountPaise = amountPaise,
            paymentMode = paymentMode,
            note = note.trim(),
            nowEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun addExpense(
        userId: String,
        title: String,
        category: String,
        amountPaise: Long,
        paymentMode: String,
        note: String
    ) {
        val now = System.currentTimeMillis()
        expenseDao.upsert(
            ExpenseEntity(
                id = "exp_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = userId,
                title = title.trim(),
                category = category.trim().ifEmpty { "Other" },
                amountPaise = amountPaise.coerceAtLeast(100L),
                paymentMode = paymentMode,
                note = note.trim(),
                occurredAtEpochMs = now,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                syncStatus = SyncState.PENDING
            )
        )
    }

    suspend fun recordStockPurchase(
        userId: String,
        product: ProductEntity,
        quantityAdded: Int,
        costPaise: Long,
        supplierName: String,
        paymentMode: String
    ) {
        val now = System.currentTimeMillis()
        val purchase = StockPurchaseEntity(
            id = "pur_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = userId,
            productId = product.id,
            productName = product.name,
            quantityAdded = quantityAdded.coerceAtLeast(1),
            costPaise = costPaise.coerceAtLeast(0L),
            supplierName = supplierName.trim(),
            paymentMode = paymentMode,
            occurredAtEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            syncStatus = SyncState.PENDING
        )
        txDao.recordStockPurchaseAtomically(
            productDao = productDao,
            stockPurchaseDao = stockPurchaseDao,
            purchase = purchase
        )
    }

    /**
     * Pushes all PENDING offline Room records to Firestore and pulls any cloud records
     * into Room (supporting multi-device restore & backup).
     */
    suspend fun syncWithCloud(userId: String): SyncSummary {
        var pushed = 0
        var pulled = 0
        var firstError: String? = null

        try {
            // 1. Push pending local changes
            for (profile in storeProfileDao.getPendingProfiles(userId)) {
                remote.pushStoreProfile(profile)
                    .onSuccess { storeProfileDao.markSynced(userId, profile.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }
            for (product in productDao.getPending(userId)) {
                remote.pushProduct(product)
                    .onSuccess { productDao.markSynced(userId, product.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }
            for (customer in customerDao.getPending(userId)) {
                remote.pushCustomer(customer)
                    .onSuccess { customerDao.markSynced(userId, customer.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }
            for (bill in billDao.getPending(userId)) {
                remote.pushBill(bill)
                    .onSuccess { billDao.markSynced(userId, bill.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }
            for (entry in udharDao.getPending(userId)) {
                remote.pushUdharEntry(entry)
                    .onSuccess { udharDao.markSynced(userId, entry.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }
            for (expense in expenseDao.getPending(userId)) {
                remote.pushExpense(expense)
                    .onSuccess { expenseDao.markSynced(userId, expense.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }
            for (purchase in stockPurchaseDao.getPending(userId)) {
                remote.pushStockPurchase(purchase)
                    .onSuccess { stockPurchaseDao.markSynced(userId, purchase.id); pushed++ }
                    .onFailure { if (firstError == null) firstError = it.localizedMessage }
            }

            // 2. Pull cloud data if missing locally (safe merge: only insert/overwrite SYNCED rows)
            remote.fetchStoreProfile(userId).onSuccess { cloudProfile ->
                if (cloudProfile != null && storeProfileDao.getProfile(userId) == null) {
                    storeProfileDao.upsertProfile(cloudProfile)
                    pulled++
                }
            }
            remote.fetchProducts(userId).onSuccess { cloudProducts ->
                val pendingIds = productDao.getPending(userId).map { it.id }.toSet()
                val toInsert = cloudProducts.filter { it.id !in pendingIds }
                if (toInsert.isNotEmpty()) {
                    productDao.upsertAll(toInsert)
                    pulled += toInsert.size
                }
            }
            remote.fetchCustomers(userId).onSuccess { cloudCustomers ->
                val pendingIds = customerDao.getPending(userId).map { it.id }.toSet()
                val toInsert = cloudCustomers.filter { it.id !in pendingIds }
                if (toInsert.isNotEmpty()) {
                    customerDao.upsertAll(toInsert)
                    pulled += toInsert.size
                }
            }
            remote.fetchBills(userId).onSuccess { cloudBills ->
                val pendingIds = billDao.getPending(userId).map { it.id }.toSet()
                val toInsert = cloudBills.filter { it.id !in pendingIds }
                if (toInsert.isNotEmpty()) {
                    billDao.insertBills(toInsert)
                    // Also reconstruct bill_items if missing
                    val restoredItems = mutableListOf<BillItemEntity>()
                    for (b in toInsert) {
                        if (billDao.getBillItems(b.id).isEmpty()) {
                            restoredItems.addAll(parseBillItemsSummary(b))
                        }
                    }
                    if (restoredItems.isNotEmpty()) {
                        billDao.insertBillItems(restoredItems)
                    }
                    pulled += toInsert.size
                }
            }
            remote.fetchUdharEntries(userId).onSuccess { cloudEntries ->
                val pendingIds = udharDao.getPending(userId).map { it.id }.toSet()
                val toInsert = cloudEntries.filter { it.id !in pendingIds }
                if (toInsert.isNotEmpty()) {
                    udharDao.insertAll(toInsert)
                    pulled += toInsert.size
                }
            }
            remote.fetchExpenses(userId).onSuccess { cloudExpenses ->
                val pendingIds = expenseDao.getPending(userId).map { it.id }.toSet()
                val toInsert = cloudExpenses.filter { it.id !in pendingIds }
                if (toInsert.isNotEmpty()) {
                    expenseDao.upsertAll(toInsert)
                    pulled += toInsert.size
                }
            }
            remote.fetchStockPurchases(userId).onSuccess { cloudPurchases ->
                val pendingIds = stockPurchaseDao.getPending(userId).map { it.id }.toSet()
                val toInsert = cloudPurchases.filter { it.id !in pendingIds }
                if (toInsert.isNotEmpty()) {
                    stockPurchaseDao.insertAll(toInsert)
                    pulled += toInsert.size
                }
            }

            if (firstError == null) {
                prefs.setLastSyncEpochMs(System.currentTimeMillis())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            firstError = e.localizedMessage ?: "Sync error"
        }

        return SyncSummary(pushedCount = pushed, pulledCount = pulled, errorMessage = firstError)
    }

    private fun parseBillItemsSummary(bill: BillEntity): List<BillItemEntity> {
        return try {
            val arr = JSONArray(bill.itemsSummaryJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        BillItemEntity(
                            id = "${bill.id}_$i",
                            billId = bill.id,
                            userId = bill.userId,
                            productId = obj.optString("productId", ""),
                            productName = obj.optString("name", "Item"),
                            unit = obj.optString("unit", "pcs"),
                            quantity = obj.optInt("qty", 1),
                            unitPricePaise = obj.optLong("unitPricePaise", 0L),
                            gstRatePercent = obj.optInt("gstRate", 0),
                            lineTotalPaise = obj.optLong("totalPaise", 0L),
                            taxablePaise = obj.optLong("taxablePaise", 0L),
                            cgstPaise = obj.optLong("cgstPaise", 0L),
                            sgstPaise = obj.optLong("sgstPaise", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
