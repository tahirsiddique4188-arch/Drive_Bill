package com.drivebill.tahir.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.data.Invoice
import com.drivebill.tahir.payment.ResolvedBillQr
import com.drivebill.tahir.payment.UpiAndWhatsAppHelper
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.roundToLong

object BillRenderer {

    private fun fmtInr(amount: Double): String {
        val df = DecimalFormat("#,##,##0.00")
        return "₹ ${df.format(amount)}"
    }

    private fun resolveTemplate(business: BusinessProfile, invoice: Invoice): BillTemplate {
        return if (invoice.brandedStyle) BillTemplates.byId(business.billTemplateId)
        else BillTemplates.byId("minimal_white")
    }

    private fun computeContentHeight(business: BusinessProfile, invoice: Invoice): Float {
        val tpl = resolveTemplate(business, invoice)
        val hasQr = UpiAndWhatsAppHelper.resolveBillQrPayload(business, invoice.number, invoice.dueAmount, invoice.dueAmount <= 0.01) != null
        return when (tpl.layout) {
            BillLayoutStyle.THERMAL_POS -> {
                val itemsH = invoice.items.size * 34f
                val qrH = if (hasQr) 136f else 18f
                (170f + itemsH + 110f + qrH + 46f).coerceAtLeast(520f)
            }
            BillLayoutStyle.LEFT_SIDEBAR -> {
                val itemsH = invoice.items.sumOf { if (it.description.isNotBlank()) 42.0 else 28.0 }.toFloat()
                (190f + itemsH + 180f + 90f).coerceAtLeast(560f)
            }
            else -> {
                val headerH = if (tpl.isDarkHeader || tpl.layout == BillLayoutStyle.ARTISAN || tpl.layout == BillLayoutStyle.CASH_MEMO) 142f else 96f
                val billToH = 62f
                val tableHeaderH = 34f
                var itemsH = 0f
                invoice.items.forEach { item ->
                    itemsH += if (invoice.brandedStyle && item.description.isNotBlank()) 44f else 30f
                }
                val totalsH = if (invoice.isGstBill && invoice.gstAmount > 0.0) 128f else 94f
                val footerH = if (invoice.brandedStyle || hasQr) 166f else 68f
                (headerH + billToH + tableHeaderH + itemsH + totalsH + footerH + 28f).coerceAtLeast(520f)
            }
        }
    }

    fun generatePdf(outFile: File, business: BusinessProfile, invoice: Invoice): File {
        val doc = PdfDocument()
        val pageH = computeContentHeight(business, invoice).toInt().coerceAtLeast(842)
        val pageInfo = PdfDocument.PageInfo.Builder(595, pageH, 1).create()
        val page = doc.startPage(pageInfo)
        drawInvoiceCanvas(page.canvas, 595f, pageH.toFloat(), business, invoice)
        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateHdImage(outFile: File, business: BusinessProfile, invoice: Invoice): File {
        val logicalW = 595f
        val logicalH = computeContentHeight(business, invoice)
        val scale = 1080f / logicalW
        val width = 1080
        val height = (logicalH * scale).toInt().coerceAtLeast(940)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        drawInvoiceCanvas(canvas, logicalW, logicalH, business, invoice)
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return outFile
    }


    fun renderTemplatePreviewBitmap(business: BusinessProfile, templateId: String): Bitmap {
        val sampleBusiness = business.copy(
            shopName = business.shopName.ifBlank { "Your Shop Name" },
            address = business.address.ifBlank { "Market Road, Kolkata" },
            phone = business.phone.ifBlank { "9876543210" },
            gstin = business.gstin.ifBlank { "19ABCDE1234F1Z5" },
            upiId = business.upiId.ifBlank { "shop@upi" },
            billTemplateId = templateId
        )
        val sampleInvoice = Invoice(
            id = "preview",
            number = "DB-1024",
            date = "22 Dec 2026",
            isWalkIn = false,
            customerName = "Rahul Sharma",
            customerPhone = "98765 00112",
            items = listOf(
                com.drivebill.tahir.data.InvoiceLineItem(name = "Cotton Kurti", description = "Size L", unit = "Pcs", qty = 2, sellingPrice = 499.0, gstRate = 12.0),
                com.drivebill.tahir.data.InvoiceLineItem(name = "Silk Dupatta", description = "Gold Border", unit = "Pcs", qty = 1, sellingPrice = 650.0, gstRate = 12.0),
                com.drivebill.tahir.data.InvoiceLineItem(name = "Gift Packing", description = "", unit = "Set", qty = 1, sellingPrice = 100.0, gstRate = 0.0)
            ),
            isGstBill = true,
            brandedStyle = true,
            subtotal = 1748.0,
            gstAmount = 197.76,
            total = 1945.76,
            paid = 1945.76,
            payMode = "UPI"
        )
        val logicalW = 595f
        val logicalH = computeContentHeight(sampleBusiness, sampleInvoice)
        val outW = 420
        val scale = outW.toFloat() / logicalW
        val outH = (logicalH * scale).toInt().coerceAtLeast(520)
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        drawInvoiceCanvas(canvas, logicalW, logicalH, sampleBusiness, sampleInvoice)
        return bmp
    }

    private fun drawInvoiceCanvas(canvas: Canvas, w: Float, h: Float, business: BusinessProfile, invoice: Invoice) {
        val tpl = resolveTemplate(business, invoice)
        val isPaid = invoice.dueAmount <= 0.01
        val qrPayload = UpiAndWhatsAppHelper.resolveBillQrPayload(business, invoice.number, invoice.dueAmount, isPaid)

        when (tpl.layout) {
            BillLayoutStyle.THERMAL_POS -> drawThermalPos(canvas, w, h, business, invoice, tpl, isPaid, qrPayload)
            BillLayoutStyle.LEFT_SIDEBAR -> drawLeftSidebar(canvas, w, h, business, invoice, tpl, isPaid, qrPayload)
            else -> drawStandardStyled(canvas, w, h, business, invoice, tpl, isPaid, qrPayload)
        }
    }

    private fun drawLogo(canvas: Canvas, path: String?, rect: RectF, radius: Float, borderColor: Int) {
        if (path.isNullOrBlank()) return
        val f = File(path)
        if (!f.exists()) return
        BitmapFactory.decodeFile(f.absolutePath)?.let { logoBmp ->
            val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(logoBmp, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = borderColor
                strokeWidth = 1.5f
            }
            canvas.drawRoundRect(rect, radius, radius, borderP)
        }
    }

    private fun drawQrBlock(
        canvas: Canvas,
        qrPayload: ResolvedBillQr,
        left: Float,
        top: Float,
        size: Float,
        isPaid: Boolean,
        labelColor: Int,
        mutedColor: Int,
        borderColor: Int
    ) {
        runCatching {
            val qrBmp = UpiAndWhatsAppHelper.generateQrBitmap(qrPayload.content, 280)
            val qrFrame = RectF(left, top, left + size, top + size)
            val whiteBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val frameBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = borderColor
                strokeWidth = 1.2f
            }
            canvas.drawRoundRect(qrFrame, 8f, 8f, whiteBg)
            canvas.drawRoundRect(qrFrame, 8f, 8f, frameBorder)
            canvas.drawBitmap(qrBmp, null, RectF(left + 4f, top + 4f, left + size - 4f, top + size - 4f), null)
            val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelColor
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 8.2f
            }
            val qrTitle = when {
                qrPayload.isUrl && !isPaid -> "Scan to Pay Link"
                qrPayload.isUrl -> "Scan Payment Link"
                !isPaid -> "Scan to Pay Due"
                else -> "Scan & Pay UPI"
            }
            canvas.drawText(qrTitle, left + 2f, top + size + 13f, labelP)
            canvas.drawText(qrPayload.displayLabel, left + 2f, top + size + 24f, subP)
        }
    }

    private fun drawStandardStyled(
        canvas: Canvas,
        w: Float,
        h: Float,
        business: BusinessProfile,
        invoice: Invoice,
        tpl: BillTemplate,
        isPaid: Boolean,
        qrPayload: ResolvedBillQr?
    ) {
        val primaryColor = Color.parseColor(tpl.primaryHex)
        val accentColor = Color.parseColor(tpl.accentHex)
        val surfaceColor = Color.parseColor(tpl.surfaceHex)
        val softColor = Color.parseColor(tpl.softHex)
        val titleFamily = if (tpl.isSerif) Typeface.SERIF else Typeface.DEFAULT

        canvas.drawColor(surfaceColor)

        // Outer luxury gold hairline border
        if (tpl.layout == BillLayoutStyle.LUXURY_GOLD) {
            val frameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = accentColor
                strokeWidth = 2f
            }
            canvas.drawRect(12f, 12f, w - 12f, h - 12f, frameP)
        }

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1220") }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 10.5f }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (tpl.layout == BillLayoutStyle.GRID_BOXED) Color.parseColor("#CBD5E1") else Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }
        val boldSmall = Paint(ink).apply { textSize = 11.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val normal = Paint(ink).apply { textSize = 11.5f }
        val rightNormal = Paint(normal).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldSmall).apply { textAlign = Paint.Align.RIGHT }

        var y = 32f
        if (tpl.layout == BillLayoutStyle.DIAGONAL_WAVE) {
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, w, 124f, primaryColor, accentColor, Shader.TileMode.CLAMP)
            }
            val wavePath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, 96f)
                quadTo(w * 0.65f, 134f, w * 0.3f, 114f)
                quadTo(w * 0.1f, 102f, 0f, 124f)
                close()
            }
            canvas.drawPath(wavePath, wavePaint)
            var textStartX = 32f
            if (!business.logoPath.isNullOrBlank() && File(business.logoPath).exists()) {
                drawLogo(canvas, business.logoPath, RectF(30f, 22f, 96f, 88f), 14f, Color.WHITE)
                textStartX = 110f
            }
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 19f; typeface = Typeface.create(titleFamily, Typeface.BOLD)
            }
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE"); textSize = 10.5f }
            canvas.drawText(business.shopName, textStartX, 44f, titleP)
            canvas.drawText(business.address, textStartX, 62f, subP)
            val gstPart = if (business.gstin.isNotBlank()) "   |   GSTIN: ${business.gstin}" else ""
            canvas.drawText("Phone: ${business.phone}$gstPart", textStartX, 79f, subP)

            val badgeP = Paint(subP).apply { textAlign = Paint.Align.RIGHT; color = Color.WHITE; textSize = 11.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            canvas.drawText(if (invoice.isGstBill) "TAX INVOICE" else "INVOICE", w - 32f, 42f, badgeP)
            canvas.drawText(invoice.number, w - 32f, 61f, Paint(badgeP).apply { textSize = 11f })
            canvas.drawText("Date: ${invoice.date}", w - 32f, 78f, Paint(subP).apply { textAlign = Paint.Align.RIGHT })
            y = 148f
        } else if (tpl.isDarkHeader || tpl.layout == BillLayoutStyle.ARTISAN || tpl.layout == BillLayoutStyle.CASH_MEMO) {
            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor }
            canvas.drawRect(0f, 0f, w, 124f, headerBg)
            val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            canvas.drawRect(0f, 120f, w, 124f, accentBar)

            var textStartX = 32f
            if (!business.logoPath.isNullOrBlank() && File(business.logoPath).exists()) {
                drawLogo(canvas, business.logoPath, RectF(30f, 24f, 102f, 96f), 14f, accentColor)
                textStartX = 116f
            }
            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 19f; typeface = Typeface.create(titleFamily, Typeface.BOLD)
            }
            val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); textSize = 10.5f }
            canvas.drawText(business.shopName, textStartX, 46f, titleP)
            canvas.drawText(business.address, textStartX, 65f, subP)
            val gstPart = if (business.gstin.isNotBlank()) "   |   GSTIN: ${business.gstin}" else ""
            canvas.drawText("Phone: ${business.phone}$gstPart", textStartX, 82f, subP)

            val badgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (tpl.layout == BillLayoutStyle.LUXURY_GOLD) accentColor else Color.parseColor("#F8FAFC")
                textSize = 11.5f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(titleFamily, Typeface.BOLD)
            }
            val docLabel = when {
                tpl.layout == BillLayoutStyle.CASH_MEMO -> "CASH MEMO"
                invoice.isGstBill -> "TAX INVOICE"
                else -> "BILL / MEMO"
            }
            canvas.drawText(docLabel, w - 32f, 44f, badgeP)
            val invNumP = Paint(subP).apply { textAlign = Paint.Align.RIGHT; color = Color.WHITE; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            canvas.drawText(invoice.number, w - 32f, 64f, invNumP)
            canvas.drawText("Date: ${invoice.date}", w - 32f, 82f, Paint(subP).apply { textAlign = Paint.Align.RIGHT })
            y = 148f
        } else {
            val titleP = Paint(ink).apply { textSize = 18.5f; typeface = Typeface.create(titleFamily, Typeface.BOLD) }
            canvas.drawText(business.shopName, 32f, y + 12f, titleP)
            val metaText = buildString {
                append("Bill No: ${invoice.number}   |   Date: ${invoice.date}")
                if (business.phone.isNotBlank()) append("   |   Ph: ${business.phone}")
            }
            canvas.drawText(metaText, 32f, y + 30f, muted)
            canvas.drawLine(32f, y + 44f, w - 32f, y + 44f, linePaint)
            y += 62f
        }

        // Bill To + Status Badge
        canvas.drawText("BILLED TO", 32f, y, muted)
        canvas.drawText(invoice.customerName, 32f, y + 17f, boldSmall)
        if (invoice.customerPhone.isNotBlank()) {
            canvas.drawText("WhatsApp: ${invoice.customerPhone}", 32f, y + 33f, muted)
        }
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(if (isPaid) "#ECFDF5" else "#FFF1F2") }
        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor(if (isPaid) "#10B981" else "#E11D48")
            strokeWidth = 1.2f
        }
        val statusText = if (isPaid) "PAID (${invoice.payMode})" else "DUE: ${fmtInr(invoice.dueAmount)}"
        val statusP = Paint(boldSmall).apply {
            textAlign = Paint.Align.CENTER; textSize = 10.5f
            color = Color.parseColor(if (isPaid) "#059669" else "#E11D48")
        }
        val pillW = (statusP.measureText(statusText) + 24f).coerceAtLeast(92f)
        val pillRect = RectF(w - 32f - pillW, y - 2f, w - 32f, y + 24f)
        canvas.drawRoundRect(pillRect, 12f, 12f, pillBg)
        canvas.drawRoundRect(pillRect, 12f, 12f, pillBorder)
        canvas.drawText(statusText, pillRect.centerX(), y + 15f, statusP)
        y += 50f

        // Table Header
        val tblBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softColor }
        val isGrid = tpl.layout == BillLayoutStyle.GRID_BOXED
        val tableTop = y
        if (isGrid) {
            canvas.drawRect(32f, y, w - 32f, y + 28f, tblBg)
            canvas.drawRect(32f, y, w - 32f, y + 28f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        } else {
            canvas.drawRoundRect(RectF(32f, y, w - 32f, y + 28f), 6f, 6f, tblBg)
        }
        val tblHeaderTextP = Paint(boldSmall).apply { color = if (isGrid) primaryColor else Color.parseColor("#0B1220") }
        canvas.drawText("#  Item & Description", 40f, y + 18f, tblHeaderTextP)
        canvas.drawText("Qty", 355f, y + 18f, Paint(tblHeaderTextP).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Rate", 445f, y + 18f, Paint(tblHeaderTextP).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Amount", w - 40f, y + 18f, Paint(tblHeaderTextP).apply { textAlign = Paint.Align.RIGHT })
        y += if (isGrid) 28f else 32f

        val zebraBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        invoice.items.forEachIndexed { idx, item ->
            val hasDesc = invoice.brandedStyle && item.description.isNotBlank()
            val rowH = if (hasDesc) 42f else 28f
            if (!isGrid && idx % 2 == 1) {
                canvas.drawRect(32f, y, w - 32f, y + rowH, zebraBg)
            }
            val lineTotal = item.sellingPrice * item.qty
            val textY = y + 18f
            canvas.drawText("${idx + 1}. ${item.name}", 40f, textY, normal)
            canvas.drawText("${item.qty} ${item.unit}", 355f, textY, rightNormal)
            canvas.drawText(String.format(Locale.US, "%.2f", item.sellingPrice), 445f, textY, rightNormal)
            canvas.drawText(String.format(Locale.US, "%.2f", lineTotal), w - 40f, textY, rightBold)
            if (hasDesc) {
                canvas.drawText("    ${item.description}", 40f, textY + 14f, muted)
            }
            y += rowH
            canvas.drawLine(32f, y, w - 32f, y, linePaint)
        }
        if (isGrid) {
            val gridStroke = Paint(linePaint).apply { style = Paint.Style.STROKE }
            canvas.drawRect(32f, tableTop, w - 32f, y, gridStroke)
            canvas.drawLine(300f, tableTop, 300f, y, gridStroke)
            canvas.drawLine(372f, tableTop, 372f, y, gridStroke)
            canvas.drawLine(462f, tableTop, 462f, y, gridStroke)
        }

        // Rubber Stamp for Cash Memo
        if (tpl.layout == BillLayoutStyle.CASH_MEMO) {
            canvas.save()
            canvas.rotate(-16f, 160f, y + 60f)
            val stampColor = Color.parseColor(if (isPaid) "#059669" else "#DC2626")
            val stampRect = RectF(108f, y + 42f, 212f, y + 78f)
            canvas.drawRoundRect(stampRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.6f; color = stampColor; alpha = 155
            })
            val stampP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stampColor; alpha = 165; textSize = 18f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(if (isPaid) "PAID" else "DUE", stampRect.centerX(), stampRect.centerY() + 6f, stampP)
            canvas.restore()
        }

        // Totals
        y += 16f
        canvas.drawText("Subtotal:", 430f, y, rightNormal)
        canvas.drawText(fmtInr(invoice.subtotal), w - 40f, y, rightNormal)
        y += 17f
        if (invoice.isGstBill && invoice.gstAmount > 0.0) {
            val halfGst = invoice.gstAmount / 2.0
            canvas.drawText("CGST:", 430f, y, rightNormal)
            canvas.drawText(fmtInr(halfGst), w - 40f, y, rightNormal)
            y += 16f
            canvas.drawText("SGST:", 430f, y, rightNormal)
            canvas.drawText(fmtInr(halfGst), w - 40f, y, rightNormal)
            y += 18f
        }

        val totalBox = RectF(318f, y - 4f, w - 32f, y + 30f)
        val totalBoxColor = if (tpl.layout == BillLayoutStyle.MINIMAL) softColor else primaryColor
        canvas.drawRoundRect(totalBox, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = totalBoxColor })
        val totalLabelP = Paint(boldSmall).apply {
            textSize = 13f
            color = if (tpl.layout == BillLayoutStyle.MINIMAL) primaryColor else Color.WHITE
        }
        val totalValP = Paint(rightBold).apply {
            textSize = 14.5f
            color = when (tpl.layout) {
                BillLayoutStyle.MINIMAL -> primaryColor
                BillLayoutStyle.LUXURY_GOLD -> accentColor
                else -> Color.WHITE
            }
        }
        canvas.drawText("Grand Total", 334f, y + 18f, totalLabelP)
        canvas.drawText(fmtInr(invoice.total), w - 42f, y + 18f, totalValP)
        y += 46f

        // Amount in Words
        val words = "In Words: Rupees ${numberToWords(invoice.total.roundToLong())} Only"
        val wordsBox = RectF(32f, y - 12f, w - 32f, y + 14f)
        canvas.drawRoundRect(wordsBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softColor })
        canvas.drawText(words.take(92), 40f, y + 5f, Paint(boldSmall).apply { textSize = 10f })
        y += 28f

        // Footer: QR + Terms + Signature
        val footerTop = maxOf(y + 6f, h - 148f)
        var leftTextX = 32f
        if (qrPayload != null) {
            drawQrBlock(canvas, qrPayload, 30f, footerTop - 2f, 84f, isPaid, primaryColor, Color.parseColor("#64748B"), Color.parseColor("#CBD5E1"))
            leftTextX = 128f
        }
        if (invoice.brandedStyle && business.billDescription.isNotBlank()) {
            canvas.drawText("Terms & Notes:", leftTextX, footerTop + 14f, Paint(boldSmall).apply { textSize = 11f })
            canvas.drawText(business.billDescription.take(62), leftTextX, footerTop + 30f, muted)
        }
        if (invoice.brandedStyle) {
            business.signaturePath?.let { path ->
                val sf = File(path)
                if (sf.exists()) {
                    BitmapFactory.decodeFile(sf.absolutePath)?.let { sigBmp ->
                        canvas.drawBitmap(sigBmp, null, RectF(w - 170f, footerTop - 4f, w - 36f, footerTop + 52f), null)
                    }
                }
            }
            canvas.drawLine(w - 175f, footerTop + 58f, w - 32f, footerTop + 58f, linePaint)
            canvas.drawText("Authorized Signatory", w - 104f, footerTop + 73f, Paint(muted).apply { textAlign = Paint.Align.CENTER })
        }

        val brandFooter = Paint(muted).apply { textSize = 9.5f; color = Color.parseColor("#94A3B8") }
        canvas.drawText("Generated by DriveBill Pro · ${tpl.name}", 32f, h - 18f, brandFooter)
    }

    private fun drawLeftSidebar(
        canvas: Canvas,
        w: Float,
        h: Float,
        business: BusinessProfile,
        invoice: Invoice,
        tpl: BillTemplate,
        isPaid: Boolean,
        qrPayload: ResolvedBillQr?
    ) {
        val sidebarW = 166f
        val primaryColor = Color.parseColor(tpl.primaryHex)
        val accentColor = Color.parseColor(tpl.accentHex)
        canvas.drawColor(Color.WHITE)

        // Left dark sidebar
        canvas.drawRect(0f, 0f, sidebarW, h, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor })
        canvas.drawRect(sidebarW - 3f, 0f, sidebarW, h, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })

        var sy = 28f
        if (!business.logoPath.isNullOrBlank() && File(business.logoPath).exists()) {
            drawLogo(canvas, business.logoPath, RectF(32f, sy, 128f, sy + 96f), 16f, accentColor)
            sy += 116f
        }
        val sideTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 15.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sideMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 9.5f }
        canvas.drawText(business.shopName.take(18), 18f, sy, sideTitle)
        sy += 18f
        if (business.phone.isNotBlank()) {
            canvas.drawText("Ph: ${business.phone}", 18f, sy, sideMuted)
            sy += 14f
        }
        if (business.gstin.isNotBlank()) {
            canvas.drawText("GST: ${business.gstin}", 18f, sy, sideMuted)
            sy += 14f
        }
        if (business.address.isNotBlank()) {
            canvas.drawText(business.address.take(24), 18f, sy, sideMuted)
            sy += 14f
        }

        // Invoice metadata inside sidebar
        sy += 24f
        canvas.drawText("INVOICE NO", 18f, sy, Paint(sideMuted).apply { color = accentColor; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })
        canvas.drawText(invoice.number, 18f, sy + 14f, Paint(sideTitle).apply { textSize = 12f })
        sy += 34f
        canvas.drawText("DATE", 18f, sy, Paint(sideMuted).apply { color = accentColor; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })
        canvas.drawText(invoice.date, 18f, sy + 14f, Paint(sideMuted).apply { color = Color.WHITE })

        // QR inside sidebar bottom
        if (qrPayload != null) {
            drawQrBlock(canvas, qrPayload, 26f, h - 150f, 106f, isPaid, Color.WHITE, Color.parseColor("#CBD5E1"), accentColor)
        }

        // Right main content area
        val rx = sidebarW + 24f
        val rw = w - 24f
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1220") }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B"); textSize = 10f }
        val bold = Paint(ink).apply { textSize = 11.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 1f }

        var y = 40f
        canvas.drawText(if (invoice.isGstBill) "TAX INVOICE" else "INVOICE", rx, y, Paint(bold).apply { textSize = 20f; color = primaryColor })
        val statusColor = Color.parseColor(if (isPaid) "#059669" else "#E11D48")
        canvas.drawText(if (isPaid) "PAID" else "DUE ${fmtInr(invoice.dueAmount)}", rw, y, Paint(bold).apply { textAlign = Paint.Align.RIGHT; color = statusColor })
        y += 28f
        canvas.drawText("BILLED TO", rx, y, muted)
        canvas.drawText(invoice.customerName, rx, y + 16f, bold)
        if (invoice.customerPhone.isNotBlank()) {
            canvas.drawText(invoice.customerPhone, rx, y + 30f, muted)
        }
        y += 48f

        canvas.drawRoundRect(RectF(rx, y, rw, y + 26f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") })
        canvas.drawText("Item", rx + 8f, y + 17f, bold)
        canvas.drawText("Qty", rw - 115f, y + 17f, Paint(bold).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Total", rw - 8f, y + 17f, Paint(bold).apply { textAlign = Paint.Align.RIGHT })
        y += 30f

        invoice.items.forEach { item ->
            val lineTotal = item.sellingPrice * item.qty
            canvas.drawText(item.name.take(26), rx + 8f, y + 16f, Paint(ink).apply { textSize = 11f })
            canvas.drawText("${item.qty}", rw - 115f, y + 16f, Paint(ink).apply { textSize = 11f; textAlign = Paint.Align.RIGHT })
            canvas.drawText(String.format(Locale.US, "%.2f", lineTotal), rw - 8f, y + 16f, Paint(bold).apply { textSize = 11f; textAlign = Paint.Align.RIGHT })
            y += if (item.description.isNotBlank()) 38f else 26f
            canvas.drawLine(rx, y, rw, y, lineP)
        }

        y += 20f
        canvas.drawText("Subtotal", rw - 120f, y, Paint(muted).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText(fmtInr(invoice.subtotal), rw - 8f, y, Paint(ink).apply { textSize = 11f; textAlign = Paint.Align.RIGHT })
        y += 18f
        if (invoice.isGstBill && invoice.gstAmount > 0.0) {
            canvas.drawText("GST", rw - 120f, y, Paint(muted).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawText(fmtInr(invoice.gstAmount), rw - 8f, y, Paint(ink).apply { textSize = 11f; textAlign = Paint.Align.RIGHT })
            y += 18f
        }
        canvas.drawRoundRect(RectF(rw - 210f, y - 4f, rw, y + 28f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor })
        canvas.drawText("TOTAL", rw - 196f, y + 17f, Paint(bold).apply { color = Color.WHITE })
        canvas.drawText(fmtInr(invoice.total), rw - 10f, y + 17f, Paint(bold).apply { textAlign = Paint.Align.RIGHT; color = accentColor; textSize = 13.5f })
        y += 50f
        if (business.billDescription.isNotBlank()) {
            canvas.drawText(business.billDescription.take(50), rx, y, muted)
        }
    }

    private fun drawThermalPos(
        canvas: Canvas,
        w: Float,
        h: Float,
        business: BusinessProfile,
        invoice: Invoice,
        tpl: BillTemplate,
        isPaid: Boolean,
        qrPayload: ResolvedBillQr?
    ) {
        canvas.drawColor(Color.parseColor("#F1F5F9"))
        val left = 110f
        val right = w - 110f
        val center = w / 2f
        val cardRect = RectF(left, 18f, right, h - 18f)
        canvas.drawRoundRect(cardRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(cardRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = Color.parseColor("#CBD5E1"); strokeWidth = 1.2f
        })

        val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827"); textSize = 11f; typeface = Typeface.MONOSPACE
        }
        val monoBold = Paint(mono).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
        val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280"); strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
        }

        var y = 50f
        canvas.drawText(business.shopName.uppercase(Locale.US), center, y, Paint(monoBold).apply { textAlign = Paint.Align.CENTER; textSize = 16f })
        y += 16f
        if (business.address.isNotBlank()) {
            canvas.drawText(business.address.take(36), center, y, Paint(mono).apply { textAlign = Paint.Align.CENTER; textSize = 9.5f })
            y += 13f
        }
        if (business.phone.isNotBlank()) {
            canvas.drawText("TEL: ${business.phone}", center, y, Paint(mono).apply { textAlign = Paint.Align.CENTER; textSize = 9.5f })
            y += 13f
        }
        y += 6f
        canvas.drawLine(left + 16f, y, right - 16f, y, dashed)
        y += 18f
        canvas.drawText("BILL: ${invoice.number}", left + 18f, y, mono)
        canvas.drawText(invoice.date, right - 18f, y, Paint(mono).apply { textAlign = Paint.Align.RIGHT })
        y += 15f
        canvas.drawText("CUST: ${invoice.customerName.take(24)}", left + 18f, y, mono)
        y += 12f
        canvas.drawLine(left + 16f, y, right - 16f, y, dashed)
        y += 18f

        invoice.items.forEach { item ->
            val lineTotal = item.sellingPrice * item.qty
            canvas.drawText("${item.qty}x ${item.name.take(20)}", left + 18f, y, mono)
            canvas.drawText(String.format(Locale.US, "%.2f", lineTotal), right - 18f, y, Paint(monoBold).apply { textAlign = Paint.Align.RIGHT })
            y += 22f
        }
        canvas.drawLine(left + 16f, y, right - 16f, y, dashed)
        y += 20f
        canvas.drawText("SUBTOTAL", left + 18f, y, mono)
        canvas.drawText(fmtInr(invoice.subtotal), right - 18f, y, Paint(mono).apply { textAlign = Paint.Align.RIGHT })
        y += 16f
        if (invoice.isGstBill && invoice.gstAmount > 0.0) {
            canvas.drawText("GST", left + 18f, y, mono)
            canvas.drawText(fmtInr(invoice.gstAmount), right - 18f, y, Paint(mono).apply { textAlign = Paint.Align.RIGHT })
            y += 16f
        }
        canvas.drawText("TOTAL", left + 18f, y + 6f, Paint(monoBold).apply { textSize = 14f })
        canvas.drawText(fmtInr(invoice.total), right - 18f, y + 6f, Paint(monoBold).apply { textAlign = Paint.Align.RIGHT; textSize = 14f })
        y += 22f
        canvas.drawText(if (isPaid) "*** PAID (${invoice.payMode}) ***" else "*** DUE: ${fmtInr(invoice.dueAmount)} ***", center, y + 6f, Paint(monoBold).apply { textAlign = Paint.Align.CENTER; textSize = 10.5f })
        y += 22f

        if (qrPayload != null) {
            drawQrBlock(canvas, qrPayload, center - 46f, y, 92f, isPaid, Color.BLACK, Color.DKGRAY, Color.LTGRAY)
            y += 126f
        }
        canvas.drawText("THANK YOU! VISIT AGAIN", center, h - 34f, Paint(mono).apply { textAlign = Paint.Align.CENTER; textSize = 9.5f })
    }

    private fun numberToWords(n: Long): String {
        if (n <= 0L) return "Zero"
        val ones = arrayOf("", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
            "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen")
        val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

        fun belowThousand(num: Int): String {
            val sb = StringBuilder()
            if (num >= 100) {
                sb.append(ones[num / 100]).append(" Hundred ")
            }
            val rem = num % 100
            if (rem in 1..19) {
                sb.append(ones[rem])
            } else if (rem >= 20) {
                sb.append(tens[rem / 10])
                if (rem % 10 > 0) sb.append(" ").append(ones[rem % 10])
            }
            return sb.toString().trim()
        }

        val parts = mutableListOf<String>()
        val crores = (n / 10_000_000L).toInt()
        val lakhs = ((n % 10_000_000L) / 100_000L).toInt()
        val thousands = ((n % 100_000L) / 1000L).toInt()
        val rest = (n % 1000L).toInt()
        if (crores > 0) parts.add("${belowThousand(crores)} Crore")
        if (lakhs > 0) parts.add("${belowThousand(lakhs)} Lakh")
        if (thousands > 0) parts.add("${belowThousand(thousands)} Thousand")
        if (rest > 0) parts.add(belowThousand(rest))
        return parts.joinToString(" ").trim()
    }
}
