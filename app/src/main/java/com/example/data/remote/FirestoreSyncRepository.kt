package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.BillEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockPurchaseEntity
import com.example.data.local.StoreProfileEntity
import com.example.data.local.SyncState
import com.example.data.local.UdharEntryEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun pushStoreProfile(profile: StoreProfileEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/storeProfile/${profile.id}"
        return try {
            requireUserId().let { check(it == profile.userId) }
            val docRef = db.collection("users").document(uid)
                .collection("storeProfile").document(profile.id)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "storeName" to profile.storeName.take(100),
                        "storeType" to profile.storeType,
                        "phone" to profile.phone.take(20),
                        "email" to profile.email.take(100),
                        "address" to profile.address.take(250),
                        "stateName" to profile.stateName.take(60),
                        "gstin" to profile.gstin.take(20),
                        "upiId" to profile.upiId.take(100),
                        "deviceCode" to profile.deviceCode.take(12),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "storeName" to profile.storeName.take(100),
                        "storeType" to profile.storeType,
                        "phone" to profile.phone.take(20),
                        "email" to profile.email.take(100),
                        "address" to profile.address.take(250),
                        "stateName" to profile.stateName.take(60),
                        "gstin" to profile.gstin.take(20),
                        "upiId" to profile.upiId.take(100),
                        "deviceCode" to profile.deviceCode.take(12),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushProduct(product: ProductEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/products/${product.id}"
        return try {
            check(requireUserId() == product.userId)
            val docRef = db.collection("users").document(uid)
                .collection("products").document(product.id)
            val exists = docRef.get().await().exists()
            val cleanPhoto = product.photoUri?.takeIf { it.isNotBlank() }?.take(500)
            if (exists) {
                val updateMap = mutableMapOf<String, Any?>(
                    "name" to product.name.take(120),
                    "category" to product.category.take(50),
                    "barcode" to product.barcode.take(64),
                    "pricePaise" to product.pricePaise.coerceAtLeast(1L),
                    "gstRatePercent" to product.gstRatePercent,
                    "stockQty" to product.stockQty.coerceAtLeast(0),
                    "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0),
                    "unit" to product.unit.take(20),
                    "photoUri" to cleanPhoto,
                    "active" to product.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to product.name.take(120),
                    "category" to product.category.take(50),
                    "barcode" to product.barcode.take(64),
                    "pricePaise" to product.pricePaise.coerceAtLeast(1L),
                    "gstRatePercent" to product.gstRatePercent,
                    "stockQty" to product.stockQty.coerceAtLeast(0),
                    "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0),
                    "unit" to product.unit.take(20),
                    "photoUri" to cleanPhoto,
                    "active" to product.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushCustomer(customer: CustomerEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/customers/${customer.id}"
        return try {
            check(requireUserId() == customer.userId)
            val docRef = db.collection("users").document(uid)
                .collection("customers").document(customer.id)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "name" to customer.name.take(100),
                        "phone" to customer.phone.take(20),
                        "notes" to customer.notes.take(200),
                        "udharBalancePaise" to customer.udharBalancePaise.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to customer.name.take(100),
                        "phone" to customer.phone.take(20),
                        "notes" to customer.notes.take(200),
                        "udharBalancePaise" to customer.udharBalancePaise.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushBill(bill: BillEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/bills/${bill.id}"
        return try {
            check(requireUserId() == bill.userId)
            val docRef = db.collection("users").document(uid)
                .collection("bills").document(bill.id)
            if (docRef.get().await().exists()) {
                return Result.success(Unit)
            }
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "invoiceNumber" to bill.invoiceNumber.take(64),
                "customerId" to bill.customerId?.takeIf { it.isNotBlank() }?.take(128),
                "customerName" to bill.customerName?.takeIf { it.isNotBlank() }?.take(100),
                "subtotalPaise" to bill.subtotalPaise,
                "discountPaise" to bill.discountPaise,
                "taxablePaise" to bill.taxablePaise,
                "cgstPaise" to bill.cgstPaise,
                "sgstPaise" to bill.sgstPaise,
                "totalTaxPaise" to bill.totalTaxPaise,
                "grandTotalPaise" to bill.grandTotalPaise,
                "cashPaise" to bill.cashPaise,
                "upiPaise" to bill.upiPaise,
                "cardPaise" to bill.cardPaise,
                "udharPaise" to bill.udharPaise,
                "cashTenderedPaise" to bill.cashTenderedPaise,
                "changeReturnedPaise" to bill.changeReturnedPaise,
                "paymentSummary" to bill.paymentSummary.take(30),
                "itemsSummaryJson" to bill.itemsSummaryJson.take(8000),
                "billedAtEpochMs" to bill.billedAtEpochMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushUdharEntry(entry: UdharEntryEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/udharLedger/${entry.id}"
        return try {
            check(requireUserId() == entry.userId)
            val docRef = db.collection("users").document(uid)
                .collection("udharLedger").document(entry.id)
            if (docRef.get().await().exists()) return Result.success(Unit)
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "customerId" to entry.customerId,
                "billId" to entry.billId?.takeIf { it.isNotBlank() },
                "entryType" to entry.entryType,
                "amountPaise" to entry.amountPaise,
                "paymentMode" to entry.paymentMode,
                "note" to entry.note.take(200),
                "occurredAtEpochMs" to entry.occurredAtEpochMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushExpense(expense: ExpenseEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/expenses/${expense.id}"
        return try {
            check(requireUserId() == expense.userId)
            val docRef = db.collection("users").document(uid)
                .collection("expenses").document(expense.id)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "title" to expense.title.take(120),
                        "category" to expense.category.take(50),
                        "amountPaise" to expense.amountPaise,
                        "paymentMode" to expense.paymentMode,
                        "note" to expense.note.take(200),
                        "occurredAtEpochMs" to expense.occurredAtEpochMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to expense.title.take(120),
                        "category" to expense.category.take(50),
                        "amountPaise" to expense.amountPaise,
                        "paymentMode" to expense.paymentMode,
                        "note" to expense.note.take(200),
                        "occurredAtEpochMs" to expense.occurredAtEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushStockPurchase(purchase: StockPurchaseEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/stockPurchases/${purchase.id}"
        return try {
            check(requireUserId() == purchase.userId)
            val docRef = db.collection("users").document(uid)
                .collection("stockPurchases").document(purchase.id)
            if (docRef.get().await().exists()) return Result.success(Unit)
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "productId" to purchase.productId,
                    "productName" to purchase.productName.take(120),
                    "quantityAdded" to purchase.quantityAdded,
                    "costPaise" to purchase.costPaise,
                    "supplierName" to purchase.supplierName.take(120),
                    "paymentMode" to purchase.paymentMode,
                    "occurredAtEpochMs" to purchase.occurredAtEpochMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchStoreProfile(userId: String): Result<StoreProfileEntity?> {
        val path = "users/$userId/storeProfile/main"
        return try {
            requireUserId()
            val snap = db.collection("users").document(userId)
                .collection("storeProfile").document("main").get().await()
            if (!snap.exists()) return Result.success(null)
            val doc = snap.toObject(StoreProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(null)
            Result.success(
                StoreProfileEntity(
                    id = doc.id.ifBlank { "main" },
                    userId = userId,
                    storeName = doc.storeName,
                    storeType = doc.storeType,
                    phone = doc.phone,
                    email = doc.email,
                    address = doc.address,
                    stateName = doc.stateName,
                    gstin = doc.gstin,
                    upiId = doc.upiId,
                    deviceCode = doc.deviceCode,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    syncStatus = SyncState.SYNCED
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun fetchProducts(userId: String): Result<List<ProductEntity>> {
        val path = "users/$userId/products"
        return try {
            requireUserId()
            val snaps = db.collection("users").document(userId).collection("products").get().await()
            val items = snaps.toObjects(ProductDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).map { doc ->
                ProductEntity(
                    id = doc.id,
                    userId = userId,
                    name = doc.name,
                    category = doc.category,
                    barcode = doc.barcode,
                    pricePaise = doc.pricePaise,
                    gstRatePercent = doc.gstRatePercent.toInt(),
                    stockQty = doc.stockQty.toInt(),
                    lowStockThreshold = doc.lowStockThreshold.toInt(),
                    unit = doc.unit,
                    photoUri = doc.photoUri,
                    active = doc.active,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    syncStatus = SyncState.SYNCED
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCustomers(userId: String): Result<List<CustomerEntity>> {
        val path = "users/$userId/customers"
        return try {
            requireUserId()
            val snaps = db.collection("users").document(userId).collection("customers").get().await()
            val items = snaps.toObjects(CustomerDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).map { doc ->
                CustomerEntity(
                    id = doc.id,
                    userId = userId,
                    name = doc.name,
                    phone = doc.phone,
                    notes = doc.notes,
                    udharBalancePaise = doc.udharBalancePaise,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    syncStatus = SyncState.SYNCED
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchBills(userId: String): Result<List<BillEntity>> {
        val path = "users/$userId/bills"
        return try {
            requireUserId()
            val snaps = db.collection("users").document(userId).collection("bills").get().await()
            val items = snaps.toObjects(BillDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).map { doc ->
                BillEntity(
                    id = doc.id,
                    userId = userId,
                    invoiceNumber = doc.invoiceNumber,
                    customerId = doc.customerId,
                    customerName = doc.customerName,
                    subtotalPaise = doc.subtotalPaise,
                    discountPaise = doc.discountPaise,
                    taxablePaise = doc.taxablePaise,
                    cgstPaise = doc.cgstPaise,
                    sgstPaise = doc.sgstPaise,
                    totalTaxPaise = doc.totalTaxPaise,
                    grandTotalPaise = doc.grandTotalPaise,
                    cashPaise = doc.cashPaise,
                    upiPaise = doc.upiPaise,
                    cardPaise = doc.cardPaise,
                    udharPaise = doc.udharPaise,
                    cashTenderedPaise = doc.cashTenderedPaise,
                    changeReturnedPaise = doc.changeReturnedPaise,
                    paymentSummary = doc.paymentSummary,
                    itemsSummaryJson = doc.itemsSummaryJson,
                    billedAtEpochMs = doc.billedAtEpochMs,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: doc.billedAtEpochMs,
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: doc.billedAtEpochMs,
                    syncStatus = SyncState.SYNCED
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchUdharEntries(userId: String): Result<List<UdharEntryEntity>> {
        val path = "users/$userId/udharLedger"
        return try {
            requireUserId()
            val snaps = db.collection("users").document(userId).collection("udharLedger").get().await()
            val items = snaps.toObjects(UdharEntryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).map { doc ->
                UdharEntryEntity(
                    id = doc.id,
                    userId = userId,
                    customerId = doc.customerId,
                    billId = doc.billId,
                    entryType = doc.entryType,
                    amountPaise = doc.amountPaise,
                    paymentMode = doc.paymentMode,
                    note = doc.note,
                    occurredAtEpochMs = doc.occurredAtEpochMs,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: doc.occurredAtEpochMs,
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: doc.occurredAtEpochMs,
                    syncStatus = SyncState.SYNCED
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchExpenses(userId: String): Result<List<ExpenseEntity>> {
        val path = "users/$userId/expenses"
        return try {
            requireUserId()
            val snaps = db.collection("users").document(userId).collection("expenses").get().await()
            val items = snaps.toObjects(ExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).map { doc ->
                ExpenseEntity(
                    id = doc.id,
                    userId = userId,
                    title = doc.title,
                    category = doc.category,
                    amountPaise = doc.amountPaise,
                    paymentMode = doc.paymentMode,
                    note = doc.note,
                    occurredAtEpochMs = doc.occurredAtEpochMs,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: doc.occurredAtEpochMs,
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: doc.occurredAtEpochMs,
                    syncStatus = SyncState.SYNCED
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchStockPurchases(userId: String): Result<List<StockPurchaseEntity>> {
        val path = "users/$userId/stockPurchases"
        return try {
            requireUserId()
            val snaps = db.collection("users").document(userId).collection("stockPurchases").get().await()
            val items = snaps.toObjects(StockPurchaseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).map { doc ->
                StockPurchaseEntity(
                    id = doc.id,
                    userId = userId,
                    productId = doc.productId,
                    productName = doc.productName,
                    quantityAdded = doc.quantityAdded.toInt(),
                    costPaise = doc.costPaise,
                    supplierName = doc.supplierName,
                    paymentMode = doc.paymentMode,
                    occurredAtEpochMs = doc.occurredAtEpochMs,
                    createdAtEpochMs = doc.createdAt?.toDate()?.time ?: doc.occurredAtEpochMs,
                    updatedAtEpochMs = doc.updatedAt?.toDate()?.time ?: doc.occurredAtEpochMs,
                    syncStatus = SyncState.SYNCED
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }
}
