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
    private lateinit var shortcutStore: ShortcutStore
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var widgetContactStore: WidgetContactStore
    private lateinit var spinner: Spinner
    private lateinit var confirmButton: Button
    private lateinit var messageText: TextView
    private var shortcuts = emptyList<ContactShortcut>()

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
        shortcutStore = ShortcutStore(this)
        contactStore = FavoriteContactStore(this)
        widgetContactStore = WidgetContactStore(this)
        spinner = findViewById(R.id.widget_shortcut_spinner)
        confirmButton = findViewById(R.id.confirm_widget_button)
        messageText = findViewById(R.id.widget_config_message)
        confirmButton.setOnClickListener { confirm() }
        findViewById<Button>(R.id.open_shortcuts_button).setOnClickListener {
            startActivity(Intent(this, ShortcutsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            loadShortcuts()
        }
    }

    private fun loadShortcuts() {
        shortcuts = shortcutStore.getAll()
        if (shortcuts.isEmpty()) {
            messageText.setText(R.string.widget_config_no_shortcuts)
            spinner.isEnabled = false
            confirmButton.isEnabled = false
            return
        }
        val contacts = contactStore.getAll()
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            shortcuts.map { shortcut ->
                val contact = contacts.firstOrNull { it.contactId == shortcut.contactId }
                val name = shortcut.customName.ifBlank {
                    contact?.displayName ?: "Raccourci"
                }
                "$name — ${shortcut.phoneNumber}"
            }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        val shortcutIndex = shortcuts.indexOfFirst {
            it.id == widgetContactStore.getShortcutId(appWidgetId)
        }
        if (shortcutIndex >= 0) {
            spinner.setSelection(shortcutIndex)
        }
        messageText.setText(R.string.widget_config_choose)
        spinner.isEnabled = true
        confirmButton.isEnabled = true
    }

    private fun confirm() {
        val shortcut = shortcuts.getOrNull(spinner.selectedItemPosition) ?: return
        widgetContactStore.setShortcutId(appWidgetId, shortcut.id)
        ContactWidgetProvider.updateAllWidgets(this)
        setResult(RESULT_OK)
        finish()
    }
}
