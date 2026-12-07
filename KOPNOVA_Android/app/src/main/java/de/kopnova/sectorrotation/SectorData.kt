package de.kopnova.sectorrotation

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Sektor-ETFs (Symbol -> deutscher Name), Reihenfolge wie im Python-Original. */
val SECTORS: Map<String, String> = linkedMapOf(
    "XLK" to "Technologie",
    "XLF" to "Finanzen",
    "XLE" to "Energie",
    "XLV" to "Gesundheit",
    "XLI" to "Industrie",
    "XLY" to "Zyklischer Konsum",
    "XLP" to "Basiskonsum",
    "XLB" to "Grundstoffe",
    "XLU" to "Versorger",
    "XLRE" to "Immobilien",
    "XLC" to "Kommunikation",
)

/** Ergebnis pro ETF. [value] ist null, wenn Daten fehlen (wird nie als 0 % gezeigt). */
data class SectorResult(
    val symbol: String,
    val value: Double?,
    val from: String,
    val to: String,
)

object SectorData {
    private val NEW_YORK = ZoneId.of("America/New_York")

    /**
     * Entspricht fetch() aus data.py: adjustierte Schlusskurse (1 Monat, Tagesraster),
     * heutiger US-Handelstag wird ausgeschlossen, Rendite = letzter Kurs / Kurs 5 Handelstage davor - 1.
     * Blockierend, daher nur aus einem Hintergrund-Dispatcher aufrufen.
     */
    fun fetch(symbol: String): SectorResult {
        return try {
            val url = URL(
                "https://query1.finance.yahoo.com/v8/finance/chart/$symbol" +
                    "?range=1mo&interval=1d&includeAdjustedClose=true"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) KOPNOVA/0.6")
                setRequestProperty("Accept", "application/json")
            }
            val body = try {
                if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            val result = JSONObject(body).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
            val meta = result.getJSONObject("meta")
            val zone = runCatching { ZoneId.of(meta.getString("exchangeTimezoneName")) }.getOrDefault(NEW_YORK)
            val stamps = result.getJSONArray("timestamp")
            val indicators = result.getJSONObject("indicators")
            val adj = indicators.optJSONArray("adjclose")?.optJSONObject(0)?.optJSONArray("adjclose")
            val closes = adj ?: indicators.getJSONArray("quote").getJSONObject(0).getJSONArray("close")

            val today: LocalDate = LocalDate.now(NEW_YORK)
            val series = ArrayList<Pair<LocalDate, Double>>()
            for (i in 0 until stamps.length()) {
                if (closes.isNull(i)) continue
                val price = closes.getDouble(i)
                if (!price.isFinite()) continue
                val day = Instant.ofEpochSecond(stamps.getLong(i)).atZone(zone).toLocalDate()
                // Heutige, evtl. unvollständige US-Handelssitzung ausschließen.
                if (day < today) series.add(day to price)
            }

            if (series.size < 6) throw IllegalStateException("Zu wenige Kurse")
            val start = series[series.size - 6]
            val end = series.last()
            if (start.second <= 0.0) throw IllegalStateException("Zu wenige Kurse")
            val value = (end.second / start.second - 1.0) * 100.0
            if (!value.isFinite()) throw IllegalStateException("Ungültiger Kurs")
            SectorResult(symbol, value, start.first.toString(), end.first.toString())
        } catch (e: Exception) {
            SectorResult(symbol, null, "", "")
        }
    }
}
