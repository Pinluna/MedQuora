package com.medquora.medquora

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

class MedQuoraWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            updateAppWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val editor = preferences.edit()
        appWidgetIds.forEach { widgetId ->
            editor.remove(modeKey(widgetId))
            editor.remove(accentKey(widgetId))
        }
        editor.apply()
    }

    companion object {
        const val PREFERENCES = "medquora_widget"
        private const val DEFAULT_GOAL = 20
        private val FLAMES = arrayOf("🔥", "✨🔥", "🔥✨")

        fun modeKey(widgetId: Int) = "mode_$widgetId"
        fun accentKey(widgetId: Int) = "accent_$widgetId"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MedQuoraWidgetProvider::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            widgetIds.forEach { widgetId ->
                updateAppWidget(context, manager, widgetId)
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int,
        ) {
            val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.medquora_widget)
            val mode = preferences.getString(modeKey(widgetId), "both") ?: "both"
            val due = preferences.getInt("due", 0)
            val streak = preferences.getInt("streak", 0)
            val weeklyGoal = preferences.getInt("weeklyGoal", DEFAULT_GOAL).coerceAtLeast(1)
            val weeklyProgress = preferences.getInt("weeklyProgress", 0).coerceAtLeast(0)
            val shownProgress = weeklyProgress.coerceAtMost(weeklyGoal)
            val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            val flame = FLAMES[(day + streak + widgetId) % FLAMES.size]
            val reminder = when {
                due > 0 -> "$due review${if (due == 1) "" else "s"} ready. Keep the flame alive."
                streak == 0 -> "Start a quick session and light your streak."
                weeklyProgress >= weeklyGoal -> "Weekly goal met. One question keeps the streak hot."
                else -> "Take a 5-minute practice break and keep the flame alive."
            }

            views.setTextViewText(R.id.widget_focus, reminder)
            views.setTextViewText(R.id.widget_goal, "GOAL $weeklyGoal")
            views.setTextViewText(R.id.widget_week, "$shownProgress / $weeklyGoal")
            views.setTextViewText(R.id.widget_flame, flame)
            views.setTextViewText(R.id.widget_streak, "$streak day${if (streak == 1) "" else "s"}")
            views.setTextViewText(R.id.widget_due, if (due > 0) "$due due" else "No reviews due")
            views.setProgressBar(R.id.widget_progress, weeklyGoal, shownProgress, false)
            views.setViewVisibility(
                R.id.widget_progress_row,
                if (mode == "plan") View.GONE else View.VISIBLE,
            )
            views.setViewVisibility(
                R.id.widget_streak_row,
                if (mode == "plan") View.GONE else View.VISIBLE,
            )
            views.setViewVisibility(
                R.id.widget_focus,
                if (mode == "progress") View.GONE else View.VISIBLE,
            )

            val buttonBackground = when (preferences.getString(accentKey(widgetId), "teal")) {
                "blue" -> R.drawable.medquora_widget_button_blue
                "purple" -> R.drawable.medquora_widget_button_purple
                else -> R.drawable.medquora_widget_button
            }
            views.setInt(R.id.widget_open, "setBackgroundResource", buttonBackground)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_QUICK_PRACTICE
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                widgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_open, openPendingIntent)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
