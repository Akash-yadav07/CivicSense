package com.civicsense.app.util



import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max

object ImageData {
    /** Shrinks the image and returns it as a Base64 string small enough to live in a Firestore document. */
    fun fileToBase64(file: File, maxSide: Int = 720, quality: Int = 60): String {
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: throw IOException("Cannot read image")
        val scale = maxSide.toFloat() / max(bmp.width, bmp.height)
        val scaled = if (scale < 1f)
            Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
        else bmp
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}