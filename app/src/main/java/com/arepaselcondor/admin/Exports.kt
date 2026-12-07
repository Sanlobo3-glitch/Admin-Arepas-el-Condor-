package com.arepaselcondor.admin

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object Exports {
    private const val XLSX_MIME =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    private const val DOCX_MIME =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    private const val PDF_MIME = "application/pdf"
    private const val XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"

    private fun outFile(context: Context, ext: String): File {
        val dir = File(context.cacheDir, "exports")
        dir.mkdirs()
        dir.listFiles()?.forEach { f ->
            if (System.currentTimeMillis() - f.lastModified() > 86_400_000L) f.delete()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return File(dir, "Pedidos_ArepasElCondor_$stamp.$ext")
    }

    private fun esc(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun clean(text: String): String = text.replace("\n", " ").replace("\r", " ")

    // ---------------------------------------------------------------- Excel

    fun excel(context: Context, orders: List<Order>, route: (String?) -> String): File {
        val orderRows = mutableListOf<List<Any?>>(
            listOf(
                "N.º", "Fecha", "Cliente", "WhatsApp", "Dirección",
                "Barrio", "Notas", "Estado", "Ruta", "Total (COP)",
                "Pagado (COP)", "Saldo (COP)", "Estado de pago"
            )
        )
        orders.forEach { o ->
            orderRows.add(
                listOf(
                    o.number, Fmt.dateTime(o.createdAt), o.customerName, o.phone,
                    o.address, o.neighborhood, clean(o.notes), statusLabel(o.status),
                    route(o.routeId), o.total, o.paid, o.owed, paymentLabel(o)
                )
            )
        }

        val itemRows = mutableListOf<List<Any?>>(
            listOf(
                "N.º pedido", "Cliente", "Producto", "Cantidad",
                "Precio unitario (COP)", "Subtotal (COP)"
            )
        )
        orders.forEach { o ->
            o.items.forEach { i ->
                itemRows.add(
                    listOf(o.number, o.customerName, i.productName, i.quantity, i.unitPrice, i.lineTotal)
                )
            }
        }

        val payRows = mutableListOf<List<Any?>>(
            listOf("N.º pedido", "Cliente", "Fecha del pago", "Método", "Monto (COP)", "Nota")
        )
        orders.forEach { o ->
            o.payments.forEach { p ->
                payRows.add(
                    listOf(
                        o.number, o.customerName, Fmt.dateTime(p.paidAt),
                        payMethodLabel(p.method), p.amountCop, clean(p.note)
                    )
                )
            }
        }

        val file = outFile(context, "xlsx")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            put(
                "[Content_Types].xml",
                XML_HEADER +
                    "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                    "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                    "<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                    "<Override PartName=\"/xl/worksheets/sheet3.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                    "</Types>"
            )
            put(
                "_rels/.rels",
                XML_HEADER +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                    "</Relationships>"
            )
            put(
                "xl/workbook.xml",
                XML_HEADER +
                    "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                    "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                    "<sheets>" +
                    "<sheet name=\"Pedidos\" sheetId=\"1\" r:id=\"rId1\"/>" +
                    "<sheet name=\"Productos\" sheetId=\"2\" r:id=\"rId2\"/>" +
                    "<sheet name=\"Pagos\" sheetId=\"3\" r:id=\"rId3\"/>" +
                    "</sheets></workbook>"
            )
            put(
                "xl/_rels/workbook.xml.rels",
                XML_HEADER +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                    "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/>" +
                    "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet3.xml\"/>" +
                    "</Relationships>"
            )
            put("xl/worksheets/sheet1.xml", sheetXml(orderRows, 13))
            put("xl/worksheets/sheet2.xml", sheetXml(itemRows, 6))
            put("xl/worksheets/sheet3.xml", sheetXml(payRows, 6))
        }
        return file
    }

    private fun sheetXml(rows: List<List<Any?>>, cols: Int): String {
        val sb = StringBuilder()
        sb.append(XML_HEADER)
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<cols><col min=\"1\" max=\"$cols\" width=\"22\" customWidth=\"1\"/></cols>")
        sb.append("<sheetData>")
        rows.forEachIndexed { r, row ->
            sb.append("<row r=\"${r + 1}\">")
            row.forEachIndexed { c, value ->
                val ref = ('A' + c).toString() + (r + 1)
                if (value is Number) {
                    sb.append("<c r=\"$ref\"><v>$value</v></c>")
                } else {
                    sb.append(
                        "<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
                            esc(value?.toString() ?: "") + "</t></is></c>"
                    )
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    // ----------------------------------------------------------------- Word

    private fun para(text: String, bold: Boolean = false, size: Int = 20): String =
        "<w:p><w:r><w:rPr>" + (if (bold) "<w:b/>" else "") +
            "<w:sz w:val=\"$size\"/></w:rPr><w:t xml:space=\"preserve\">" +
            esc(text) + "</w:t></w:r></w:p>"

    private fun cell(text: String, bold: Boolean): String =
        "<w:tc><w:tcPr><w:tcW w:w=\"0\" w:type=\"auto\"/></w:tcPr>" + para(text, bold, 16) + "</w:tc>"

    private fun row(cells: List<String>, bold: Boolean = false): String =
        "<w:tr>" + cells.joinToString("") { cell(it, bold) } + "</w:tr>"

    fun word(context: Context, orders: List<Order>, route: (String?) -> String): File {
        val body = StringBuilder()
        body.append(para("Pedidos - Arepas El Cóndor", bold = true, size = 36))
        body.append(
            para(
                "Generado: " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date()) +
                    "  |  Pedidos: ${orders.size}  |  Total: ${Fmt.cop(orders.sumOf { it.total })}" +
                    "  |  Cobrado: ${Fmt.cop(orders.sumOf { it.paid })}" +
                    "  |  Por cobrar: ${Fmt.cop(orders.sumOf { it.owed })}"
            )
        )

        val headers = listOf(
            "N.º", "Fecha", "Cliente", "Barrio", "Estado", "Ruta", "Total", "Pagado", "Saldo"
        )
        val border = listOf("top", "left", "bottom", "right", "insideH", "insideV")
            .joinToString("") { "<w:$it w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"888888\"/>" }
        body.append("<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/>")
        body.append("<w:tblBorders>$border</w:tblBorders></w:tblPr>")
        body.append("<w:tblGrid>")
        repeat(headers.size) { body.append("<w:gridCol w:w=\"1500\"/>") }
        body.append("</w:tblGrid>")
        body.append(row(headers, bold = true))
        orders.forEach { o ->
            body.append(
                row(
                    listOf(
                        o.number.toString(), Fmt.dateTime(o.createdAt), o.customerName,
                        o.neighborhood, statusLabel(o.status), route(o.routeId), Fmt.cop(o.total),
                        Fmt.cop(o.paid), Fmt.cop(o.owed)
                    )
                )
            )
        }
        body.append("</w:tbl>")

        body.append(para("", size = 20))
        body.append(para("Detalle de pedidos", bold = true, size = 28))
        orders.forEach { o ->
            body.append(
                para(
                    "N.º ${o.number}  -  ${Fmt.dateTime(o.createdAt)}  -  " +
                        "${statusLabel(o.status)}  -  ${route(o.routeId)}",
                    bold = true, size = 22
                )
            )
            body.append(para("Cliente: ${o.customerName}   WhatsApp: ${o.phone}"))
            body.append(para("Dirección: ${o.address}  -  Barrio: ${o.neighborhood}"))
            if (o.notes.isNotBlank()) body.append(para("Notas: ${clean(o.notes)}"))
            o.items.forEach { i ->
                body.append(para("    ${i.quantity} x ${i.productName}   ${Fmt.cop(i.lineTotal)}"))
            }
            body.append(para("Total: ${Fmt.cop(o.total)}", bold = true))
            body.append(
                para(
                    "Pagado: ${Fmt.cop(o.paid)}   Saldo por cobrar: ${Fmt.cop(o.owed)}" +
                        "   (${paymentLabel(o)})",
                    bold = true
                )
            )
            o.payments.forEach { p ->
                body.append(
                    para(
                        "    Pago ${Fmt.dateTime(p.paidAt)} - ${payMethodLabel(p.method)}: " +
                            Fmt.cop(p.amountCop) +
                            (if (p.note.isNotBlank()) " (${clean(p.note)})" else "")
                    )
                )
            }
            body.append(para(""))
        }

        val document = XML_HEADER +
            "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
            "<w:body>" + body +
            "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>" +
            "<w:pgMar w:top=\"900\" w:right=\"900\" w:bottom=\"900\" w:left=\"900\" " +
            "w:header=\"400\" w:footer=\"400\" w:gutter=\"0\"/></w:sectPr>" +
            "</w:body></w:document>"

        val file = outFile(context, "docx")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put(
                "[Content_Types].xml",
                XML_HEADER +
                    "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
                    "</Types>"
            )
            put(
                "_rels/.rels",
                XML_HEADER +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
                    "</Relationships>"
            )
            put("word/document.xml", document)
        }
        return file
    }

    // ------------------------------------------------------------------ PDF

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in text.split(" ")) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = word
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines
    }

    fun pdf(context: Context, orders: List<Order>, route: (String?) -> String): File {
        val pageW = 595
        val pageH = 842
        val margin = 36f

        val titlePaint = Paint().apply {
            textSize = 17f
            isFakeBoldText = true
            color = 0xFF39833C.toInt()
        }
        val boldPaint = Paint().apply {
            textSize = 11f
            isFakeBoldText = true
            color = 0xFF000000.toInt()
        }
        val normalPaint = Paint().apply {
            textSize = 10f
            color = 0xFF000000.toInt()
        }
        val linePaint = Paint().apply {
            color = 0xFFAAAAAA.toInt()
            strokeWidth = 0.7f
        }

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas
        var y = margin + 16f

        fun newPage() {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page.canvas
            y = margin + 10f
        }

        fun line(text: String, paint: Paint, indent: Float = 0f) {
            val maxW = pageW - 2 * margin - indent
            for (part in wrap(text, paint, maxW)) {
                if (y > pageH - margin) newPage()
                canvas.drawText(part, margin + indent, y, paint)
                y += paint.textSize + 4f
            }
        }

        line("Pedidos - Arepas El Cóndor", titlePaint)
        line(
            "Generado: " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date()) +
                "  |  Pedidos: ${orders.size}  |  Total: ${Fmt.cop(orders.sumOf { it.total })}" +
                    "  |  Cobrado: ${Fmt.cop(orders.sumOf { it.paid })}" +
                    "  |  Por cobrar: ${Fmt.cop(orders.sumOf { it.owed })}",
            normalPaint
        )
        y += 8f

        orders.forEach { o ->
            if (y > pageH - margin - 90f) newPage()
            line(
                "N.º ${o.number}   ${Fmt.dateTime(o.createdAt)}   " +
                    "${statusLabel(o.status)}   ${route(o.routeId)}",
                boldPaint
            )
            line("Cliente: ${o.customerName}   WhatsApp: ${o.phone}", normalPaint)
            line("Dirección: ${o.address}  -  Barrio: ${o.neighborhood}", normalPaint)
            if (o.notes.isNotBlank()) line("Notas: ${clean(o.notes)}", normalPaint)
            o.items.forEach { i ->
                line("${i.quantity} x ${i.productName}   ${Fmt.cop(i.lineTotal)}", normalPaint, 14f)
            }
            line("Total: ${Fmt.cop(o.total)}", boldPaint)
            line(
                "Pagado: ${Fmt.cop(o.paid)}   Saldo por cobrar: ${Fmt.cop(o.owed)}" +
                    "   (${paymentLabel(o)})",
                boldPaint
            )
            o.payments.forEach { p ->
                line(
                    "Pago ${Fmt.dateTime(p.paidAt)} - ${payMethodLabel(p.method)}: " +
                        Fmt.cop(p.amountCop) +
                        (if (p.note.isNotBlank()) " (${clean(p.note)})" else ""),
                    normalPaint,
                    14f
                )
            }
            y += 2f
            if (y > pageH - margin) newPage()
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
            y += 12f
        }

        doc.finishPage(page)
        val file = outFile(context, "pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    // ------------------------------------------------------------ Compartir

    fun share(context: Context, file: File) {
        val mime = when (file.extension) {
            "xlsx" -> XLSX_MIME
            "docx" -> DOCX_MIME
            else -> PDF_MIME
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Enviar o guardar").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
