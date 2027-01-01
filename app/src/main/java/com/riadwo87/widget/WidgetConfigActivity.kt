package com.riadwo87.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class WidgetConfigActivity : AppCompatActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var shortcutStore: ShortcutStore
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var widgetContactStore: WidgetContactStore
    private lateinit var styleSpinner: Spinner
    private lateinit var themeSpinner: Spinner
    private lateinit var shortcutSpinner: Spinner
    private lateinit var shortcutLabel: TextView
    private lateinit var favoritesButton: Button
    private lateinit var favoritesSummary: TextView
    private lateinit var confirmButton: Button
    private lateinit var messageText: TextView
    private var shortcuts = emptyList<ContactShortcut>()
    private var contacts = emptyList<FavoriteContact>()
    private var selectedFavoriteIds = mutableSetOf<String>()
    private var initializing = false
    private val styleIds = listOf(
        WidgetContactStore.STYLE_INDIVIDUAL,
        WidgetContactStore.STYLE_FAVORITES,
        WidgetContactStore.STYLE_CONTACT_1X1
    )
    private val themeIds = listOf(
        WidgetContactStore.THEME_BORDER,
        WidgetContactStore.THEME_SHADOW,
        WidgetContactStore.THEME_GRADIENT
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
        shortcutStore = ShortcutStore(this)
        contactStore = FavoriteContactStore(this)
        widgetContactStore = WidgetContactStore(this)
        styleSpinner = findViewById(R.id.widget_style_spinner)
        themeSpinner = findViewById(R.id.widget_theme_spinner)
        shortcutSpinner = findViewById(R.id.widget_shortcut_spinner)
        shortcutLabel = findViewById(R.id.widget_shortcut_label)
        favoritesButton = findViewById(R.id.widget_favorites_button)
        favoritesSummary = findViewById(R.id.widget_favorites_summary)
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
        styleSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (!initializing) {
                    updateFavoritesVisibility()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
        favoritesButton.setOnClickListener { showFavoritesPicker() }
        confirmButton.setOnClickListener { confirm() }
        findViewById<Button>(R.id.open_shortcuts_button).setOnClickListener {
            startActivity(Intent(this, ShortcutsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            loadData()
        }
    }

    private fun loadData() {
        shortcuts = shortcutStore.getAll()
        contacts = contactStore.getAll()
        val shortcutId = widgetContactStore.getShortcutId(appWidgetId)
        val shortcut = shortcutId?.let { shortcutStore.getById(it) }
        val currentStyle = widgetContactStore.getStyleOrNull(appWidgetId)
            ?: shortcut?.style
            ?: WidgetContactStore.STYLE_CONTACT_1X1
        val currentTheme = widgetContactStore.getThemeOrNull(appWidgetId)
            ?: shortcut?.theme
            ?: WidgetContactStore.THEME_BORDER
        initializing = true
        styleSpinner.setSelection(
            styleIds.indexOf(currentStyle).coerceAtLeast(0)
        )
        themeSpinner.setSelection(
            themeIds.indexOf(currentTheme).coerceAtLeast(0)
        )
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            shortcuts.map { item ->
                val contact = contacts.firstOrNull { it.contactId == item.contactId }
                val name = item.customName.ifBlank {
                    contact?.displayName ?: "Raccourci"
                }
                "$name — ${item.phoneNumber}"
            }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        shortcutSpinner.adapter = adapter
        val shortcutIndex = shortcuts.indexOfFirst { it.id == shortcutId }
        if (shortcutIndex >= 0) {
            shortcutSpinner.setSelection(shortcutIndex)
        }
        selectedFavoriteIds = widgetContactStore.getFavoriteContactIds(appWidgetId)
            ?.toMutableSet()
            ?: contacts.map { it.contactId }.toMutableSet()
        updateFavoritesVisibility()
        messageText.setText(
            if (shortcuts.isEmpty() && currentStyle != WidgetContactStore.STYLE_FAVORITES) {
                R.string.widget_config_no_shortcuts
            } else {
                R.string.widget_config_choose
            }
        )
        confirmButton.isEnabled = when (currentStyle) {
            WidgetContactStore.STYLE_FAVORITES -> contacts.isNotEmpty()
            else -> shortcuts.isNotEmpty()
        }
        initializing = false
    }

    private fun updateFavoritesVisibility() {
        val isFavorites = styleIds.getOrNull(styleSpinner.selectedItemPosition) ==
            WidgetContactStore.STYLE_FAVORITES
        shortcutLabel.visibility = if (isFavorites) View.GONE else View.VISIBLE
        shortcutSpinner.visibility = if (isFavorites) View.GONE else View.VISIBLE
        favoritesButton.visibility = if (isFavorites) View.VISIBLE else View.GONE
        favoritesSummary.visibility = if (isFavorites) View.VISIBLE else View.GONE
        if (isFavorites) {
            val names = selectedFavoriteIds.mapNotNull { contactId ->
                contacts.firstOrNull { it.contactId == contactId }?.displayName
            }
            favoritesSummary.text = if (names.isEmpty()) {
                getString(R.string.widget_config_no_favorites)
            } else {
                names.joinToString(", ")
            }
        }
        confirmButton.isEnabled = if (isFavorites) {
            contacts.isNotEmpty()
        } else {
            shortcuts.isNotEmpty()
        }
    }

    private fun showFavoritesPicker() {
        if (contacts.isEmpty()) {
            Toast.makeText(this, R.string.widget_config_no_contacts, Toast.LENGTH_SHORT).show()
            return
        }
        val names = contacts.map { it.displayName }
        val checked = contacts.map { contact ->
            selectedFavoriteIds.contains(contact.contactId)
        }.toBooleanArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.widget_config_favorites_title)
            .setMultiChoiceItems(names.toTypedArray(), checked) { _, which, isChecked ->
                val contactId = contacts[which].contactId
                if (isChecked) {
                    selectedFavoriteIds.add(contactId)
                } else {
                    selectedFavoriteIds.remove(contactId)
                }
            }
            .setPositiveButton(android.R.string.ok) { _, _ ->
                updateFavoritesVisibility()
            }
            .show()
    }

    private fun confirm() {
        val style = styleIds.getOrNull(styleSpinner.selectedItemPosition) ?: return
        val theme = themeIds.getOrNull(themeSpinner.selectedItemPosition) ?: return
        widgetContactStore.setStyle(appWidgetId, style)
        widgetContactStore.setTheme(appWidgetId, theme)
        if (style == WidgetContactStore.STYLE_FAVORITES) {
            widgetContactStore.clearShortcutId(appWidgetId)
            if (selectedFavoriteIds.isEmpty()) {
                Toast.makeText(
                    this,
                    R.string.widget_config_select_favorites,
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            widgetContactStore.setFavoriteContactIds(
                appWidgetId,
                selectedFavoriteIds.toList()
            )
        } else {
            val shortcut = shortcuts.getOrNull(shortcutSpinner.selectedItemPosition) ?: return
            widgetContactStore.setShortcutId(appWidgetId, shortcut.id)
        }
        ContactWidgetProvider.updateAllWidgets(this)
        setResult(RESULT_OK)
        finish()
    }
}
