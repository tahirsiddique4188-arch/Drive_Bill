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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.data.Customer
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.Invoice
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechHeroCard
import com.drivebill.tahir.ui.components.FintechOutlineButton
import com.drivebill.tahir.ui.components.FintechPrimaryButton
import com.drivebill.tahir.ui.components.StatusPill
import com.drivebill.tahir.ui.theme.FintechBorder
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
    onEditClient: (customer: Customer, newName: String, newPhone: String, newAddress: String) -> Unit,
    onDeleteClient: (customer: Customer) -> Unit,
    onStartBillForClient: (Customer) -> Unit,
    onEditBill: (Invoice) -> Unit,
    onDeleteBill: (Invoice) -> Unit,
    onReSendBill: (Invoice, String) -> Unit,
    onMarkBillPaid: (Invoice) -> Unit,
    onSendDueReminder: (Customer) -> Unit,
    onSendAllDueReminders: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<Customer?>(null) }
    var deletingClient by remember { mutableStateOf<Customer?>(null) }
    var viewingClientId by remember { mutableStateOf<String?>(null) }
    var viewingInvoice by remember { mutableStateOf<Invoice?>(null) }
    var deletingInvoice by remember { mutableStateOf<Invoice?>(null) }

    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    val activeClient = viewingClientId?.let { id -> db.customers.firstOrNull { it.id == id } }

    if (activeClient != null) {
        // Vyapar-style Party Ledger Screen for selected client
        val clientBills = db.invoices.filter { it.customerId == activeClient.id }.sortedByDescending { it.createdAtMillis }
        val totalBilled = clientBills.sumOf { it.total }
        val totalPaid = clientBills.sumOf { it.paid }
        val totalDue = clientBills.sumOf { it.dueAmount }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FintechCanvas)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = { viewingClientId = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = FintechInk)
                    }
                    Column {
                        Text(activeClient.name, color = FintechInk, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${activeClient.phone.ifBlank { "No phone" }} · /Regular_Clients/${activeClient.folderName}", color = FintechMuted, fontSize = 11.sp)
                    }
                }
                Row {
                    IconButton(onClick = {
                        name = activeClient.name; phone = activeClient.phone; address = activeClient.address
                        editingClient = activeClient
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Client", tint = FintechCobalt)
                    }
                    IconButton(onClick = { deletingClient = activeClient }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Client", tint = FintechRose)
                    }
                }
            }

            FintechHeroCard {
                Text("PARTY LEDGER SUMMARY", color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("₹${"%,.2f".format(totalBilled)}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Bills", color = Color(0xFF93C5FD), fontSize = 11.sp)
                        Text("${clientBills.size}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Received", color = Color(0xFF93C5FD), fontSize = 11.sp)
                        Text("₹${"%,.0f".format(totalPaid)}", color = Color(0xFF34D399), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pending Due", color = Color(0xFF93C5FD), fontSize = 11.sp)
                        Text("₹${"%,.0f".format(totalDue)}", color = if (totalDue > 0.01) Color(0xFFFDA4AF) else Color(0xFF34D399), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (totalDue > 0.01 && activeClient.phone.isNotBlank()) {
                FintechOutlineButton(
                    text = "Send Due Reminder on WhatsApp (₹${"%.0f".format(totalDue)})",
                    icon = Icons.Rounded.Send,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSendDueReminder(activeClient) }
                )
            }

            FintechPrimaryButton(
                text = "Create New Bill for ${activeClient.name}",
                icon = Icons.Rounded.Add,
                containerColor = FintechEmerald,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onStartBillForClient(activeClient) }
            )

            Text("All Bills (${clientBills.size})", color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)

            if (clientBills.isEmpty()) {
                FintechCard {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("No bills for this client yet.", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Tap Create New Bill above to generate their first invoice.", color = FintechMuted, fontSize = 12.sp)
                    }
                }
            } else {
                clientBills.forEach { inv ->
                    FintechCard(modifier = Modifier.clickable { viewingInvoice = inv }) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${inv.number} · ${inv.date}", color = FintechInk, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                                    Text("${inv.items.size} items · Tap to view full bill", color = FintechMuted, fontSize = 11.5.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("₹${"%,.2f".format(inv.total)}", color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                    if (inv.dueAmount <= 0.01) {
                                        StatusPill("Paid (${inv.payMode})", FintechSoftEmerald, FintechEmerald)
                                    } else {
                                        StatusPill("Due ₹${"%.0f".format(inv.dueAmount)}", FintechSoftRose, FintechRose)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Main Clients Folder List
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

            val sevenDaysMs = 7L * 86_400_000L
            val nowMs = System.currentTimeMillis()
            val reminderTargets = db.customers.filter { c ->
                val d = db.invoices.filter { it.customerId == c.id }.sumOf { it.dueAmount }
                d > 0.01 && c.phone.isNotBlank() && (nowMs - c.lastReminderMillis) >= sevenDaysMs
            }
            if (reminderTargets.isNotEmpty()) {
                FintechCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("7-Day Due Reminders Ready", color = FintechRose, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            StatusPill("${reminderTargets.size} Clients", FintechSoftRose, FintechRose)
                        }
                        Text(
                            "Auto-sends WhatsApp due reminders one by one using Accessibility Auto-Send.",
                            color = FintechMuted,
                            fontSize = 11.5.sp
                        )
                        FintechPrimaryButton(
                            text = "Send All ${reminderTargets.size} Reminders Now",
                            icon = Icons.Rounded.Send,
                            containerColor = FintechCobalt,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onSendAllDueReminders
                        )
                    }
                }
            }

            if (db.customers.isEmpty()) {
                FintechCard {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("No clients added yet", color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Add your first regular client below to create their dedicated Google Drive folder & ledger.", color = FintechMuted, fontSize = 12.sp)
                    }
                }
            } else {
                db.customers.forEach { c ->
                    val clientBills = db.invoices.filter { it.customerId == c.id }
                    val due = clientBills.sumOf { it.dueAmount }
                    val billed = clientBills.sumOf { it.total }
                    FintechCard(modifier = Modifier.clickable { viewingClientId = c.id }) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text("${clientBills.size} bills · Total ₹${"%,.0f".format(billed)} · Tap to open ledger", color = FintechMuted, fontSize = 11.5.sp)
                                }
                                if (due > 0.01) {
                                    StatusPill("Due ₹${"%.0f".format(due)}", FintechSoftRose, FintechRose)
                                } else {
                                    StatusPill("Settled", FintechSoftEmerald, FintechEmerald)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { viewingClientId = c.id }) {
                                    Text("View Bills (${clientBills.size})", color = FintechCobalt, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                TextButton(onClick = { onStartBillForClient(c) }) {
                                    Text("+ Bill", color = FintechEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                IconButton(onClick = {
                                    name = c.name; phone = c.phone; address = c.address
                                    editingClient = c
                                }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Client", tint = FintechCobalt, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deletingClient = c }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Client", tint = FintechRose, modifier = Modifier.size(18.dp))
                                }
                            }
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
                onClick = { name = ""; phone = ""; address = ""; showAdd = true }
            )
        }
    }

    // Full Vyapar-style Invoice Detail Preview Dialog
    viewingInvoice?.let { inv ->
        val freshInv = db.invoices.firstOrNull { it.id == inv.id } ?: inv
        AlertDialog(
            onDismissRequest = { viewingInvoice = null },
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(freshInv.number, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    if (freshInv.dueAmount <= 0.01) {
                        StatusPill("PAID (${freshInv.payMode})", FintechSoftEmerald, FintechEmerald)
                    } else {
                        StatusPill("DUE ₹${"%.0f".format(freshInv.dueAmount)}", FintechSoftRose, FintechRose)
                    }
                }
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Client: ${freshInv.customerName}", fontWeight = FontWeight.Bold, color = FintechInk, fontSize = 13.5.sp)
                    Text("Date: ${freshInv.date} · Folder: ${freshInv.folderPath}", color = FintechMuted, fontSize = 11.5.sp)
                    if (freshInv.customerPhone.isNotBlank()) {
                        Text("WhatsApp: ${freshInv.customerPhone}", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    HorizontalDivider(color = FintechBorder)
                    freshInv.items.forEachIndexed { idx, item ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${item.name}", color = FintechInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${item.qty} ${item.unit} × ₹${"%.2f".format(item.sellingPrice)}", color = FintechMuted, fontSize = 11.5.sp)
                            }
                            Text("₹${"%.2f".format(item.sellingPrice * item.qty)}", color = FintechInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(color = FintechBorder)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", color = FintechMuted, fontSize = 12.5.sp)
                        Text("₹${"%.2f".format(freshInv.subtotal)}", color = FintechInk, fontSize = 12.5.sp)
                    }
                    if (freshInv.isGstBill && freshInv.gstAmount > 0.0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GST (CGST + SGST)", color = FintechMuted, fontSize = 12.5.sp)
                            Text("₹${"%.2f".format(freshInv.gstAmount)}", color = FintechInk, fontSize = 12.5.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grand Total", color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text("₹${"%,.2f".format(freshInv.total)}", color = FintechCobalt, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    if (freshInv.dueAmount > 0.01) {
                        FintechPrimaryButton(
                            text = "Mark Paid (Cash)",
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = FintechEmerald,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onMarkBillPaid(freshInv) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FintechOutlineButton(
                            text = "Image",
                            icon = Icons.Rounded.Send,
                            modifier = Modifier.weight(1f),
                            onClick = { onReSendBill(freshInv, "IMAGE") }
                        )
                        FintechOutlineButton(
                            text = "PDF",
                            icon = Icons.Rounded.Send,
                            modifier = Modifier.weight(1f),
                            onClick = { onReSendBill(freshInv, "PDF") }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = {
                            viewingInvoice = null
                            onEditBill(freshInv)
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = FintechCobalt)
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Bill", color = FintechCobalt, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            viewingInvoice = null
                            deletingInvoice = freshInv
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = FintechRose)
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = FintechRose, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingInvoice = null }) { Text("Close") }
            }
        )
    }

    deletingInvoice?.let { inv ->
        AlertDialog(
            onDismissRequest = { deletingInvoice = null },
            title = { Text("Delete Invoice ${inv.number}?", fontWeight = FontWeight.Bold) },
            text = { Text("This deletes ${inv.number} from both this app and your Google Drive folder (${inv.folderPath}).") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBill(inv)
                    deletingInvoice = null
                }) { Text("Delete from App & Drive", color = FintechRose, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingInvoice = null }) { Text("Cancel") } }
        )
    }

    if (showAdd || editingClient != null) {
        val isEdit = editingClient != null
        AlertDialog(
            onDismissRequest = { showAdd = false; editingClient = null },
            title = { Text(if (isEdit) "Edit Client & Drive Folder" else "Create Client Folder", fontWeight = FontWeight.Bold) },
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
                        val target = editingClient
                        if (target != null) {
                            onEditClient(target, name.trim(), phone.trim(), address.trim())
                        } else {
                            onAddClient(name.trim(), phone.trim(), address.trim())
                        }
                        name = ""; phone = ""; address = ""; showAdd = false; editingClient = null
                    }
                }) { Text(if (isEdit) "Save Changes" else "Create Folder") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; editingClient = null }) { Text("Cancel") } }
        )
    }

    deletingClient?.let { c ->
        AlertDialog(
            onDismissRequest = { deletingClient = null },
            title = { Text("Delete ${c.name}?", fontWeight = FontWeight.Bold) },
            text = { Text("This will delete ${c.name}, all their bills, and their entire Google Drive folder (/Regular_Clients/${c.folderName}).") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteClient(c)
                    if (viewingClientId == c.id) viewingClientId = null
                    deletingClient = null
                }) { Text("Delete Client & Drive Folder", color = FintechRose, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingClient = null }) { Text("Cancel") } }
        )
    }
}
