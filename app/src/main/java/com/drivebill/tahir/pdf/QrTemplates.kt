package com.drivebill.tahir.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.print.PrintAttributes
import android.print.PrintManager
import com.drivebill.tahir.data.BusinessProfile
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class QrStandeeTemplate(
    val id: String,
    val name: String,
    val bgStart: Int,
    val bgEnd: Int,
    val accent: Int,
    val textColor: Int,
    val qrBg: Int,
    val qrFg: Int,
    val frameStyle: String // "DECO", "DOUBLE", "ARCH", "MINIMAL", "CORNER", "PHOTO"
)

object QrTemplates {
    val all: List<QrStandeeTemplate> = listOf(
        QrStandeeTemplate("obsidian_gold", "Obsidian Gold", 0xFF0E1117.toInt(), 0xFF1C2028.toInt(), 0xFFD4AF37.toInt(), 0xFFF7E7B4.toInt(), 0xFFFFFFFF.toInt(), 0xFF0E1117.toInt(), "DECO"),
        QrStandeeTemplate("carrara_marble", "Carrara Marble", 0xFFF8F8F6.toInt(), 0xFFE9E6DF.toInt(), 0xFFC5A059.toInt(), 0xFF1F242D.toInt(), 0xFFFFFFFF.toInt(), 0xFF14181F.toInt(), "DOUBLE"),
        QrStandeeTemplate("emerald_velvet", "Emerald Velvet", 0xFF063A2E.toInt(), 0xFF0A5241.toInt(), 0xFFE0C078.toInt(), 0xFFF5E6C4.toInt(), 0xFFFFFFFF.toInt(), 0xFF063A2E.toInt(), "DECO"),
        QrStandeeTemplate("brushed_titanium", "Brushed Titanium", 0xFFC8CDD3.toInt(), 0xFFA2A9B2.toInt(), 0xFF2B313A.toInt(), 0xFF181C22.toInt(), 0xFFFFFFFF.toInt(), 0xFF181C22.toInt(), "DOUBLE"),
        QrStandeeTemplate("sapphire_glass", "Sapphire Glass", 0xFF0D2B6B.toInt(), 0xFF1D4ED8.toInt(), 0xFF93C5FD.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF0B1938.toInt(), "CORNER"),
        QrStandeeTemplate("walnut_wood", "Walnut Executive", 0xFF3E2718.toInt(), 0xFF5A3924.toInt(), 0xFFD4A373.toInt(), 0xFFF5E5D0.toInt(), 0xFFFFFFFF.toInt(), 0xFF2C1B10.toInt(), "DOUBLE"),
        QrStandeeTemplate("burgundy_rose", "Burgundy Rose", 0xFF4B0D1F.toInt(), 0xFF6B142D.toInt(), 0xFFE2A699.toInt(), 0xFFFCE8E3.toInt(), 0xFFFFFFFF.toInt(), 0xFF3B0918.toInt(), "DECO"),
        QrStandeeTemplate("carbon_cyan", "Carbon Cyan", 0xFF0F172A.toInt(), 0xFF1E293B.toInt(), 0xFF06B6D4.toInt(), 0xFFE0F2FE.toInt(), 0xFFFFFFFF.toInt(), 0xFF0F172A.toInt(), "CORNER"),
        QrStandeeTemplate("ivory_arch", "Ivory Terracotta", 0xFFF7F2EA.toInt(), 0xFFECE2D4.toInt(), 0xFFB86B4B.toInt(), 0xFF3A241A.toInt(), 0xFFFFFFFF.toInt(), 0xFF3A241A.toInt(), "ARCH"),
        QrStandeeTemplate("holographic_pearl", "Holographic Pearl", 0xFFE6ECF5.toInt(), 0xFFDCD6F0.toInt(), 0xFF7C3AED.toInt(), 0xFF1E1B4B.toInt(), 0xFFFFFFFF.toInt(), 0xFF1E1B4B.toInt(), "DOUBLE"),
        QrStandeeTemplate("arch_slate", "Architectural Slate", 0xFF94A3B8.toInt(), 0xFF64748B.toInt(), 0xFF0F172A.toInt(), 0xFF0F172A.toInt(), 0xFFFFFFFF.toInt(), 0xFF0F172A.toInt(), "MINIMAL"),
        QrStandeeTemplate("midnight_stars", "Midnight Indigo", 0xFF0B102E.toInt(), 0xFF1B2457.toInt(), 0xFFF3C669.toInt(), 0xFFFDE8B0.toInt(), 0xFFFFFFFF.toInt(), 0xFF0B102E.toInt(), "CORNER"),
        QrStandeeTemplate("royal_amethyst", "Royal Amethyst", 0xFF2E1065.toInt(), 0xFF4C1D95.toInt(), 0xFFD8B4FE.toInt(), 0xFFFAF5FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF2E1065.toInt(), "DECO"),
        QrStandeeTemplate("bronze_exec", "Bronze Executive", 0xFF2B1D14.toInt(), 0xFF473022.toInt(), 0xFFCD7F32.toInt(), 0xFFF8DFC2.toInt(), 0xFFFFFFFF.toInt(), 0xFF2B1D14.toInt(), "DOUBLE"),
        QrStandeeTemplate("platinum_frost", "Platinum Frost", 0xFFF1F5F9.toInt(), 0xFFCBD5E1.toInt(), 0xFF334155.toInt(), 0xFF0F172A.toInt(), 0xFFFFFFFF.toInt(), 0xFF0F172A.toInt(), "MINIMAL"),
        QrStandeeTemplate("onyx_rose", "Onyx Rose Gold", 0xFF171717.toInt(), 0xFF262626.toInt(), 0xFFE8A598.toInt(), 0xFFFBE7E3.toInt(), 0xFFFFFFFF.toInt(), 0xFF171717.toInt(), "CORNER"),
        QrStandeeTemplate("teal_velvet", "Teal Velvet", 0xFF042F2E.toInt(), 0xFF115E59.toInt(), 0xFF5EEAD4.toInt(), 0xFFF0FDFA.toInt(), 0xFFFFFFFF.toInt(), 0xFF042F2E.toInt(), "ARCH"),
        QrStandeeTemplate("champagne_silk", "Champagne Silk", 0xFFFDF8EE.toInt(), 0xFFEDE0C8.toInt(), 0xFFB08D57.toInt(), 0xFF2C2214.toInt(), 0xFFFFFFFF.toInt(), 0xFF2C2214.toInt(), "ARCH"),
        QrStandeeTemplate("crimson_royale", "Crimson Royale", 0xFF7F1D1D.toInt(), 0xFF450A0A.toInt(), 0xFFFCD34D.toInt(), 0xFFFEF3C7.toInt(), 0xFFFFFFFF.toInt(), 0xFF450A0A.toInt(), "DECO"),
        QrStandeeTemplate("forest_gold", "Forest Pine Gold", 0xFF14291E.toInt(), 0xFF1F4230.toInt(), 0xFFD4AF37.toInt(), 0xFFF4EBD0.toInt(), 0xFFFFFFFF.toInt(), 0xFF14291E.toInt(), "DOUBLE"),
        QrStandeeTemplate("navy_pinstripe", "Navy Pinstripe", 0xFF0B1938.toInt(), 0xFF152C5B.toInt(), 0xFF38BDF8.toInt(), 0xFFE0F2FE.toInt(), 0xFFFFFFFF.toInt(), 0xFF0B1938.toInt(), "MINIMAL"),
        QrStandeeTemplate("copper_horizon", "Copper Horizon", 0xFF3B1D12.toInt(), 0xFF7C3F26.toInt(), 0xFFFDBA74.toInt(), 0xFFFFEDD5.toInt(), 0xFFFFFFFF.toInt(), 0xFF3B1D12.toInt(), "CORNER"),
        QrStandeeTemplate("pearl_minimal", "Pearl Minimal", 0xFFFFFFFF.toInt(), 0xFFF8FAFC.toInt(), 0xFF1D4ED8.toInt(), 0xFF0B1220.toInt(), 0xFFFFFFFF.toInt(), 0xFF0B1220.toInt(), "MINIMAL"),
        QrStandeeTemplate("custom_photo", "Custom Photo Pro", 0xFF0F172A.toInt(), 0xFF1E293B.toInt(), 0xFFF5D061.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF0B1220.toInt(), "PHOTO")
    )

    fun byId(id: String?): QrStandeeTemplate =
        all.firstOrNull { it.id == id } ?: all.first()

    fun generateQrBitmap(content: String, sizePx: Int, fg: Int = Color.BLACK, bg: Int = Color.WHITE): Bitmap {
        val safe = content.ifBlank { "upi://pay?pa=merchant@upi&pn=DriveBill" }
        val matrix = MultiFormatWriter().encode(safe, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) fg else bg)
            }
        }
        return bmp
    }

    private val posterCache = ConcurrentHashMap<String, Bitmap>()

    fun preloadAllThumbnails(business: BusinessProfile, qrPayload: String) {
        all.forEach { tpl ->
            val key = "${tpl.id}|${widthKey(180, 245)}|${business.shopName}|${business.customQrPhotoPath.orEmpty()}"
            if (!posterCache.containsKey(key)) {
                posterCache[key] = renderLuxuryQrPosterInternal(business, qrPayload, tpl.id, 180, 245)
            }
        }
    }

    private fun widthKey(w: Int, h: Int): String = "v2_${w}x${h}"

    fun renderLuxuryQrPoster(
        business: BusinessProfile,
        qrPayload: String,
        designId: String = business.qrStandeeDesignId,
        widthPx: Int = 720,
        heightPx: Int = 980
    ): Bitmap {
        val key = "$designId|${widthKey(widthPx, heightPx)}|${business.shopName}|${business.customQrPhotoPath.orEmpty()}|${if (widthPx > 300) qrPayload else ""}"
        posterCache[key]?.let { return it }
        val bmp = renderLuxuryQrPosterInternal(business, qrPayload, designId, widthPx, heightPx)
        posterCache[key] = bmp
        return bmp
    }

    private fun renderLuxuryQrPosterInternal(
        business: BusinessProfile,
        qrPayload: String,
        designId: String = business.qrStandeeDesignId,
        widthPx: Int = 720,
        heightPx: Int = 980
    ): Bitmap {
        val tpl = byId(designId)
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background gradient
        paint.shader = LinearGradient(
            0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
            tpl.bgStart, tpl.bgEnd, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), 42f, 42f, paint)
        paint.shader = null

        // Optional custom photo background
        if (tpl.frameStyle == "PHOTO" && !business.customQrPhotoPath.isNullOrBlank()) {
            val photoFile = File(business.customQrPhotoPath)
            if (photoFile.exists()) {
                val decoded = BitmapFactory.decodeFile(photoFile.absolutePath)
                if (decoded != null) {
                    val clip = Path().apply {
                        addRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), 42f, 42f, Path.Direction.CW)
                    }
                    canvas.save()
                    canvas.clipPath(clip)
                    canvas.drawBitmap(decoded, null, RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), paint)
                    // Soft dark scrim for readability
                    paint.color = Color.argb(145, 10, 16, 28)
                    canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), paint)
                    canvas.restore()
                }
            }
        }

        // Procedural luxury textures
        val texPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (tpl.id) {
            "carrara_marble", "champagne_silk" -> {
                texPaint.color = Color.argb(48, 197, 160, 89)
                texPaint.strokeWidth = 3f
                canvas.drawLine(0f, heightPx * 0.22f, widthPx * 0.65f, 0f, texPaint)
                canvas.drawLine(widthPx * 0.35f, heightPx.toFloat(), widthPx.toFloat(), heightPx * 0.62f, texPaint)
                texPaint.color = Color.argb(26, 100, 116, 139)
                texPaint.strokeWidth = 2f
                canvas.drawLine(0f, heightPx * 0.78f, widthPx * 0.55f, heightPx * 0.45f, texPaint)
            }
            "walnut_wood", "bronze_exec" -> {
                texPaint.color = Color.argb(28, 255, 224, 178)
                texPaint.strokeWidth = 1.6f
                var y = 30f
                while (y < heightPx) {
                    canvas.drawLine(0f, y, widthPx.toFloat(), y + 4f, texPaint)
                    y += 18f
                }
            }
            "carbon_cyan", "obsidian_gold" -> {
                texPaint.color = Color.argb(20, 255, 255, 255)
                texPaint.strokeWidth = 1.5f
                var x = -heightPx.toFloat()
                while (x < widthPx.toFloat() * 1.5f) {
                    canvas.drawLine(x, 0f, x + heightPx * 0.6f, heightPx.toFloat(), texPaint)
                    x += 22f
                }
            }
            "midnight_stars" -> {
                texPaint.color = Color.argb(115, 243, 198, 105)
                listOf(0.14f to 0.12f, 0.82f to 0.10f, 0.20f to 0.82f, 0.86f to 0.76f, 0.12f to 0.52f, 0.90f to 0.42f).forEach { (px, py) ->
                    canvas.drawCircle(widthPx * px, heightPx * py, 3.8f, texPaint)
                }
            }
        }

        // Frame styling
        val m = widthPx * 0.055f
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tpl.accent
            style = Paint.Style.STROKE
            strokeWidth = (widthPx * 0.008f).coerceAtLeast(2.5f)
        }
        when (tpl.frameStyle) {
            "DOUBLE", "DECO" -> {
                canvas.drawRoundRect(RectF(m, m, widthPx - m, heightPx - m), 28f, 28f, stroke)
                stroke.strokeWidth *= 0.55f
                canvas.drawRoundRect(RectF(m + 14f, m + 14f, widthPx - m - 14f, heightPx - m - 14f), 20f, 20f, stroke)
            }
            "ARCH" -> {
                val archPath = Path().apply {
                    val archTop = heightPx * 0.07f
                    addRoundRect(RectF(m, archTop, widthPx - m, heightPx - m), floatArrayOf(widthPx * 0.4f, widthPx * 0.4f, widthPx * 0.4f, widthPx * 0.4f, 20f, 20f, 20f, 20f), Path.Direction.CW)
                }
                canvas.drawPath(archPath, stroke)
            }
            "CORNER" -> {
                val l = widthPx * 0.11f
                canvas.drawLine(m, m, m + l, m, stroke); canvas.drawLine(m, m, m, m + l, stroke)
                canvas.drawLine(widthPx - m, m, widthPx - m - l, m, stroke); canvas.drawLine(widthPx - m, m, widthPx - m, m + l, stroke)
                canvas.drawLine(m, heightPx - m, m + l, heightPx - m, stroke); canvas.drawLine(m, heightPx - m, m, heightPx - m - l, stroke)
                canvas.drawLine(widthPx - m, heightPx - m, widthPx - m - l, heightPx - m, stroke); canvas.drawLine(widthPx - m, heightPx - m, widthPx - m, heightPx - m - l, stroke)
            }
            else -> {
                canvas.drawRoundRect(RectF(m, m, widthPx - m, heightPx - m), 26f, 26f, stroke)
            }
        }

        // Shop Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tpl.textColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = widthPx * 0.068f
        }
        val shopTitle = business.shopName.ifBlank { "DRIVEBILL PRO" }.uppercase().take(20)
        canvas.drawText(shopTitle, widthPx / 2f, heightPx * 0.19f, titlePaint)

        // QR white holder box
        val qrBoxSize = widthPx * 0.58f
        val qrLeft = (widthPx - qrBoxSize) / 2f
        val qrTop = heightPx * 0.27f
        val holderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.qrBg }
        canvas.drawRoundRect(RectF(qrLeft - 22f, qrTop - 22f, qrLeft + qrBoxSize + 22f, qrTop + qrBoxSize + 22f), 28f, 28f, holderPaint)

        val qrBmp = generateQrBitmap(qrPayload, qrBoxSize.toInt().coerceAtLeast(120), tpl.qrFg, tpl.qrBg)
        canvas.drawBitmap(qrBmp, qrLeft, qrTop, null)

        // Footer CTA
        val ctaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tpl.textColor
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = widthPx * 0.055f
        }
        canvas.drawText("SCAN TO PAY", widthPx / 2f, qrTop + qrBoxSize + heightPx * 0.11f, ctaPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tpl.accent
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = widthPx * 0.032f
        }
        val upiText = business.upiId.ifBlank { "UPI PAYMENTS ACCEPTED" }
        canvas.drawText(upiText, widthPx / 2f, qrTop + qrBoxSize + heightPx * 0.155f, subPaint)

        return bmp
    }

    fun renderBarcodeLabelBitmap(
        shopName: String,
        productName: String,
        skuCode: String,
        priceText: String,
        widthPx: Int = 600,
        heightPx: Int = 280
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(6f, 6f, widthPx - 6f, heightPx - 6f), 16f, 16f, border)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1220")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        textPaint.textSize = 24f
        canvas.drawText(shopName.ifBlank { "DRIVEBILL PRO" }.uppercase().take(24), widthPx / 2f, 40f, textPaint)

        textPaint.textSize = 26f
        canvas.drawText("${productName.ifBlank { "Item" }.take(20)}  ·  $priceText", widthPx / 2f, 76f, textPaint)

        val code = skuCode.ifBlank { "DB1001" }
        val bw = widthPx - 80
        val bh = 128
        val matrix = runCatching {
            MultiFormatWriter().encode(code, BarcodeFormat.CODE_128, bw, bh)
        }.getOrNull()
        if (matrix != null) {
            val barBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            for (x in 0 until bw) {
                for (y in 0 until bh) {
                    barBmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            canvas.drawBitmap(barBmp, 40f, 94f, null)
        }

        textPaint.typeface = Typeface.MONOSPACE
        textPaint.textSize = 22f
        canvas.drawText(code, widthPx / 2f, 250f, textPaint)
        return bmp
    }

    fun printBitmapDirectly(context: Context, jobName: String, bitmap: Bitmap) {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : android.print.PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = android.print.PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("No destination")
                    return
                }
                val pdf = android.graphics.pdf.PdfDocument()
                try {
                    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
                    val page = pdf.startPage(pageInfo)
                    page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                    pdf.finishPage(page)
                    java.io.FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                } finally {
                    pdf.close()
                }
            }
        }
        pm.print(jobName, adapter, PrintAttributes.Builder().build())
    }
}
