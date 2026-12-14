package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface StoreProfileDao {
    @Query("SELECT * FROM store_profile WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<StoreProfileEntity?>

    @Query("SELECT * FROM store_profile WHERE userId = :userId LIMIT 1")
    suspend fun getProfile(userId: String): StoreProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: StoreProfileEntity)

    @Query("SELECT * FROM store_profile WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPendingProfiles(userId: String, status: String = SyncState.PENDING): List<StoreProfileEntity>

    @Query("UPDATE store_profile SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE userId = :userId AND active = 1 ORDER BY name ASC")
    fun observeActiveProducts(userId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE userId = :userId AND active = 1 AND stockQty <= lowStockThreshold ORDER BY stockQty ASC")
    fun observeLowStockProducts(userId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE userId = :userId AND barcode = :barcode AND active = 1 ORDER BY updatedAtEpochMs DESC LIMIT 1")
    suspend fun findByBarcode(userId: String, barcode: String): ProductEntity?

    @Query("SELECT * FROM products WHERE userId = :userId AND active = 1 ORDER BY updatedAtEpochMs DESC")
    suspend fun getActiveProductsList(userId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getById(userId: String, id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(products: List<ProductEntity>)

    @Query("UPDATE products SET stockQty = MAX(0, stockQty - :qty), updatedAtEpochMs = :updatedAt, syncStatus = :syncStatus WHERE id = :productId AND userId = :userId")
    suspend fun decrementStock(userId: String, productId: String, qty: Int, updatedAt: Long, syncStatus: String = SyncState.PENDING)

    @Query("UPDATE products SET stockQty = stockQty + :qty, updatedAtEpochMs = :updatedAt, syncStatus = :syncStatus WHERE id = :productId AND userId = :userId")
    suspend fun incrementStock(userId: String, productId: String, qty: Int, updatedAt: Long, syncStatus: String = SyncState.PENDING)

    @Query("SELECT * FROM products WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPending(userId: String, status: String = SyncState.PENDING): List<ProductEntity>

    @Query("UPDATE products SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE userId = :userId ORDER BY udharBalancePaise DESC, name ASC")
    fun observeCustomers(userId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getById(userId: String, id: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(customers: List<CustomerEntity>)

    @Query("UPDATE customers SET udharBalancePaise = MAX(0, udharBalancePaise + :deltaPaise), updatedAtEpochMs = :updatedAt, syncStatus = :syncStatus WHERE id = :customerId AND userId = :userId")
    suspend fun adjustUdharBalance(userId: String, customerId: String, deltaPaise: Long, updatedAt: Long, syncStatus: String = SyncState.PENDING)

    @Query("SELECT * FROM customers WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPending(userId: String, status: String = SyncState.PENDING): List<CustomerEntity>

    @Query("UPDATE customers SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE userId = :userId ORDER BY billedAtEpochMs DESC")
    fun observeBills(userId: String): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE userId = :userId AND id = :billId LIMIT 1")
    suspend fun getBillById(userId: String, billId: String): BillEntity?

    @Query("SELECT * FROM bill_items WHERE billId = :billId")
    suspend fun getBillItems(billId: String): List<BillItemEntity>

    @Query("SELECT * FROM bill_items WHERE userId = :userId AND billId IN (SELECT id FROM bills WHERE userId = :userId AND billedAtEpochMs >= :sinceEpochMs)")
    fun observeBillItemsSince(userId: String, sinceEpochMs: Long): Flow<List<BillItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBills(bills: List<BillEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillItems(items: List<BillItemEntity>)

    @Query("SELECT * FROM invoice_counters WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getCounter(dateKey: String): InvoiceCounterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCounter(counter: InvoiceCounterEntity)

    @Query("SELECT * FROM bills WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPending(userId: String, status: String = SyncState.PENDING): List<BillEntity>

    @Query("UPDATE bills SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface HeldBillDao {
    @Query("SELECT * FROM held_bills WHERE userId = :userId ORDER BY createdAtEpochMs DESC")
    fun observeHeldBills(userId: String): Flow<List<HeldBillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(heldBill: HeldBillEntity)

    @Query("DELETE FROM held_bills WHERE id = :id AND userId = :userId")
    suspend fun deleteById(userId: String, id: String)
}

@Dao
interface UdharDao {
    @Query("SELECT * FROM udhar_entries WHERE userId = :userId ORDER BY occurredAtEpochMs DESC")
    fun observeAllEntries(userId: String): Flow<List<UdharEntryEntity>>

    @Query("SELECT * FROM udhar_entries WHERE userId = :userId AND customerId = :customerId ORDER BY occurredAtEpochMs DESC")
    fun observeCustomerEntries(userId: String, customerId: String): Flow<List<UdharEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: UdharEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<UdharEntryEntity>)

    @Query("SELECT * FROM udhar_entries WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPending(userId: String, status: String = SyncState.PENDING): List<UdharEntryEntity>

    @Query("UPDATE udhar_entries SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY occurredAtEpochMs DESC")
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id AND userId = :userId")
    suspend fun deleteById(userId: String, id: String)

    @Query("SELECT * FROM expenses WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPending(userId: String, status: String = SyncState.PENDING): List<ExpenseEntity>

    @Query("UPDATE expenses SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface StockPurchaseDao {
    @Query("SELECT * FROM stock_purchases WHERE userId = :userId ORDER BY occurredAtEpochMs DESC")
    fun observePurchases(userId: String): Flow<List<StockPurchaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(purchase: StockPurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(purchases: List<StockPurchaseEntity>)

    @Query("SELECT * FROM stock_purchases WHERE userId = :userId AND syncStatus = :status")
    suspend fun getPending(userId: String, status: String = SyncState.PENDING): List<StockPurchaseEntity>

    @Query("UPDATE stock_purchases SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun markSynced(userId: String, id: String, status: String = SyncState.SYNCED)
}

@Dao
interface BillingTransactionDao {
    /**
     * Atomically saves the completed bill, line items, stock decrements,
     * and udhar credit ledger update inside a single SQLite transaction.
     */
    @Transaction
    suspend fun saveBillAtomically(
        billDao: BillDao,
        productDao: ProductDao,
        customerDao: CustomerDao,
        udharDao: UdharDao,
        heldBillDao: HeldBillDao,
        dateKey: String,
        deviceCode: String,
        billWithoutInvoice: BillEntity,
        items: List<BillItemEntity>,
        resumedHeldBillId: String?
    ): BillEntity {
        val currentCounter = billDao.getCounter(dateKey)?.lastSequence ?: 0
        val nextSeq = currentCounter + 1
        billDao.upsertCounter(InvoiceCounterEntity(dateKey = dateKey, lastSequence = nextSeq))

        val invoiceNo = "INV-${deviceCode.uppercase()}-$dateKey-${nextSeq.toString().padStart(4, '0')}"
        val finalBill = billWithoutInvoice.copy(invoiceNumber = invoiceNo)

        billDao.insertBill(finalBill)
        billDao.insertBillItems(items)

        val now = finalBill.updatedAtEpochMs
        for (item in items) {
            productDao.decrementStock(
                userId = finalBill.userId,
                productId = item.productId,
                qty = item.quantity,
                updatedAt = now
            )
        }

        if (finalBill.udharPaise > 0L && !finalBill.customerId.isNullOrBlank()) {
            customerDao.adjustUdharBalance(
                userId = finalBill.userId,
                customerId = finalBill.customerId,
                deltaPaise = finalBill.udharPaise,
                updatedAt = now
            )
            udharDao.insert(
                UdharEntryEntity(
                    id = "ud_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    userId = finalBill.userId,
                    customerId = finalBill.customerId,
                    billId = finalBill.id,
                    entryType = "CREDIT",
                    amountPaise = finalBill.udharPaise,
                    paymentMode = "UDHAR",
                    note = "Bill $invoiceNo",
                    occurredAtEpochMs = finalBill.billedAtEpochMs,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                    syncStatus = SyncState.PENDING
                )
            )
        }

        if (!resumedHeldBillId.isNullOrBlank()) {
            heldBillDao.deleteById(finalBill.userId, resumedHeldBillId)
        }

        return finalBill
    }

    @Transaction
    suspend fun recordUdharRepaymentAtomically(
        customerDao: CustomerDao,
        udharDao: UdharDao,
        userId: String,
        customerId: String,
        amountPaise: Long,
        paymentMode: String,
        note: String,
        nowEpochMs: Long
    ) {
        customerDao.adjustUdharBalance(
            userId = userId,
            customerId = customerId,
            deltaPaise = -amountPaise,
            updatedAt = nowEpochMs
        )
        udharDao.insert(
            UdharEntryEntity(
                id = "ud_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                userId = userId,
                customerId = customerId,
                billId = null,
                entryType = "REPAYMENT",
                amountPaise = amountPaise,
                paymentMode = paymentMode,
                note = note.ifBlank { "Payment received" },
                occurredAtEpochMs = nowEpochMs,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
                syncStatus = SyncState.PENDING
            )
        )
    }

    @Transaction
    suspend fun recordStockPurchaseAtomically(
        productDao: ProductDao,
        stockPurchaseDao: StockPurchaseDao,
        purchase: StockPurchaseEntity
    ) {
        productDao.incrementStock(
            userId = purchase.userId,
            productId = purchase.productId,
            qty = purchase.quantityAdded,
            updatedAt = purchase.updatedAtEpochMs
        )
        stockPurchaseDao.insert(purchase)
    }
}
