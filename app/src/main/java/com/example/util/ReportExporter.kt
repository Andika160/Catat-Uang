package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.CustomCategory
import com.example.data.model.Expense
import com.example.data.model.TransactionType
import com.example.data.model.resolveCategoryDisplay
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun buildCsvContent(
        expenses: List<Expense>,
        customCategories: List<CustomCategory> = emptyList(),
        walletNamesById: Map<String, String> = emptyMap()
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Tanggal,Tipe,Judul,Kategori,Dompet,Nominal (IDR),Catatan")
        expenses.forEach { expense ->
            val date = escapeCsv(expense.dateKey)
            val txType = escapeCsv(expense.resolvedType().label)
            val title = escapeCsv(expense.title)
            val category = escapeCsv(expense.resolveCategoryDisplay(customCategories).displayName)
            val walletName = escapeCsv(walletNamesById[expense.resolvedWalletId()] ?: defaultWalletLabel(expense.resolvedWalletId()))
            val amount = expense.amount.toString()
            val note = escapeCsv(expense.note.orEmpty())
            sb.appendLine("$date,$txType,$title,$category,$walletName,$amount,$note")
        }
        return sb.toString()
    }

    fun exportCsvToCache(
        context: Context,
        expenses: List<Expense>,
        filePrefix: String = "catatuang_laporan",
        customCategories: List<CustomCategory> = emptyList(),
        walletNamesById: Map<String, String> = emptyMap()
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "${filePrefix}_${Formatters.todayDateKey()}.csv")
        file.writeText(buildCsvContent(expenses, customCategories, walletNamesById), Charsets.UTF_8)
        return file
    }

    fun exportPdfToCache(
        context: Context,
        expenses: List<Expense>,
        periodLabel: String,
        totalAmount: Long,
        filePrefix: String = "catatuang_laporan",
        customCategories: List<CustomCategory> = emptyList(),
        walletNamesById: Map<String, String> = emptyMap()
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "${filePrefix}_${Formatters.todayDateKey()}.pdf")

        val totalIncome = expenses.filter { it.resolvedType() == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = expenses.filter { it.resolvedType() == TransactionType.EXPENSE }.sumOf { it.amount }

        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0A736C")
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val incomePaint = Paint(bodyPaint).apply {
            color = Color.parseColor("#0F9D58")
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin + 10f

        canvas.drawText("Laporan Keuangan CatatUang", margin, y, titlePaint)
        y += 20f
        canvas.drawText("Periode: $periodLabel  •  Dicetak: ${Formatters.todayDateKey()}", margin, y, subtitlePaint)
        y += 16f
        canvas.drawText(
            "Keluar: ${Formatters.formatRupiah(totalExpense)}  •  Masuk: ${Formatters.formatRupiah(totalIncome)}  •  (${expenses.size} transaksi)",
            margin,
            y,
            headerPaint
        )
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 16f

        fun drawTableHeaders() {
            canvas.drawText("Tanggal", margin, y, headerPaint)
            canvas.drawText("Judul", margin + 74f, y, headerPaint)
            canvas.drawText("Kategori", margin + 260f, y, headerPaint)
            canvas.drawText("Dompet", margin + 350f, y, headerPaint)
            canvas.drawText("Nominal", margin + 430f, y, headerPaint)
            y += 7f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 15f
        }

        drawTableHeaders()

        expenses.forEach { expense ->
            if (y > pageHeight - margin - 24f) {
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin + 10f
                drawTableHeaders()
            }
            val titleClipped = if (expense.title.length > 26) expense.title.take(23) + "..." else expense.title
            val categoryLabel = expense.resolveCategoryDisplay(customCategories).displayName.take(14)
            val walletLabel = (walletNamesById[expense.resolvedWalletId()] ?: defaultWalletLabel(expense.resolvedWalletId())).take(12)
            val isIncome = expense.resolvedType() == TransactionType.INCOME
            val amountStr = (if (isIncome) "+" else "-") + Formatters.formatRupiah(expense.amount)

            canvas.drawText(expense.dateKey, margin, y, bodyPaint)
            canvas.drawText(titleClipped, margin + 74f, y, bodyPaint)
            canvas.drawText(categoryLabel, margin + 260f, y, bodyPaint)
            canvas.drawText(walletLabel, margin + 350f, y, bodyPaint)
            canvas.drawText(amountStr, margin + 430f, y, if (isIncome) incomePaint else bodyPaint)
            y += 15f
        }

        document.finishPage(page)
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
        return file
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    }

    private fun defaultWalletLabel(id: String): String = when (id) {
        "BANK" -> "Rekening Bank"
        "EWALLET" -> "E-Wallet"
        else -> "Tunai"
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
