package com.drivebill.tahir.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.data.Invoice
import java.io.File
import java.io.FileOutputStream

object BillRenderer {

    fun generatePdf(outFile: File, business: BusinessProfile, invoice: Invoice): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        drawInvoiceCanvas(page.canvas, 595f, 842f, business, invoice)
        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateHdImage(outFile: File, business: BusinessProfile, invoice: Invoice): File {
        val width = 1080
        val height = 1528
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(width / 595f, height / 842f)
        drawInvoiceCanvas(canvas, 595f, 842f, business, invoice)
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return outFile
    }

    private fun drawInvoiceCanvas(canvas: Canvas, w: Float, h: Float, business: BusinessProfile, invoice: Invoice) {
        val branded = invoice.brandedStyle
        canvas.drawColor(Color.WHITE)

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1220") }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 11f }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 36f
        if (branded) {
            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1938") }
            canvas.drawRect(0f, 0f, w, 128f, headerBg)

            var textStartX = 32f
            business.logoPath?.let { path ->
                val f = File(path)
                if (f.exists()) {
                    BitmapFactory.decodeFile(f.absolutePath)?.let { logoBmp ->
                        canvas.drawBitmap(logoBmp, null, RectF(32f, 24f, 104f, 96f), null)
                        textStartX = 118f
                    }
                }
            }
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 11f }
            canvas.drawText(business.shopName, textStartX, 46f, titleP)
            canvas.drawText(business.address, textStartX, 66f, subP)
            canvas.drawText("Phone: ${business.phone}   |   GSTIN: ${business.gstin}", textStartX, 84f, subP)

            val badgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                textSize = 12f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(if (invoice.isGstBill) "TAX INVOICE" else "CASH MEMO", w - 32f, 44f, badgeP)
            val invNumP = Paint(subP).apply { textAlign = Paint.Align.RIGHT; color = Color.WHITE }
            canvas.drawText(invoice.number, w - 32f, 64f, invNumP)
            canvas.drawText("Date: ${invoice.date}", w - 32f, 82f, invNumP)
            y = 152f
        } else {
            // Plain White Bill (Sada Bill)
            val titleP = Paint(ink).apply { textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            canvas.drawText(business.shopName, 32f, y + 12f, titleP)
            canvas.drawText("Bill No: ${invoice.number}   |   Date: ${invoice.date}", 32f, y + 32f, muted)
            canvas.drawLine(32f, y + 46f, w - 32f, y + 46f, linePaint)
            y += 66f
        }

        // Bill To block
        val boldSmall = Paint(ink).apply { textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        canvas.drawText("Billed To:", 32f, y, muted)
        canvas.drawText(invoice.customerName, 32f, y + 18f, boldSmall)
        if (invoice.customerPhone.isNotBlank()) {
            canvas.drawText("WhatsApp: ${invoice.customerPhone}", 32f, y + 34f, muted)
        }
        val statusRight = Paint(boldSmall).apply {
            textAlign = Paint.Align.RIGHT
            color = if (invoice.dueAmount <= 0.01) Color.parseColor("#10B981") else Color.parseColor("#E11D48")
        }
        canvas.drawText(if (invoice.dueAmount <= 0.01) "PAID (${invoice.payMode})" else "DUE: Rs ${"%.2f".format(invoice.dueAmount)}", w - 32f, y + 18f, statusRight)
        y += 54f

        // Table Header
        val tblBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(if (branded) "#EFF6FF" else "#F8FAFC") }
        canvas.drawRect(32f, y, w - 32f, y + 28f, tblBg)
        canvas.drawText("#  Item & Description", 40f, y + 18f, boldSmall)
        val rightBold = Paint(boldSmall).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Qty", 355f, y + 18f, rightBold)
        canvas.drawText("Rate", 445f, y + 18f, rightBold)
        canvas.drawText("Amount", w - 40f, y + 18f, rightBold)
        y += 42f

        val normal = Paint(ink).apply { textSize = 11.5f }
        val rightNormal = Paint(normal).apply { textAlign = Paint.Align.RIGHT }
        invoice.items.forEachIndexed { idx, item ->
            val lineTotal = item.sellingPrice * item.qty
            canvas.drawText("${idx + 1}. ${item.name}", 40f, y, normal)
            canvas.drawText("${item.qty} ${item.unit}", 355f, y, rightNormal)
            canvas.drawText("${"%.2f".format(item.sellingPrice)}", 445f, y, rightNormal)
            canvas.drawText("${"%.2f".format(lineTotal)}", w - 40f, y, rightNormal)
            if (branded && item.description.isNotBlank()) {
                y += 14f
                canvas.drawText("    ${item.description}", 40f, y, muted)
            }
            y += 14f
            canvas.drawLine(32f, y, w - 32f, y, linePaint)
            y += 18f
        }

        // Totals
        y += 8f
        canvas.drawText("Subtotal:", 430f, y, rightNormal)
        canvas.drawText("Rs ${"%.2f".format(invoice.subtotal)}", w - 40f, y, rightNormal)
        y += 18f
        if (invoice.isGstBill && invoice.gstAmount > 0.0) {
            canvas.drawText("GST (CGST + SGST):", 430f, y, rightNormal)
            canvas.drawText("Rs ${"%.2f".format(invoice.gstAmount)}", w - 40f, y, rightNormal)
            y += 18f
        }
        val grandP = Paint(rightBold).apply { textSize = 15f; color = Color.parseColor("#0B1938") }
        canvas.drawText("Grand Total:", 430f, y + 6f, grandP)
        canvas.drawText("Rs ${"%.2f".format(invoice.total)}", w - 40f, y + 6f, grandP)
        y += 38f

        // Description & Digital Signature (Branded HD Mode)
        if (branded) {
            if (business.billDescription.isNotBlank()) {
                canvas.drawText("Terms & Description:", 32f, h - 118f, boldSmall)
                canvas.drawText(business.billDescription.take(90), 32f, h - 102f, muted)
            }
            business.signaturePath?.let { path ->
                val sf = File(path)
                if (sf.exists()) {
                    BitmapFactory.decodeFile(sf.absolutePath)?.let { sigBmp ->
                        canvas.drawBitmap(sigBmp, null, RectF(w - 170f, h - 135f, w - 36f, h - 76f), null)
                    }
                }
            }
            canvas.drawLine(w - 175f, h - 72f, w - 32f, h - 72f, linePaint)
            val sigLabel = Paint(muted).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText("Authorized Signatory", w - 104f, h - 56f, sigLabel)
        }
        canvas.drawText("Generated by DriveBill", 32f, h - 26f, muted)
    }
}
