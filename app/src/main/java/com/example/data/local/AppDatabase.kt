package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StoreProfileEntity::class,
        ProductEntity::class,
        CustomerEntity::class,
        BillEntity::class,
        BillItemEntity::class,
        HeldBillEntity::class,
        UdharEntryEntity::class,
        ExpenseEntity::class,
        StockPurchaseEntity::class,
        InvoiceCounterEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storeProfileDao(): StoreProfileDao
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun billDao(): BillDao
    abstract fun heldBillDao(): HeldBillDao
    abstract fun udharDao(): UdharDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun stockPurchaseDao(): StockPurchaseDao
    abstract fun billingTransactionDao(): BillingTransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "billpay_offline_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
