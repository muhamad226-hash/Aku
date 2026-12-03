package com.example.util

import android.content.Context
import android.net.Uri
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedStudentRow(
    val name: String,
    val nisn: String? = null,
    val className: String = "Kelas 6"
)

object ExcelXlsxHelper {

    suspend fun importStudentsFromUri(context: Context, uri: Uri): Result<List<ImportedStudentRow>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Tidak dapat membuka file yang dipilih.")

                val isZip = rawBytes.size >= 4 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()
                val rows = if (isZip) {
                    parseXlsxRows(rawBytes)
                } else {
                    parseCsvRows(rawBytes)
                }

                val parsed = mutableListOf<ImportedStudentRow>()
                val seen = mutableSetOf<String>()
                for ((idx, cols) in rows.withIndex()) {
                    val cleaned = cols.map { it.trim() }
                    if (cleaned.all { it.isBlank() }) continue
                    if (idx == 0 && isHeaderRow(cleaned)) continue

                    // Support formats: [No, Nama, NISN, Kelas] or [Nama, NISN] or [Nama]
                    val candidateName: String
                    val candidateNisn: String?
                    val candidateClass: String
                    if (cleaned.size >= 2 && cleaned[0].all { it.isDigit() } && cleaned[1].any { it.isLetter() }) {
                        candidateName = cleaned[1]
                        candidateNisn = cleaned.getOrNull(2)?.takeIf { it.isNotBlank() }
                        candidateClass = cleaned.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "Kelas 6"
                    } else {
                        candidateName = cleaned.firstOrNull { it.any { ch -> ch.isLetter() } } ?: ""
                        candidateNisn = cleaned.getOrNull(1)?.takeIf { it.isNotBlank() && it != candidateName }
                        candidateClass = cleaned.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Kelas 6"
                    }

                    val normalized = DateTimeUtils.normalizeStudentName(candidateName)
                    if (candidateName.length >= 2 && seen.add(normalized)) {
                        parsed.add(
                            ImportedStudentRow(
                                name = candidateName.trim().replace(Regex("\\s+"), " "),
                                nisn = candidateNisn,
                                className = candidateClass
                            )
                        )
                    }
                }
                require(parsed.isNotEmpty()) {
                    "Tidak ditemukan data nama siswa yang valid. Pastikan kolom berisi Nama Siswa."
                }
                parsed
            }
        }

    private fun isHeaderRow(cols: List<String>): Boolean {
        val joined = cols.joinToString(" ").lowercase()
        return joined.contains("nama") || joined.contains("siswa") || joined.contains("student")
    }

    private fun parseCsvRows(bytes: ByteArray): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)).use { reader ->
            reader.forEachLine { line ->
                val cleanLine = line.removePrefix("\uFEFF")
                if (cleanLine.isNotBlank()) {
                    val delimiter = if (cleanLine.count { it == ';' } > cleanLine.count { it == ',' }) ';' else ','
                    rows.add(splitCsvLine(cleanLine, delimiter))
                }
            }
        }
        return rows
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        result.add(sb.toString())
        return result
    }

    private fun parseXlsxRows(bytes: ByteArray): List<List<String>> {
        var sharedStringsXml: ByteArray? = null
        var firstSheetXml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "xl/sharedStrings.xml" -> sharedStringsXml = zis.readBytes()
                    name == "xl/worksheets/sheet1.xml" -> firstSheetXml = zis.readBytes()
                    firstSheetXml == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                        firstSheetXml = zis.readBytes()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val sheetBytes = firstSheetXml ?: error("File Excel (.xlsx) tidak memiliki worksheet yang valid.")
        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        return parseSheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> {
                        inSi = false
                        strings.add(current.toString())
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseSheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow = mutableMapOf<Int, String>()
        var currentColIdx = 0
        var cellType = ""
        var inV = false
        var inInlineT = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableMapOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        currentColIdx = columnIndexFromRef(ref, currentRow.size)
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        valueBuilder.clear()
                    }
                    "v" -> inV = true
                    "t" -> if (cellType == "inlineStr") inInlineT = true
                }
                XmlPullParser.TEXT -> if (inV || inInlineT) valueBuilder.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inV = false
                    "t" -> inInlineT = false
                    "c" -> {
                        val raw = valueBuilder.toString()
                        val resolved = when (cellType) {
                            "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                            else -> raw
                        }
                        currentRow[currentColIdx] = resolved
                    }
                    "row" -> {
                        if (currentRow.isNotEmpty()) {
                            val maxCol = currentRow.keys.maxOrNull() ?: 0
                            rows.add((0..maxCol).map { currentRow[it] ?: "" })
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String, fallback: Int): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return fallback
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    suspend fun writeXlsxToStream(
        outputStream: OutputStream,
        sheetTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val allRows = listOf(headers) + rows
            ZipOutputStream(outputStream).use { zos ->
                fun putEntry(path: String, content: String) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                putEntry("[Content_Types].xml", CONTENT_TYPES_XML)
                putEntry("_rels/.rels", ROOT_RELS_XML)
                putEntry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
                putEntry("xl/workbook.xml", buildWorkbookXml(sheetTitle))
                putEntry("xl/styles.xml", STYLES_XML)
                putEntry("xl/worksheets/sheet1.xml", buildSheetXml(allRows))
            }
        }
    }

    suspend fun writeXlsxBytes(
        sheetTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        writeXlsxToStream(baos, sheetTitle, headers, rows).getOrThrow()
        return baos.toByteArray()
    }

    private fun escapeXml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun colLetter(indexZeroBased: Int): String {
        var n = indexZeroBased + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun buildWorkbookXml(sheetTitle: String): String {
        val safeTitle = escapeXml(sheetTitle.take(30).ifBlank { "Laporan" })
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeTitle" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
    }

    private fun buildSheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIdx, cols ->
            val rNum = rowIdx + 1
            sb.append("""<row r="$rNum">""")
            cols.forEachIndexed { colIdx, value ->
                val ref = "${colLetter(colIdx)}$rNum"
                val styleAttr = if (rowIdx == 0) """ s="1"""" else ""
                sb.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${escapeXml(value)}</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0A6641"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
}
