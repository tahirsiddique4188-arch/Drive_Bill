package com.drivebill.tahir.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.data.PendingPayment
import com.drivebill.tahir.data.SubscriptionPlan
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.payment.UpiAndWhatsAppHelper
import com.drivebill.tahir.ui.components.DynamicSupportFooterBar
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
import com.drivebill.tahir.ui.theme.FintechSurface

@Composable
fun SubscriptionScreen(
    userEmail: String,
    plans: List<SubscriptionPlan>,
    selectedPlan: SubscriptionPlan?,
    activeOrder: PendingPayment?,
    supportConfig: SupportConfig,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onGenerateQr: (SubscriptionPlan) -> Unit,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FintechHeroCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("DRIVEBILL PRO", color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(userEmail, color = Color(0xFFCBD5E1), fontSize = 11.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text("Choose Your Plan", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Select any plan below to generate your Dynamic UPI QR. Plan unlocks automatically right after payment.",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp
            )
        }

        plans.forEach { plan ->
            val isSelected = selectedPlan?.id == plan.id
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectPlan(plan) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) FintechSoftBlue else FintechSurface,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) FintechCobalt else FintechBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(plan.name, color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            if (plan.badge.isNotBlank()) {
                                StatusPill(plan.badge, FintechSoftEmerald, FintechEmerald)
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text("${plan.durationDays} Days · ${plan.description}", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Text("₹${plan.priceInr}", color = FintechCobalt, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (selectedPlan != null && activeOrder == null) {
            FintechPrimaryButton(
                text = "Generate Dynamic QR for ${selectedPlan.name}",
                icon = Icons.Rounded.QrCode2,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onGenerateQr(selectedPlan) }
            )
        }

        if (activeOrder != null) {
            FintechCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusPill("Waiting for Auto-Verify · ${activeOrder.orderId}", FintechSoftEmerald, FintechEmerald)
                    Spacer(Modifier.height(10.dp))
                    if (supportConfig.adminUpiId.isBlank()) {
                        Text(
                            "Admin UPI ID is not configured yet. Please contact support below.",
                            color = FintechRose,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        val upiUri = remember(activeOrder.orderId, supportConfig.adminUpiId) {
                            UpiAndWhatsAppHelper.buildDynamicUpiUri(
                                upiId = supportConfig.adminUpiId,
                                merchantName = supportConfig.adminMerchantName,
                                amount = activeOrder.uniqueAmount,
                                note = "DB ${activeOrder.orderId}"
                            )
                        }
                        val qrBmp = remember(upiUri) { UpiAndWhatsAppHelper.generateQrBitmap(upiUri, 500) }
                        Image(
                            bitmap = qrBmp.asImageBitmap(),
                            contentDescription = "Dynamic Plan QR",
                            modifier = Modifier.size(210.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Pay Exact Amount: ₹${"%.2f".format(activeOrder.uniqueAmount)}",
                            color = FintechInk,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "Scan with GPay, PhonePe, or Paytm. Your ${activeOrder.planName} activates automatically.",
                            color = FintechMuted,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FintechPrimaryButton(
                        text = "I Have Paid · Check Activation",
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = FintechEmerald,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onRefreshStatus
                    )
                }
            }
        }

        DynamicSupportFooterBar(support = supportConfig)

        FintechOutlineButton(
            text = "Refresh Plan / Switch Google Account",
            icon = Icons.Rounded.Refresh,
            modifier = Modifier.fillMaxWidth(),
            onClick = onSignOut
        )
    }
}
