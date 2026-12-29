package com.example.schedulewidget

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object HolidayFetcher {
    private const val URL_STR = "https://romsgamew.github.io/New_widget_school/holiday.json" // вставь свой URL, например https://romsgamew.github.io/New_widget_school/holiday.json

    private val executor = Executors.newSingleThreadExecutor()

    fun fetchOnce(context: Context) {
        if (URL_STR.isBlank()) return

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        @Suppress("DEPRECATION")
        val hasNet = cm?.activeNetworkInfo?.isConnected == true
        if (!hasNet) return

        executor.execute {
            var ok = false
            try {
                val conn = URL(URL_STR).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.requestMethod = "GET"
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val json = JSONObject(body)
                    val holidays = json.optJSONArray("holidays")
                    if (holidays != null) {
                        ScheduleStorage.setHolidaysJson(context, holidays.toString())
                        ok = true
                    } else {
                        // fallback: одиночные даты
                        val date = json.optString("holidayDate", "").trim()
                        val endDate = json.optString("holidayEndDate", "").trim()
                        if (date.isNotEmpty()) {
                            val arr = org.json.JSONArray()
                            val obj = JSONObject()
                            obj.put("start", date)
                            if (endDate.isNotEmpty()) obj.put("end", endDate)
                            arr.put(obj)
                            ScheduleStorage.setHolidaysJson(context, arr.toString())
                            ok = true
                        }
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
}
