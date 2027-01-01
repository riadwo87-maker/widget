package com.riadwo87.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class WidgetConfigActivity : AppCompatActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var widgetContactStore: WidgetContactStore
    private lateinit var contactSpinner: Spinner
    private lateinit var numberSpinner: Spinner
    private lateinit var styleSpinner: Spinner
    private lateinit var themeSpinner: Spinner
    private lateinit var nameInput: EditText
    private lateinit var confirmButton: Button
    private lateinit var messageText: TextView
    private var contacts = emptyList<FavoriteContact>()
    private var initializing = false
    private val themeIds = listOf(
        WidgetContactStore.THEME_BORDER,
        WidgetContactStore.THEME_SHADOW,
        WidgetContactStore.THEME_GRADIENT
    )
    private val styleIds = listOf(
        WidgetContactStore.STYLE_INDIVIDUAL,
        WidgetContactStore.STYLE_FAVORITES,
        WidgetContactStore.STYLE_CONTACT_1X1
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_widget_config)
        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED)
        contactStore = FavoriteContactStore(this)
        widgetContactStore = WidgetContactStore(this)
        contactSpinner = findViewById(R.id.widget_contact_spinner)
        numberSpinner = findViewById(R.id.widget_number_spinner)
        styleSpinner = findViewById(R.id.widget_style_spinner)
        themeSpinner = findViewById(R.id.widget_theme_spinner)
        nameInput = findViewById(R.id.widget_name_input)
        confirmButton = findViewById(R.id.confirm_widget_button)
        messageText = findViewById(R.id.widget_config_message)
        styleSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            listOf(
                getString(R.string.style_individual),
                getString(R.string.style_favorites),
                getString(R.string.style_contact_1x1)
            )
        )
        themeSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            listOf(
                getString(R.string.theme_border),
                getString(R.string.theme_shadow),
                getString(R.string.theme_gradient)
            )
        )
        contactSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (initializing) return
                val contact = contacts.getOrNull(position) ?: return
                loadPhoneNumbers(contact, null)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        confirmButton.setOnClickListener { confirm() }
        findViewById<Button>(R.id.open_contacts_button).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            loadContacts()
        }
    }

    private fun loadContacts() {
        contacts = contactStore.getAll()
        if (contacts.isEmpty()) {
            messageText.setText(R.string.widget_config_no_contacts)
            contactSpinner.isEnabled = false
            numberSpinner.isEnabled = false
            confirmButton.isEnabled = false
            return
        }
        initializing = true
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            contacts.map { it.displayName }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        contactSpinner.adapter = adapter
        val contactIndex = contacts.indexOfFirst {
            it.contactId == widgetContactStore.getContactId(appWidgetId)
        }
        if (contactIndex >= 0) {
            contactSpinner.setSelection(contactIndex)
        }
        nameInput.setText(widgetContactStore.getCustomName(appWidgetId))
        val styleIndex = styleIds.indexOf(widgetContactStore.getStyle(appWidgetId))
        styleSpinner.setSelection(if (styleIndex >= 0) styleIndex else 2)
        val themeIndex = themeIds.indexOf(widgetContactStore.getTheme(appWidgetId))
        themeSpinner.setSelection(if (themeIndex >= 0) themeIndex else 0)
        val selectedContact = contacts.getOrNull(contactSpinner.selectedItemPosition)
            ?: contacts.first()
        loadPhoneNumbers(selectedContact, widgetContactStore.getPhoneNumber(appWidgetId))
        messageText.setText(R.string.widget_config_choose)
        contactSpinner.isEnabled = true
        confirmButton.isEnabled = true
        initializing = false
    }

    private fun loadPhoneNumbers(contact: FavoriteContact, preferredNumber: String?) {
        val numbers = queryPhoneNumbers(contact.contactId)
        val items = if (numbers.isEmpty()) listOf(contact.phoneNumber) else numbers
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        numberSpinner.adapter = adapter
        numberSpinner.isEnabled = numbers.isNotEmpty()
        if (preferredNumber != null) {
            val index = items.indexOf(preferredNumber)
            if (index >= 0) {
                numberSpinner.setSelection(index)
            }
        }
    }

    private fun queryPhoneNumbers(contactId: String): List<String> {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_CONTACTS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
        return contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId),
            null
        )?.use { cursor ->
            val numbers = linkedSetOf<String>()
            val numberIndex = cursor.getColumnIndexOrThrow(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            while (cursor.moveToNext()) {
                val number = cursor.getString(numberIndex)
                if (!number.isNullOrBlank()) {
                    numbers.add(number)
                }
            }
            numbers.toList()
        } ?: emptyList()
    }

    private fun confirm() {
        val contact = contacts.getOrNull(contactSpinner.selectedItemPosition) ?: return
        val phoneNumber = numberSpinner.selectedItem as? String ?: contact.phoneNumber
        widgetContactStore.setContact(appWidgetId, contact.contactId)
        widgetContactStore.setPhoneNumber(appWidgetId, phoneNumber)
        widgetContactStore.setCustomName(appWidgetId, nameInput.text.toString().trim())
        widgetContactStore.setStyle(
            appWidgetId,
            styleIds.getOrNull(styleSpinner.selectedItemPosition)
                ?: WidgetContactStore.STYLE_CONTACT_1X1
        )
        widgetContactStore.setTheme(
            appWidgetId,
            themeIds.getOrNull(themeSpinner.selectedItemPosition)
                ?: WidgetContactStore.THEME_BORDER
        )
        ContactWidgetProvider.updateAllWidgets(this)
        setResult(RESULT_OK)
        finish()
    }
}
