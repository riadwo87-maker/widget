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
import android.os.Build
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
            val config = resolveConfig(context, appWidgetId)
            when (config.style) {
                WidgetContactStore.STYLE_FAVORITES -> {
                    updateFavoritesWidget(context, appWidgetManager, appWidgetId, config)
                }
                WidgetContactStore.STYLE_INDIVIDUAL -> {
                    updateIndividualWidget(context, appWidgetManager, appWidgetId, config)
                }
                else -> {
                    updateContactWidget(context, appWidgetManager, appWidgetId, config)
                }
            }
        }

        private fun updateContactWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            config: ResolvedWidgetConfig
        ) {
            val contact = config.contact
            val canCall = hasCallPermission(context)
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val expanded = isExpanded(options)
            val views = RemoteViews(context.packageName, R.layout.widget_contact_favorite)
            applyTheme(views, config.theme)
            val photo = contact?.let { ContactPhotoStore(context).getBitmap(it.contactId) }
            if (photo == null) {
                views.setImageViewResource(R.id.widget_contact_photo, R.drawable.ic_contact_placeholder)
            } else {
                views.setImageViewBitmap(R.id.widget_contact_photo, photo)
            }
            val contactName = config.customName?.takeIf { it.isNotBlank() }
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
            val clickIntent = createClickIntent(context, appWidgetId, config, canCall)
            views.setOnClickPendingIntent(R.id.widget_root, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_contact_photo, clickIntent)
            views.setOnClickPendingIntent(R.id.widget_call_button, clickIntent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun updateIndividualWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            config: ResolvedWidgetConfig
        ) {
            val contact = config.contact
            val canCall = hasCallPermission(context)
            val views = RemoteViews(context.packageName, R.layout.widget_contact_individual)
            applyTheme(views, config.theme)
            val photo = contact?.let { ContactPhotoStore(context).getSquareBitmap(it.contactId) }
            if (photo == null) {
                views.setImageViewResource(R.id.widget_contact_photo, R.drawable.ic_contact_placeholder)
            } else {
                views.setImageViewBitmap(R.id.widget_contact_photo, photo)
            }
            val contactName = config.customName?.takeIf { it.isNotBlank() }
                ?: contact?.displayName
                ?: context.getString(R.string.widget_contact_placeholder)
            views.setTextViewText(R.id.widget_contact_name, contactName)
            views.setContentDescription(R.id.widget_root, contactName)
            views.setContentDescription(R.id.widget_contact_photo, contactName)
            val callIntent = createClickIntent(context, appWidgetId, config, canCall)
            val messageIntent = if (contact != null && config.phoneNumber != null) {
                PendingIntent.getActivity(
                    context,
                    appWidgetId + 1000,
                    Intent(
                        Intent.ACTION_SENDTO,
                        Uri.fromParts("smsto", config.phoneNumber, null)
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
            appWidgetId: Int,
            config: ResolvedWidgetConfig
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_contacts_favorites)
            applyTheme(views, config.theme)
            val allContacts = FavoriteContactStore(context).getAll()
            val selectedContactIds = WidgetContactStore(context)
                .getFavoriteContactIds(appWidgetId)
            val contacts = if (selectedContactIds == null) {
                allContacts
            } else {
                selectedContactIds.mapNotNull { contactId ->
                    allContacts.firstOrNull { it.contactId == contactId }
                }
            }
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

        private fun resolveConfig(context: Context, appWidgetId: Int): ResolvedWidgetConfig {
            val widgetContactStore = WidgetContactStore(context)
            val shortcutId = widgetContactStore.getShortcutId(appWidgetId)
            val shortcut = shortcutId?.let { ShortcutStore(context).getById(it) }
            val contacts = FavoriteContactStore(context).getAll()
            val contact = if (shortcutId != null) {
                shortcut?.let { item ->
                    contacts.firstOrNull { it.contactId == item.contactId }
                }
            } else {
                val contactId = widgetContactStore.getContactId(appWidgetId)
                contacts.firstOrNull { it.contactId == contactId }
                    ?: if (contactId == null && contacts.size == 1) contacts.first() else null
            }
            return ResolvedWidgetConfig(
                contact = contact,
                phoneNumber = if (shortcutId != null) {
                    shortcut?.phoneNumber
                } else {
                    widgetContactStore.getPhoneNumber(appWidgetId) ?: contact?.phoneNumber
                },
                customName = if (shortcutId != null) {
                    shortcut?.customName
                } else {
                    widgetContactStore.getCustomName(appWidgetId)
                },
                style = shortcut?.style
                    ?: widgetContactStore.getStyleOrNull(appWidgetId)
                    ?: widgetContactStore.getStyle(appWidgetId),
                theme = shortcut?.theme
                    ?: widgetContactStore.getThemeOrNull(appWidgetId)
                    ?: widgetContactStore.getTheme(appWidgetId)
            )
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
            config: ResolvedWidgetConfig,
            canCall: Boolean
        ): PendingIntent {
            if (config.contact != null && canCall && config.phoneNumber != null) {
                return PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    Intent(
                        Intent.ACTION_CALL,
                        Uri.fromParts("tel", config.phoneNumber, null)
                    ),
                    PENDING_INTENT_FLAGS
                )
            }
            val setupIntent = if (config.contact == null) {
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

        private fun applyTheme(views: RemoteViews, theme: String) {
            when (theme) {
                WidgetContactStore.THEME_SHADOW -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        R.drawable.widget_theme_shadow
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        views.setFloat(R.id.widget_root, "setElevation", 6f)
                    }
                }
                WidgetContactStore.THEME_GRADIENT -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        R.drawable.widget_theme_gradient
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        views.setFloat(R.id.widget_root, "setElevation", 2f)
                    }
                }
                else -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        R.drawable.widget_theme_border
                    )
                }
            }
        }

        private data class ResolvedWidgetConfig(
            val contact: FavoriteContact?,
            val phoneNumber: String?,
            val customName: String?,
            val style: String,
            val theme: String
        )
    }
}
