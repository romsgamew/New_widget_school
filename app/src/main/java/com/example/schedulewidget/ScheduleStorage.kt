package com.example.schedulewidget

import android.content.Context

object ScheduleStorage {
    private const val PREFS = "schedule_prefs"
    private const val KEY = "schedule_json"
    private const val KEY_HOLIDAY = "holiday_date"
    private const val KEY_HOLIDAY_END = "holiday_end_date"
    private const val KEY_HOLIDAY_TRIED = "holiday_tried"
    private const val KEY_BG_COLOR = "widget_bg_color"
    private const val KEY_BG_IMAGE = "widget_bg_image"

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

    fun getHolidayEnd(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_HOLIDAY_END, null)

    fun setHolidayEnd(context: Context, date: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_HOLIDAY_END, date).apply()
    }

    fun wasHolidayTried(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HOLIDAY_TRIED, false)

    fun setHolidayTried(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HOLIDAY_TRIED, true).apply()
    }

    fun setBgColor(context: Context, color: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_BG_COLOR, color).apply()
    }

    fun getBgColor(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_BG_COLOR, 0)

    fun setBgImage(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_BG_IMAGE, name).apply()
    }

    fun getBgImage(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BG_IMAGE, null)

    fun clearBgImage(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_BG_IMAGE).apply()
    }
}
