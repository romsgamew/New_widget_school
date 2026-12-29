package com.example.schedulewidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateWidget(context, mgr, id)
        WidgetUpdateReceiver.scheduleNext(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, mgr: AppWidgetManager, widgetId: Int, newOptions: Bundle) {
        updateWidget(context, mgr, widgetId)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdateReceiver.scheduleNext(context)
    }

    companion object {
        private val DAYS = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")
        private val DAYS_FULL = listOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")
        private const val MAX_LESSONS = 8
        private val ROW_IDS = intArrayOf(
            R.id.wLes1, R.id.wLes2, R.id.wLes3, R.id.wLes4,
            R.id.wLes5, R.id.wLes6, R.id.wLes7, R.id.wLes8
        )

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) updateWidget(context, mgr, id)
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            val data = try { JSONObject(ScheduleStorage.loadRaw(context)) } catch (e: Exception) { JSONObject() }

            // ---- Фон ----
            var lightBg = true
            val bgImageName = ScheduleStorage.getBgImage(context)
            if (!bgImageName.isNullOrEmpty()) {
                val resId = context.resources.getIdentifier(bgImageName, "drawable", context.packageName)
                if (resId != 0) {
                    views.setInt(R.id.widget_root, "setBackgroundResource", resId)
                    lightBg = bgIsLight(context, bgImageName)
                } else {
                    val bgColor = ScheduleStorage.getBgColor(context)
                    val col = if (bgColor != 0) bgColor else Color.parseColor("#CCCCCC")
                    views.setInt(R.id.widget_root, "setBackgroundColor", col)
                    lightBg = isLight(col)
                }
            } else {
                val bgColor = ScheduleStorage.getBgColor(context)
                val col = if (bgColor != 0) bgColor else Color.parseColor("#CCCCCC")
                views.setInt(R.id.widget_root, "setBackgroundColor", col)
                lightBg = isLight(col)
            }

            val textColor = if (lightBg) Color.BLACK else Color.WHITE
            val dimColor = if (lightBg) Color.parseColor("#66000000") else Color.parseColor("#88FFFFFF")

            val now = Calendar.getInstance()
            val dow = now.get(Calendar.DAY_OF_WEEK)
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val timeNow = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now.time)

            views.setTextColor(R.id.wDate, textColor)
            views.setTextColor(R.id.wDow, textColor)
            views.setTextColor(R.id.wStatusTitle, textColor)
            views.setTextColor(R.id.wStatusSub, textColor)
            views.setTextColor(R.id.wStatusDetail, textColor)
            views.setTextColor(R.id.wHoliday, textColor)
            views.setTextColor(R.id.wEmptyRight, textColor)
            views.setTextColor(R.id.wRightNote, textColor)
            views.setInt(R.id.wDivider, "setBackgroundColor", textColor)

            views.setTextViewText(R.id.wDate, SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(now.time))
            views.setTextViewText(R.id.wDow, DAYS_FULL[dow - 1])
            views.setTextViewText(R.id.wHoliday, holidayText(context, data, now))

            views.setViewVisibility(R.id.wRightNote, View.GONE)
            views.setViewVisibility(R.id.wStars, View.GONE)
            views.setViewVisibility(R.id.wEmptyRight, View.GONE)
            views.setTextViewText(R.id.wRightNote, "")
            views.setTextViewText(R.id.wStars, "")
            views.setTextViewText(R.id.wEmptyRight, "")

            // ---- Каникулы ----
            val currentHoliday = findCurrentOrNextHoliday(context, data, now)
            if (currentHoliday != null && isNowInHoliday(now, currentHoliday)) {
                views.setTextViewText(R.id.wStatusTitle, "Каникулы! 🎉😎")
                views.setTextColor(R.id.wStatusTitle, Color.parseColor("#D32F2F"))
                val endStr = currentHoliday.optString("end", "").trim()
                val endLine = if (endStr.isNotEmpty()) "\nдо ${fmtDateRu(endStr)}" else ""
                views.setTextViewText(R.id.wStatusSub, "Уроки? Какие ещё уроки?\nСейчас же... каникулы! ⚡$endLine")
                views.setTextViewText(R.id.wStatusDetail, timeNow)
                hideAllRows(views)
                mgr.updateAppWidget(widgetId, views)
                return
            }

            // ---- Выходной ----
            val isSunday = dow == Calendar.SUNDAY
            val isSaturday = dow == Calendar.SATURDAY
            val saturdayLessons = if (isSaturday) dayLessonNames(data, "Суббота") else emptyList()
            val isDayOff = isSunday || (isSaturday && saturdayLessons.isEmpty())

            if (isDayOff) {
                views.setTextViewText(R.id.wStatusTitle, "😎 Выходной день 😎")
                views.setTextViewText(R.id.wStatusSub, "Делай Д/З и делай что душе угодно!")
                views.setTextViewText(R.id.wStatusDetail, timeNow)

                val nextLessons = dayLessonNames(data, "Понедельник")
                if (nextLessons.isNotEmpty()) {
                    showRows(views, nextLessons, textColor)
                } else {
                    hideAllRows(views)
                    views.setViewVisibility(R.id.wRightNote, View.VISIBLE)
                    views.setTextViewText(R.id.wRightNote, "Уроки на след.\nрабочий день\nне заданы")
                }
                mgr.updateAppWidget(widgetId, views)
                return
            }

            // ---- Учебный день ----
            val dayName = DAYS[dow - 2]
            val schedule = buildSchedule(data, dayName)

            if (schedule.isEmpty()) {
                views.setTextViewText(R.id.wStatusTitle, timeNow)
                views.setTextViewText(R.id.wStatusSub, "")
                views.setTextViewText(R.id.wStatusDetail, "")
                hideAllRows(views)
                views.setViewVisibility(R.id.wEmptyRight, View.VISIBLE)
                views.setTextViewText(R.id.wEmptyRight, "У вас не заданы\nуроки в приложении!")
                mgr.updateAppWidget(widgetId, views)
                return
            }

            var curIdx = -1
            var curType: String? = null
            var nextIdx = -1
            for (i in schedule.indices) {
                val s = schedule[i]
                if (nowMin in s.start until s.end) {
                    curIdx = i; curType = "lesson"; nextIdx = if (i + 1 < schedule.size) i + 1 else -1; break
                }
                if (nowMin in s.end until (s.end + s.br)) {
                    curIdx = i; curType = "break"; nextIdx = if (i + 1 < schedule.size) i + 1 else -1; break
                }
            }

            when {
                curType == "lesson" -> {
                    val l = schedule[curIdx]
                    val next = if (nextIdx >= 0) schedule[nextIdx] else null
                    views.setTextViewText(R.id.wStatusTitle, "Текущий урок:\n${l.name}")
                    views.setTextViewText(R.id.wStatusSub, "Следующий урок: ${next?.name ?: "—"}\nВремя до окончания урока: ${fmtDur(l.end - nowMin)}")
                    views.setTextViewText(R.id.wStatusDetail, "$timeNow\nСколько длится следующая перемена: ${fmtDur(l.br)}")
                }
                curType == "break" -> {
                    val b = schedule[curIdx]
                    val next = if (nextIdx >= 0) schedule[nextIdx] else null
                    val bLeft = (b.end + b.br) - nowMin
                    views.setTextViewText(R.id.wStatusTitle, "🎉 Перемена! 🎉")
                    views.setTextViewText(R.id.wStatusSub, "Отдыхай и набирайся сил!\nСледующий урок: ${next?.name ?: "—"}")
                    views.setTextViewText(R.id.wStatusDetail, "$timeNow\nСколько осталось времени до окончания перемены: ${fmtDur(bLeft)}")
                }
                nowMin < schedule[0].start -> {
                    val first = schedule[0]
                    views.setTextViewText(R.id.wStatusTitle, "Скоро начало:\n${first.name}")
                    views.setTextViewText(R.id.wStatusSub, "До начала: ${fmtDur(first.start - nowMin)}\nНачало в ${fmtHHMM(first.start)}")
                    views.setTextViewText(R.id.wStatusDetail, timeNow)
                }
                else -> {
                    val last = schedule.last()
                    views.setTextViewText(R.id.wStatusTitle, "🎉 Уроки закончились! 🎉")
                    views.setTextViewText(R.id.wStatusSub, "Делу время, а потехе час!")
                    views.setTextViewText(R.id.wStatusDetail, "$timeNow\nПоследний: ${last.name} до ${fmtHHMM(last.end)}")
                    views.setViewVisibility(R.id.wStars, View.VISIBLE)
                    views.setTextViewText(R.id.wStars, "⭐ ⭐ ⭐")
                }
            }

            for (i in 0 until MAX_LESSONS) {
                val rowId = ROW_IDS[i]
                if (i < schedule.size) {
                    val l = schedule[i]
                    views.setViewVisibility(rowId, View.VISIBLE)
                    when {
                        i == curIdx && curType == "lesson" -> {
                            views.setTextViewText(rowId, "➡ ${l.num}. ${l.name} ⬅")
                            views.setInt(rowId, "setBackgroundColor", Color.parseColor("#55D32F2F"))
                            views.setTextColor(rowId, textColor)
                        }
                        i == nextIdx && curType != "lesson" || (i == curIdx && curType == "break") -> {
                            views.setTextViewText(rowId, "⇨ ${l.num}. ${l.name} ⇦")
                            views.setInt(rowId, "setBackgroundColor", Color.parseColor("#33D32F2F"))
                            views.setTextColor(rowId, textColor)
                        }
                        nowMin >= l.end -> {
                            views.setTextViewText(rowId, "${l.num}. ${l.name}")
                            views.setInt(rowId, "setBackgroundColor", Color.TRANSPARENT)
                            views.setTextColor(rowId, dimColor)
                        }
                        else -> {
                            views.setTextViewText(rowId, "${l.num}. ${l.name}")
                            views.setInt(rowId, "setBackgroundColor", Color.TRANSPARENT)
                            views.setTextColor(rowId, textColor)
                        }
                    }
                } else {
                    views.setViewVisibility(rowId, View.GONE)
                }
            }

            mgr.updateAppWidget(widgetId, views)
        }

        // ---- Каникулы: разбор списка ----
        private fun getHolidaysArray(context: Context, data: JSONObject): JSONArray {
            val fromData = data.optJSONArray("holidays")
            if (fromData != null && fromData.length() > 0) return fromData

            val fromStorage = ScheduleStorage.getHolidaysJson(context)
            if (!fromStorage.isNullOrEmpty()) {
                try {
                    val arr = JSONArray(fromStorage)
                    if (arr.length() > 0) return arr
                } catch (_: Exception) {}
            }

            // fallback: одиночные даты holidayDate/holidayEndDate
            val start = data.optString("holidayDate", "").trim()
            val end = data.optString("holidayEndDate", "").trim()
            if (start.isNotEmpty()) {
                val arr = JSONArray()
                val obj = JSONObject()
                obj.put("start", start)
                if (end.isNotEmpty()) obj.put("end", end)
                arr.put(obj)
                return arr
            }
            return JSONArray()
        }

        private fun findCurrentOrNextHoliday(context: Context, data: JSONObject, now: Calendar): JSONObject? {
            val arr = getHolidaysArray(context, data)
            if (arr.length() == 0) return null

            val nowMs = now.timeInMillis
            var best: JSONObject? = null
            var bestStart = Long.MAX_VALUE

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val startStr = obj.optString("start", "").trim()
                val endStr = obj.optString("end", "").trim()
                val start = parseDate(startStr) ?: continue
                val end = if (endStr.isNotEmpty()) parseDate(endStr) else null

                // текущие каникулы
                if (end != null && nowMs >= start.timeInMillis && nowMs < end.timeInMillis) {
                    return obj
                }
                if (end == null && nowMs >= start.timeInMillis) {
                    return obj
                }
                // следующие (start > now)
                if (start.timeInMillis > nowMs && start.timeInMillis < bestStart) {
                    best = obj
                    bestStart = start.timeInMillis
                }
            }
            return best
        }

        private fun isNowInHoliday(now: Calendar, obj: JSONObject): Boolean {
            val startStr = obj.optString("start", "").trim()
            val endStr = obj.optString("end", "").trim()
            val start = parseDate(startStr) ?: return false
            val end = if (endStr.isNotEmpty()) parseDate(endStr) else null
            return if (end == null) now.timeInMillis >= start.timeInMillis
            else now.timeInMillis >= start.timeInMillis && now.timeInMillis < end.timeInMillis
        }

        private fun parseDate(dateStr: String): Calendar? {
            val parts = dateStr.split("-")
            if (parts.size != 3) return null
            return try {
                val y = parts[0].toInt(); val m = parts[1].toInt(); val d = parts[2].toInt()
                val cal = Calendar.getInstance()
                cal.set(y, m - 1, d, 0, 0, 0)
                cal
            } catch (_: Exception) { null }
        }

        private fun fmtDateRu(iso: String): String {
            val parts = iso.split("-")
            if (parts.size != 3) return iso
            return "${parts[2]}.${parts[1]}.${parts[0]}"
        }

        private fun holidayText(context: Context, data: JSONObject, now: Calendar): String {
            val arr = getHolidaysArray(context, data)
            if (arr.length() == 0) {
                if (!ScheduleStorage.wasHolidayTried(context)) HolidayFetcher.fetchOnce(context)
                return "Время до каникул:\nукажите дату"
            }

            val nowMs = now.timeInMillis

            // ищем текущие или ближайшие
            var current: JSONObject? = null
            var next: JSONObject? = null
            var nextStart = Long.MAX_VALUE

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val start = parseDate(obj.optString("start", "")) ?: continue
                val endStr = obj.optString("end", "")
                val end = if (endStr.isNotEmpty()) parseDate(endStr) else null

                if (end != null && nowMs >= start.timeInMillis && nowMs < end.timeInMillis) {
                    current = obj
                    break
                }
                if (end == null && nowMs >= start.timeInMillis) {
                    current = obj
                    break
                }
                if (start.timeInMillis > nowMs && start.timeInMillis < nextStart) {
                    next = obj
                    nextStart = start.timeInMillis
                }
            }

            if (current != null) {
                val start = parseDate(current.optString("start", ""))
                val endStr = current.optString("end", "")
                val end = if (endStr.isNotEmpty()) parseDate(endStr) else null
                if (end != null && start != null) {
                    val daysLeft = Math.ceil((end.timeInMillis - nowMs) / 86400000.0).toInt()
                    return "Каникулы до\n${fmtDateRu(endStr)}\n(осталось $daysLeft дн.)"
                }
                return "Каникулы! 🎉"
            }

            if (next != null) {
                val startStr = next.optString("start", "")
                val start = parseDate(startStr) ?: return "Время до каникул:\n$startStr"
                val days = Math.ceil((start.timeInMillis - nowMs) / 86400000.0).toInt()
                return if (days == 0) "Каникулы\nсегодня! 🎉" else "Время до каникул:\n$days дн."
            }

            return "Время до каникул:\nукажите дату"
        }

        private fun isLight(color: Int): Boolean {
            val lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
            return lum > 0.55
        }

        private fun bgIsLight(context: Context, bgImageName: String?): Boolean {
            if (!bgImageName.isNullOrEmpty()) {
                val resId = context.resources.getIdentifier(bgImageName, "drawable", context.packageName)
                if (resId != 0) {
                    return try {
                        val bmp = BitmapFactory.decodeResource(context.resources, resId)
                        val lum = averageLuminance(bmp)
                        bmp.recycle()
                        lum > 0.55
                    } catch (_: Exception) { true }
                }
            }
            val bgColor = ScheduleStorage.getBgColor(context)
            val col = if (bgColor != 0) bgColor else Color.parseColor("#CCCCCC")
            return isLight(col)
        }

        private fun averageLuminance(bmp: Bitmap): Double {
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return 0.5
            var sum = 0.0
            var n = 0
            val stepX = Math.max(1, w / 20)
            val stepY = Math.max(1, h / 20)
            var y = 0
            while (y < h) {
                var x = 0
                while (x < w) {
                    val c = bmp.getPixel(x, y)
                    sum += (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0
                    n++
                    x += stepX
                }
                y += stepY
            }
            return if (n > 0) sum / n else 0.5
        }

        private fun hideAllRows(views: RemoteViews) {
            for (id in ROW_IDS) views.setViewVisibility(id, View.GONE)
        }

        private fun showRows(views: RemoteViews, names: List<String>, color: Int) {
            for (i in 0 until MAX_LESSONS) {
                val rowId = ROW_IDS[i]
                if (i < names.size) {
                    views.setViewVisibility(rowId, View.VISIBLE)
                    views.setTextViewText(rowId, "${i + 1}. ${names[i]}")
                    views.setInt(rowId, "setBackgroundColor", Color.TRANSPARENT)
                    views.setTextColor(rowId, color)
                } else {
                    views.setViewVisibility(rowId, View.GONE)
                }
            }
        }

        private fun dayLessonNames(data: JSONObject, dayName: String): List<String> {
            val arr = data.optJSONObject("lessons")?.optJSONArray(dayName) ?: return emptyList()
            val res = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val n = arr.optString(i, "").trim()
                if (n.isNotEmpty()) res.add(n)
            }
            return res
        }

        private fun buildSchedule(data: JSONObject, dayName: String): List<L> {
            val lessonsArr = data.optJSONObject("lessons")?.optJSONArray(dayName)
            val timesObj = data.optJSONObject("lessonTimes")
            val list = mutableListOf<L>()
            for (i in 1..MAX_LESSONS) {
                val name = lessonsArr?.optString(i - 1)?.trim() ?: ""
                if (name.isEmpty()) continue
                val t = timesObj?.optJSONObject(i.toString()) ?: continue
                val s = parse(t.optString("start")) ?: continue
                val e = parse(t.optString("end")) ?: continue
                list.add(L(i, name, s, e))
            }
            for (j in 0 until list.size - 1) {
                val d = list[j + 1].start - list[j].end
                list[j].br = if (d > 0) d else 0
            }
            return list
        }

        private fun parse(s: String): Int? {
            val p = s.split(":")
            if (p.size != 2) return null
            val h = p[0].toIntOrNull() ?: return null
            val m = p[1].toIntOrNull() ?: return null
            return h * 60 + m
        }

        private fun fmtHHMM(min: Int): String {
            val h = min / 60; val m = min % 60
            return "%02d:%02d".format(h, m)
        }

        private fun fmtDur(min: Int): String {
            val m = if (min < 0) 0 else min
            val h = m / 60; val mm = m % 60
            return if (h > 0) "${h}ч ${mm}м" else "${mm}м"
        }

        data class L(val num: Int, val name: String, val start: Int, val end: Int, var br: Int = 0)
    }
}
