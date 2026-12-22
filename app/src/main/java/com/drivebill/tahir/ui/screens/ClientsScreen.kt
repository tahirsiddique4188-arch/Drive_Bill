package com.drivebill.tahir.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.drivebill.tahir.data.Customer
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechPrimaryButton
import com.drivebill.tahir.ui.components.StatusPill
import com.drivebill.tahir.ui.theme.FintechCanvas
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechRose
import com.drivebill.tahir.ui.theme.FintechSoftBlue
import com.drivebill.tahir.ui.theme.FintechSoftEmerald
import com.drivebill.tahir.ui.theme.FintechSoftRose

@Composable
fun ClientsScreen(
    db: DriveBillDatabase,
    onAddClient: (name: String, phone: String, address: String) -> Unit,
    onStartBillForClient: (Customer) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Regular Client Folders", color = FintechInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            StatusPill("${db.customers.size} Folders", FintechSoftBlue, FintechCobalt)
        }

        db.customers.forEach { c ->
            val due = db.invoices.filter { it.customerId == c.id }.sumOf { it.dueAmount }
            FintechCard(modifier = Modifier.clickable { onStartBillForClient(c) }) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("${c.phone} · /Regular_Clients/${c.folderName}", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    if (due > 0.01) {
                        StatusPill("Due ₹${"%.0f".format(due)}", FintechSoftRose, FintechRose)
                    } else {
                        StatusPill("Settled", FintechSoftEmerald, FintechEmerald)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        FintechPrimaryButton(
            text = "New Regular Client Folder",
            icon = Icons.Rounded.Add,
            containerColor = FintechEmerald,
            modifier = Modifier.fillMaxWidth(),
            onClick = { showAdd = true }
        )
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Create Client Folder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Client / Party Name") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp Number") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onAddClient(name.trim(), phone.trim(), address.trim())
                        name = ""; phone = ""; address = ""; showAdd = false
                    }
                }) { Text("Create Folder") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
