package com.drivebill.tahir.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.payment.UpiAndWhatsAppHelper
import com.drivebill.tahir.ui.theme.FintechBorder
import com.drivebill.tahir.ui.theme.FintechCobalt
import com.drivebill.tahir.ui.theme.FintechCyan
import com.drivebill.tahir.ui.theme.FintechEmerald
import com.drivebill.tahir.ui.theme.FintechInk
import com.drivebill.tahir.ui.theme.FintechMuted
import com.drivebill.tahir.ui.theme.FintechNavyDark
import com.drivebill.tahir.ui.theme.FintechSoftBlue
import com.drivebill.tahir.ui.theme.FintechSoftEmerald
import com.drivebill.tahir.ui.theme.FintechSurface

@Composable
fun FintechCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = FintechSurface,
        border = BorderStroke(1.dp, FintechBorder)
    ) {
        Column(content = content)
    }
}

@Composable
fun FintechHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(FintechNavyDark, Color(0xFF163B8A), Color(0xFF0E4D8A))
                )
            )
            .padding(20.dp)
    ) {
        Column(content = content)
    }
}

@Composable
fun FintechPrimaryButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = FintechCobalt,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = Color.White)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun FintechOutlineButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FintechCobalt),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = FintechCobalt)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun StatusPill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun DynamicSupportFooterBar(support: SupportConfig, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    FintechCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Need Help? Contact Support", color = FintechMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SupportChip(
                    label = "WhatsApp",
                    icon = Icons.Rounded.Chat,
                    bg = FintechSoftEmerald,
                    fg = FintechEmerald,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (support.whatsappNumber.isNotBlank()) {
                            UpiAndWhatsAppHelper.openWhatsAppChat(context, support.whatsappNumber, "Hello DriveBill Support, I need assistance.")
                        }
                    }
                )
                SupportChip(
                    label = "Telegram",
                    icon = Icons.Rounded.Send,
                    bg = FintechSoftBlue,
                    fg = FintechCobalt,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (support.telegramUsername.isNotBlank()) {
                            UpiAndWhatsAppHelper.openTelegram(context, support.telegramUsername)
                        }
                    }
                )
                SupportChip(
                    label = "Call",
                    icon = Icons.Rounded.Call,
                    bg = Color(0xFFF1F5F9),
                    fg = FintechInk,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (support.phoneNumber.isNotBlank()) {
                            UpiAndWhatsAppHelper.openPhoneDialer(context, support.phoneNumber)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SupportChip(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
