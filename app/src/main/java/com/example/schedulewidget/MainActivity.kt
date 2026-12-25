package com.example.schedulewidget

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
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
            fun pickBgImage() {
                runOnUiThread {
                    val intent = Intent(Intent.ACTION_GET_CONTENT)
                    intent.addCategory(Intent.CATEGORY_OPENABLE)
                    intent.type = "image/*"
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivityForResult(
                        Intent.createChooser(intent, "Выберите картинку"),
                        REQ_PICK_BG
                    )
                }
            }

            @JavascriptInterface
            fun clearBgImage() {
                ScheduleStorage.clearBgImage(applicationContext)
                ScheduleWidgetProvider.updateAll(applicationContext)
            }

            @JavascriptInterface
            fun hasBgImage(): Boolean = ScheduleStorage.getBgImage(applicationContext) != null
        }, "Android")

        webView.loadUrl("file:///android_asset/index.html")
        WidgetUpdateReceiver.scheduleNext(applicationContext)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_BG && resultCode == RESULT_OK && data != null) {
            val uri: Uri = data.data ?: return
            try {
                val opts = BitmapFactory.Options()
                opts.inJustDecodeBounds = true
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }

                val maxW = 1200
                var scale = 1
                while (opts.outWidth / scale > maxW) scale *= 2

                val opts2 = BitmapFactory.Options()
                opts2.inSampleSize = scale
                val bmp: Bitmap? = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts2)
                }
                if (bmp != null) {
                    val file = File(filesDir, "widget_bg_top.png")
                    file.outputStream().use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    bmp.recycle()
                    ScheduleStorage.setBgImage(applicationContext, file.absolutePath)
                    ScheduleWidgetProvider.updateAll(applicationContext)
                    webView.post { webView.loadUrl("file:///android_asset/index.html") }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    companion object {
        private const val REQ_PICK_BG = 1001
    }
}
