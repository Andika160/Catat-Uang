package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ReceiptStorage {
    private const val RECEIPTS_DIR = "saved_receipts"

    suspend fun saveReceiptCopy(context: Context, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "Berkas gambar struk tidak valid."
            }

            var inSampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / inSampleSize > 1600) {
                inSampleSize *= 2
            }

            val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val bitmap = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: error("Gagal membaca foto struk.")

            val dir = File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }
            val fileName = "struk_${UUID.randomUUID().toString().take(12)}.jpg"
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 84, out)
            }
            bitmap.recycle()
            fileName
        }
    }

    suspend fun loadReceiptBitmap(
        context: Context,
        receiptPath: String?,
        maxDimension: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = resolveReceiptFile(context, receiptPath) ?: return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var inSampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / inSampleSize > maxDimension) {
                inSampleSize *= 2
            }
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            )
        }.getOrNull()
    }

    fun resolveReceiptFile(context: Context, receiptPath: String?): File? {
        if (receiptPath.isNullOrBlank()) return null
        val sanitizedName = File(receiptPath).name
        val file = File(File(context.filesDir, RECEIPTS_DIR), sanitizedName)
        return if (file.exists() && file.isFile) file else null
    }
}
