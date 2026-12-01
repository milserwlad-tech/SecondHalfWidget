package com.secondhalf.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

class SecondHalfWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> updateWidget(context, manager, id) }
        WeatherWorker.enqueueOneTime(context)
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_secondhalf)
            val now = Calendar.getInstance()
            val ru = Locale("ru", "RU")
            val month = now.get(Calendar.MONTH)
            val year = now.get(Calendar.YEAR)
            val months = DateFormatSymbols(ru).months
            views.setTextViewText(R.id.widget_month, "${months[month].replaceFirstChar { it.uppercase(ru) }} $year")
            views.setTextViewText(R.id.widget_calendar, buildCalendar(now, ru))

            val prefs = context.getSharedPreferences("secondhalf", Context.MODE_PRIVATE)
            val temp = prefs.getString("temp", "—")
            val condition = prefs.getString("condition", "Ожидание погоды")
            val place = prefs.getString("place", "Определение местоположения…")
            val low = prefs.getString("low", "—")
            val high = prefs.getString("high", "—")
            val forecast = prefs.getString("forecast", "Прогноз загружается")
            views.setTextViewText(R.id.widget_weather_location, place)
            views.setTextViewText(R.id.widget_temp, if (temp == "—") "—°" else "$temp°")
            views.setTextViewText(R.id.widget_condition, condition)
            views.setTextViewText(R.id.widget_high_low, "▼ ${low}°   ▲ ${high}°")
            views.setTextViewText(R.id.widget_forecast, forecast)
            manager.updateAppWidget(id, views)
        }

        private fun buildCalendar(cal: Calendar, locale: Locale): String {
            val c = cal.clone() as Calendar
            c.set(Calendar.DAY_OF_MONTH, 1)
            val first = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val days = c.getActualMaximum(Calendar.DAY_OF_MONTH)
            val today = cal.get(Calendar.DAY_OF_MONTH)
            val headers = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
            val out = StringBuilder(headers.joinToString(" ") { it.padStart(3) }).append('\n')
            val cells = MutableList(first) { 0 } + (1..days).toList()
            while (cells.size % 7 != 0) cells.add(0)
            cells.chunked(7).forEach { row ->
                out.append(row.joinToString(" ") { day ->
                    when {
                        day == 0 -> "   "
                        day == today -> "[$day]".padStart(3)
                        else -> day.toString().padStart(3)
                    }
                }).append('\n')
            }
            return out.toString()
        }
    }
}
