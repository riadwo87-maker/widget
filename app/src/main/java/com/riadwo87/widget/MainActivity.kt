package com.riadwo87.widget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var photoStore: ContactPhotoStore
    private lateinit var widgetContactStore: WidgetContactStore
    private lateinit var contactsContainer: LinearLayout
    private lateinit var emptyContactsText: TextView
    private lateinit var permissionText: TextView
    private var photoContactId: String? = null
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
            val contactId = photoContactId
            if (contactId != null) {
                cropPhoto.launch(
                    Intent(this, CropImageActivity::class.java)
                        .putExtra(CropImageActivity.EXTRA_IMAGE_URI, uri.toString())
                        .putExtra(CropImageActivity.EXTRA_CONTACT_ID, contactId)
                )
            }
        }
    }

    private val cropPhoto = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        photoContactId = null
        if (result.resultCode == RESULT_OK) {
            showContacts()
            ContactWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, R.string.photo_saved, Toast.LENGTH_SHORT).show()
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
        widgetContactStore = WidgetContactStore(this)
        contactsContainer = findViewById(R.id.favorite_contacts_list)
        emptyContactsText = findViewById(R.id.empty_contacts_text)
        permissionText = findViewById(R.id.permission_status_text)
        findViewById<Button>(R.id.add_contact_button).setOnClickListener {
            requestContactSelection()
        }
        findViewById<Button>(R.id.open_shortcuts_button).setOnClickListener {
            startActivity(Intent(this, ShortcutsActivity::class.java))
        }
        if (!hasRequiredPermissions()) {
            permissionRequest.launch(REQUIRED_PERMISSIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        showContacts()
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
        photoStore.saveFromContact(this, contactId, contactUri)
        showContacts()
        ContactWidgetProvider.updateAllWidgets(this)
        Toast.makeText(this, R.string.contact_saved, Toast.LENGTH_SHORT).show()
    }

    private fun showContacts() {
        val contacts = contactStore.getAll()
        emptyContactsText.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE
        contactsContainer.removeAllViews()
        contacts.forEach { contact ->
            val row = LayoutInflater.from(this).inflate(
                R.layout.item_favorite_contact,
                contactsContainer,
                false
            )
            val photo = row.findViewById<ImageView>(R.id.item_contact_photo)
            val bitmap = photoStore.getBitmap(contact.contactId)
            if (bitmap == null) {
                photo.setImageResource(R.drawable.ic_contact_placeholder)
            } else {
                photo.setImageBitmap(bitmap)
            }
            row.findViewById<TextView>(R.id.item_contact_name).text = contact.displayName
            row.findViewById<TextView>(R.id.item_contact_number).text = contact.phoneNumber
            row.findViewById<Button>(R.id.item_call_button).setOnClickListener {
                callContact(contact)
            }
            row.findViewById<Button>(R.id.item_photo_button).setOnClickListener {
                photoContactId = contact.contactId
                pickPhoto.launch("image/*")
            }
            row.findViewById<Button>(R.id.item_delete_button).setOnClickListener {
                val shortcutStore = ShortcutStore(this)
                shortcutStore.getAll().filter { it.contactId == contact.contactId }.forEach { shortcut ->
                    shortcutStore.delete(shortcut.id)
                }
                contactStore.remove(contact.contactId)
                photoStore.delete(contact.contactId)
                widgetContactStore.removeContact(contact.contactId)
                showContacts()
                ContactWidgetProvider.updateAllWidgets(this)
            }
            contactsContainer.addView(row)
        }
    }

    private fun callContact(contact: FavoriteContact) {
        if (!hasRequiredPermissions()) {
            Toast.makeText(this, R.string.permissions_required, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_CALL,
                    Uri.fromParts("tel", contact.phoneNumber, null)
                )
            )
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.permissions_required, Toast.LENGTH_SHORT).show()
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
