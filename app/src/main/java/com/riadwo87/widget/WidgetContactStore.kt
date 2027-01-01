package com.riadwo87.widget

import android.content.Context

class WidgetContactStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getContactId(appWidgetId: Int): String? {
        return preferences.getString(key(appWidgetId), null)
    }

    fun setContact(appWidgetId: Int, contactId: String) {
        preferences.edit().putString(key(appWidgetId), contactId).apply()
    }

    fun remove(appWidgetId: Int) {
        preferences.edit().remove(key(appWidgetId)).apply()
    }

    fun removeContact(contactId: String) {
        val editor = preferences.edit()
        preferences.all.keys.filter { it.startsWith(KEY_PREFIX) }.forEach { key ->
            if (preferences.getString(key, null) == contactId) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    private fun key(appWidgetId: Int): String {
        return "$KEY_PREFIX$appWidgetId"
    }

    private companion object {
        const val PREFERENCES_NAME = "widget_contacts"
        const val KEY_PREFIX = "widget_"
    }
}
