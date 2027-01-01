package com.riadwo87.widget

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class ContactShortcut(
    val id: String,
    val contactId: String,
    val phoneNumber: String,
    val customName: String,
    val style: String,
    val theme: String
)

class ShortcutStore(context: Context) {
    private val preferences: SharedPreferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun getAll(): List<ContactShortcut> {
        val json = preferences.getString(KEY_SHORTCUTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            val shortcuts = mutableListOf<ContactShortcut>()
            for (index in 0 until array.length()) {
                val obj = array.getJSONObject(index)
                shortcuts.add(
                    ContactShortcut(
                        id = obj.getString(KEY_ID),
                        contactId = obj.getString(KEY_CONTACT_ID),
                        phoneNumber = obj.getString(KEY_PHONE_NUMBER),
                        customName = obj.getString(KEY_CUSTOM_NAME),
                        style = obj.getString(KEY_STYLE),
                        theme = obj.getString(KEY_THEME)
                    )
                )
            }
            shortcuts
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun getById(id: String): ContactShortcut? {
        return getAll().firstOrNull { it.id == id }
    }

    fun save(shortcut: ContactShortcut) {
        val shortcuts = getAll().toMutableList()
        val index = shortcuts.indexOfFirst { it.id == shortcut.id }
        if (index >= 0) {
            shortcuts[index] = shortcut
        } else {
            shortcuts.add(shortcut)
        }
        write(shortcuts)
    }

    fun delete(id: String) {
        write(getAll().filter { it.id != id })
    }

    private fun write(shortcuts: List<ContactShortcut>) {
        val array = JSONArray()
        shortcuts.forEach { shortcut ->
            array.put(
                JSONObject()
                    .put(KEY_ID, shortcut.id)
                    .put(KEY_CONTACT_ID, shortcut.contactId)
                    .put(KEY_PHONE_NUMBER, shortcut.phoneNumber)
                    .put(KEY_CUSTOM_NAME, shortcut.customName)
                    .put(KEY_STYLE, shortcut.style)
                    .put(KEY_THEME, shortcut.theme)
            )
        }
        preferences.edit().putString(KEY_SHORTCUTS, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "contact_shortcuts"
        const val KEY_SHORTCUTS = "shortcuts"
        const val KEY_ID = "id"
        const val KEY_CONTACT_ID = "contact_id"
        const val KEY_PHONE_NUMBER = "phone_number"
        const val KEY_CUSTOM_NAME = "custom_name"
        const val KEY_STYLE = "style"
        const val KEY_THEME = "theme"
    }
}
