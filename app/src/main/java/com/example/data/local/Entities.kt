package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object SyncState {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
}

@Entity(tableName = "store_profile")
data class StoreProfileEntity(
    @PrimaryKey val id: String = "main",
    val userId: String,
    val storeName: String,
    val storeType: String, // KIRANA, COSMETICS, MEDICAL, GENERAL
    val phone: String,
    val email: String,
    val address: String,
    val stateName: String,
    val gstin: String,
    val upiId: String,
    val deviceCode: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["barcode"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val category: String,
    val barcode: String,
    val pricePaise: Long,
    val gstRatePercent: Int,
    val stockQty: Int,
    val lowStockThreshold: Int,
    val unit: String,
    val photoUri: String?,
    val active: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(
    tableName = "customers",
    indices = [Index(value = ["userId"])]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val phone: String,
    val notes: String,
    val udharBalancePaise: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(
    tableName = "bills",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["billedAtEpochMs"])
    ]
)
data class BillEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val invoiceNumber: String,
    val customerId: String?,
    val customerName: String?,
    val subtotalPaise: Long,
    val discountPaise: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val totalTaxPaise: Long,
    val grandTotalPaise: Long,
    val cashPaise: Long,
    val upiPaise: Long,
    val cardPaise: Long,
    val udharPaise: Long,
    val cashTenderedPaise: Long,
    val changeReturnedPaise: Long,
    val paymentSummary: String, // CASH, UPI, CARD, UDHAR, SPLIT
    val itemsSummaryJson: String,
    val billedAtEpochMs: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(
    tableName = "bill_items",
    indices = [Index(value = ["billId"])]
)
data class BillItemEntity(
    @PrimaryKey val id: String,
    val billId: String,
    val userId: String,
    val productId: String,
    val productName: String,
    val unit: String,
    val quantity: Int,
    val unitPricePaise: Long,
    val gstRatePercent: Int,
    val lineTotalPaise: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long
)

@Entity(tableName = "held_bills")
data class HeldBillEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val label: String,
    val customerId: String?,
    val customerName: String?,
    val discountPaise: Long,
    val itemsJson: String,
    val totalPaise: Long,
    val itemCount: Int,
    val createdAtEpochMs: Long
)

@Entity(
    tableName = "udhar_entries",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["customerId"])
    ]
)
data class UdharEntryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val customerId: String,
    val billId: String?,
    val entryType: String, // CREDIT, REPAYMENT
    val amountPaise: Long,
    val paymentMode: String, // UDHAR, CASH, UPI, CARD
    val note: String,
    val occurredAtEpochMs: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["userId"])]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val amountPaise: Long,
    val paymentMode: String, // CASH, UPI, BANK
    val note: String,
    val occurredAtEpochMs: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(
    tableName = "stock_purchases",
    indices = [Index(value = ["userId"])]
)
data class StockPurchaseEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val productId: String,
    val productName: String,
    val quantityAdded: Int,
    val costPaise: Long,
    val supplierName: String,
    val paymentMode: String, // CASH, UPI, CREDIT
    val occurredAtEpochMs: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val syncStatus: String = SyncState.PENDING
)

@Entity(tableName = "invoice_counters")
data class InvoiceCounterEntity(
    @PrimaryKey val dateKey: String, // YYYYMMDD
    val lastSequence: Int
)
