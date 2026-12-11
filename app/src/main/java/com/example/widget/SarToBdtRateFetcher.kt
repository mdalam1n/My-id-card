package com.example.widget

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object SarToBdtRateFetcher {

    private const val PREFS_NAME = "sar_bdt_widget_prefs"
    private const val KEY_RATE = "cached_sar_bdt_rate"
    private const val KEY_LAST_FETCH_MS = "last_fetch_timestamp_ms"
    private const val THREE_HOURS_MS = 3L * 60L * 60L * 1000L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val googleFinancePricePattern: Pattern =
        Pattern.compile("""data-last-price="([0-9]+(?:\.[0-9]+)?)"""")

    private val googleFinanceFallbackPattern: Pattern =
        Pattern.compile("""\[\s*"SAR\s*/\s*BDT"\s*,[^\]]*?,\s*([0-9]+(?:\.[0-9]+)?)""")

    fun formatRateText(rate: Double?): String {
        return if (rate != null && rate > 0.0) {
            String.format(Locale.US, "BDT:%.2f TK", rate)
        } else {
            "BDT:--.-- TK"
        }
    }

    fun getCachedRate(context: Context): Double? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getFloat(KEY_RATE, -1f)
        return if (raw > 0f) raw.toDouble() else null
    }

    fun isCacheStale(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastFetch = prefs.getLong(KEY_LAST_FETCH_MS, 0L)
        if (lastFetch <= 0L) return true
        return (System.currentTimeMillis() - lastFetch) >= THREE_HOURS_MS
    }

    fun saveCachedRate(context: Context, rate: Double) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_RATE, rate.toFloat())
            .putLong(KEY_LAST_FETCH_MS, System.currentTimeMillis())
            .apply()
    }

    /**
     * Fetches the live SAR -> BDT conversion rate from Google Finance first,
     * falling back to reliable public exchange-rate APIs if Google is blocked or unreachable.
     */
    fun fetchLatestRate(context: Context): Double? {
        val rate = fetchFromGoogleFinance()
            ?: fetchFromOpenExchangeApi()
            ?: fetchFromCurrencyApiCdn()

        if (rate != null && isValidSarToBdtRate(rate)) {
            saveCachedRate(context, rate)
            return rate
        }
        return getCachedRate(context)
    }

    internal fun parseGoogleFinanceHtml(html: String): Double? {
        val matcher = googleFinancePricePattern.matcher(html)
        if (matcher.find()) {
            val parsed = matcher.group(1)?.toDoubleOrNull()
            if (parsed != null && isValidSarToBdtRate(parsed)) {
                return parsed
            }
        }
        val fallbackMatcher = googleFinanceFallbackPattern.matcher(html)
        if (fallbackMatcher.find()) {
            val parsed = fallbackMatcher.group(1)?.toDoubleOrNull()
            if (parsed != null && isValidSarToBdtRate(parsed)) {
                return parsed
            }
        }
        return null
    }

    internal fun parseOpenErApiJson(json: String): Double? {
        return try {
            val root = JSONObject(json)
            val rates = root.optJSONObject("rates") ?: return null
            val bdt = rates.optDouble("BDT", -1.0)
            if (isValidSarToBdtRate(bdt)) bdt else null
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseCurrencyApiCdnJson(json: String): Double? {
        return try {
            val root = JSONObject(json)
            val sar = root.optJSONObject("sar") ?: return null
            val bdt = sar.optDouble("bdt", -1.0)
            if (isValidSarToBdtRate(bdt)) bdt else null
        } catch (_: Exception) {
            null
        }
    }

    private fun isValidSarToBdtRate(rate: Double): Boolean {
        return !rate.isNaN() && !rate.isInfinite() && rate in 5.0..500.0
    }

    private fun fetchFromGoogleFinance(): Double? {
        return try {
            val request = Request.Builder()
                .url("https://www.google.com/finance/quote/SAR-BDT")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                parseGoogleFinanceHtml(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFromOpenExchangeApi(): Double? {
        return try {
            val request = Request.Builder()
                .url("https://open.er-api.com/v6/latest/SAR")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                parseOpenErApiJson(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFromCurrencyApiCdn(): Double? {
        return try {
            val request = Request.Builder()
                .url("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/sar.json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                parseCurrencyApiCdnJson(body)
            }
        } catch (_: Exception) {
            null
        }
    }
}
