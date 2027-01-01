package com.riadwo87.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class WidgetConfigActivity : AppCompatActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var widgetContactStore: WidgetContactStore
    private lateinit var spinner: Spinner
    private lateinit var confirmButton: Button
    private lateinit var messageText: TextView
    private var contacts = emptyList<FavoriteContact>()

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
        spinner = findViewById(R.id.widget_contact_spinner)
        confirmButton = findViewById(R.id.confirm_widget_button)
        messageText = findViewById(R.id.widget_config_message)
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
            spinner.isEnabled = false
            confirmButton.isEnabled = false
            return
        }
        messageText.setText(R.string.widget_config_choose)
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            contacts.map { "${it.displayName} — ${it.phoneNumber}" }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.isEnabled = true
        confirmButton.isEnabled = true
    }

    private fun confirm() {
        val contact = contacts.getOrNull(spinner.selectedItemPosition) ?: return
        widgetContactStore.setContact(appWidgetId, contact.contactId)
        ContactWidgetProvider.updateAllWidgets(this)
        setResult(RESULT_OK)
        finish()
    }
}
