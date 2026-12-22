package com.drivebill.tahir.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.R
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.ui.components.DynamicSupportFooterBar
import com.drivebill.tahir.ui.components.FintechCard
import com.drivebill.tahir.ui.components.FintechPrimaryButton
import com.drivebill.tahir.ui.theme.FintechCanvas
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechCyan
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechRose

@Composable
fun LoginScreen(
    errorMessage: String?,
    supportConfig: SupportConfig,
    onGoogleSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FintechCanvas)
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.ic_drivebill_logo),
                contentDescription = "DriveBill Logo",
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
            Spacer(Modifier.height(14.dp))
            Text("DriveBill", color = FintechInk, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Sign in with Google to connect your private DriveBill_Data vault",
                color = FintechMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            FintechCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureRow(Icons.Rounded.FolderShared, FintechCobalt, "Client-Wise Google Drive Folders", "Walk-In & per-client folders synced as ultra-light text JSON.")
                    FeatureRow(Icons.Rounded.QrCode2, FintechCyan, "Dynamic UPI QR & Auto-Verify", "Instant subscription unlock & live UPI billing listener.")
                    FeatureRow(Icons.Rounded.CloudDone, FintechEmerald, "Vyapar-Style HD PDF & Image Bills", "Branded Logo + GST + Signature or Plain White bill via 1-Tap WhatsApp.")
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(errorMessage, color = FintechRose, fontSize = 12.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(20.dp))
            FintechPrimaryButton(
                text = "Continue with Google",
                icon = Icons.Rounded.AccountCircle,
                modifier = Modifier.fillMaxWidth(),
                onClick = onGoogleSignIn
            )
        }
        DynamicSupportFooterBar(support = supportConfig)
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, tint: Color, title: String, sub: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = FintechInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = FintechMuted, fontSize = 11.5.sp)
        }
    }
}
