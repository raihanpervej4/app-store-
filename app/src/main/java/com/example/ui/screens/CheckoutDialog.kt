package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PaymentAndLicenseService
import com.example.model.MarketplaceApp
import com.example.model.WhatsAppOrder
import com.example.ui.components.formatPriceLabel
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenDark

@Composable
fun CheckoutDialog(
  app: MarketplaceApp,
  currentUserId: String,
  latestOrder: WhatsAppOrder? = null,
  initialTab: Int = 0, // 0 = Buy on WhatsApp, 1 = Enter Unlock Code
  isBusy: Boolean = false,
  onDismiss: () -> Unit,
  onBuyNowWhatsApp: (paymentReference: String?) -> Unit,
  onContactAdminWhatsApp: (orderId: String?) -> Unit,
  onRedeemUnlockCode: (code: String) -> Unit,
) {
  var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
  var paymentNote by remember { mutableStateOf(latestOrder?.paymentReference ?: "") }
  var unlockCodeInput by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = if (activeTab == 0) Icons.AutoMirrored.Filled.Chat else Icons.Filled.Key,
          contentDescription = null,
          tint = if (activeTab == 0) WhatsAppGreenDark else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(if (activeTab == 0) "Buy Premium App" else "Enter Unlock Code")
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // App & Price Card
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(app.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = formatPriceLabel(app),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
            Text(
              text = "App ID: ${app.id}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (latestOrder != null) {
              Text(
                text = "Latest Order: ${latestOrder.orderId} (${latestOrder.status.uppercase()})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        // Mode Switcher
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = activeTab == 0,
            onClick = { activeTab = 0 },
            label = { Text("Buy via WhatsApp") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("checkout_tab_buy"),
          )
          FilterChip(
            selected = activeTab == 1,
            onClick = { activeTab = 1 },
            label = { Text("Unlock Code") },
            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("checkout_tab_unlock"),
          )
        }

        AnimatedContent(targetState = activeTab, label = "checkout_tab_anim") { tab ->
          if (tab == 0) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Surface(
                color = WhatsAppGreen.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "Manual Admin Verification (${PaymentAndLicenseService.ADMIN_WHATSAPP_INTL})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = WhatsAppGreenDark,
                  )
                  Text(
                    text = "1. Tap Buy Now to create a unique Order ID and open WhatsApp.\n" +
                      "2. Send the pre-filled order message to Admin.\n" +
                      "3. Pay via the Admin-approved method; Admin manually verifies and sends your single-use Unlock Code.\n" +
                      "4. Enter the code in the Unlock Code tab.",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }

              // Pre-filled Message Preview
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(
                    text = "WhatsApp Order Summary Preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                  Text("App Name: ${app.name}", style = MaterialTheme.typography.labelSmall)
                  Text("App ID: ${app.id}", style = MaterialTheme.typography.labelSmall)
                  Text("Price: ₹${app.effectivePriceInr.toInt()}", style = MaterialTheme.typography.labelSmall)
                  Text("User ID: $currentUserId", style = MaterialTheme.typography.labelSmall)
                  Text(
                    text = "Unique Order ID: Generated automatically on submit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              OutlinedTextField(
                value = paymentNote,
                onValueChange = { paymentNote = it },
                label = { Text("Optional UPI / Note for Admin") },
                placeholder = { Text("Can also share directly in WhatsApp chat") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )

              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Filled.Security,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "Payments are never auto-approved. Manual administrator approval is mandatory.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                  Icon(
                    Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "Enter the single-use activation code sent by RaihanX Store Admin via WhatsApp. Codes are bound to your account and this app only.",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }

              OutlinedTextField(
                value = unlockCodeInput,
                onValueChange = { unlockCodeInput = it.uppercase() },
                label = { Text("Activation / Unlock Code *") },
                placeholder = { Text("RX-XXXX-XXXX-XXXX") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("unlock_code_input"),
              )

              OutlinedButton(
                onClick = { onContactAdminWhatsApp(latestOrder?.orderId) },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("dialog_contact_whatsapp_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = WhatsAppGreenDark, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Need Code? Contact Admin on WhatsApp")
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (activeTab == 0) {
        Button(
          onClick = { onBuyNowWhatsApp(paymentNote.trim().ifBlank { null }) },
          enabled = !isBusy,
          colors = ButtonDefaults.buttonColors(
            containerColor = WhatsAppGreen,
            contentColor = Color.White,
          ),
          modifier = Modifier
            .height(48.dp)
            .testTag("confirm_buy_whatsapp_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Buy Now via WhatsApp")
        }
      } else {
        val normalized = PaymentAndLicenseService.normalizeCode(unlockCodeInput)
        Button(
          onClick = { onRedeemUnlockCode(normalized) },
          enabled = !isBusy && normalized.length >= 8,
          modifier = Modifier
            .height(48.dp)
            .testTag("confirm_redeem_code_button"),
        ) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Verify & Unlock")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
        Text("Close")
      }
    },
  )
}
