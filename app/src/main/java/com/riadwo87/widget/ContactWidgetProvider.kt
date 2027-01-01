package com.riadwo87.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

class ContactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(
                ComponentName(context, ContactWidgetProvider::class.java)
            )
            updateWidgets(context, appWidgetManager, appWidgetIds)
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            appWidgetIds.forEach { appWidgetId ->
                updateWidget(context, appWidgetManager, appWidgetId)
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val contact = FavoriteContactStore(context).get()
            val canCall = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED
            val views = RemoteViews(context.packageName, R.layout.widget_contact_favorite)
            val clickIntent: PendingIntent
            val photo = ContactPhotoStore(context).getBitmap()

            if (photo == null) {
                views.setImageViewResource(R.id.widget_contact_photo, R.drawable.ic_contact_placeholder)
            } else {
                views.setImageViewBitmap(R.id.widget_contact_photo, photo)
            }

            if (contact == null) {
                views.setTextViewText(
                    R.id.widget_contact_name,
                    context.getString(R.string.widget_contact_placeholder)
                )
            } else {
                views.setTextViewText(R.id.widget_contact_name, contact.displayName)
            }

            if (contact != null && canCall) {
                views.setContentDescription(
                    R.id.widget_call_button,
                    context.getString(R.string.widget_call)
                )
                val callIntent = Intent(
                    Intent.ACTION_CALL,
                    Uri.fromParts("tel", contact.phoneNumber, null)
                )
                clickIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    callIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                views.setContentDescription(
                    R.id.widget_call_button,
                    context.getString(R.string.widget_configure)
                )
                val setupIntent = Intent(context, MainActivity::class.java)
                clickIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    setupIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            views.setOnClickPendingIntent(R.id.widget_root, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_contact_photo, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_call_button, clickIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
