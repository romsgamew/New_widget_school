package com.example.schedulewidget

import android.content.Context

object ScheduleStorage {
    private const val PREFS = "schedule_prefs"
    private const val KEY = "schedule_json"
    private const val KEY_HOLIDAY = "holiday_date"
    private const val KEY_HOLIDAY_TRIED = "holiday_tried"

    private const val KEY_BG_TYPE = "widget_bg_type"      // preset | solid | gradient | image
    private const val KEY_BG_VALUE1 = "widget_bg_value1"  // preset index | #RRGGBB | image name
    private const val KEY_BG_VALUE2 = "widget_bg_value2"  // #RRGGBB для градиента

    fun saveRaw(context: Context, json: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, json).apply()
    }

    fun loadRaw(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}"

    fun getHoliday(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_HOLIDAY, null)

    fun setHoliday(context: Context, date: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_HOLIDAY, date).apply()
    }

    fun wasHolidayTried(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HOLIDAY_TRIED, false)

    fun setHolidayTried(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HOLIDAY_TRIED, true).apply()
    }

    // ---- Фон ----
    fun setBgPreset(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BG_TYPE, "preset")
            .putString(KEY_BG_VALUE1, index.toString())
            .putString(KEY_BG_VALUE2, "")
            .apply()
    }

    fun setBgSolid(context: Context, color: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BG_TYPE, "solid")
            .putString(KEY_BG_VALUE1, color)
            .putString(KEY_BG_VALUE2, "")
            .apply()
    }

    fun setBgGradient(context: Context, color1: String, color2: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BG_TYPE, "gradient")
            .putString(KEY_BG_VALUE1, color1)
            .putString(KEY_BG_VALUE2, color2)
            .apply()
    }

    fun setBgImage(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BG_TYPE, "image")
            .putString(KEY_BG_VALUE1, name)
            .putString(KEY_BG_VALUE2, "")
            .apply()
    }

    fun getBgType(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BG_TYPE, "preset") ?: "preset"

    fun getBgValue1(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BG_VALUE1, "0") ?: "0"

    fun getBgValue2(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BG_VALUE2, "") ?: ""
}
