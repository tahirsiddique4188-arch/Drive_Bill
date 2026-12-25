package com.drivebill.tahir.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.Product
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechOutlineButton
import com.drivebill.tahir.ui.components.FintechPrimaryButton
import com.drivebill.tahir.ui.components.StatusPill
import com.drivebill.tahir.ui.theme.FintechCanvas
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechSoftBlue
import com.drivebill.tahir.ui.theme.FintechSoftEmerald

@Composable
fun StockScreen(
    db: DriveBillDatabase,
    onAddProduct: (Product) -> Unit,
    onOneClickSell: (Product) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var buy by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("10") }
    var gst by remember { mutableStateOf("12") }

    val stockValue = db.products.sumOf { it.purchasePrice * it.stock }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Inventory Stock", color = FintechInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            StatusPill("Value ₹${"%,.0f".format(stockValue)}", FintechSoftEmerald, FintechEmerald)
        }

        db.products.forEach { p ->
            FintechCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Buy ₹${"%.0f".format(p.purchasePrice)} · Sell ₹${"%.0f".format(p.sellingPrice)} · GST ${p.gstRate.toInt()}%", color = FintechMuted, fontSize = 11.5.sp)
                        }
                        StatusPill("${p.stock} ${p.unit}", FintechSoftBlue, FintechCobalt)
                    }
                    FintechOutlineButton(
                        text = "1-Click Walk-In Sell & Send PDF",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOneClickSell(p) }
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        FintechPrimaryButton(
            text = "Add Stock Item",
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
            onClick = { showAdd = true }
        )
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Stock Product", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description (Optional)") }, singleLine = true)
                    OutlinedTextField(value = buy, onValueChange = { buy = it }, label = { Text("Purchase Price") }, singleLine = true)
                    OutlinedTextField(value = sell, onValueChange = { sell = it }, label = { Text("Selling Price") }, singleLine = true)
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Stock Qty") }, singleLine = true)
                    OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val s = sell.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank() && s > 0) {
                        onAddProduct(
                            Product(
                                id = "prod_${System.currentTimeMillis()}",
                                name = name.trim(),
                                description = desc.trim(),
                                purchasePrice = buy.toDoubleOrNull() ?: 0.0,
                                sellingPrice = s,
                                stock = qty.toIntOrNull() ?: 1,
                                gstRate = gst.toDoubleOrNull() ?: 12.0
                            )
                        )
                        name = ""; desc = ""; buy = ""; sell = ""; showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
