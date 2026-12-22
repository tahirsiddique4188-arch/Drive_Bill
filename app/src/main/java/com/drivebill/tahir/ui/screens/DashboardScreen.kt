package com.drivebill.tahir.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.R
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.UserSubscription
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechHeroCard
import com.drivebill.tahir.ui.components.StatusPill
import com.drivebill.tahir.ui.theme.FintechBorder
import com.drivebill.tahir.ui.theme.FintechCanvas
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechCyan
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechNavyDark
import com.drivebill.tahir.ui.theme.FintechRose
import com.drivebill.tahir.ui.theme.FintechSoftEmerald
import com.drivebill.tahir.ui.theme.FintechSoftRose
import com.drivebill.tahir.ui.theme.FintechSurface

@Composable
fun DashboardScreen(
    db: DriveBillDatabase,
    subscription: UserSubscription,
    syncStatus: String,
    onOpenWalkInBill: () -> Unit,
    onOpenClientBill: () -> Unit,
    onOpenStock: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val totalSold = db.invoices.sumOf { it.total }
    val totalDue = db.invoices.sumOf { it.dueAmount }
    val dueCount = db.invoices.count { it.dueAmount > 0.01 }
    val stockWorth = db.products.sumOf { it.purchasePrice * it.stock }
    val netProfit = db.invoices.sumOf { inv ->
        inv.items.sumOf { (it.sellingPrice - it.purchasePrice) * it.qty }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top App Bar matching approved Screen 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_drivebill_logo),
                    contentDescription = "DriveBill",
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Text("DriveBill", color = FintechInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(syncStatus, FintechSoftEmerald, FintechEmerald)
                StatusPill(subscription.planName.ifBlank { "PRO" }.take(10), FintechNavyDark, Color.White)
            }
        }

        // Flagship Sapphire Hero Card
        FintechHeroCard {
            Text("TOTAL SALES", color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("₹${"%,.2f".format(totalSold)}", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Stock Worth", color = Color(0xFF93C5FD), fontSize = 11.sp)
                    Text("₹${"%,.0f".format(stockWorth)}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Net Profit", color = Color(0xFF93C5FD), fontSize = 11.sp)
                    Text("₹${"%,.0f".format(netProfit)}", color = Color(0xFF34D399), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Pending Dues Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(FintechSurface)
                .border(1.dp, FintechBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenClientBill)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(4.dp).height(26.dp).clip(RoundedCornerShape(2.dp)).background(FintechRose))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Pending Dues · ₹${"%,.0f".format(totalDue)}", color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Text("$dueCount pending invoices", color = FintechMuted, fontSize = 11.sp)
                }
            }
            StatusPill("Collect", FintechNavyDark, Color.White)
        }

        // 2x2 Quick Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionTile("Walk-In Bill", "Direct Folder", Icons.Rounded.Folder, FintechCobalt, Modifier.weight(1f), onOpenWalkInBill)
            QuickActionTile("Client Bill", "Party Folders", Icons.Rounded.FolderShared, FintechCyan, Modifier.weight(1f), onOpenClientBill)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionTile("Stock & 1-Click", "${db.products.size} Items", Icons.Rounded.Inventory2, Color(0xFF0284C7), Modifier.weight(1f), onOpenStock)
            QuickActionTile("UPI Listener", "Settings & OTA", Icons.Rounded.Bolt, FintechEmerald, Modifier.weight(1f), onOpenSettings)
        }

        // Recent Invoices
        FintechCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Recent Invoices", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                db.invoices.takeLast(5).reversed().forEachIndexed { idx, inv ->
                    if (idx > 0) HorizontalDivider(color = FintechBorder, modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(inv.customerName, color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("${inv.folderPath} · ${inv.number}", color = FintechMuted, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("₹${"%,.0f".format(inv.total)}", color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            if (inv.dueAmount <= 0.01) {
                                StatusPill("Paid ${inv.payMode}", FintechSoftEmerald, FintechEmerald)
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

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(FintechSurface)
            .border(1.dp, FintechBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = FintechInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = FintechMuted, fontSize = 11.sp)
        }
    }
}
