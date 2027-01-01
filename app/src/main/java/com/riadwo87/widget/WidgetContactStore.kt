package com.riadwo87.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONException

class WidgetContactStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getContactId(appWidgetId: Int): String? {
        return preferences.getString(baseKey(appWidgetId), null)
    }

    fun setContact(appWidgetId: Int, contactId: String) {
        preferences.edit().putString(baseKey(appWidgetId), contactId).apply()
    }

    fun getShortcutId(appWidgetId: Int): String? {
        return preferences.getString(shortcutKey(appWidgetId), null)
    }

    fun setShortcutId(appWidgetId: Int, shortcutId: String) {
        preferences.edit().putString(shortcutKey(appWidgetId), shortcutId).apply()
    }

    fun clearShortcutId(appWidgetId: Int) {
        preferences.edit().remove(shortcutKey(appWidgetId)).apply()
    }

    fun getPhoneNumber(appWidgetId: Int): String? {
        return preferences.getString(phoneKey(appWidgetId), null)
    }

    fun setPhoneNumber(appWidgetId: Int, phoneNumber: String) {
        preferences.edit().putString(phoneKey(appWidgetId), phoneNumber).apply()
    }

    fun getCustomName(appWidgetId: Int): String? {
        return preferences.getString(nameKey(appWidgetId), null)
    }

    fun setCustomName(appWidgetId: Int, customName: String) {
        if (customName.isBlank()) {
            preferences.edit().remove(nameKey(appWidgetId)).apply()
        } else {
            preferences.edit().putString(nameKey(appWidgetId), customName).apply()
        }
    }

    fun getTheme(appWidgetId: Int): String {
        return preferences.getString(themeKey(appWidgetId), THEME_BORDER) ?: THEME_BORDER
    }

    fun getThemeOrNull(appWidgetId: Int): String? {
        return preferences.getString(themeKey(appWidgetId), null)
    }

    fun setTheme(appWidgetId: Int, theme: String) {
        preferences.edit().putString(themeKey(appWidgetId), theme).apply()
    }

    fun getStyle(appWidgetId: Int): String {
        return preferences.getString(styleKey(appWidgetId), STYLE_CONTACT_1X1) ?: STYLE_CONTACT_1X1
    }

    fun getStyleOrNull(appWidgetId: Int): String? {
        return preferences.getString(styleKey(appWidgetId), null)
    }

    fun setStyle(appWidgetId: Int, style: String) {
        preferences.edit().putString(styleKey(appWidgetId), style).apply()
    }

    fun getFavoriteContactIds(appWidgetId: Int): List<String>? {
        val json = preferences.getString(favoritesKey(appWidgetId), null) ?: return null
        return try {
            val array = JSONArray(json)
            val contactIds = mutableListOf<String>()
            for (index in 0 until array.length()) {
                contactIds.add(array.getString(index))
            }
            contactIds
        } catch (_: JSONException) {
            null
        }
    }

    fun setFavoriteContactIds(appWidgetId: Int, contactIds: List<String>) {
        val array = JSONArray()
        contactIds.forEach { array.put(it) }
        preferences.edit().putString(favoritesKey(appWidgetId), array.toString()).apply()
    }

    fun remove(appWidgetId: Int) {
        preferences.edit()
            .remove(baseKey(appWidgetId))
            .remove(phoneKey(appWidgetId))
            .remove(nameKey(appWidgetId))
            .remove(themeKey(appWidgetId))
            .remove(styleKey(appWidgetId))
            .remove(shortcutKey(appWidgetId))
            .remove(favoritesKey(appWidgetId))
            .apply()
    }

    fun removeContact(contactId: String) {
        val editor = preferences.edit()
        preferences.all.keys.filter { it.matches(Regex("widget_\\d+")) }.forEach { base ->
            if (preferences.getString(base, null) == contactId) {
                val appWidgetId = base.removePrefix(KEY_PREFIX).toIntOrNull()
                if (appWidgetId != null) {
                    editor.remove(base)
                    editor.remove(phoneKey(appWidgetId))
                    editor.remove(nameKey(appWidgetId))
                    editor.remove(themeKey(appWidgetId))
                    editor.remove(styleKey(appWidgetId))
                }
            }
        }
        editor.apply()
    }

    private fun baseKey(appWidgetId: Int): String {
        return "$KEY_PREFIX$appWidgetId"
    }

    private fun phoneKey(appWidgetId: Int): String {
        return "${baseKey(appWidgetId)}_phone"
    }

    private fun nameKey(appWidgetId: Int): String {
        return "${baseKey(appWidgetId)}_name"
    }

    private fun themeKey(appWidgetId: Int): String {
        return "${baseKey(appWidgetId)}_theme"
    }

    private fun styleKey(appWidgetId: Int): String {
        return "${baseKey(appWidgetId)}_style"
    }

    private fun shortcutKey(appWidgetId: Int): String {
        return "${baseKey(appWidgetId)}_shortcut"
    }

    private fun favoritesKey(appWidgetId: Int): String {
        return "${baseKey(appWidgetId)}_favorites"
    }

    companion object {
        const val THEME_BORDER = "border"
        const val THEME_SHADOW = "shadow"
        const val THEME_GRADIENT = "gradient"
        const val STYLE_CONTACT_1X1 = "contact_1x1"
        const val STYLE_INDIVIDUAL = "individual"
        const val STYLE_FAVORITES = "favorites"
        private const val PREFERENCES_NAME = "widget_contacts"
        private const val KEY_PREFIX = "widget_"
    }
}
