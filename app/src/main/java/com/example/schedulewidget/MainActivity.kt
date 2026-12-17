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
            fun getBgPreset(): Int {
                val type = ScheduleStorage.getBgType(applicationContext)
                return if (type == "preset")
                    ScheduleStorage.getBgValue(applicationContext).toIntOrNull() ?: 0
                else -1
            }
        }, "Android")

        webView.loadUrl("file:///android_asset/index.html")
        WidgetUpdateReceiver.scheduleNext(applicationContext)
    }
}
