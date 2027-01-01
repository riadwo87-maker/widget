package com.riadwo87.widget

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class FavoriteContact(
    val contactId: String,
    val displayName: String,
    val phoneNumber: String
)

class FavoriteContactStore(context: Context) {
    private val preferences: SharedPreferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    init {
        migrateLegacyContact(context)
    }

    fun getAll(): List<FavoriteContact> {
        val json = preferences.getString(KEY_CONTACTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            val contacts = mutableListOf<FavoriteContact>()
            for (index in 0 until array.length()) {
                val obj = array.getJSONObject(index)
                contacts.add(
                    FavoriteContact(
                        contactId = obj.getString(KEY_CONTACT_ID),
                        displayName = obj.getString(KEY_DISPLAY_NAME),
                        phoneNumber = obj.getString(KEY_PHONE_NUMBER)
                    )
                )
            }
            contacts
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun save(contact: FavoriteContact) {
        val contacts = getAll().toMutableList()
        val index = contacts.indexOfFirst { it.contactId == contact.contactId }
        if (index >= 0) {
            contacts[index] = contact
        } else {
            contacts.add(contact)
        }
        write(contacts)
    }

    fun remove(contactId: String) {
        write(getAll().filter { it.contactId != contactId })
    }

    private fun migrateLegacyContact(context: Context) {
        if (preferences.contains(KEY_CONTACTS)) return
        val legacy = context.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)
        val contactId = legacy.getString(KEY_CONTACT_ID, null) ?: return
        val displayName = legacy.getString(KEY_DISPLAY_NAME, null) ?: return
        val phoneNumber = legacy.getString(KEY_PHONE_NUMBER, null) ?: return
        write(listOf(FavoriteContact(contactId, displayName, phoneNumber)))
    }

    private fun write(contacts: List<FavoriteContact>) {
        val array = JSONArray()
        contacts.forEach { contact ->
            array.put(
                JSONObject()
                    .put(KEY_CONTACT_ID, contact.contactId)
                    .put(KEY_DISPLAY_NAME, contact.displayName)
                    .put(KEY_PHONE_NUMBER, contact.phoneNumber)
            )
        }
        preferences.edit().putString(KEY_CONTACTS, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "favorite_contacts"
        const val LEGACY_PREFERENCES_NAME = "favorite_contact"
        const val KEY_CONTACTS = "contacts"
        const val KEY_CONTACT_ID = "contact_id"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_PHONE_NUMBER = "phone_number"
    }
}
