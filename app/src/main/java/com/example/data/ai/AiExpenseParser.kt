package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.AiFinancialInsight
import com.example.data.model.ExpenseCategory
import com.example.data.model.ParsedExpenseDraft
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class AiExpenseParser {

    private val parsedExpenseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(
                description = "Concise Indonesian expense title or merchant name, 1 to 80 characters"
            ),
            "amount" to Schema.integer(
                description = "Total expense amount in whole Indonesian Rupiah (integer > 0)"
            ),
            "category" to Schema.enumeration(
                values = ExpenseCategory.entries.map { it.name },
                description = "Matching expense category enum"
            ),
            "dateKey" to Schema.string(
                description = "Transaction date in YYYY-MM-DD format; use the provided todayDateKey if unclear"
            ),
            "note" to Schema.string(
                description = "Optional brief note such as payment method or key receipt items (max 160 chars)",
                nullable = true
            )
        ),
        optionalProperties = listOf("note")
    )

    private val insightSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(
                description = "Concise Indonesian 1-sentence summary of the user's current financial pattern"
            ),
            "healthStatus" to Schema.enumeration(
                values = listOf("SEHAT", "WASPADA", "BOROS"),
                description = "Overall spending health assessment"
            ),
            "highlights" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 short bullet insights in Indonesian referencing exact categories or comparisons"
            ),
            "savingTip" to Schema.string(
                description = "1 concrete, actionable Indonesian saving tip for the remaining days of the cycle"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = parsedExpenseSchema
                temperature = 0.2f
            }
        )
    }

    private val insightModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = insightSchema
                temperature = 0.4f
            }
        )
    }

    suspend fun generateFinancialInsight(
        cycleLabel: String,
        currentExpenseTotal: Long,
        previousExpenseTotal: Long,
        currentIncomeTotal: Long,
        monthlyLimit: Long,
        topCategoriesSummary: String
    ): Result<AiFinancialInsight> {
        return try {
            val prompt = """
                Berikan evaluasi keuangan pribadi singkat dalam bahasa Indonesia yang ramah, objektif, dan praktis untuk pengguna aplikasi CatatUang.
                Data periode $cycleLabel:
                - Total Pengeluaran periode ini: Rp $currentExpenseTotal
                - Total Pengeluaran periode sebelumnya: Rp $previousExpenseTotal
                - Total Pemasukan periode ini: Rp $currentIncomeTotal
                - Batas anggaran bulanan: Rp $monthlyLimit (0 artinya belum diatur)
                - Rincian kategori terbesar: $topCategoriesSummary

                Buat headline ringkas, pilih healthStatus (SEHAT, WASPADA, atau BOROS), berikan 2 sampai 3 highlights singkat yang menyebut angka/kategori nyata, dan 1 savingTip konkret.
            """.trimIndent()

            val response = withTimeout(TIMEOUT_MILLIS) {
                insightModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: throw IllegalStateException("AI tidak mengembalikan evaluasi keuangan.")
            val json = JSONObject(jsonText)
            val highlightsArr = json.optJSONArray("highlights")
            val highlights = buildList {
                if (highlightsArr != null) {
                    for (i in 0 until highlightsArr.length()) {
                        val item = highlightsArr.optString(i, "").trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }
            Result.success(
                AiFinancialInsight(
                    headline = json.optString("headline", "Ringkasan Pengeluaran Periode Ini").trim(),
                    healthStatus = json.optString("healthStatus", "WASPADA").trim().uppercase(),
                    highlights = highlights,
                    savingTip = json.optString("savingTip", "Catat setiap pengeluaran kecil agar arus kas tetap terkontrol.").trim()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI financial insight timed out", e)
            Result.failure(IllegalStateException("Evaluasi AI melebihi 60 detik. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI financial insight failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseQuickText(
        rawText: String,
        todayDateKey: String
    ): Result<ParsedExpenseDraft> {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Masukkan deskripsi pengeluaran terlebih dahulu."))
        }
        return try {
            val prompt = """
                Ekstrak detail pengeluaran berikut menjadi JSON terstruktur untuk aplikasi CatatUang (mata uang Rupiah/IDR).
                Tanggal hari ini adalah $todayDateKey.
                Jika pengguna menulis singkatan nominal Indonesia seperti "25rb", "25k", "1.5jt", konversikan ke angka penuh integer (misal 25000, 1500000).
                Pilih category yang paling sesuai dari: FOOD, TRANSPORT, SHOPPING, BILLS, ENTERTAINMENT, HEALTH, OTHER.
                Teks pengguna: "$trimmed"
            """.trimIndent()

            val response = withTimeout(TIMEOUT_MILLIS) {
                model.generateContent(prompt)
            }
            val jsonText = response.text
                ?: throw IllegalStateException("AI tidak mengembalikan respons.")
            Result.success(parseJsonToDraft(jsonText, todayDateKey))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quick text AI parsing timed out", e)
            Result.failure(IllegalStateException("Waktu permintaan AI habis (60 detik). Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quick text AI parsing failed", e)
            Result.failure(e)
        }
    }

    suspend fun parseReceiptUri(
        context: Context,
        imageUri: Uri,
        todayDateKey: String
    ): Result<ParsedExpenseDraft> {
        return try {
            val bitmap = withContext(Dispatchers.IO) {
                decodeDownscaledBitmap(context, imageUri)
            } ?: return Result.failure(IllegalArgumentException("Gagal membaca gambar struk yang dipilih."))
            parseReceiptImage(bitmap, todayDateKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed preparing receipt image", e)
            Result.failure(e)
        }
    }

    suspend fun parseReceiptImage(
        bitmap: Bitmap,
        todayDateKey: String
    ): Result<ParsedExpenseDraft> {
        return try {
            val scaledBitmap = scaleBitmapForPayload(bitmap, maxDimension = 1280)
            val prompt = """
                Analisis foto struk atau bukti pembayaran ini untuk aplikasi pencatatan keuangan CatatUang (IDR).
                Tanggal hari ini adalah $todayDateKey.
                Ambil nama merchant atau ringkasan belanja (title), total bayar akhir dalam angka bulat Rupiah (amount), kategori terbaik (FOOD, TRANSPORT, SHOPPING, BILLS, ENTERTAINMENT, HEALTH, OTHER), tanggal transaksi format YYYY-MM-DD (gunakan $todayDateKey jika tanggal tidak terlihat), dan catatan singkat item utama/metode bayar (note).
            """.trimIndent()

            val response = withTimeout(TIMEOUT_MILLIS) {
                model.generateContent(
                    content {
                        image(scaledBitmap)
                        text(prompt)
                    }
                )
            }
            val jsonText = response.text
                ?: throw IllegalStateException("AI tidak mengembalikan data dari struk.")
            Result.success(parseJsonToDraft(jsonText, todayDateKey))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt scanning timed out", e)
            Result.failure(IllegalStateException("Pemindaian struk melebihi 60 detik. Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt scanning failed", e)
            Result.failure(e)
        }
    }

    private fun parseJsonToDraft(jsonText: String, fallbackDateKey: String): ParsedExpenseDraft {
        val json = JSONObject(jsonText)
        val rawTitle = json.optString("title", "").trim().take(80)
        val title = rawTitle.ifBlank { "Pengeluaran" }
        val amount = json.optLong("amount", 0L).coerceIn(1L, 1_000_000_000L)
        val category = ExpenseCategory.fromRaw(json.optString("category", "OTHER"))
        val rawDateKey = json.optString("dateKey", fallbackDateKey).trim()
        val dateKey = if (DATE_KEY_REGEX.matches(rawDateKey)) rawDateKey else fallbackDateKey
        val rawNote = if (json.isNull("note")) null else json.optString("note", "").trim()
        val note = rawNote?.takeIf { it.isNotBlank() }?.take(160)
        return ParsedExpenseDraft(
            title = title,
            amount = amount,
            category = category,
            dateKey = dateKey,
            note = note
        )
    }

    private fun decodeDownscaledBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / inSampleSize > 1600) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun scaleBitmapForPayload(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private companion object {
        const val TAG = "AiExpenseParser"
        const val TIMEOUT_MILLIS = 60_000L
        val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }
}
