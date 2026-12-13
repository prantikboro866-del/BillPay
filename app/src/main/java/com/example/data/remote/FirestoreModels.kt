package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StoreProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storeName: String = "",
    val storeType: String = "KIRANA",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val stateName: String = "",
    val gstin: String = "",
    val upiId: String = "",
    val deviceCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "General",
    val barcode: String = "",
    val pricePaise: Long = 0L,
    val gstRatePercent: Long = 0L,
    val stockQty: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val unit: String = "pcs",
    val photoUri: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val notes: String = "",
    val udharBalancePaise: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String? = null,
    val customerName: String? = null,
    val subtotalPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxablePaise: Long = 0L,
    val cgstPaise: Long = 0L,
    val sgstPaise: Long = 0L,
    val totalTaxPaise: Long = 0L,
    val grandTotalPaise: Long = 0L,
    val cashPaise: Long = 0L,
    val upiPaise: Long = 0L,
    val cardPaise: Long = 0L,
    val udharPaise: Long = 0L,
    val cashTenderedPaise: Long = 0L,
    val changeReturnedPaise: Long = 0L,
    val paymentSummary: String = "CASH",
    val itemsSummaryJson: String = "[]",
    val billedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UdharEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val billId: String? = null,
    val entryType: String = "CREDIT",
    val amountPaise: Long = 0L,
    val paymentMode: String = "UDHAR",
    val note: String = "",
    val occurredAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Other",
    val amountPaise: Long = 0L,
    val paymentMode: String = "CASH",
    val note: String = "",
    val occurredAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockPurchaseDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val quantityAdded: Long = 0L,
    val costPaise: Long = 0L,
    val supplierName: String = "",
    val paymentMode: String = "CASH",
    val occurredAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
