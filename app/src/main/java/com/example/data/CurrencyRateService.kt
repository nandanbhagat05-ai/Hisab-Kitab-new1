package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CurrencyInfo(
    val code: String,
    val name: String,
    val symbol: String
)

data class CurrencyRatesSnapshot(
    val ratesFromUsd: Map<String, Double>,
    val lastUpdatedLabel: String,
    val isLiveFetched: Boolean
)

object CurrencyRateService {

    val SUPPORTED_CURRENCIES = listOf(
        CurrencyInfo("INR", "Indian Rupee", "₹"),
        CurrencyInfo("USD", "US Dollar", "$"),
        CurrencyInfo("EUR", "Euro", "€"),
        CurrencyInfo("GBP", "British Pound", "£"),
        CurrencyInfo("AED", "UAE Dirham", "د.إ"),
        CurrencyInfo("SAR", "Saudi Riyal", "﷼"),
        CurrencyInfo("CAD", "Canadian Dollar", "C$"),
        CurrencyInfo("AUD", "Australian Dollar", "A$"),
        CurrencyInfo("JPY", "Japanese Yen", "¥")
    )

    // Baseline fallback rates (per 1 USD) used only before the first network fetch succeeds
    val BASELINE_USD_RATES = mapOf(
        "USD" to 1.0,
        "INR" to 84.40,
        "EUR" to 0.945,
        "GBP" to 0.790,
        "AED" to 3.6725,
        "SAR" to 3.75,
        "CAD" to 1.395,
        "AUD" to 1.535,
        "JPY" to 154.20
    )

    suspend fun fetchLiveUsdRates(): Result<CurrencyRatesSnapshot> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://open.er-api.com/v6/latest/USD")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("HTTP $code from rate server"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val ratesObj = json.getJSONObject("rates")
            val parsed = mutableMapOf<String, Double>()
            SUPPORTED_CURRENCIES.forEach { info ->
                val v = ratesObj.optDouble(info.code, Double.NaN)
                if (!v.isNaN() && v > 0.0) {
                    parsed[info.code] = v
                }
            }
            if (parsed.size < 3) {
                return@withContext Result.failure(IllegalStateException("Incomplete currency response"))
            }
            val timeStr = json.optString("time_last_update_utc", "Live")
                .substringBeforeLast(" +")
                .take(28)
            Result.success(
                CurrencyRatesSnapshot(
                    ratesFromUsd = parsed,
                    lastUpdatedLabel = timeStr,
                    isLiveFetched = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun convert(amount: Double, fromCode: String, toCode: String, usdRates: Map<String, Double>): Double {
        if (fromCode == toCode) return amount
        val fromPerUsd = usdRates[fromCode] ?: BASELINE_USD_RATES[fromCode] ?: 1.0
        val toPerUsd = usdRates[toCode] ?: BASELINE_USD_RATES[toCode] ?: 1.0
        val inUsd = amount / fromPerUsd
        return inUsd * toPerUsd
    }

    fun serializeRatesCache(snapshot: CurrencyRatesSnapshot): String {
        val root = JSONObject()
        root.put("updated", snapshot.lastUpdatedLabel)
        val ratesJson = JSONObject()
        snapshot.ratesFromUsd.forEach { (k, v) -> ratesJson.put(k, v) }
        root.put("rates", ratesJson)
        return root.toString()
    }

    fun parseRatesCache(raw: String?): CurrencyRatesSnapshot {
        if (raw.isNullOrBlank()) {
            return CurrencyRatesSnapshot(
                ratesFromUsd = BASELINE_USD_RATES,
                lastUpdatedLabel = "Offline baseline (tap Refresh for live rate)",
                isLiveFetched = false
            )
        }
        return try {
            val root = JSONObject(raw)
            val ratesJson = root.getJSONObject("rates")
            val map = BASELINE_USD_RATES.toMutableMap()
            SUPPORTED_CURRENCIES.forEach { info ->
                val v = ratesJson.optDouble(info.code, Double.NaN)
                if (!v.isNaN() && v > 0.0) map[info.code] = v
            }
            CurrencyRatesSnapshot(
                ratesFromUsd = map,
                lastUpdatedLabel = root.optString("updated", "Cached"),
                isLiveFetched = true
            )
        } catch (_: Exception) {
            CurrencyRatesSnapshot(
                ratesFromUsd = BASELINE_USD_RATES,
                lastUpdatedLabel = "Offline baseline",
                isLiveFetched = false
            )
        }
    }
}
