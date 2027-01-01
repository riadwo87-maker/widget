package com.riadwo87.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.provider.ContactsContract
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

class ContactPhotoStore(context: Context) {
    private val photoFile = File(context.filesDir, PHOTO_FILE_NAME)

    fun saveFromContentUri(context: Context, uri: Uri): Boolean {
        return saveFromStream(context.contentResolver.openInputStream(uri))
    }

    fun saveFromContact(context: Context, contactUri: Uri): Boolean {
        val stream = ContactsContract.Contacts.openContactPhotoInputStream(
            context.contentResolver,
            contactUri
        )
        return saveFromStream(stream)
    }

    fun getBitmap(): Bitmap? {
        if (!photoFile.exists()) return null
        return BitmapFactory.decodeFile(photoFile.absolutePath)
    }

    private fun saveFromStream(stream: InputStream?): Boolean {
        if (stream == null) return false
        val source = stream.use { BitmapFactory.decodeStream(it) } ?: return false
        val size = minOf(source.width, source.height)
        if (size <= 0) return false
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2
        val square = Bitmap.createBitmap(source, x, y, size, size)
        val output = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.setShader(BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
        val radius = OUTPUT_SIZE / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        val saved = try {
            FileOutputStream(photoFile).use { outputStream ->
                output.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
        } catch (_: IOException) {
            false
        }
        output.recycle()
        return saved
    }

    private companion object {
        const val PHOTO_FILE_NAME = "favorite_contact_photo.png"
        const val OUTPUT_SIZE = 256
    }
}
