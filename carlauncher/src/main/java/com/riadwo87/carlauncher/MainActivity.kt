package com.riadwo87.carlauncher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.text.format.DateFormat
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    private val clockHandler = Handler(Looper.getMainLooper())
    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var mainScroll: ScrollView
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 60_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        clockText = findViewById(R.id.clock_text)
        dateText = findViewById(R.id.date_text)
        mainScroll = findViewById(R.id.main_scroll)

        bindAction(R.id.calls_button, ::openCalls)
        bindAction(R.id.contacts_button, ::openCalls)
        bindAction(R.id.dock_calls_button, ::openCalls)
        bindAction(R.id.music_button, ::openMusic)
        bindAction(R.id.music_card_button, ::openMusic)
        bindAction(R.id.dock_music_button, ::openMusic)
        bindAction(R.id.navigation_button, ::openNavigation)
        bindAction(R.id.destination_button, ::openNavigation)
        bindAction(R.id.dock_navigation_button, ::openNavigation)
        bindAction(R.id.messages_button, ::openMessages)
        bindAction(R.id.dock_messages_button, ::openMessages)
        bindAction(R.id.settings_button, ::openSettings)
        bindAction(R.id.dock_settings_button, ::openSettings)
        bindAction(R.id.dock_home_button) { showHome() }
        bindAction(R.id.dock_apps_button) { showHome() }

        if (!hasRequiredPermissions()) {
            permissionRequest.launch(REQUIRED_PERMISSIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        updateClock()
        clockHandler.removeCallbacks(clockRunnable)
        clockHandler.post(clockRunnable)
    }

    override fun onPause() {
        clockHandler.removeCallbacks(clockRunnable)
        super.onPause()
    }

    private fun bindAction(id: Int, action: () -> Unit) {
        findViewById<View>(id).setOnClickListener { action() }
    }

    private fun showHome() {
        mainScroll.fullScroll(View.FOCUS_UP)
    }

    private fun updateClock() {
        val now = Calendar.getInstance()
        clockText.text = String.format(
            Locale.getDefault(),
            "%02d:%02d",
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE)
        )
        dateText.text = DateFormat.getDateFormat(this).format(now.time)
    }

    private fun openCalls() {
        startActivity(Intent(this, CallsActivity::class.java))
    }

    private fun openMusic() {
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                )
            )
        } catch (_: ActivityNotFoundException) {
            showNoApp()
        }
    }

    private fun openNavigation() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")))
        } catch (_: ActivityNotFoundException) {
            showNoApp()
        }
    }

    private fun openMessages() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("sms:")))
        } catch (_: ActivityNotFoundException) {
            showNoApp()
        }
    }

    private fun openSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            showNoApp()
        }
    }

    private fun showNoApp() {
        Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
    }

    private fun hasRequiredPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    companion object {
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
    }
}
