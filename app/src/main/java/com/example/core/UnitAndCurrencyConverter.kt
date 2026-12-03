package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

enum class UnitCategory(val labelEn: String, val labelHi: String) {
    LENGTH("Length", "लंबाई"),
    WEIGHT("Weight", "वज़न"),
    TEMPERATURE("Temperature", "तापमान"),
    DATA("Data", "डेटा"),
    SPEED("Speed", "गति")
}

data class ConversionUnit(
    val id: String,
    val label: String,
    val toBaseFactor: Double
)

data class CurrencyRatesSnapshot(
    val ratesFromUsd: Map<String, Double>,
    val isLiveNetwork: Boolean,
    val lastUpdatedLabel: String
)

object UnitAndCurrencyConverter {

    val supportedCurrencies = listOf("USD", "INR", "EUR", "GBP", "JPY", "AED", "CAD", "AUD", "SGD")

    // Baseline fallback rates relative to 1 USD (explicitly labeled offline fallback when offline)
    val fallbackUsdRates: Map<String, Double> = mapOf(
        "USD" to 1.0,
        "INR" to 84.5,
        "EUR" to 0.94,
        "GBP" to 0.79,
        "JPY" to 152.0,
        "AED" to 3.67,
        "CAD" to 1.40,
        "AUD" to 1.54,
        "SGD" to 1.34
    )

    fun unitsFor(category: UnitCategory): List<ConversionUnit> = when (category) {
        UnitCategory.LENGTH -> listOf(
            ConversionUnit("m", "Meter (m)", 1.0),
            ConversionUnit("km", "Kilometer (km)", 1000.0),
            ConversionUnit("cm", "Centimeter (cm)", 0.01),
            ConversionUnit("ft", "Foot (ft)", 0.3048),
            ConversionUnit("mi", "Mile (mi)", 1609.344),
            ConversionUnit("in", "Inch (in)", 0.0254)
        )
        UnitCategory.WEIGHT -> listOf(
            ConversionUnit("kg", "Kilogram (kg)", 1.0),
            ConversionUnit("g", "Gram (g)", 0.001),
            ConversionUnit("lb", "Pound (lb)", 0.45359237),
            ConversionUnit("oz", "Ounce (oz)", 0.02834952),
            ConversionUnit("ton", "Metric Ton", 1000.0)
        )
        UnitCategory.TEMPERATURE -> listOf(
            ConversionUnit("C", "Celsius (°C)", 1.0),
            ConversionUnit("F", "Fahrenheit (°F)", 1.0),
            ConversionUnit("K", "Kelvin (K)", 1.0)
        )
        UnitCategory.DATA -> listOf(
            ConversionUnit("MB", "Megabyte (MB)", 1.0),
            ConversionUnit("KB", "Kilobyte (KB)", 1.0 / 1024.0),
            ConversionUnit("GB", "Gigabyte (GB)", 1024.0),
            ConversionUnit("TB", "Terabyte (TB)", 1024.0 * 1024.0)
        )
        UnitCategory.SPEED -> listOf(
            ConversionUnit("kmh", "km/h", 1.0 / 3.6),
            ConversionUnit("ms", "m/s", 1.0),
            ConversionUnit("mph", "mph", 0.44704)
        )
    }

    fun convertUnit(
        category: UnitCategory,
        value: Double,
        fromId: String,
        toId: String
    ): Double {
        if (fromId == toId) return value
        if (category == UnitCategory.TEMPERATURE) {
            val celsius = when (fromId) {
                "F" -> (value - 32.0) * 5.0 / 9.0
                "K" -> value - 273.15
                else -> value
            }
            return when (toId) {
                "F" -> (celsius * 9.0 / 5.0) + 32.0
                "K" -> celsius + 273.15
                else -> celsius
            }
        }
        val units = unitsFor(category)
        val fromUnit = units.firstOrNull { it.id == fromId } ?: return value
        val toUnit = units.firstOrNull { it.id == toId } ?: return value
        val baseValue = value * fromUnit.toBaseFactor
        return baseValue / toUnit.toBaseFactor
    }

    fun convertCurrency(
        amount: Double,
        fromCode: String,
        toCode: String,
        ratesFromUsd: Map<String, Double>
    ): Double {
        if (fromCode == toCode) return amount
        val fromRate = ratesFromUsd[fromCode] ?: fallbackUsdRates[fromCode] ?: 1.0
        val toRate = ratesFromUsd[toCode] ?: fallbackUsdRates[toCode] ?: 1.0
        val usd = amount / fromRate
        return usd * toRate
    }

    suspend fun fetchLiveUsdRates(): CurrencyRatesSnapshot = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://open.er-api.com/v6/latest/USD")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(body)
                val ratesObj = json.optJSONObject("rates")
                if (ratesObj != null) {
                    val map = mutableMapOf<String, Double>()
                    for (code in supportedCurrencies) {
                        val v = ratesObj.optDouble(code, Double.NaN)
                        if (!v.isNaN() && v > 0.0) {
                            map[code] = v
                        }
                    }
                    if (map.isNotEmpty()) {
                        val updated = json.optString("time_last_update_utc").take(22).ifBlank { "Live" }
                        return@withContext CurrencyRatesSnapshot(
                            ratesFromUsd = map,
                            isLiveNetwork = true,
                            lastUpdatedLabel = updated
                        )
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
        CurrencyRatesSnapshot(
            ratesFromUsd = fallbackUsdRates,
            isLiveNetwork = false,
            lastUpdatedLabel = "Offline baseline"
        )
    }
}
