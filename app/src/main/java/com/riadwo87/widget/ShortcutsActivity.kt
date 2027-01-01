package com.riadwo87.widget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class ShortcutsActivity : AppCompatActivity() {
    private lateinit var shortcutStore: ShortcutStore
    private lateinit var contactStore: FavoriteContactStore
    private lateinit var shortcutsContainer: LinearLayout
    private lateinit var emptyText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_shortcuts)
        shortcutStore = ShortcutStore(this)
        contactStore = FavoriteContactStore(this)
        shortcutsContainer = findViewById(R.id.shortcuts_list)
        emptyText = findViewById(R.id.empty_shortcuts_text)
        findViewById<Button>(R.id.add_shortcut_button).setOnClickListener {
            openEditor(null)
        }
    }

    override fun onResume() {
        super.onResume()
        showShortcuts()
    }

    private fun openEditor(shortcut: ContactShortcut?) {
        val intent = Intent(this, ShortcutEditActivity::class.java)
        shortcut?.let { intent.putExtra(ShortcutEditActivity.EXTRA_SHORTCUT_ID, it.id) }
        startActivity(intent)
    }

    private fun showShortcuts() {
        val shortcuts = shortcutStore.getAll()
        val contacts = contactStore.getAll()
        emptyText.visibility = if (shortcuts.isEmpty()) View.VISIBLE else View.GONE
        shortcutsContainer.removeAllViews()
        shortcuts.forEach { shortcut ->
            val row = LayoutInflater.from(this).inflate(
                R.layout.item_shortcut,
                shortcutsContainer,
                false
            )
            val contact = contacts.firstOrNull { it.contactId == shortcut.contactId }
            val name = shortcut.customName.ifBlank {
                contact?.displayName ?: shortcut.contactId
            }
            row.findViewById<TextView>(R.id.shortcut_name).text = name
            row.findViewById<TextView>(R.id.shortcut_contact).text =
                "${contact?.displayName ?: "Contact"} — ${shortcut.phoneNumber}"
            row.findViewById<Button>(R.id.shortcut_call_button).setOnClickListener {
                callShortcut(shortcut)
            }
            row.findViewById<Button>(R.id.shortcut_edit_button).setOnClickListener {
                openEditor(shortcut)
            }
            row.findViewById<Button>(R.id.shortcut_delete_button).setOnClickListener {
                shortcutStore.delete(shortcut.id)
                showShortcuts()
                ContactWidgetProvider.updateAllWidgets(this)
            }
            shortcutsContainer.addView(row)
        }
    }

    private fun callShortcut(shortcut: ContactShortcut) {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CALL_PHONE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, R.string.permissions_required, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(
                    Intent.ACTION_CALL,
                    Uri.fromParts("tel", shortcut.phoneNumber, null)
                )
            )
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.permissions_required, Toast.LENGTH_SHORT).show()
        }
    }
}
