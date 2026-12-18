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
            fun setBgGradient(color1: String, color2: String) {
                ScheduleStorage.setBgGradient(applicationContext, color1, color2)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun setBgImage(name: String) {
                ScheduleStorage.setBgImage(applicationContext, name)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun getBgType(): String = ScheduleStorage.getBgType(applicationContext)

            @JavascriptInterface
            fun getBgValue1(): String = ScheduleStorage.getBgValue1(applicationContext)

            @JavascriptInterface
            fun getBgValue2(): String = ScheduleStorage.getBgValue2(applicationContext)
        }, "Android")

        webView.loadUrl("file:///android_asset/index.html")
        WidgetUpdateReceiver.scheduleNext(applicationContext)
    }
}
