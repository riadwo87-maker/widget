package com.riadwo87.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CropImageActivity : AppCompatActivity() {
    private lateinit var cropImageView: CropImageView
    private lateinit var photoStore: ContactPhotoStore
    private var contactId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crop_image)
        setTitle(R.string.crop_title)
        cropImageView = findViewById(R.id.crop_image_view)
        photoStore = ContactPhotoStore(this)
        contactId = intent.getStringExtra(EXTRA_CONTACT_ID)
        val uriString = intent.getStringExtra(EXTRA_IMAGE_URI)
        if (contactId == null || uriString == null) {
            finish()
            return
        }
        val bitmap = decodeBitmap(Uri.parse(uriString))
        if (bitmap == null) {
            Toast.makeText(this, R.string.photo_save_error, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        cropImageView.setImageBitmap(bitmap)
        findViewById<Button>(R.id.cancel_crop_button).setOnClickListener {
            setResult(RESULT_CANCELED)
            finish()
        }
        findViewById<Button>(R.id.confirm_crop_button).setOnClickListener {
            saveCroppedPhoto()
        }
    }

    private fun saveCroppedPhoto() {
        val cropped = cropImageView.getCroppedBitmap()
        val contactId = contactId
        if (cropped == null || contactId == null) {
            Toast.makeText(this, R.string.photo_save_error, Toast.LENGTH_SHORT).show()
            return
        }
        if (photoStore.saveBitmap(contactId, cropped)) {
            setResult(RESULT_OK)
            finish()
        } else {
            Toast.makeText(this, R.string.photo_save_error, Toast.LENGTH_SHORT).show()
            setResult(RESULT_CANCELED)
        }
    }

    private fun decodeBitmap(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= 2048) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    companion object {
        const val EXTRA_IMAGE_URI = "image_uri"
        const val EXTRA_CONTACT_ID = "contact_id"
    }
}
