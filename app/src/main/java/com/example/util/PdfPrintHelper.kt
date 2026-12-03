package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class ReportTableSpec(
    val title: String,
    val subtitle: String,
    val schoolName: String,
    val periodLabel: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footerSummary: String = ""
)

object PdfPrintHelper {

    suspend fun writeReportPdfToStream(
        outputStream: OutputStream,
        spec: ReportTableSpec
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pdf = buildPdfDocument(spec)
            try {
                pdf.writeTo(outputStream)
            } finally {
                pdf.close()
            }
        }
    }

    fun printReport(context: Context, spec: ReportTableSpec) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Laporan_Absensi_Salat_SDN_Plosogede_1"
        val adapter = object : PrintDocumentAdapter() {
            private var pdfDocument: PdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                pdfDocument?.close()
                pdfDocument = buildPdfDocument(spec)
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pdfDocument?.pages?.size ?: 1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = pdfDocument
                if (doc == null) {
                    callback.onWriteFailed("Dokumen PDF belum siap.")
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    doc.close()
                    pdfDocument = null
                }
            }

            override fun onFinish() {
                pdfDocument?.close()
                pdfDocument = null
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun buildPdfDocument(spec: ReportTableSpec): PdfDocument {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val titlePaint = Paint().apply {
            color = Color.rgb(10, 102, 65)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(40, 55, 48)
            textSize = 10.5f
            isAntiAlias = true
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(10, 102, 65)
            style = Paint.Style.FILL
        }
        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val zebraPaint = Paint().apply {
            color = Color.rgb(242, 248, 244)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.rgb(200, 214, 206)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val cellPaint = Paint().apply {
            color = Color.rgb(24, 34, 29)
            textSize = 8.8f
            isAntiAlias = true
        }
        val footerPaint = Paint().apply {
            color = Color.rgb(90, 104, 96)
            textSize = 8.5f
            isAntiAlias = true
        }

        val colCount = spec.headers.size.coerceAtLeast(1)
        val colWidths = computeColumnWidths(colCount, contentWidth)
        val rowHeight = 22f
        val rowsPerPage = 28

        val rowChunks = if (spec.rows.isEmpty()) listOf(emptyList()) else spec.rows.chunked(rowsPerPage)

        rowChunks.forEachIndexed { pageIndex, chunk ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            var y = margin + 12f
            canvas.drawText(spec.schoolName.uppercase(), margin, y, titlePaint)
            y += 16f
            canvas.drawText(spec.title, margin, y, subtitlePaint.apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 12f
            })
            y += 14f
            canvas.drawText("${spec.subtitle} • ${spec.periodLabel}", margin, y, subtitlePaint.apply {
                typeface = Typeface.DEFAULT
                textSize = 10f
            })
            y += 16f

            // Table Header
            canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, headerBgPaint)
            var x = margin
            spec.headers.forEachIndexed { idx, header ->
                val w = colWidths[idx]
                canvas.drawText(truncateText(header, w - 8f, headerTextPaint), x + 4f, y + 14.5f, headerTextPaint)
                x += w
            }
            y += rowHeight

            // Table Rows
            if (chunk.isEmpty()) {
                canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, borderPaint)
                canvas.drawText("Belum ada data absensi pada periode ini.", margin + 6f, y + 14.5f, cellPaint)
                y += rowHeight
            } else {
                chunk.forEachIndexed { rIdx, row ->
                    if (rIdx % 2 == 1) {
                        canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, zebraPaint)
                    }
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, borderPaint)
                    var cx = margin
                    row.forEachIndexed { cIdx, cell ->
                        if (cIdx < colWidths.size) {
                            val w = colWidths[cIdx]
                            canvas.drawText(truncateText(cell, w - 6f, cellPaint), cx + 3f, y + 14.5f, cellPaint)
                            cx += w
                        }
                    }
                    y += rowHeight
                }
            }

            if (pageIndex == rowChunks.lastIndex && spec.footerSummary.isNotBlank()) {
                y += 18f
                canvas.drawText(spec.footerSummary, margin, y, subtitlePaint)
            }

            canvas.drawText(
                "Halaman ${pageIndex + 1} dari ${rowChunks.size} • Dicetak ${DateTimeUtils.nowRevisionStamp()}",
                margin,
                pageHeight - margin + 10f,
                footerPaint
            )

            pdf.finishPage(page)
        }

        return pdf
    }

    private fun computeColumnWidths(colCount: Int, totalWidth: Float): List<Float> {
        if (colCount == 8) {
            // Nama Siswa | Subuh | Zuhur | Asar | Magrib | Isya | Total | Persentase
            val nameW = totalWidth * 0.28f
            val otherW = (totalWidth - nameW) / 7f
            return listOf(nameW) + List(7) { otherW }
        }
        val each = totalWidth / colCount
        return List(colCount) { each }
    }

    private fun truncateText(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.isNotEmpty() && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return if (trimmed.isEmpty()) "" else "$trimmed…"
    }

    fun saveTempPdfFile(context: Context, spec: ReportTableSpec): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "laporan_salat_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out ->
            val doc = buildPdfDocument(spec)
            try {
                doc.writeTo(out)
            } finally {
                doc.close()
            }
        }
        return file
    }
}
