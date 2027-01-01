package com.riadwo87.widget

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var photoStore: ContactPhotoStore
    private lateinit var contactText: TextView
    private lateinit var permissionText: TextView
    private lateinit var photoImage: ImageView
    private var pickContactAfterPermissions = false

    private val pickContact = registerForActivityResult(
        ActivityResultContracts.PickContact()
    ) { contactUri ->
        contactUri?.let(::showContact)
    }

    private val pickPhoto = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { photoUri ->
        photoUri?.let { uri ->
            if (photoStore.saveFromContentUri(this, uri)) {
                showSavedPhoto()
                ContactWidgetProvider.updateAllWidgets(this)
                Toast.makeText(this, R.string.photo_saved, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, R.string.photo_save_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val shouldPickContact = pickContactAfterPermissions
        pickContactAfterPermissions = false
        updatePermissionStatus()
        ContactWidgetProvider.updateAllWidgets(this)
        if (hasRequiredPermissions() && shouldPickContact) {
            pickContact.launch(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        contactStore = FavoriteContactStore(this)
        photoStore = ContactPhotoStore(this)
        contactText = findViewById(R.id.favorite_contact_text)
        permissionText = findViewById(R.id.permission_status_text)
        photoImage = findViewById(R.id.favorite_contact_photo)
        findViewById<Button>(R.id.choose_contact_button).setOnClickListener {
            requestContactSelection()
        }
        findViewById<Button>(R.id.choose_photo_button).setOnClickListener {
            pickPhoto.launch("image/*")
        }
        if (!hasRequiredPermissions()) {
            permissionRequest.launch(REQUIRED_PERMISSIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        showSavedContact()
        showSavedPhoto()
        updatePermissionStatus()
        ContactWidgetProvider.updateAllWidgets(this)
    }

    private fun requestContactSelection() {
        if (hasRequiredPermissions()) {
            pickContact.launch(null)
        } else {
            pickContactAfterPermissions = true
            permissionRequest.launch(REQUIRED_PERMISSIONS)
        }
    }

    private fun showContact(contactUri: Uri) {
        val contactId = contactUri.lastPathSegment
        if (contactId == null || !hasRequiredPermissions()) {
            updatePermissionStatus()
            return
        }
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.Contacts.DISPLAY_NAME
        )
        val contact = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId),
            "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC, " +
                "${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC"
        )?.use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val phoneNumbers = linkedSetOf<String>()
            var displayName: String? = null
            while (cursor.moveToNext()) {
                if (displayName.isNullOrBlank()) {
                    displayName = cursor.getString(nameIndex)
                }
                val phoneNumber = cursor.getString(numberIndex)
                if (!phoneNumber.isNullOrBlank()) {
                    phoneNumbers.add(phoneNumber)
                }
            }
            if (phoneNumbers.isEmpty()) {
                null
            } else {
                ContactPhoneNumbers(
                    displayName = displayName?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.app_name),
                    numbers = phoneNumbers.toList()
                )
            }
        }
        if (contact == null) {
            Toast.makeText(this, R.string.contact_without_phone, Toast.LENGTH_SHORT).show()
            return
        }
        if (contact.numbers.size == 1) {
            saveFavoriteContact(contactId, contact.displayName, contact.numbers.first(), contactUri)
        } else {
            showPhoneNumberPicker(contactId, contact, contactUri)
        }
    }

    private fun showPhoneNumberPicker(
        contactId: String,
        contact: ContactPhoneNumbers,
        contactUri: Uri
    ) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.choose_phone_number, contact.displayName))
            .setItems(contact.numbers.toTypedArray()) { _, which ->
                saveFavoriteContact(
                    contactId,
                    contact.displayName,
                    contact.numbers[which],
                    contactUri
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saveFavoriteContact(
        contactId: String,
        displayName: String,
        phoneNumber: String,
        contactUri: Uri
    ) {
        contactStore.save(FavoriteContact(contactId, displayName, phoneNumber))
        if (photoStore.saveFromContact(this, contactUri)) {
            showSavedPhoto()
        }
        showSavedContact()
        ContactWidgetProvider.updateAllWidgets(this)
        Toast.makeText(this, R.string.contact_saved, Toast.LENGTH_SHORT).show()
    }

    private fun showSavedContact() {
        val contact = contactStore.get()
        if (contact == null) {
            contactText.setText(R.string.no_contact_selected)
        } else {
            contactText.setText(
                getString(R.string.selected_contact, contact.displayName, contact.phoneNumber)
            )
        }
    }

    private fun showSavedPhoto() {
        val photo = photoStore.getBitmap()
        if (photo == null) {
            photoImage.setImageResource(R.drawable.ic_contact_placeholder)
        } else {
            photoImage.setImageBitmap(photo)
        }
    }

    private fun updatePermissionStatus() {
        permissionText.setText(
            if (hasRequiredPermissions()) {
                R.string.permissions_granted
            } else {
                R.string.permissions_required
            }
        )
    }

    private fun hasRequiredPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private data class ContactPhoneNumbers(
        val displayName: String,
        val numbers: List<String>
    )

    companion object {
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
    }
}
