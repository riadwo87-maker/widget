package com.riadwo87.carlauncher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class CallsActivity : AppCompatActivity() {
    private lateinit var contactsContainer: LinearLayout
    private lateinit var emptyText: TextView
    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        loadContacts()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calls)
        findViewById<View>(R.id.back_button).setOnClickListener { finish() }
        contactsContainer = findViewById(R.id.contacts_list)
        emptyText = findViewById(R.id.empty_contacts_text)
        if (hasRequiredPermissions()) {
            loadContacts()
        } else {
            permissionRequest.launch(REQUIRED_PERMISSIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasRequiredPermissions()) {
            loadContacts()
        }
    }

    private fun loadContacts() {
        if (!hasRequiredPermissions()) {
            contactsContainer.removeAllViews()
            emptyText.setText(R.string.permissions_required)
            emptyText.visibility = View.VISIBLE
            return
        }
        val contacts = queryContacts()
        emptyText.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE
        contactsContainer.removeAllViews()
        contacts.forEach { contact ->
            val row = LayoutInflater.from(this).inflate(
                R.layout.item_contact_phone,
                contactsContainer,
                false
            )
            row.findViewById<TextView>(R.id.contact_name).text = contact.name
            row.findViewById<TextView>(R.id.contact_number).text = contact.phoneNumber
            row.findViewById<Button>(R.id.call_button).setOnClickListener {
                callContact(contact)
            }
            contactsContainer.addView(row)
        }
    }

    private fun queryContacts(): List<ContactPhone> {
        val projection = arrayOf(
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        return contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.Contacts.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val contacts = mutableListOf<ContactPhone>()
            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            while (cursor.moveToNext()) {
                val phoneNumber = cursor.getString(numberIndex)
                if (!phoneNumber.isNullOrBlank()) {
                    val name = cursor.getString(nameIndex)
                        ?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.app_name)
                    contacts.add(ContactPhone(name, phoneNumber))
                }
            }
            contacts
        } ?: emptyList()
    }

    private fun callContact(contact: ContactPhone) {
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

    private fun hasRequiredPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private data class ContactPhone(
        val name: String,
        val phoneNumber: String
    )

    companion object {
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
    }
}
