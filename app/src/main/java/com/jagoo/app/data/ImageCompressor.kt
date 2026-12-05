package com.jagoo.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Reduce la foto antes de subirla (comprobante o receta): máximo ~1600 px de
 * lado y JPEG al 80 %. Lee el stream UNA sola vez para evitar errores de
 * permisos temporales en galerías Android/Huawei.
 */
object ImageCompressor {
    private const val MAX_SIDE = 1600
    private const val QUALITY = 80

    fun compressToJpeg(context: Context, uri: Uri): ByteArray {
        val rawBytes: ByteArray = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            File(uri.path!!).readBytes()
        } else {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("No se pudo leer la imagen seleccionada")
        }
        if (rawBytes.isEmpty()) {
            throw IllegalStateException("La imagen seleccionada está vacía")
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

        val decoded: Bitmap = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            var sample = 1
            while (bounds.outWidth / sample > MAX_SIDE * 2 || bounds.outHeight / sample > MAX_SIDE * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: throw IllegalStateException("No se pudo decodificar la imagen")
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            throw IllegalStateException("El archivo no es una imagen válida")
        }

        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height))
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()
        return out.toByteArray()
    }
}
