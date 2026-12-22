package com.drivebill.tahir.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.BuildConfig
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.data.OtaReleaseInfo
import com.drivebill.tahir.data.SupportConfig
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
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechRose
import com.drivebill.tahir.ui.theme.FintechSoftBlue

@Composable
fun SettingsScreen(
    business: BusinessProfile,
    supportConfig: SupportConfig,
    otaInfo: OtaReleaseInfo,
    onSaveBusiness: (BusinessProfile) -> Unit,
    onPickShopLogo: () -> Unit,
    onPickSignature: () -> Unit,
    onCheckOta: () -> Unit,
    onInstallOta: (String) -> Unit,
    onCleanDriveData: () -> Unit
) {
    val context = LocalContext.current
    var shopName by remember(business) { mutableStateOf(business.shopName) }
    var phone by remember(business) { mutableStateOf(business.phone) }
    var gstin by remember(business) { mutableStateOf(business.gstin) }
    var address by remember(business) { mutableStateOf(business.address) }
    var upiId by remember(business) { mutableStateOf(business.upiId) }
    var desc by remember(business) { mutableStateOf(business.billDescription) }
    var brandedDefault by remember(business) { mutableStateOf(business.brandedBillDefault) }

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
                OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("Shop UPI ID (for Customer Bill QR)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Bill Footer Description / Terms") }, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Branded HD Bill by Default", color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Logo + GST + Digital Signature (Off = White Bill)", color = FintechMuted, fontSize = 11.sp)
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

        // Drive Cleaner
        FintechCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCleanDriveData)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Google Drive Vault Cleaner", color = FintechRose, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Clear local exports cache & sync fresh vault", color = FintechMuted, fontSize = 11.5.sp)
                }
                androidx.compose.material3.Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = FintechRose)
            }
        }

        DynamicSupportFooterBar(support = supportConfig)
        Spacer(Modifier.height(12.dp))
    }
}
