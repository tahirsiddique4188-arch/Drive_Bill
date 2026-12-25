package com.drivebill.tahir.ui.screens

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.drivebill.tahir.pdf.BillRenderer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.drivebill.tahir.BuildConfig
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.data.OtaReleaseInfo
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.data.UserSubscription
import com.drivebill.tahir.payment.UpiAndWhatsAppHelper
import com.drivebill.tahir.pdf.BillLayoutStyle
import com.drivebill.tahir.pdf.BillTemplate
import com.drivebill.tahir.pdf.BillTemplates
import com.drivebill.tahir.ui.components.DynamicSupportFooterBar
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechHeroCard
import com.drivebill.tahir.ui.components.FintechOutlineButton
import com.drivebill.tahir.ui.components.FintechPrimaryButton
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
import com.drivebill.tahir.ui.theme.FintechSoftBlue
import com.drivebill.tahir.ui.theme.FintechSoftEmerald

@Composable
fun SettingsScreen(
    business: BusinessProfile,
    subscription: UserSubscription,
    supportConfig: SupportConfig,
    otaInfo: OtaReleaseInfo,
    onSaveBusiness: (BusinessProfile) -> Unit,
    onPickShopLogo: () -> Unit,
    onPickSignature: () -> Unit,
    onApplyReferral: (String) -> Unit,
    onCheckOta: () -> Unit,
    onInstallOta: (String) -> Unit,
    onCleanDriveData: () -> Unit,
    onSignOut: () -> Unit,
    onRestoreFromDrive: () -> Unit = {},
    onOpenTools: () -> Unit = {}
) {
    val context = LocalContext.current
    var shopName by remember(business) { mutableStateOf(business.shopName) }
    var phone by remember(business) { mutableStateOf(business.phone) }
    var gstin by remember(business) { mutableStateOf(business.gstin) }
    var address by remember(business) { mutableStateOf(business.address) }
    var upiId by remember(business) { mutableStateOf(business.upiId) }
    var paymentQrUrl by remember(business) { mutableStateOf(business.paymentQrUrl) }
    var qrSourceMode by remember(business) { mutableStateOf(business.qrSourceMode.ifBlank { "AUTO" }) }
    var selectedTemplateId by remember(business) { mutableStateOf(business.billTemplateId.ifBlank { "modern_navy" }) }
    var desc by remember(business) { mutableStateOf(business.billDescription) }
    var brandedDefault by remember(business) { mutableStateOf(business.brandedBillDefault) }
    var refInput by remember { mutableStateOf("") }
    var showDesignPicker by remember { mutableStateOf(false) }
    val cloudScope = androidx.compose.runtime.rememberCoroutineScope()
    var cloudGmail by remember { mutableStateOf("") }
    var cloudAppPass by remember { mutableStateOf("") }
    var cloudBusy by remember { mutableStateOf(false) }
    var dueAutoEnabled by remember(business) { mutableStateOf(business.dueAutoSendEnabled) }
    var dueIntervalDays by remember(business) { mutableStateOf(business.dueReminderIntervalDays.toString()) }
    var dueHour by remember(business) { mutableStateOf(business.dueReminderHour.toString()) }
    var dueMinute by remember(business) { mutableStateOf(business.dueReminderMinute.toString()) }
    var dueTemplate by remember(business) { mutableStateOf(business.dueReminderTemplate) }
    val cloudBaseUrl = remember(supportConfig.cloudServerUrl) {
        supportConfig.cloudServerUrl.ifBlank { "https://drive-bill-payment-getway.onrender.com" }.trimEnd('/')
    }

    val activeTemplate = remember(selectedTemplateId) { BillTemplates.byId(selectedTemplateId) }

    if (showDesignPicker) {
        BillTemplatePickerDialog(
            business = business.copy(
                shopName = shopName.ifBlank { business.shopName },
                phone = phone.ifBlank { business.phone },
                address = address.ifBlank { business.address },
                gstin = gstin.ifBlank { business.gstin },
                upiId = upiId.ifBlank { business.upiId },
                paymentQrUrl = paymentQrUrl.ifBlank { business.paymentQrUrl },
                qrSourceMode = qrSourceMode
            ),
            selectedId = selectedTemplateId,
            onDismiss = { showDesignPicker = false },
            onSelect = { tpl ->
                selectedTemplateId = tpl.id
                showDesignPicker = false
                onSaveBusiness(
                    business.copy(
                        shopName = shopName.trim(),
                        phone = phone.trim(),
                        gstin = gstin.trim(),
                        address = address.trim(),
                        upiId = upiId.trim(),
                        paymentQrUrl = paymentQrUrl.trim(),
                        qrSourceMode = qrSourceMode,
                        billTemplateId = tpl.id,
                        billDescription = desc.trim(),
                        brandedBillDefault = brandedDefault
                    )
                )
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", color = FintechInk, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            StatusPill("v${BuildConfig.VERSION_NAME}", FintechSoftBlue, FintechCobalt)
        }

        // Refer & Earn Free Lifetime Card
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("REFER & EARN FREE LIFETIME", color = FintechCobalt, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    StatusPill(
                        if (subscription.isLifetime()) "LIFETIME UNLOCKED" else "${subscription.verifiedReferrals}/${supportConfig.referralTargetActive} Active",
                        FintechSoftEmerald,
                        FintechEmerald
                    )
                }
                Text(
                    "Your Code: ${subscription.referralCode.ifBlank { "Generating..." }} · Paid Refs: ${subscription.paidReferrals}/${supportConfig.referralTargetPaid}",
                    color = FintechInk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechOutlineButton(
                        text = "Copy Code",
                        icon = Icons.Rounded.ContentCopy,
                        modifier = Modifier.weight(1f),
                        onClick = { UpiAndWhatsAppHelper.copyToClipboard(context, "Referral Code", subscription.referralCode) }
                    )
                    FintechPrimaryButton(
                        text = "Share",
                        icon = Icons.Rounded.Share,
                        containerColor = FintechEmerald,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            UpiAndWhatsAppHelper.shareText(
                                context,
                                "Try DriveBill Pro — Cloud Billing on your Google Drive + 1-Tap WhatsApp Bill Send! Use my Referral Code: ${subscription.referralCode}",
                                "Share DriveBill Referral"
                            )
                        }
                    )
                }
                if (subscription.referredByCode.isBlank()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = refInput,
                            onValueChange = { refInput = it.uppercase() },
                            label = { Text("Enter Friend's Referral Code") },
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
                    Text("Referred by: ${subscription.referredByCode}", color = FintechMuted, fontSize = 11.5.sp)
                }
            }
        }

        // Choose Bill Design Card
        FintechCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDesignPicker = true }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(AndroidColor.parseColor(activeTemplate.primaryHex))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("CHOOSE BILL DESIGN (14 TEMPLATES)", color = FintechMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Text(activeTemplate.name, color = FintechInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Text(activeTemplate.category, color = FintechCobalt, fontSize = 11.5.sp)
                }
                Text("Change >", color = FintechCobalt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("BUSINESS PROFILE & BRANDING", color = FintechMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechOutlineButton(
                        text = if (business.logoPath != null) "Change Logo" else "Upload Logo",
                        icon = Icons.Rounded.Upload,
                        modifier = Modifier.weight(1f),
                        onClick = onPickShopLogo
                    )
                    FintechOutlineButton(
                        text = if (business.signaturePath != null) "Change Sign" else "Upload Sign",
                        icon = Icons.Rounded.Upload,
                        modifier = Modifier.weight(1f),
                        onClick = onPickSignature
                    )
                }
                OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Shop Phone") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

                HorizontalDivider(color = FintechBorder)
                Text("BILL PAYMENT QR SOURCE", color = FintechCobalt, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AUTO" to "Auto", "UPI" to "UPI ID", "URL" to "Payment URL").forEach { (key, label) ->
                        FilterChip(
                            selected = qrSourceMode == key,
                            onClick = { qrSourceMode = key },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Shop UPI ID (e.g. name@ybl, name@fam)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = paymentQrUrl,
                    onValueChange = { paymentQrUrl = it },
                    label = { Text("Payment URL / QR Link (if no UPI ID)") },
                    placeholder = { Text("https://... or upi://pay?...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text(
                    when (qrSourceMode) {
                        "URL" -> "Bills will show a QR code for your Payment URL (falls back to UPI ID if blank)."
                        "UPI" -> "Bills will show a dynamic UPI QR for your UPI ID (falls back to URL if blank)."
                        else -> "Auto mode uses UPI ID when filled, or Payment URL if UPI ID is empty."
                    },
                    color = FintechMuted,
                    fontSize = 11.sp
                )

                HorizontalDivider(color = FintechBorder)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Bill Footer Description / Terms") }, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Branded HD Bill by Default", color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Uses selected design + Logo + QR + Signature", color = FintechMuted, fontSize = 11.sp)
                    }
                    Switch(checked = brandedDefault, onCheckedChange = { brandedDefault = it })
                }

                FintechPrimaryButton(
                    text = "Save Shop Settings",
                    icon = Icons.Rounded.Save,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onSaveBusiness(
                            business.copy(
                                shopName = shopName.trim(),
                                phone = phone.trim(),
                                gstin = gstin.trim(),
                                address = address.trim(),
                                upiId = upiId.trim(),
                                paymentQrUrl = paymentQrUrl.trim(),
                                qrSourceMode = qrSourceMode,
                                billTemplateId = selectedTemplateId,
                                billDescription = desc.trim(),
                                brandedBillDefault = brandedDefault
                            )
                        )
                    }
                )
            }
        }

        // Automation Permissions
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PAYMENTS & 1-TAP WHATSAPP AUTO-SEND", color = FintechMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("UPI Auto-Verify Listener", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Tap to enable Notification Access", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Text("Open >", color = FintechCobalt, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = FintechBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("1-Tap WhatsApp Auto-Send", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Tap to enable Accessibility Auto-Tap", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Text("Open >", color = FintechCobalt, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Scheduled Due Reminder & Custom Message Template Card
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("AUTO DUE REMINDER & MESSAGE", color = FintechMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Send Due Alerts", color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text("Runs at scheduled time (uses Accessibility when unlocked)", color = FintechMuted, fontSize = 11.sp)
                    }
                    Switch(checked = dueAutoEnabled, onCheckedChange = { dueAutoEnabled = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueIntervalDays,
                        onValueChange = { dueIntervalDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Every Days") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueHour,
                        onValueChange = { dueHour = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Hour (0-23)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueMinute,
                        onValueChange = { dueMinute = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Min (0-59)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = dueTemplate,
                    onValueChange = { dueTemplate = it },
                    label = { Text("Due Reminder Message") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5
                )
                Text(
                    "Tags: {name}, {shop}, {amount}, {upi}",
                    color = FintechMuted,
                    fontSize = 11.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FintechPrimaryButton(
                        text = "Save Reminder",
                        icon = Icons.Rounded.Save,
                        containerColor = FintechCobalt,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onSaveBusiness(
                                business.copy(
                                    shopName = shopName.trim(),
                                    phone = phone.trim(),
                                    gstin = gstin.trim(),
                                    address = address.trim(),
                                    upiId = upiId.trim(),
                                    paymentQrUrl = paymentQrUrl.trim(),
                                    qrSourceMode = qrSourceMode,
                                    billTemplateId = selectedTemplateId,
                                    billDescription = desc.trim(),
                                    brandedBillDefault = brandedDefault,
                                    dueAutoSendEnabled = dueAutoEnabled,
                                    dueReminderIntervalDays = dueIntervalDays.toIntOrNull()?.coerceIn(1, 365) ?: 7,
                                    dueReminderHour = dueHour.toIntOrNull()?.coerceIn(0, 23) ?: 10,
                                    dueReminderMinute = dueMinute.toIntOrNull()?.coerceIn(0, 59) ?: 0,
                                    dueReminderTemplate = dueTemplate.trim().ifBlank { business.dueReminderTemplate }
                                )
                            )
                        }
                    )
                    FintechPrimaryButton(
                        text = "Auto-Send Perm",
                        icon = Icons.Rounded.Settings,
                        containerColor = FintechNavyDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            runCatching {
                                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                        }
                    )
                }
            }
        }

        // GitHub OTA Update Card
        FintechHeroCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("GitHub OTA Auto-Update", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (otaInfo.hasUpdate) "New version v${otaInfo.tagName} available" else "Drive_Bill · Current v${BuildConfig.VERSION_NAME}",
                        color = Color(0xFF93C5FD),
                        fontSize = 12.sp
                    )
                }
                FintechPrimaryButton(
                    text = if (otaInfo.hasUpdate) "Install" else "Check",
                    icon = Icons.Rounded.SystemUpdate,
                    containerColor = FintechCyan,
                    onClick = {
                        if (otaInfo.hasUpdate) onInstallOta(otaInfo.apkDownloadUrl) else onCheckOta()
                    }
                )
            }
        }

        // Cache Cleaner & Account Sign Out
        FintechCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenTools),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Tools Studio (Print, Barcode & QR)", color = FintechEmerald, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Direct printing, Code 128 labels & 24 luxury QR designs", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Text("Open >", color = FintechEmerald, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = FintechBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onRestoreFromDrive),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Recover Bills from Google Drive", color = FintechCobalt, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Scan WalkIn & Regular_Clients folders to restore", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Text("Recover >", color = FintechCobalt, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = FintechBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onCleanDriveData),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Clear Local Exports Cache", color = FintechInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Free temporary PNG/PDF files from phone", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = FintechCobalt)
                }
                HorizontalDivider(color = FintechBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onSignOut),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Sign Out (${subscription.email})", color = FintechRose, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Switch Google Account", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = FintechRose)
                }
            }
        }

        DynamicSupportFooterBar(support = supportConfig)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BillTemplatePickerDialog(
    business: BusinessProfile,
    selectedId: String,
    onDismiss: () -> Unit,
    onSelect: (BillTemplate) -> Unit
) {
    var zoomedTemplate by remember { mutableStateOf<BillTemplate?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            shape = RoundedCornerShape(20.dp),
            color = FintechCanvas
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Choose Bill Design", color = FintechInk, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Tap any bill to preview full size", color = FintechMuted, fontSize = 11.5.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = FintechInk)
                    }
                }
                HorizontalDivider(color = FintechBorder)

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(BillTemplates.ALL, key = { it.id }) { tpl ->
                        BillTemplatePreviewCard(
                            business = business,
                            template = tpl,
                            selected = tpl.id == selectedId,
                            onClick = { zoomedTemplate = tpl }
                        )
                    }
                }
            }
        }
    }

    zoomedTemplate?.let { tpl ->
        Dialog(
            onDismissRequest = { zoomedTemplate = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var fullBmp by remember(tpl.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(tpl.id) {
                fullBmp = withContext(Dispatchers.Default) {
                    runCatching { BillRenderer.renderTemplatePreviewBitmap(business, tpl.id) }.getOrNull()
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color.White
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, color = FintechInk, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            Text(tpl.category, color = FintechCobalt, fontSize = 12.sp)
                        }
                        IconButton(onClick = { zoomedTemplate = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = FintechInk)
                        }
                    }
                    HorizontalDivider(color = FintechBorder)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(FintechCanvas)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val bmp = fullBmp
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = tpl.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, FintechBorder, RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.FillWidth
                            )
                        } else {
                            Box(modifier = Modifier.height(320.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = FintechCobalt)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FintechOutlineButton(
                            text = "Back",
                            icon = Icons.Rounded.Close,
                            modifier = Modifier.weight(1f),
                            onClick = { zoomedTemplate = null }
                        )
                        FintechPrimaryButton(
                            text = if (tpl.id == selectedId) "Selected" else "Use This Design",
                            icon = Icons.Rounded.CheckCircle,
                            containerColor = if (tpl.id == selectedId) FintechEmerald else FintechCobalt,
                            modifier = Modifier.weight(1.5f),
                            onClick = {
                                zoomedTemplate = null
                                onSelect(tpl)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BillTemplatePreviewCard(
    business: BusinessProfile,
    template: BillTemplate,
    selected: Boolean,
    onClick: () -> Unit
) {
    val primary = Color(AndroidColor.parseColor(template.primaryHex))
    var thumbBmp by remember(template.id, business.shopName) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(template.id, business.shopName) {
        thumbBmp = withContext(Dispatchers.Default) {
            runCatching { BillRenderer.renderTemplatePreviewBitmap(business, template.id) }.getOrNull()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(if (selected) 2.2.dp else 1.dp, if (selected) FintechCobalt else FintechBorder)
    ) {
        Column(modifier = Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.76f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FintechCanvas)
                    .border(0.7.dp, FintechBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbBmp
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = template.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter
                    )
                } else {
                    CircularProgressIndicator(color = primary, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = FintechCobalt, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(primary))
                Text(template.name, color = FintechInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(template.category, color = FintechMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
