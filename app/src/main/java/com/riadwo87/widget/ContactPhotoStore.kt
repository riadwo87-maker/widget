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
    private val directory = File(context.filesDir, "contact_photos").apply { mkdirs() }

    fun saveFromContentUri(context: Context, contactId: String, uri: Uri): Boolean {
        return saveFromStream(contactId, context.contentResolver.openInputStream(uri))
    }

    fun saveFromContact(context: Context, contactId: String, contactUri: Uri): Boolean {
        val stream = ContactsContract.Contacts.openContactPhotoInputStream(
            context.contentResolver,
            contactUri
        )
        return saveFromStream(contactId, stream)
    }

    fun saveBitmap(contactId: String, source: Bitmap): Boolean {
        val size = minOf(source.width, source.height)
        if (size <= 0) return false
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2
        val square = Bitmap.createBitmap(source, x, y, size, size)
        val squareSaved = try {
            FileOutputStream(squarePhotoFile(contactId)).use { outputStream ->
                square.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
        } catch (_: IOException) {
            false
        }
        val output = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.setShader(BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
        val radius = OUTPUT_SIZE / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        val circularSaved = try {
            FileOutputStream(photoFile(contactId)).use { outputStream ->
                output.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
        } catch (_: IOException) {
            false
        }
        output.recycle()
        return squareSaved && circularSaved
    }

    fun getBitmap(contactId: String): Bitmap? {
        val file = photoFile(contactId)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun getSquareBitmap(contactId: String): Bitmap? {
        val file = squarePhotoFile(contactId)
        if (file.exists()) {
            return BitmapFactory.decodeFile(file.absolutePath)
        }
        return getBitmap(contactId)
    }

    fun delete(contactId: String) {
        photoFile(contactId).delete()
        squarePhotoFile(contactId).delete()
    }

    private fun saveFromStream(contactId: String, stream: InputStream?): Boolean {
        if (stream == null) return false
        val source = stream.use { BitmapFactory.decodeStream(it) } ?: return false
        return saveBitmap(contactId, source)
    }

    private fun photoFile(contactId: String): File {
        return File(directory, "${contactId.hashCode()}.png")
    }

    private fun squarePhotoFile(contactId: String): File {
        return File(directory, "${contactId.hashCode()}_square.png")
    }

    private companion object {
        const val OUTPUT_SIZE = 256
    }
}
