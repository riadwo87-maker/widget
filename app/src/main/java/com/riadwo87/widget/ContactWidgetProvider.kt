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
import android.os.Bundle
import android.view.View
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val widgetContactStore = WidgetContactStore(context)
        appWidgetIds.forEach { appWidgetId ->
            widgetContactStore.remove(appWidgetId)
        }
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
            val widgetContactStore = WidgetContactStore(context)
            val contactId = widgetContactStore.getContactId(appWidgetId)
            val contacts = FavoriteContactStore(context).getAll()
            val contact = contacts.firstOrNull { it.contactId == contactId }
                ?: if (contactId == null && contacts.size == 1) contacts.first() else null
            val canCall = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 40)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 40)
            val expanded = width >= 110 && height >= 110
            val views = RemoteViews(context.packageName, R.layout.widget_contact_favorite)
            val clickIntent: PendingIntent
            val photo = contact?.let { ContactPhotoStore(context).getBitmap(it.contactId) }

            if (photo == null) {
                views.setImageViewResource(R.id.widget_contact_photo, R.drawable.ic_contact_placeholder)
            } else {
                views.setImageViewBitmap(R.id.widget_contact_photo, photo)
            }

            val contactName = widgetContactStore.getCustomName(appWidgetId)
                ?.takeIf { it.isNotBlank() }
                ?: contact?.displayName
                ?: context.getString(R.string.widget_contact_placeholder)
            views.setContentDescription(R.id.widget_root, contactName)
            views.setContentDescription(R.id.widget_contact_photo, contactName)
            views.setViewVisibility(
                R.id.widget_contact_name,
                if (expanded) View.VISIBLE else View.GONE
            )
            if (expanded) {
                views.setTextViewText(R.id.widget_contact_name, contactName)
            }

            when (widgetContactStore.getTheme(appWidgetId)) {
                WidgetContactStore.THEME_SHADOW -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        R.drawable.widget_theme_shadow
                    )
                    views.setFloat(R.id.widget_root, "setElevation", 6f)
                }
                WidgetContactStore.THEME_GRADIENT -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        R.drawable.widget_theme_gradient
                    )
                    views.setFloat(R.id.widget_root, "setElevation", 2f)
                }
                else -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        R.drawable.widget_theme_border
                    )
                    views.setFloat(R.id.widget_root, "setElevation", 0f)
                }
            }

            if (contact != null && canCall) {
                views.setContentDescription(
                    R.id.widget_call_button,
                    context.getString(R.string.widget_call)
                )
                val phoneNumber = widgetContactStore.getPhoneNumber(appWidgetId)
                    ?: contact.phoneNumber
                val callIntent = Intent(
                    Intent.ACTION_CALL,
                    Uri.fromParts("tel", phoneNumber, null)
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
                val setupIntent = if (contact == null) {
                    Intent(context, WidgetConfigActivity::class.java).putExtra(
                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                        appWidgetId
                    )
                } else {
                    Intent(context, MainActivity::class.java)
                }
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
