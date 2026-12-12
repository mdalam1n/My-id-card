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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CurrencyClockWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val appContext = context.applicationContext
        CurrencyRateWorker.schedulePeriodicWork(appContext)
        fetchImmediatelyAsync(appContext)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val appContext = context.applicationContext
        CurrencyRateWorker.schedulePeriodicWork(appContext)

        for (appWidgetId in appWidgetIds) {
            updateAppWidget(appContext, appWidgetManager, appWidgetId)
        }

        if (SarToBdtRateFetcher.getCachedRate(appContext) == null ||
            SarToBdtRateFetcher.isCacheStale(appContext)
        ) {
            fetchImmediatelyAsync(appContext)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_RATE) {
            val appContext = context.applicationContext
            CurrencyRateWorker.schedulePeriodicWork(appContext)
            fetchImmediatelyAsync(appContext)
        }
    }

    private fun fetchImmediatelyAsync(context: Context) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                SarToBdtRateFetcher.fetchLatestRate(context)
                updateAllWidgets(context)
            } finally {
                pendingResult.finish()
            }
        }
        // Also queue WorkManager fallback in case network wakes up slightly later
        CurrencyRateWorker.triggerImmediateFetch(context)
    }

    companion object {
        const val ACTION_REFRESH_RATE = "com.example.widget.ACTION_REFRESH_RATE"

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, CurrencyClockWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val cachedRate = SarToBdtRateFetcher.getCachedRate(context)
            val formattedRate = SarToBdtRateFetcher.formatRateText(cachedRate)

            val views = RemoteViews(context.packageName, R.layout.widget_clock_currency)
            views.setTextViewText(R.id.widget_currency_text, formattedRate)

            // Tap left side (Digital Clock) to open the app
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId * 2,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_clock_container, openAppPendingIntent)

            // Tap right side (Currency) to immediately check the latest online rate
            val refreshIntent = Intent(context, CurrencyClockWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_RATE
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 2 + 1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_currency_container, refreshPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
