package com.example.schedulewidget

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.Executors

object HolidayFetcher {
    private const val URL_STR =
        "https://rg.ru/post/kanikuly-uchebnom-godu-polnyj-kalendar-dlia-vseh-klassov.html"

    private val executor = Executors.newSingleThreadExecutor()

    fun fetchOnce(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        @Suppress("DEPRECATION")
        val hasNet = cm?.activeNetworkInfo?.isConnected == true
        if (!hasNet) return

        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val savedYear = ScheduleStorage.getHolidayYear(context)
        if (savedYear == currentYear && !ScheduleStorage.getHolidaysJson(context).isNullOrEmpty()) {
            // уже скачивали в этом году — не ходим
            return
        }

        executor.execute {
            var ok = false
            try {
                val conn = URL(URL_STR).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                conn.requestMethod = "GET"
                if (conn.responseCode == 200) {
                    val html = conn.inputStream.bufferedReader().use { it.readText() }
                    val list = parseHolidays(html, currentYear)
                    if (list.length() > 0) {
                        ScheduleStorage.setHolidaysJson(context, list.toString())
                        ScheduleStorage.setHolidayYear(context, currentYear)
                        ok = true
                    }
                }
            } catch (_: Exception) {
            } finally {
                if (ok) ScheduleStorage.setHolidayTried(context)
                Handler(Looper.getMainLooper()).post {
                    ScheduleWidgetProvider.updateAll(context)
                }
            }
        }
    }

    // -------- парсинг текста страницы --------
    private fun parseHolidays(html: String, year: Int): JSONArray {
        val arr = JSONArray()
        val text = html.replace(Regex("<[^>]+>"), " ") // убрать теги
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")

        // Примеры фраз на странице:
        // "осенние - с 26 октября по 3 ноября 2026 года"
        // "зимние - с 31 декабря 2026 года по 10 января 2027 года"
        // "весенние - с 27 марта по 4 апреля 2027 года"
        // "летние - с 27 мая по 31 августа 2027 года"
        // ищем все "с <день> <месяц> [год] по <день> <месяц> [год]"
        val months = mapOf(
            "января" to 1, "февраля" to 2, "марта" to 3, "апреля" to 4,
            "мая" to 5, "июня" to 6, "июля" to 7, "августа" to 8,
            "сентября" to 9, "октября" to 10, "ноября" to 11, "декабря" to 12
        )

        val re = Regex(
            "с\\s+(\\d{1,2})\\s+([а-яё]+)\\s*(?:\\d{4})?\\s*по\\s+(\\d{1,2})\\s+([а-яё]+)\\s*(\\d{4})?",
            RegexOption.IGNORE_CASE
        )

        var startYear = year
        var lastEnd: Calendar? = null

        for (m in re.findAll(text)) {
            val d1 = m.groupValues[1].toIntOrNull() ?: continue
            val m1 = months[m.groupValues[2].lowercase()] ?: continue
            val d2 = m.groupValues[3].toIntOrNull() ?: continue
            val m2 = months[m.groupValues[4].lowercase()] ?: continue
            val y2 = m.groupValues[5].toIntOrNull()

            val startCal = Calendar.getInstance()
            val endCal = Calendar.getInstance()

            // если год не указан, определяем логически (осень 2026 → 2026, зима 2026-2027 → 2026→2027)
            val startYearFinal = if (y2 != null && m1 > m2) y2 - 1 else (y2 ?: year)
            val endYearFinal = y2 ?: if (m2 < m1) year + 1 else year

            startCal.set(startYearFinal, m1 - 1, d1, 0, 0, 0)
            endCal.set(endYearFinal, m2 - 1, d2, 0, 0, 0)

            // отсекаем явно мусор (например, "с 15 по 21 февраля" без года)
            if (endCal.timeInMillis < startCal.timeInMillis) continue

            val obj = org.json.JSONObject()
            obj.put("start", fmtIso(startCal))
            obj.put("end", fmtIso(endCal))
            arr.put(obj)
            lastEnd = endCal
        }
        return arr
    }

    private fun fmtIso(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format("%04d-%02d-%02d", y, m, d)
    }
}
