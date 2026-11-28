package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AngleMode
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hisabcalc_prefs")

class UserPreferencesRepository(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val ANGLE_MODE = stringPreferencesKey("angle_mode")
        val CALC_SOUND_ENABLED = booleanPreferencesKey("calc_sound_enabled")
        val CURRENCY_RATES_CACHE = stringPreferencesKey("currency_rates_cache")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val currencySymbol: Flow<String> = appContext.dataStore.data.map { prefs ->
        val raw = prefs[Keys.CURRENCY_SYMBOL] ?: "₹"
        if (raw in CurrencyFormatter.SUPPORTED_CURRENCIES) raw else "₹"
    }

    val angleMode: Flow<AngleMode> = appContext.dataStore.data.map { prefs ->
        if (prefs[Keys.ANGLE_MODE] == AngleMode.RAD.name) AngleMode.RAD else AngleMode.DEG
    }

    val calcSoundEnabled: Flow<Boolean> = appContext.dataStore.data.map { prefs ->
        prefs[Keys.CALC_SOUND_ENABLED] ?: true
    }

    val currencyRatesCache: Flow<CurrencyRatesSnapshot> = appContext.dataStore.data.map { prefs ->
        CurrencyRateService.parseRatesCache(prefs[Keys.CURRENCY_RATES_CACHE])
    }

    val appLanguage: Flow<AppLanguage> = appContext.dataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE])
    }

    suspend fun setCurrencySymbol(symbol: String) {
        val safe = if (symbol in CurrencyFormatter.SUPPORTED_CURRENCIES) symbol else "₹"
        appContext.dataStore.edit { prefs ->
            prefs[Keys.CURRENCY_SYMBOL] = safe
        }
    }

    suspend fun setAngleMode(mode: AngleMode) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.ANGLE_MODE] = mode.name
        }
    }

    suspend fun setCalcSoundEnabled(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.CALC_SOUND_ENABLED] = enabled
        }
    }

    suspend fun saveCurrencyRates(snapshot: CurrencyRatesSnapshot) {
        val encoded = CurrencyRateService.serializeRatesCache(snapshot)
        appContext.dataStore.edit { prefs ->
            prefs[Keys.CURRENCY_RATES_CACHE] = encoded
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.code
        }
    }
}
