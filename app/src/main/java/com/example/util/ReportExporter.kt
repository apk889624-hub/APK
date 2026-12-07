package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.AttendanceRecord
import com.example.model.EmployeePerformanceSummary
import com.example.model.ReportPeriod
import com.example.model.SalesTransaction
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportBundle(
    val period: ReportPeriod,
    val generatedAtLabel: String,
    val totalSales: Double,
    val totalRecharge: Double,
    val totalCommission: Double,
    val transactionCount: Int,
    val attendanceCount: Int,
    val presentCount: Int,
    val summaries: List<EmployeePerformanceSummary>,
    val transactions: List<SalesTransaction>,
    val attendanceRecords: List<AttendanceRecord>
)

object ReportExporter {

    private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    fun formatCurrency(amount: Double): String = currencyFormat.format(amount)

    fun exportPdfToCache(context: Context, bundle: ReportBundle): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val file = File(dir, "RP_BOY_${bundle.period.name}_$stamp.pdf")
            FileOutputStream(file).use { out ->
                writePdf(out, bundle)
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportPdfToUri(context: Context, uri: Uri, bundle: ReportBundle): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                writePdf(out, bundle)
            } ?: error("Unable to open destination file.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportExcelToCache(context: Context, bundle: ReportBundle): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val file = File(dir, "RP_BOY_${bundle.period.name}_$stamp.xlsx")
            FileOutputStream(file).use { out ->
                writeXlsx(out, bundle)
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportExcelToUri(context: Context, uri: Uri, bundle: ReportBundle): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                writeXlsx(out, bundle)
            } ?: error("Unable to open destination file.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun writePdf(outputStream: OutputStream, bundle: ReportBundle) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.rgb(174, 21, 24) }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(255, 226, 226)
            textSize = 10.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 10f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        // Top executive banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerBgPaint)
        canvas.drawText("RP BOY ADMIN — ${bundle.period.label.uppercase()} REPORT", 32f, 34f, titlePaint)
        canvas.drawText(
            "Airtel Distributor Field Operations • Generated ${bundle.generatedAtLabel}",
            32f,
            54f,
            subtitlePaint
        )

        var y = 104f

        fun nextPageIfNeeded(requiredHeight: Float = 28f) {
            if (y + requiredHeight > pageHeight - 40f) {
                doc.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }
        }

        // Summary KPIs
        canvas.drawText("Executive Summary (${bundle.period.label})", 32f, y, sectionPaint)
        y += 18f
        canvas.drawText("Total Sales: ${formatCurrency(bundle.totalSales)}", 32f, y, boldBodyPaint)
        canvas.drawText("Total Recharge: ${formatCurrency(bundle.totalRecharge)}", 220f, y, boldBodyPaint)
        canvas.drawText("Commission: ${formatCurrency(bundle.totalCommission)}", 415f, y, boldBodyPaint)
        y += 16f
        canvas.drawText("Transactions: ${bundle.transactionCount}", 32f, y, bodyPaint)
        canvas.drawText("Attendance Present: ${bundle.presentCount}/${bundle.attendanceCount}", 220f, y, bodyPaint)
        y += 12f
        canvas.drawLine(32f, y, pageWidth - 32f, y, dividerPaint)
        y += 22f

        // Employee performance table
        canvas.drawText("Employee Performance Breakdown", 32f, y, sectionPaint)
        y += 16f
        canvas.drawText("ID", 32f, y, boldBodyPaint)
        canvas.drawText("Employee", 95f, y, boldBodyPaint)
        canvas.drawText("Sales", 240f, y, boldBodyPaint)
        canvas.drawText("Recharge", 330f, y, boldBodyPaint)
        canvas.drawText("Present", 425f, y, boldBodyPaint)
        canvas.drawText("Tasks", 495f, y, boldBodyPaint)
        y += 8f
        canvas.drawLine(32f, y, pageWidth - 32f, y, dividerPaint)
        y += 14f

        for (item in bundle.summaries) {
            nextPageIfNeeded(22f)
            canvas.drawText(item.employee.employeeCode.take(10), 32f, y, bodyPaint)
            canvas.drawText(item.employee.name.take(22), 95f, y, bodyPaint)
            canvas.drawText(formatCurrency(item.totalSales), 240f, y, bodyPaint)
            canvas.drawText(formatCurrency(item.totalRecharge), 330f, y, bodyPaint)
            canvas.drawText("${item.presentDays}d", 425f, y, bodyPaint)
            canvas.drawText("${item.completedTasks}/${item.completedTasks + item.pendingTasks}", 495f, y, bodyPaint)
            y += 16f
        }

        y += 14f
        nextPageIfNeeded(44f)
        canvas.drawText("Recent Transactions (${bundle.transactions.size})", 32f, y, sectionPaint)
        y += 16f
        canvas.drawText("Date", 32f, y, boldBodyPaint)
        canvas.drawText("Type", 102f, y, boldBodyPaint)
        canvas.drawText("Employee", 170f, y, boldBodyPaint)
        canvas.drawText("Retailer", 295f, y, boldBodyPaint)
        canvas.drawText("Amount", 460f, y, boldBodyPaint)
        y += 8f
        canvas.drawLine(32f, y, pageWidth - 32f, y, dividerPaint)
        y += 14f

        for (txn in bundle.transactions.take(60)) {
            nextPageIfNeeded(20f)
            canvas.drawText(txn.dateKey, 32f, y, bodyPaint)
            canvas.drawText(txn.type, 102f, y, bodyPaint)
            canvas.drawText(txn.employeeName.take(18), 170f, y, bodyPaint)
            canvas.drawText(txn.retailerName.take(22), 295f, y, bodyPaint)
            canvas.drawText(formatCurrency(txn.amount), 460f, y, bodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    /**
     * Generates a valid Office Open XML (.xlsx) workbook with 3 worksheets:
     * 1) Performance Summary, 2) Sales & Recharge Transactions, 3) Attendance Logs.
     */
    private fun writeXlsx(outputStream: OutputStream, bundle: ReportBundle) {
        val summaryRows = buildList {
            add(listOf("RP BOY ADMIN - ${bundle.period.label} Report", "Generated", bundle.generatedAtLabel))
            add(listOf("Total Sales", bundle.totalSales, "Total Recharge", bundle.totalRecharge, "Total Commission", bundle.totalCommission))
            add(emptyList())
            add(listOf("Employee Code", "Employee Name", "Territory", "Active", "Sales (INR)", "Recharge (INR)", "Total Revenue (INR)", "Present Days", "Tasks Done", "Tasks Pending"))
            bundle.summaries.forEach { s ->
                add(
                    listOf(
                        s.employee.employeeCode,
                        s.employee.name,
                        s.employee.territory,
                        if (s.employee.active) "Active" else "Inactive",
                        s.totalSales,
                        s.totalRecharge,
                        s.totalRevenue,
                        s.presentDays,
                        s.completedTasks,
                        s.pendingTasks
                    )
                )
            }
        }

        val txnRows = buildList {
            add(listOf("Date", "Reference", "Type", "Category", "Employee", "Retailer", "Amount (INR)", "Commission (INR)", "Status"))
            bundle.transactions.forEach { t ->
                add(
                    listOf(
                        t.dateKey,
                        t.referenceNumber,
                        t.type,
                        t.category,
                        t.employeeName,
                        t.retailerName,
                        t.amount,
                        t.commission,
                        t.status
                    )
                )
            }
        }

        val attRows = buildList {
            add(listOf("Date", "Employee Code", "Employee Name", "Status", "Consent Verified", "Location Address", "Notes"))
            bundle.attendanceRecords.forEach { a ->
                add(
                    listOf(
                        a.dateKey,
                        a.employeeCode,
                        a.employeeName,
                        a.status,
                        if (a.locationConsentVerified) "Yes" else "No",
                        a.checkInAddress ?: "",
                        a.notes ?: ""
                    )
                )
            }
        }

        ZipOutputStream(outputStream).use { zip ->
            fun addEntry(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )

            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Performance" sheetId="1" r:id="rId1"/>
    <sheet name="Transactions" sheetId="2" r:id="rId2"/>
    <sheet name="Attendance" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>"""
            )

            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
  <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
</styleSheet>"""
            )

            addEntry("xl/worksheets/sheet1.xml", buildWorksheetXml(summaryRows))
            addEntry("xl/worksheets/sheet2.xml", buildWorksheetXml(txnRows))
            addEntry("xl/worksheets/sheet3.xml", buildWorksheetXml(attRows))
        }
    }

    private fun buildWorksheetXml(rows: List<List<Any>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIndex, row ->
            val rowNum = rIndex + 1
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { cIndex, value ->
                val colRef = colName(cIndex) + rowNum
                when (value) {
                    is Number -> sb.append("""<c r="$colRef"><v>$value</v></c>""")
                    else -> sb.append("""<c r="$colRef" t="inlineStr"><is><t>${escapeXml(value.toString())}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
