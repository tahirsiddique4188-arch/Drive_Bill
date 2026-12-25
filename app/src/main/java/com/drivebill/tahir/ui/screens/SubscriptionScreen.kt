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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.data.PendingPayment
import com.drivebill.tahir.data.SubscriptionPlan
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.data.UserSubscription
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
    subscription: UserSubscription,
    plans: List<SubscriptionPlan>,
    selectedPlan: SubscriptionPlan?,
    activeOrder: PendingPayment?,
    supportConfig: SupportConfig,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onGenerateQr: (SubscriptionPlan) -> Unit,
    onStartFreeTrial: () -> Unit,
    onApplyReferral: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var refInput by remember { mutableStateOf("") }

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
                "Start your Free Trial or pay via UPI app / Dynamic QR. Plan unlocks automatically after payment.",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp
            )
        }

        // 7-Day Free Trial Banner (if eligible)
        val trialDays = supportConfig.freeTrialDays.coerceAtLeast(7)
        if (!subscription.trialUsed) {
            FintechCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$trialDays-Day Free Trial", color = FintechInk, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Test full Google Drive billing & WhatsApp send free", color = FintechMuted, fontSize = 11.5.sp)
                        }
                        StatusPill("FREE", FintechSoftEmerald, FintechEmerald)
                    }
                    FintechPrimaryButton(
                        text = "Start $trialDays-Day Free Trial Now",
                        icon = Icons.Rounded.Star,
                        containerColor = FintechEmerald,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onStartFreeTrial
                    )
                }
            }
        }

        plans.forEach { plan ->
            val isSelected = selectedPlan?.id == plan.id
            val durationText = if (plan.isLifetimePlan) "Lifetime Validity" else "${plan.durationDays} Days"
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
                        Text("$durationText · ${plan.description}", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Text("₹${plan.priceInr}", color = FintechCobalt, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (selectedPlan != null && activeOrder == null) {
            FintechPrimaryButton(
                text = "Pay ₹${selectedPlan.priceInr} · ${selectedPlan.name}",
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
                                note = "DriveBill ${activeOrder.orderId}",
                                transactionRef = activeOrder.orderId
                            )
                        }
                        val qrBmp = remember(upiUri) { UpiAndWhatsAppHelper.generateQrBitmap(upiUri, 500) }
                        Image(
                            bitmap = qrBmp.asImageBitmap(),
                            contentDescription = "Dynamic Plan QR",
                            modifier = Modifier.size(200.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Pay Exact Amount: ₹${"%.2f".format(activeOrder.uniqueAmount)}",
                            color = FintechInk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "UPI ID: ${supportConfig.adminUpiId}",
                            color = FintechMuted,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        FintechPrimaryButton(
                            text = "Pay ₹${"%.2f".format(activeOrder.uniqueAmount)} via UPI App",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            containerColor = FintechCobalt,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { UpiAndWhatsAppHelper.launchUpiApp(context, upiUri) }
                        )
                        Spacer(Modifier.height(8.dp))
                        FintechOutlineButton(
                            text = "Copy UPI ID (${supportConfig.adminUpiId})",
                            icon = Icons.Rounded.ContentCopy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { UpiAndWhatsAppHelper.copyToClipboard(context, "UPI ID", supportConfig.adminUpiId) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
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

        // Referral Code Card
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Refer & Earn Free Lifetime", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (subscription.referralCode.isNotBlank()) {
                        StatusPill(subscription.referralCode, FintechSoftBlue, FintechCobalt)
                    }
                }
                Text(
                    "Invite ${supportConfig.referralTargetActive} active users or ${supportConfig.referralTargetPaid} paid users to unlock Lifetime Free! (${subscription.verifiedReferrals} verified · ${subscription.paidReferrals} paid)",
                    color = FintechMuted,
                    fontSize = 11.5.sp
                )
                if (subscription.referredByCode.isBlank()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = refInput,
                            onValueChange = { refInput = it.uppercase() },
                            label = { Text("Friend's Referral Code") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        FintechPrimaryButton(
                            text = "Apply",
                            icon = Icons.Rounded.CardGiftcard,
                            onClick = { if (refInput.isNotBlank()) onApplyReferral(refInput) }
                        )
                    }
                } else {
                    Text("Applied Referral Code: ${subscription.referredByCode}", color = FintechEmerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (subscription.referralCode.isNotBlank()) {
                    FintechOutlineButton(
                        text = "Share My Referral Code (${subscription.referralCode})",
                        icon = Icons.Rounded.Share,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            UpiAndWhatsAppHelper.shareText(
                                context,
                                "Use DriveBill Pro for shop billing with Google Drive backup & WhatsApp Auto-Send! Use my Referral Code: ${subscription.referralCode}",
                                "Share DriveBill Referral"
                            )
                        }
                    )
                }
            }
        }

        DynamicSupportFooterBar(support = supportConfig)

        FintechOutlineButton(
            text = "Switch Google Account",
            icon = Icons.Rounded.Refresh,
            modifier = Modifier.fillMaxWidth(),
            onClick = onSignOut
        )
    }
}
