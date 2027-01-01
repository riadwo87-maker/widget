package com.riadwo87.widget

import android.content.Context
import android.content.SharedPreferences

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

    fun save(contact: FavoriteContact) {
        preferences.edit()
            .putString(KEY_CONTACT_ID, contact.contactId)
            .putString(KEY_DISPLAY_NAME, contact.displayName)
            .putString(KEY_PHONE_NUMBER, contact.phoneNumber)
            .apply()
    }

    fun get(): FavoriteContact? {
        val contactId = preferences.getString(KEY_CONTACT_ID, null) ?: return null
        val displayName = preferences.getString(KEY_DISPLAY_NAME, null) ?: return null
        val phoneNumber = preferences.getString(KEY_PHONE_NUMBER, null) ?: return null
        return FavoriteContact(contactId, displayName, phoneNumber)
    }

    private companion object {
        const val PREFERENCES_NAME = "favorite_contact"
        const val KEY_CONTACT_ID = "contact_id"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_PHONE_NUMBER = "phone_number"
    }
}
