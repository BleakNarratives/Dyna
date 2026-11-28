package com.example.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Minimal-footprint Home Screen AppWidget ("Shelf Presence") using standard RemoteViews.
 * Deliberately avoids heavier Glance Compose runtime to keep background memory usage near zero.
 */
class PetRockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId, "Swarm & Docs standing watch")
        }
    }

    companion object {
        fun pushStatus(context: Context, statusText: String) {
            try {
                val mgr = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, PetRockWidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(component)
                for (id in ids) {
                    updateSingleWidget(context, mgr, id, statusText)
                }
            } catch (_: Exception) {
            }
        }

        private fun updateSingleWidget(
            context: Context,
            mgr: AppWidgetManager,
            widgetId: Int,
            statusText: String
        ) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                widgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_pet_rock).apply {
                setTextViewText(R.id.widget_status, statusText.take(80))
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
