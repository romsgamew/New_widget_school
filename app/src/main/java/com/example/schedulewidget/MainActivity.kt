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
            fun setBgPreset(index: Int) {
                ScheduleStorage.setBgPreset(applicationContext, index)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun setBgSolid(color: String) {
                ScheduleStorage.setBgSolid(applicationContext, color)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun setBgGradient(c1: String, c2: String) {
                ScheduleStorage.setBgGradient(applicationContext, c1, c2)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun setBgImage(name: String) {
                ScheduleStorage.setBgImage(applicationContext, name)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }
        }, "Android")

        webView.loadUrl("file:///android_asset/index.html")
        WidgetUpdateReceiver.scheduleNext(applicationContext)
    }
}
