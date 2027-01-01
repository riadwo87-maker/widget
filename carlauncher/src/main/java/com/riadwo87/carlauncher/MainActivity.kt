package com.riadwo87.carlauncher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.calls_button).setOnClickListener {
            startActivity(Intent(this, CallsActivity::class.java))
        }
        findViewById<Button>(R.id.music_button).setOnClickListener {
            openMusic()
        }
        findViewById<Button>(R.id.navigation_button).setOnClickListener {
            openNavigation()
        }
        findViewById<Button>(R.id.messages_button).setOnClickListener {
            openMessages()
        }
        findViewById<Button>(R.id.settings_button).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
        if (!hasRequiredPermissions()) {
            permissionRequest.launch(REQUIRED_PERMISSIONS)
        }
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
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openNavigation() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openMessages() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("sms:")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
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
