package com.example.schedulewidget

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val webView = findViewById<WebView>(R.id.webView)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = WebViewClient()

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun saveData(json: String) {
                ScheduleStorage.saveRaw(applicationContext, json)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun loadData(): String = ScheduleStorage.loadRaw(applicationContext)

            @JavascriptInterface
            fun setBgColor(hex: String) {
                try {
                    val color = android.graphics.Color.parseColor(hex)
                    ScheduleStorage.setBgColor(applicationContext, color)
                    ScheduleStorage.clearBgImage(applicationContext)
                    ScheduleWidgetProvider.updateAll(applicationContext)
                } catch (_: Exception) {}
            }

            @JavascriptInterface
            fun getBgColor(): String {
                val c = ScheduleStorage.getBgColor(applicationContext)
                if (c == 0) return "#CCCCCC"
                return String.format("#%06X", 0xFFFFFF and c)
            }

            @JavascriptInterface
            fun setBgImage(name: String) {
                ScheduleStorage.setBgImage(applicationContext, name)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun clearBgImage() {
                ScheduleStorage.clearBgImage(applicationContext)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun getBgImage(): String = ScheduleStorage.getBgImage(applicationContext) ?: ""
        }, "Android")

        webView.loadUrl("file:///android_asset/index.html")
        WidgetUpdateReceiver.scheduleNext(applicationContext)
    }
}
