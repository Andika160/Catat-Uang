package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.util.Formatters

object WidgetSnapshotStore {
    private const val PREFS_NAME = "catatuang_widget_snapshot"
    private const val KEY_TODAY_TOTAL = "today_total"
    private const val KEY_CYCLE_TOTAL = "cycle_total"
    private const val KEY_DAILY_LIMIT = "daily_limit"
    private const val KEY_DATE_KEY = "date_key"

    data class Snapshot(
        val todayTotal: Long,
        val cycleTotal: Long,
        val dailyLimit: Long,
        val dateKey: String
    )

    fun saveAndRefresh(
        context: Context,
        todayTotal: Long,
        cycleTotal: Long,
        dailyLimit: Long,
        dateKey: String = Formatters.todayDateKey()
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_TODAY_TOTAL, todayTotal)
            .putLong(KEY_CYCLE_TOTAL, cycleTotal)
            .putLong(KEY_DAILY_LIMIT, dailyLimit)
            .putString(KEY_DATE_KEY, dateKey)
            .apply()
        CatatUangWidgetProvider.updateAllWidgets(context)
    }

    fun read(context: Context): Snapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString(KEY_DATE_KEY, "") ?: ""
        val todayKey = Formatters.todayDateKey()
        val todayTotal = if (savedDate == todayKey) prefs.getLong(KEY_TODAY_TOTAL, 0L) else 0L
        return Snapshot(
            todayTotal = todayTotal,
            cycleTotal = prefs.getLong(KEY_CYCLE_TOTAL, 0L),
            dailyLimit = prefs.getLong(KEY_DAILY_LIMIT, 0L),
            dateKey = savedDate
        )
    }
}

class CatatUangWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        const val EXTRA_OPEN_QUICK_ADD = "extra_open_quick_add"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CatatUangWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { widgetId ->
                updateSingleWidget(context, manager, widgetId)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int
        ) {
            val snapshot = WidgetSnapshotStore.read(context)
            val views = RemoteViews(context.packageName, R.layout.widget_catatuang)
            views.setTextViewText(R.id.widget_today_total, Formatters.formatRupiah(snapshot.todayTotal))
            val subtitle = if (snapshot.dailyLimit > 0L) {
                val remaining = (snapshot.dailyLimit - snapshot.todayTotal).coerceAtLeast(0L)
                "Sisa limit harian: ${Formatters.formatRupiah(remaining)}"
            } else {
                "Siklus ini: ${Formatters.formatRupiah(snapshot.cycleTotal)}"
            }
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                1001,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

            val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_QUICK_ADD, true)
            }
            val quickAddPending = PendingIntent.getActivity(
                context,
                1002,
                quickAddIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_quick_add_btn, quickAddPending)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
