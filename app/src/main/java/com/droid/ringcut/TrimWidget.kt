package com.droid.ringcut

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen button that opens the trim pop-up. */
class TrimWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val open = Intent(context, TrimActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val views = RemoteViews(context.packageName, R.layout.widget_trim)
        views.setOnClickPendingIntent(
            R.id.widget_trim,
            PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE),
        )
        manager.updateAppWidget(ids, views)
    }
}
