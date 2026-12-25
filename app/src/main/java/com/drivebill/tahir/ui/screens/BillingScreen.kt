package com.drivebill.tahir.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.data.Customer
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.Invoice
import com.drivebill.tahir.data.InvoiceLineItem
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechOutlineButton
import com.drivebill.tahir.ui.components.FintechPrimaryButton
import com.drivebill.tahir.ui.components.StatusPill
import com.drivebill.tahir.ui.theme.FintechBorder
import com.drivebill.tahir.ui.theme.FintechCanvas
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechNavyDark
import com.drivebill.tahir.ui.theme.FintechRose
import com.drivebill.tahir.ui.theme.FintechSoftBlue
import com.drivebill.tahir.ui.theme.FintechSurface

@Composable
fun BillingScreen(
    db: DriveBillDatabase,
    preselectedCustomer: Customer?,
    editingInvoice: Invoice?,
    onCancelEdit: () -> Unit,
    onCreateAndSendBill: (
        isWalkIn: Boolean,
        customer: Customer?,
        walkInName: String,
        walkInPhone: String,
        items: List<InvoiceLineItem>,
        isGst: Boolean,
        branded: Boolean,
        format: String,
        payMode: String,
        editingInvoice: Invoice?
    ) -> Unit
) {
    var selectedCustomer by remember(preselectedCustomer, editingInvoice) {
        mutableStateOf(
            if (editingInvoice != null && !editingInvoice.isWalkIn) {
                db.customers.firstOrNull { it.id == editingInvoice.customerId }
            } else preselectedCustomer
        )
    }
    var isWalkIn by remember(preselectedCustomer, editingInvoice) {
        mutableStateOf(editingInvoice?.isWalkIn ?: (preselectedCustomer == null))
    }
    var walkInName by remember(editingInvoice) { mutableStateOf(editingInvoice?.customerName ?: "Walk-In Customer") }
    var walkInPhone by remember(editingInvoice) { mutableStateOf(editingInvoice?.customerPhone ?: "") }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showCustomItemDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customQty by remember { mutableStateOf("1") }
    var customPrice by remember { mutableStateOf("") }
    var customUnit by remember { mutableStateOf("Pcs") }

    val cart = remember { mutableStateListOf<InvoiceLineItem>() }
    LaunchedEffect(editingInvoice?.id) {
        cart.clear()
        if (editingInvoice != null) {
            cart.addAll(editingInvoice.items)
        }
    }

    var brandedStyle by remember(editingInvoice) { mutableStateOf(editingInvoice?.brandedStyle ?: db.business.brandedBillDefault) }
    var billFormat by remember { mutableStateOf(db.business.defaultBillFormat) }
    var isGst by remember(editingInvoice) { mutableStateOf(editingInvoice?.isGstBill ?: db.business.gstEnabledByDefault) }
    var payMode by remember(editingInvoice) { mutableStateOf(editingInvoice?.payMode ?: "UPI") }

    val subtotal = cart.sumOf { it.sellingPrice * it.qty }
    val gstAmt = if (isGst) cart.sumOf { (it.sellingPrice * it.qty) * (it.gstRate / 100.0) } else 0.0
    val grandTotal = subtotal + gstAmt

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (editingInvoice != null) "Edit Invoice" else "New Invoice", color = FintechInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (editingInvoice != null) {
                    TextButton(onClick = onCancelEdit) { Text("Cancel", color = FintechRose, fontWeight = FontWeight.Bold) }
                }
                StatusPill(
                    editingInvoice?.number ?: "#${db.business.invoicePrefix}${db.business.nextInvoiceNumber}",
                    FintechSoftBlue,
                    FintechCobalt
                )
            }
        }

        // Selected Client Folder Card
        FintechCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFolderDialog = true }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = FintechCobalt, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.padding(9.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            if (isWalkIn) "Walk-In Direct Bill" else (selectedCustomer?.name ?: "Select Client"),
                            color = FintechInk,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            if (isWalkIn) "/WalkIn_Direct_Bills" else "/Regular_Clients/${selectedCustomer?.folderName ?: ""}",
                            FintechSoftBlue,
                            FintechCobalt
                        )
                    }
                }
                Text("Change >", color = FintechCobalt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (isWalkIn) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = walkInName, onValueChange = { walkInName = it }, label = { Text("Customer Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = walkInPhone, onValueChange = { walkInPhone = it }, label = { Text("WhatsApp Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            }
        }

        // Bill Items Card
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Bill Items", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${cart.size} Items", color = FintechMuted, fontSize = 12.sp)
                }
                if (cart.isEmpty()) {
                    Text("Tap Add Product below to add items to this bill.", color = FintechMuted, fontSize = 12.sp)
                } else {
                    cart.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(color = FintechBorder)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("GST ${item.gstRate.toInt()}% · ₹${"%.0f".format(item.sellingPrice)}/${item.unit}", color = FintechMuted, fontSize = 11.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    if (item.qty > 1) cart[i] = item.copy(qty = item.qty - 1) else cart.removeAt(i)
                                }) { Text("-", fontWeight = FontWeight.Bold) }
                                Text("${item.qty}", fontWeight = FontWeight.Bold, color = FintechInk)
                                TextButton(onClick = { cart[i] = item.copy(qty = item.qty + 1) }) { Text("+", fontWeight = FontWeight.Bold) }
                                Text("₹${"%.0f".format(item.sellingPrice * item.qty)}", color = FintechInk, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                FintechOutlineButton(
                    text = "Add Product from Stock",
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showAddProductDialog = true }
                )
                FintechOutlineButton(
                    text = "Add Custom Item (No Stock)",
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        customName = ""
                        customQty = "1"
                        customPrice = ""
                        customUnit = "Pcs"
                        showCustomItemDialog = true
                    }
                )
            }
        }

        // Bill Format Selector
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bill Format & Tax", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TogglePill("Branded HD", brandedStyle, FintechNavyDark, Modifier.weight(1f)) { brandedStyle = true }
                    TogglePill("White Bill", !brandedStyle, FintechNavyDark, Modifier.weight(1f)) { brandedStyle = false }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TogglePill("HD Image", billFormat == "IMAGE", FintechCobalt, Modifier.weight(1f)) { billFormat = "IMAGE" }
                    TogglePill("PDF Bill", billFormat == "PDF", FintechCobalt, Modifier.weight(1f)) { billFormat = "PDF" }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TogglePill("GST Invoice", isGst, FintechEmerald, Modifier.weight(1f)) { isGst = true }
                    TogglePill("Non-GST", !isGst, FintechEmerald, Modifier.weight(1f)) { isGst = false }
                }
            }
        }

        // Summary & Payment
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Subtotal", color = FintechMuted, fontSize = 13.sp)
                    Text("₹${"%.2f".format(subtotal)}", color = FintechInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (isGst) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("GST (CGST + SGST)", color = FintechMuted, fontSize = 13.sp)
                        Text("₹${"%.2f".format(gstAmt)}", color = FintechInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = FintechBorder)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Grand Total", color = FintechInk, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text("₹${"%.2f".format(grandTotal)}", color = FintechNavyDark, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("UPI", "Cash", "Due").forEach { m ->
                        TogglePill(m, payMode == m, FintechCobalt, Modifier.weight(1f)) { payMode = m }
                    }
                }
            }
        }

        FintechPrimaryButton(
            text = if (editingInvoice != null) "Update & Send $billFormat to WhatsApp" else "Save & Auto-Send $billFormat to WhatsApp",
            icon = Icons.Rounded.Send,
            containerColor = FintechEmerald,
            enabled = cart.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onCreateAndSendBill(isWalkIn, selectedCustomer, walkInName, walkInPhone, cart.toList(), isGst, brandedStyle, billFormat, payMode, editingInvoice)
                cart.clear()
            }
        )
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Select Client Folder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable {
                            isWalkIn = true; selectedCustomer = null; showFolderDialog = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = FintechSoftBlue
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Walk-In Direct Bill", fontWeight = FontWeight.Bold, color = FintechCobalt)
                            Text("/WalkIn_Direct_Bills", fontSize = 11.sp, color = FintechMuted)
                        }
                    }
                    db.customers.forEach { c ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                isWalkIn = false; selectedCustomer = c; showFolderDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, FintechBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(c.name, fontWeight = FontWeight.Bold, color = FintechInk)
                                Text("/Regular_Clients/${c.folderName} · ${c.phone}", fontSize = 11.sp, color = FintechMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFolderDialog = false }) { Text("Close") } }
        )
    }

    if (showAddProductDialog) {
        AlertDialog(
            onDismissRequest = { showAddProductDialog = false },
            title = { Text("Add Product", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    db.products.forEach { p ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val existingIdx = cart.indexOfFirst { it.productId == p.id }
                                if (existingIdx >= 0) {
                                    cart[existingIdx] = cart[existingIdx].copy(qty = cart[existingIdx].qty + 1)
                                } else {
                                    cart.add(InvoiceLineItem(p.id, p.name, p.description, p.unit, 1, p.purchasePrice, p.sellingPrice, p.gstRate))
                                }
                                showAddProductDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, FintechBorder)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(p.name, fontWeight = FontWeight.Bold, color = FintechInk)
                                    Text("Stock: ${p.stock} ${p.unit}", fontSize = 11.sp, color = FintechMuted)
                                }
                                Text("₹${"%.0f".format(p.sellingPrice)}", fontWeight = FontWeight.Bold, color = FintechCobalt)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddProductDialog = false }) { Text("Done") } }
        )
    }

    if (showCustomItemDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCustomItemDialog = false },
            title = { Text("Add Custom Item (No Stock)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = customQty, onValueChange = { customQty = it.filter { ch -> ch.isDigit() } }, label = { Text("Qty") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = customUnit, onValueChange = { customUnit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = customPrice, onValueChange = { customPrice = it }, label = { Text("Price (Per Unit Rs)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val priceVal = customPrice.toDoubleOrNull() ?: 0.0
                    val qtyVal = customQty.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    if (customName.isNotBlank() && priceVal > 0.0) {
                        cart.add(
                            InvoiceLineItem(
                                productId = "",
                                name = customName.trim(),
                                description = "",
                                unit = customUnit.trim().ifBlank { "Pcs" },
                                qty = qtyVal,
                                purchasePrice = 0.0,
                                sellingPrice = priceVal,
                                gstRate = if (isGst) 12.0 else 0.0
                            )
                        )
                        showCustomItemDialog = false
                    }
                }) { Text("Add to Bill", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomItemDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TogglePill(text: String, selected: Boolean, activeColor: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeColor else FintechSurface,
        border = BorderStroke(1.dp, if (selected) activeColor else FintechBorder)
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else FintechMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
