package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.billPayDataStore by preferencesDataStore(name = "billpay_prefs")

enum class AppLanguage {
    EN, HI
}

class AppPreferences(private val context: Context) {

    private val keyLanguage = stringPreferencesKey("language")
    private val keyDeviceCode = stringPreferencesKey("device_code")
    private val keyLastSync = longPreferencesKey("last_sync_epoch_ms")

    val languageFlow: Flow<AppLanguage> = context.billPayDataStore.data.map { prefs ->
        when (prefs[keyLanguage]) {
            "HI" -> AppLanguage.HI
            else -> AppLanguage.EN
        }
    }

    val lastSyncEpochFlow: Flow<Long> = context.billPayDataStore.data.map { prefs ->
        prefs[keyLastSync] ?: 0L
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.billPayDataStore.edit { prefs ->
            prefs[keyLanguage] = lang.name
        }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        context.billPayDataStore.edit { prefs ->
            prefs[keyLastSync] = epochMs
        }
    }

    /**
     * Generates and persists a stable 4-character alphanumeric device code once per install
     * so offline invoice numbers remain globally unique across multiple devices.
     */
    suspend fun getOrCreateDeviceCode(): String {
        val existing = context.billPayDataStore.data.first()[keyDeviceCode]
        if (!existing.isNullOrBlank()) return existing
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        val generated = buildString {
            repeat(4) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
        context.billPayDataStore.edit { prefs ->
            prefs[keyDeviceCode] = generated
        }
        return generated
    }
}
