package io.github.erdnaxeli.qrcodemanager

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class QrCodeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidgetAsync(context, appWidgetManager, appWidgetId, goAsync())
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val preferences = context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().apply {
            appWidgetIds.forEach {
                remove(qrIdPreferenceKey(it))
                remove(showNamePreferenceKey(it))
            }
        }.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH_QR_WIDGETS) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QrCodeWidgetProvider::class.java))
            onUpdate(context, manager, ids)
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val EXTRA_QR_ID = "io.github.erdnaxeli.qrcodemanager.EXTRA_QR_ID"
        const val ACTION_REFRESH_QR_WIDGETS =
            "io.github.erdnaxeli.qrcodemanager.ACTION_REFRESH_QR_WIDGETS"
        private const val PREFERENCES_NAME = "qr_code_widgets"
        private const val TAG = "QrCodeWidget"
        private const val QR_BITMAP_SIZE_PX = 512

        fun saveQrId(context: Context, appWidgetId: Int, qrId: Long) {
            context.applicationContext
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(qrIdPreferenceKey(appWidgetId), qrId)
                .apply()
        }

        fun saveShowName(context: Context, appWidgetId: Int, showName: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(showNamePreferenceKey(appWidgetId), showName)
                .apply()
        }

        fun requestRefresh(context: Context) {
            val appContext = context.applicationContext
            appContext.sendBroadcast(
                Intent(appContext, QrCodeWidgetProvider::class.java)
                    .setAction(ACTION_REFRESH_QR_WIDGETS),
            )
        }

        private fun qrIdPreferenceKey(appWidgetId: Int) = "qr_id_$appWidgetId"
        private fun showNamePreferenceKey(appWidgetId: Int) = "show_name_$appWidgetId"

        private fun updateWidgetAsync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            pendingResult: BroadcastReceiver.PendingResult,
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val appContext = context.applicationContext
                    val preferences = appContext.getSharedPreferences(
                        PREFERENCES_NAME,
                        Context.MODE_PRIVATE,
                    )
                    val views = RemoteViews(appContext.packageName, R.layout.qr_code_widget)
                    val qrId = preferences
                        .getLong(qrIdPreferenceKey(appWidgetId), -1L)
                    val showName = preferences
                        .getBoolean(showNamePreferenceKey(appWidgetId), true)
                    val app = appContext as QrCodeManagerApplication
                    val qrCode = if (qrId > 0L) {
                        app.container.repository.observeById(qrId)
                            .first()
                    } else {
                        null
                    }
                    val bitmap = qrCode?.let {
                        app.container.qrCodeGenerator
                            .generate(it.value, QR_BITMAP_SIZE_PX)
                    }

                    if (qrCode == null) {
                        views.setViewVisibility(R.id.qr_widget_image, View.GONE)
                        views.setViewVisibility(R.id.qr_widget_name, View.GONE)
                        views.setTextViewText(
                            R.id.qr_widget_status,
                            appContext.getString(R.string.qr_widget_unavailable),
                        )
                        views.setViewVisibility(R.id.qr_widget_status, View.VISIBLE)
                    } else if (bitmap == null) {
                        views.setViewVisibility(R.id.qr_widget_image, View.GONE)
                        views.setViewVisibility(R.id.qr_widget_name, View.GONE)
                        views.setTextViewText(
                            R.id.qr_widget_status,
                            appContext.getString(R.string.qr_widget_generation_failed),
                        )
                        views.setViewVisibility(R.id.qr_widget_status, View.VISIBLE)
                    } else {
                        views.setImageViewBitmap(R.id.qr_widget_image, bitmap)
                        views.setViewVisibility(R.id.qr_widget_image, View.VISIBLE)
                        views.setTextViewText(R.id.qr_widget_name, qrCode.name)
                        views.setViewVisibility(
                            R.id.qr_widget_name,
                            if (showName) View.VISIBLE else View.GONE,
                        )
                        views.setViewVisibility(R.id.qr_widget_status, View.GONE)
                    }

                    if (qrId > 0L) {
                        val launchIntent = Intent(appContext, MainActivity::class.java)
                            .putExtra(EXTRA_QR_ID, qrId)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        val pendingIntent = PendingIntent.getActivity(
                            appContext,
                            appWidgetId,
                            launchIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        views.setOnClickPendingIntent(R.id.qr_widget_root, pendingIntent)
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                } catch (exception: Exception) {
                    Log.e(TAG, "Unable to update QR widget $appWidgetId.", exception)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
