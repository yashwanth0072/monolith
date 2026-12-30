package com.monolith.finance.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.monolith.finance.domain.model.AppSettings
import com.monolith.finance.domain.model.TransactionTypeOption
import com.monolith.finance.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "monolith_settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {
    private object Keys {
        val hideBalances = booleanPreferencesKey("hide_balances")
        val defaultAccountId = longPreferencesKey("default_account_id")
        val defaultTransactionType = stringPreferencesKey("default_transaction_type")
    }

    override val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            AppSettings(
                hideBalances = prefs[Keys.hideBalances] ?: false,
                defaultAccountId = prefs[Keys.defaultAccountId],
                defaultTransactionType = prefs[Keys.defaultTransactionType] ?: TransactionTypeOption.EXPENSE.name,
            )
        }

    override suspend fun setHideBalances(hide: Boolean) {
        context.settingsDataStore.edit { it[Keys.hideBalances] = hide }
    }

    override suspend fun setDefaultAccount(accountId: Long?) {
        context.settingsDataStore.edit { prefs ->
            if (accountId == null) prefs.remove(Keys.defaultAccountId) else prefs[Keys.defaultAccountId] = accountId
        }
    }

    override suspend fun setDefaultTransactionType(type: String) {
        context.settingsDataStore.edit { it[Keys.defaultTransactionType] = type }
    }
}
