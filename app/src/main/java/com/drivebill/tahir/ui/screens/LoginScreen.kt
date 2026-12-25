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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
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
import com.drivebill.tahir.ui.components.FintechHeroCard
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
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(6.dp))
        Image(
            painter = painterResource(id = R.drawable.ic_drivebill_logo),
            contentDescription = "DriveBill Pro Logo",
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(22.dp))
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("DriveBill Pro", color = FintechInk, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Protected Business Vault. Zero Bill Loss. Built for Power.",
                color = FintechMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }

        // 2x2 Bento Feature Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoFeatureCard(
                icon = Icons.Rounded.Shield,
                tint = FintechCobalt,
                title = "Hack-Resistant Vault",
                desc = "Isolated personal vault protects records from breaches & leaks.",
                modifier = Modifier.weight(1f)
            )
            BentoFeatureCard(
                icon = Icons.Rounded.Sync,
                tint = FintechCyan,
                title = "Zero Corruption Sync",
                desc = "Atomic sync keeps 10+ shop phones aligned with auto-recovery.",
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoFeatureCard(
                icon = Icons.Rounded.Bolt,
                tint = Color(0xFFD97706),
                title = "Auto-Pay & Alerts",
                desc = "Dynamic UPI QR, 24x7 verify & scheduled due reminders built in.",
                modifier = Modifier.weight(1f)
            )
            BentoFeatureCard(
                icon = Icons.Rounded.Print,
                tint = FintechEmerald,
                title = "Print, Barcode & QR",
                desc = "Direct thermal/A4 print, barcode labels & 24 luxury QR standees.",
                modifier = Modifier.weight(1f)
            )
        }

        // Dark Navy Comparison Highlight Card
        FintechHeroCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Why Businesses Trust DriveBill", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                CompareRow("Data Risk", "Shared Server Risk", "Isolated Safe Vault")
                CompareRow("Bill Loss", "Corrupted DB Crash", "Instant Auto-Recovery")
                CompareRow("Extra Tools", "Paid Add-Ons", "Print, QR & Alerts Built-in")
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(errorMessage, color = FintechRose, fontSize = 12.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
        }

        FintechPrimaryButton(
            text = "Continue with Google",
            icon = Icons.Rounded.AccountCircle,
            modifier = Modifier.fillMaxWidth(),
            onClick = onGoogleSignIn
        )

        DynamicSupportFooterBar(support = supportConfig)
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun BentoFeatureCard(icon: ImageVector, tint: Color, title: String, desc: String, modifier: Modifier = Modifier) {
    FintechCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Text(title, color = FintechInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(desc, color = FintechMuted, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun CompareRow(label: String, other: String, driveBill: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.28f))
        Text(other, color = Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.weight(0.32f))
        Row(modifier = Modifier.weight(0.40f), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = FintechEmerald, modifier = Modifier.size(13.dp))
            Text(" $driveBill", color = Color(0xFF6EE7B7), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
