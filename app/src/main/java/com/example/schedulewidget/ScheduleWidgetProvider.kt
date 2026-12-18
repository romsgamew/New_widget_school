package com.example.schedulewidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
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
        private val DAYS = listOf("Понедельник","Вторник","Среда","Четверг","Пятница","Суббота")
        private val DAYS_FULL = listOf("Воскресенье","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота")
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
            applyBackground(context, views)

            val now = Calendar.getInstance()
            val dow = now.get(Calendar.DAY_OF_WEEK)
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val timeNow = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now.time)

            views.setTextViewText(R.id.wDate, SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(now.time))
            views.setTextViewText(R.id.wDow, DAYS_FULL[dow - 1])
            views.setTextViewText(R.id.wHoliday, holidayText(data, now))

            views.setViewVisibility(R.id.wRightNote, View.GONE)
            views.setViewVisibility(R.id.wStars, View.GONE)
            views.setViewVisibility(R.id.wEmptyRight, View.GONE)
            views.setTextViewText(R.id.wRightNote, "")
            views.setTextViewText(R.id.wStars, "")
            views.setTextViewText(R.id.wEmptyRight, "")

            val hDate = holidayDate(data)
            if (hDate != null && isOnHoliday(now, hDate)) {
                views.setTextViewText(R.id.wStatusTitle, "Каникулы! 🎉😎")
                views.setTextColor(R.id.wStatusTitle, Color.parseColor("#D32F2F"))
                views.setTextViewText(R.id.wStatusSub, "Уроки? Какие ещё уроки?\nСейчас же... каникулы! ⚡")
                views.setTextViewText(R.id.wStatusDetail, "Текущее время: $timeNow")
                hideAllRows(views)
                mgr.updateAppWidget(widgetId, views)
                return
            }
            views.setTextColor(R.id.wStatusTitle, Color.BLACK)

            if (dow == Calendar.SUNDAY) {
                views.setTextViewText(R.id.wStatusTitle, "😎 Выходной день 😎")
                views.setTextViewText(R.id.wStatusSub, "Делай Д/З и делай что душе угодно!")
                views.setTextViewText(R.id.wStatusDetail, "Текущее время: $timeNow")
                val nextLessons = dayLessonNames(data, "Понедельник")
                showRows(views, nextLessons)
                views.setViewVisibility(R.id.wRightNote, View.VISIBLE)
                views.setTextViewText(R.id.wRightNote, "Уроки на след.\nрабочий день\n(понедельник и т.д.)")
                mgr.updateAppWidget(widgetId, views)
                return
            }

            val dayName = DAYS[dow - 2]
            val schedule = buildSchedule(data, dayName)

            if (schedule.isEmpty()) {
                views.setTextViewText(R.id.wStatusTitle, "Текущее время: $timeNow")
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
                    views.setTextViewText(
                        R.id.wStatusSub,
                        "Следующий урок: ${next?.name ?: "—"}\nВремя до окончания урока: ${fmtDur(l.end - nowMin)}"
                    )
                    views.setTextViewText(
                        R.id.wStatusDetail,
                        "Текущее время: $timeNow\nСколько длится следующая перемена: ${fmtDur(l.br)}"
                    )
                }
                curType == "break" -> {
                    val b = schedule[curIdx]
                    val next = if (nextIdx >= 0) schedule[nextIdx] else null
                    val bLeft = (b.end + b.br) - nowMin
                    views.setTextViewText(R.id.wStatusTitle, "🎉 Перемена! 🎉")
                    views.setTextViewText(
                        R.id.wStatusSub,
                        "Отдыхай и набирайся сил!\nСледующий урок: ${next?.name ?: "—"}"
                    )
                    views.setTextViewText(
                        R.id.wStatusDetail,
                        "Текущее время: $timeNow\nСколько осталось времени до окончания перемены: ${fmtDur(bLeft)}"
                    )
                }
                nowMin < schedule[0].start -> {
                    val first = schedule[0]
                    views.setTextViewText(R.id.wStatusTitle, "Скоро начало:\n${first.name}")
                    views.setTextViewText(
                        R.id.wStatusSub,
                        "До начала: ${fmtDur(first.start - nowMin)}\nНачало в ${fmtHHMM(first.start)}"
                    )
                    views.setTextViewText(R.id.wStatusDetail, "Текущее время: $timeNow")
                }
                else -> {
                    val last = schedule.last()
                    views.setTextViewText(R.id.wStatusTitle, "🎉 Уроки закончились! 🎉")
                    views.setTextViewText(R.id.wStatusSub, "Делу время, а потехе час!")
                    views.setTextViewText(R.id.wStatusDetail, "Текущее время: $timeNow\nПоследний: ${last.name} до ${fmtHHMM(last.end)}")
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
                            views.setTextColor(rowId, Color.BLACK)
                        }
                        i == nextIdx && curType != "lesson" || (i == curIdx && curType == "break") -> {
                            views.setTextViewText(rowId, "⇨ ${l.num}. ${l.name} ⇦")
                            views.setInt(rowId, "setBackgroundColor", Color.parseColor("#33D32F2F"))
                            views.setTextColor(rowId, Color.BLACK)
                        }
                        nowMin >= l.end -> {
                            views.setTextViewText(rowId, "${l.num}. ${l.name}")
                            views.setInt(rowId, "setBackgroundColor", Color.TRANSPARENT)
                            views.setTextColor(rowId, Color.parseColor("#66000000"))
                        }
                        else -> {
                            views.setTextViewText(rowId, "${l.num}. ${l.name}")
                            views.setInt(rowId, "setBackgroundColor", Color.TRANSPARENT)
                            views.setTextColor(rowId, Color.BLACK)
                        }
                    }
                } else {
                    views.setViewVisibility(rowId, View.GONE)
                }
            }

            mgr.updateAppWidget(widgetId, views)
        }

        // ---- ПРИМЕНЕНИЕ ФОНА ----
        private fun applyBackground(context: Context, views: RemoteViews) {
            val type = ScheduleStorage.getBgType(context)
            val v1 = ScheduleStorage.getBgValue1(context)
            val v2 = ScheduleStorage.getBgValue2(context)

            when (type) {
                "solid" -> {
                    val color = parseColorSafe(v1, Color.parseColor("#CCCCCC"))
                    val d = GradientDrawable()
                    d.shape = GradientDrawable.RECTANGLE
                    d.cornerRadius = dp(context, 16f)
                    d.setColor(color)
                    views.setImageViewBitmap(R.id.wBgColor, drawBitmapFromDrawable(context, d))
                }
                "gradient" -> {
                    val c1 = parseColorSafe(v1, Color.parseColor("#CCCCCC"))
                    val c2 = parseColorSafe(v2, Color.parseColor("#888888"))
                    val d = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(c1, c2)
                    )
                    d.shape = GradientDrawable.RECTANGLE
                    d.cornerRadius = dp(context, 16f)
                    views.setImageViewBitmap(R.id.wBgColor, drawBitmapFromDrawable(context, d))
                }
                "image" -> {
                    val resId = when (v1) {
                        "bg_water" -> R.drawable.bg_water
                        "bg_mountain" -> R.drawable.bg_mountain
                        "bg_sky" -> R.drawable.bg_sky
                        "bg_star" -> R.drawable.bg_star
                        else -> R.drawable.bg_preset_0
                    }
                    val bmp = BitmapFactory.decodeResource(context.resources, resId)
                    views.setImageViewBitmap(R.id.wBgColor, bmp)
                }
                else -> {
                    val idx = v1.toIntOrNull() ?: 0
                    val resId = when (idx) {
                        1 -> R.drawable.bg_preset_1
                        2 -> R.drawable.bg_preset_2
                        3 -> R.drawable.bg_preset_3
                        4 -> R.drawable.bg_preset_4
                        5 -> R.drawable.bg_preset_5
                        else -> R.drawable.bg_preset_0
                    }
                    views.setImageViewResource(R.id.wBgColor, resId)
                }
            }
        }

        private fun parseColorSafe(s: String, def: Int): Int {
            return try { Color.parseColor(s) } catch (e: Exception) { def }
        }

        private fun dp(context: Context, v: Float): Float =
            v * context.resources.displayMetrics.density

        private fun drawBitmapFromDrawable(context: Context, d: GradientDrawable): Bitmap {
            val w = 300
            val h = 300
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            d.setBounds(0, 0, w, h)
            d.draw(c)
            return bmp
        }

        private fun hideAllRows(views: RemoteViews) {
            for (id in ROW_IDS) views.setViewVisibility(id, View.GONE)
        }

        private fun showRows(views: RemoteViews, names: List<String>) {
            for (i in 0 until MAX_LESSONS) {
                val rowId = ROW_IDS[i]
                if (i < names.size) {
                    views.setViewVisibility(rowId, View.VISIBLE)
                    views.setTextViewText(rowId, "${i + 1}. ${names[i]}")
                    views.setInt(rowId, "setBackgroundColor", Color.TRANSPARENT)
                    views.setTextColor(rowId, Color.BLACK)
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

        private fun holidayDate(data: JSONObject): String? {
            val d = data.optString("holidayDate", "").trim()
            return if (d.isNotEmpty()) d else null
        }

        private fun isOnHoliday(now: Calendar, dateStr: String): Boolean {
            val parts = dateStr.split("-")
            if (parts.size != 3) return false
            return try {
                val y = parts[0].toInt(); val m = parts[1].toInt(); val d = parts[2].toInt()
                val start = Calendar.getInstance()
                start.set(y, m - 1, d, 0, 0, 0)
                now.timeInMillis >= start.timeInMillis
            } catch (e: Exception) { false }
        }

        private fun holidayText(data: JSONObject, now: Calendar): String {
            val dateStr = data.optString("holidayDate", "").trim()
            if (dateStr.isEmpty()) return "Время до каникул: укажите дату"
            val parts = dateStr.split("-")
            if (parts.size != 3) return "Время до каникул: $dateStr"
            return try {
                val y = parts[0].toInt(); val m = parts[1].toInt(); val d = parts[2].toInt()
                val target = Calendar.getInstance()
                target.set(y, m - 1, d, 0, 0, 0)
                val diffMs = target.timeInMillis - now.timeInMillis
                val days = Math.ceil(diffMs / 86400000.0).toInt()
                when {
                    days < 0 -> "Каникулы: $dateStr"
                    days == 0 -> "Каникулы сегодня! 🎉"
                    else -> "Время до каникул: $days дн."
                }
            } catch (e: Exception) {
                "Время до каникул: $dateStr"
            }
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
