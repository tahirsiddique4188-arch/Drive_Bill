package com.drivebill.tahir.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.data.Invoice
import com.drivebill.tahir.pdf.BillRenderer
import com.drivebill.tahir.pdf.QrTemplates
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechPrimaryButton
import com.drivebill.tahir.ui.theme.FintechBorder
import com.drivebill.tahir.ui.theme.FintechCanvas
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechCyan
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechNavyDark
import java.io.File
import java.io.FileOutputStream

@Composable
fun ToolsScreen(
    business: BusinessProfile,
    latestInvoice: Invoice?,
    onBack: () -> Unit,
    onSaveQrDesign: (String) -> Unit,
    onPickCustomQrPhoto: () -> Unit
) {
    val context = LocalContext.current
    var selectedQrId by remember(business.qrStandeeDesignId) {
        mutableStateOf(business.qrStandeeDesignId.ifBlank { "obsidian_gold" })
    }
    var barcodeName by remember { mutableStateOf("Cotton Shirt") }
    var barcodeSku by remember { mutableStateOf("DB-1001") }
    var barcodePrice by remember { mutableStateOf("Rs 499") }

    val qrPayload = remember(business.upiId, business.shopName, business.paymentQrUrl) {
        when {
            business.upiId.isNotBlank() -> "upi://pay?pa=${business.upiId.trim()}&pn=${business.shopName.ifBlank { "Shop" }}"
            business.paymentQrUrl.isNotBlank() -> business.paymentQrUrl.trim()
            else -> "upi://pay?pa=merchant@upi&pn=${business.shopName.ifBlank { "DriveBill" }}"
        }
    }

    val barcodePreview = remember(business.shopName, barcodeName, barcodeSku, barcodePrice) {
        QrTemplates.renderBarcodeLabelBitmap(business.shopName, barcodeName, barcodeSku, barcodePrice)
    }

    val activeQrPoster = remember(business, qrPayload, selectedQrId) {
        QrTemplates.renderLuxuryQrPoster(business, qrPayload, selectedQrId, 720, 980)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = FintechInk)
            }
            Column {
                Text("Tools Studio", color = FintechInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Direct Print, Barcode & 24 Luxury QR Designs", color = FintechMuted, fontSize = 12.sp)
            }
        }

        // 1. Direct Printing Card
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DIRECT INVOICE PRINTING", color = FintechMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Print A4 GST invoices or 58mm/80mm receipts directly via Android Print Service (Wi-Fi / USB / Bluetooth).",
                    color = FintechInk,
                    fontSize = 12.5.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechPrimaryButton(
                        text = if (latestInvoice != null) "Print Latest Bill" else "Print Test Bill",
                        icon = Icons.Rounded.Print,
                        containerColor = FintechCobalt,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val inv = latestInvoice ?: Invoice(
                                number = "TEST-1001",
                                date = "Today",
                                customerName = "Sample Customer",
                                total = 499.0,
                                paid = 499.0
                            )
                            val tmp = File(context.cacheDir, "print_bill.png")
                            BillRenderer.generateHdImage(tmp, business, inv)
                            val bmp = android.graphics.BitmapFactory.decodeFile(tmp.absolutePath)
                            if (bmp != null) {
                                QrTemplates.printBitmapDirectly(context, "DriveBill_${inv.number}", bmp)
                            } else {
                                Toast.makeText(context, "Could not render bill", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        // 2. Barcode Label Generator Card
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("BARCODE LABEL GENERATOR (CODE 128)", color = FintechMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Image(
                    bitmap = barcodePreview.asImageBitmap(),
                    contentDescription = "Barcode Preview",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, FintechBorder, RoundedCornerShape(12.dp))
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = barcodeName, onValueChange = { barcodeName = it }, label = { Text("Item") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = barcodePrice, onValueChange = { barcodePrice = it }, label = { Text("Price") }, modifier = Modifier.weight(0.7f), singleLine = true)
                }
                OutlinedTextField(value = barcodeSku, onValueChange = { barcodeSku = it }, label = { Text("Barcode / SKU") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechPrimaryButton(
                        text = "Print Label",
                        icon = Icons.Rounded.Print,
                        containerColor = FintechCobalt,
                        modifier = Modifier.weight(1f),
                        onClick = { QrTemplates.printBitmapDirectly(context, "Barcode_${barcodeSku}", barcodePreview) }
                    )
                    FintechPrimaryButton(
                        text = "Share PNG",
                        icon = Icons.Rounded.Share,
                        containerColor = FintechNavyDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            runCatching {
                                val f = File(context.cacheDir, "barcode_${barcodeSku.replace(" ", "_")}.png")
                                FileOutputStream(f).use { barcodePreview.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Barcode Label"))
                            }
                        }
                    )
                }
            }
        }

        // 3. Luxury Payment QR Standee Studio (24 Designs + Custom Photo)
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LUXURY PAYMENT QR STUDIO (24 DESIGNS)", color = FintechMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Image(
                    bitmap = activeQrPoster.asImageBitmap(),
                    contentDescription = "Selected QR Standee",
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(0.73f)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(16.dp))
                        .border(2.dp, FintechCobalt, RoundedCornerShape(16.dp))
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechPrimaryButton(
                        text = "Set Default",
                        icon = Icons.Rounded.Save,
                        containerColor = FintechEmerald,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSaveQrDesign(selectedQrId)
                            Toast.makeText(context, "Default QR design saved!", Toast.LENGTH_SHORT).show()
                        }
                    )
                    FintechPrimaryButton(
                        text = "Print QR",
                        icon = Icons.Rounded.Print,
                        containerColor = FintechCobalt,
                        modifier = Modifier.weight(1f),
                        onClick = { QrTemplates.printBitmapDirectly(context, "PaymentQR_${business.shopName}", activeQrPoster) }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechPrimaryButton(
                        text = "My Photo BG",
                        icon = Icons.Rounded.PhotoCamera,
                        containerColor = FintechCyan,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedQrId = "custom_photo"
                            onPickCustomQrPhoto()
                        }
                    )
                    FintechPrimaryButton(
                        text = "Share QR",
                        icon = Icons.Rounded.Share,
                        containerColor = FintechNavyDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            runCatching {
                                val f = File(context.cacheDir, "payment_qr_standee.png")
                                FileOutputStream(f).use { activeQrPoster.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Payment QR"))
                            }
                        }
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text("Tap any design below (24 Luxury Templates)", color = FintechMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)

                val chunked = QrTemplates.all.chunked(3)
                chunked.forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { tpl ->
                            val isSelected = tpl.id == selectedQrId
                            val thumb = remember(business.shopName, business.customQrPhotoPath, tpl.id) {
                                QrTemplates.renderLuxuryQrPoster(business, qrPayload, tpl.id, 180, 245)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(if (isSelected) 2.5.dp else 1.dp, if (isSelected) FintechCobalt else FintechBorder, RoundedCornerShape(10.dp))
                                    .clickable { selectedQrId = tpl.id }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = tpl.name,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(0.73f).clip(RoundedCornerShape(8.dp))
                                    )
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = FintechEmerald,
                                            modifier = Modifier.size(18.dp).align(Alignment.TopEnd).padding(2.dp)
                                        )
                                    }
                                }
                                Text(tpl.name, color = FintechInk, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
