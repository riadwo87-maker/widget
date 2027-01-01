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
        private val PENDING_INTENT_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or
            PendingIntent.FLAG_IMMUTABLE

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
            when (widgetContactStore.getStyle(appWidgetId)) {
                WidgetContactStore.STYLE_FAVORITES -> {
                    updateFavoritesWidget(context, appWidgetManager, appWidgetId)
                }
                WidgetContactStore.STYLE_INDIVIDUAL -> {
                    updateIndividualWidget(context, appWidgetManager, appWidgetId)
                }
                else -> {
                    updateContactWidget(context, appWidgetManager, appWidgetId)
                }
            }
        }

        private fun updateContactWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val widgetContactStore = WidgetContactStore(context)
            val contact = getContactForWidget(context, widgetContactStore, appWidgetId)
            val canCall = hasCallPermission(context)
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val expanded = isExpanded(options)
            val views = RemoteViews(context.packageName, R.layout.widget_contact_favorite)
            applyTheme(context, views, appWidgetId)
            val photo = contact?.let { ContactPhotoStore(context).getBitmap(it.contactId) }
            if (photo == null) {
                views.setImageViewResource(R.id.widget_contact_photo, R.drawable.ic_contact_placeholder)
            } else {
                views.setImageViewBitmap(R.id.widget_contact_photo, photo)
            }
            val contactName = getWidgetName(context, widgetContactStore, appWidgetId, contact)
            views.setContentDescription(R.id.widget_root, contactName)
            views.setContentDescription(R.id.widget_contact_photo, contactName)
            views.setViewVisibility(
                R.id.widget_contact_name,
                if (expanded) View.VISIBLE else View.GONE
            )
            if (expanded) {
                views.setTextViewText(R.id.widget_contact_name, contactName)
            }
            val clickIntent = createClickIntent(context, appWidgetId, contact, canCall)
            views.setOnClickPendingIntent(R.id.widget_root, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_contact_photo, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_call_button, clickIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun updateIndividualWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val widgetContactStore = WidgetContactStore(context)
            val contact = getContactForWidget(context, widgetContactStore, appWidgetId)
            val canCall = hasCallPermission(context)
            val views = RemoteViews(context.packageName, R.layout.widget_contact_individual)
            applyTheme(context, views, appWidgetId)
            val photo = contact?.let { ContactPhotoStore(context).getSquareBitmap(it.contactId) }
            if (photo == null) {
                views.setImageViewResource(R.id.widget_contact_photo, R.drawable.ic_contact_placeholder)
            } else {
                views.setImageViewBitmap(R.id.widget_contact_photo, photo)
            }
            val contactName = getWidgetName(context, widgetContactStore, appWidgetId, contact)
            views.setTextViewText(R.id.widget_contact_name, contactName)
            views.setContentDescription(R.id.widget_root, contactName)
            views.setContentDescription(R.id.widget_contact_photo, contactName)
            val callIntent = createClickIntent(context, appWidgetId, contact, canCall)
            val messageIntent = if (contact != null) {
                val phoneNumber = widgetContactStore.getPhoneNumber(appWidgetId)
                    ?: contact.phoneNumber
                PendingIntent.getActivity(
                    context,
                    appWidgetId + 1000,
                    Intent(
                        Intent.ACTION_SENDTO,
                        Uri.fromParts("smsto", phoneNumber, null)
                    ),
                    PENDING_INTENT_FLAGS
                )
            } else {
                callIntent
            }
            views.setContentDescription(
                R.id.widget_message_button,
                context.getString(R.string.widget_message)
            )
            views.setOnClickPendingIntent(R.id.widget_root, callIntent)
            views.setOnClickPendingIntent(R.id.widget_contact_photo, callIntent)
            views.setOnClickPendingIntent(R.id.widget_call_button, callIntent)
            views.setOnClickPendingIntent(R.id.widget_message_button, messageIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun updateFavoritesWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_contacts_favorites)
            applyTheme(context, views, appWidgetId)
            val contacts = FavoriteContactStore(context).getAll()
            val canCall = hasCallPermission(context)
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 40)
            val visibleCount = when {
                width >= 250 -> 4
                width >= 180 -> 3
                width >= 110 -> 2
                else -> 1
            }
            val containerIds = listOf(
                R.id.favorite_item_1,
                R.id.favorite_item_2,
                R.id.favorite_item_3,
                R.id.favorite_item_4
            )
            val photoIds = listOf(
                R.id.favorite_item_1_photo,
                R.id.favorite_item_2_photo,
                R.id.favorite_item_3_photo,
                R.id.favorite_item_4_photo
            )
            val nameIds = listOf(
                R.id.favorite_item_1_name,
                R.id.favorite_item_2_name,
                R.id.favorite_item_3_name,
                R.id.favorite_item_4_name
            )
            containerIds.forEachIndexed { index, containerId ->
                val contact = contacts.getOrNull(index)
                if (index < visibleCount && contact != null) {
                    views.setViewVisibility(containerId, View.VISIBLE)
                    val photo = ContactPhotoStore(context).getBitmap(contact.contactId)
                    if (photo == null) {
                        views.setImageViewResource(photoIds[index], R.drawable.ic_contact_placeholder)
                    } else {
                        views.setImageViewBitmap(photoIds[index], photo)
                    }
                    views.setTextViewText(nameIds[index], contact.displayName)
                    val clickIntent = if (canCall) {
                        PendingIntent.getActivity(
                            context,
                            appWidgetId * 10 + index,
                            Intent(
                                Intent.ACTION_CALL,
                                Uri.fromParts("tel", contact.phoneNumber, null)
                            ),
                            PENDING_INTENT_FLAGS
                        )
                    } else {
                        PendingIntent.getActivity(
                            context,
                            appWidgetId * 10 + index,
                            Intent(context, MainActivity::class.java),
                            PENDING_INTENT_FLAGS
                        )
                    }
                    views.setOnClickPendingIntent(containerId, clickIntent)
                    views.setOnClickPendingIntent(photoIds[index], clickIntent)
                    views.setOnClickPendingIntent(nameIds[index], clickIntent)
                } else {
                    views.setViewVisibility(containerId, View.GONE)
                }
            }
            views.setViewVisibility(
                R.id.favorites_empty_text,
                if (contacts.isEmpty()) View.VISIBLE else View.GONE
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun getContactForWidget(
            context: Context,
            widgetContactStore: WidgetContactStore,
            appWidgetId: Int
        ): FavoriteContact? {
            val contactId = widgetContactStore.getContactId(appWidgetId)
            val contacts = FavoriteContactStore(context).getAll()
            return contacts.firstOrNull { it.contactId == contactId }
                ?: if (contactId == null && contacts.size == 1) contacts.first() else null
        }

        private fun getWidgetName(
            context: Context,
            widgetContactStore: WidgetContactStore,
            appWidgetId: Int,
            contact: FavoriteContact?
        ): String {
            return widgetContactStore.getCustomName(appWidgetId)
                ?.takeIf { it.isNotBlank() }
                ?: contact?.displayName
                ?: context.getString(R.string.widget_contact_placeholder)
        }

        private fun hasCallPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED
        }

        private fun isExpanded(options: Bundle): Boolean {
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 40)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 40)
            return width >= 110 && height >= 110
        }

        private fun createClickIntent(
            context: Context,
            appWidgetId: Int,
            contact: FavoriteContact?,
            canCall: Boolean
        ): PendingIntent {
            if (contact != null && canCall) {
                val phoneNumber = WidgetContactStore(context).getPhoneNumber(appWidgetId)
                    ?: contact.phoneNumber
                return PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    Intent(
                        Intent.ACTION_CALL,
                        Uri.fromParts("tel", phoneNumber, null)
                    ),
                    PENDING_INTENT_FLAGS
                )
            }
            val setupIntent = if (contact == null) {
                Intent(context, WidgetConfigActivity::class.java).putExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    appWidgetId
                )
            } else {
                Intent(context, MainActivity::class.java)
            }
            return PendingIntent.getActivity(
                context,
                appWidgetId,
                setupIntent,
                PENDING_INTENT_FLAGS
            )
        }

        private fun applyTheme(context: Context, views: RemoteViews, appWidgetId: Int) {
            val widgetContactStore = WidgetContactStore(context)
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
        }
    }
}
