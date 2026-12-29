package com.example.schedulewidget

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object HolidayFetcher {package com.example.schedulewidget

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object HolidayFetcher {
    private const val URL_STR = ""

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
                    val date = json.optString("holidayDate", "").trim()
                    val endDate = json.optString("holidayEndDate", "").trim()
                    if (date.isNotEmpty()) {
                        ScheduleStorage.setHoliday(context, date)
                        ok = true
                    }
                    if (endDate.isNotEmpty()) ScheduleStorage.setHolidayEnd(context, endDate)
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
    // Сюда вставь ссылку на JSON вида {"holidayDate":"2027-01-10"}.
    // Пример: "https://твой_логин.github.io/New_widget_school/holiday.json"
    private const val URL_STR = "https://romsgamew.github.io/New_widget_school/holiday.json"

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
                    val date = JSONObject(body).optString("holidayDate", "").trim()
                    if (date.isNotEmpty()) {
                        ScheduleStorage.setHoliday(context, date)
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
}
