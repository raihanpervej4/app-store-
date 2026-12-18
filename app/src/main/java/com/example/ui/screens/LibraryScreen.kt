package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import com.example.model.AppLicense
import com.example.model.DownloadRecord
import com.example.model.MarketplaceApp
import com.example.model.PurchaseRecord
import com.example.model.SubscriptionRecord
import com.example.model.UserAppBookmark
import com.example.model.WhatsAppOrder
import com.example.ui.components.DynamicAppIcon
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.LicenseStatusBadge
import com.example.ui.components.PricePill
import com.example.ui.components.StoreStyledCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenDark

@Composable
fun LibraryScreen(
  publishedApps: List<MarketplaceApp>,
  orders: List<WhatsAppOrder>,
  downloads: List<DownloadRecord>,
  purchases: List<PurchaseRecord>,
  wishlist: List<UserAppBookmark>,
  favorites: List<UserAppBookmark>,
  subscriptions: List<SubscriptionRecord>,
  licenses: List<AppLicense>,
  isBusy: Boolean,
  onOpenAppDetail: (String) -> Unit,
  onRedeemUnlockCode: (code: String, expectedAppId: String?) -> Unit,
  onContactAdminWhatsApp: (orderId: String?, appName: String?) -> Unit,
  onSubmitPaymentReference: (orderId: String, reference: String) -> Unit,
  onCancelSubscription: (String) -> Unit,
  onRequestRefund: (PurchaseRecord, String) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var refundTarget by remember { mutableStateOf<PurchaseRecord?>(null) }
  var showUnlockDialog by remember { mutableStateOf(false) }
  var unlockTargetAppId by remember { mutableStateOf<String?>(null) }
  var unlockTargetAppName by remember { mutableStateOf<String?>(null) }
  var paymentRefTarget by remember { mutableStateOf<WhatsAppOrder?>(null) }

  val premiumApps = remember(publishedApps) {
    publishedApps.filter { it.pricingModel != "free" && it.effectivePriceInr > 0.0 }
  }

  val tabs = listOf(
    "My Orders (${orders.size})",
    "Purchases (${purchases.size})",
    "Premium Apps (${premiumApps.size})",
    "Downloads (${downloads.size})",
    "Wishlist (${wishlist.size})",
    "Favorites (${favorites.size})",
    "Licenses (${licenses.size})",
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .testTag("library_screen"),
  ) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
      Text("My Dashboard & Library", style = MaterialTheme.typography.headlineMedium)
      Text(
        text = "Orders, payment status, unlock codes, purchases & verified licenses",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = {
            unlockTargetAppId = null
            unlockTargetAppName = null
            showUnlockDialog = true
          },
          enabled = !isBusy,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("library_enter_unlock_code_button"),
        ) {
          Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Enter Unlock Code", maxLines = 1)
        }
        OutlinedButton(
          onClick = { onContactAdminWhatsApp(null, null) },
          border = BorderStroke(1.dp, WhatsAppGreenDark),
          modifier = Modifier
            .height(48.dp)
            .testTag("library_contact_admin_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = WhatsAppGreenDark, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("WhatsApp", color = WhatsAppGreenDark)
        }
      }
    }

    ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
      tabs.forEachIndexed { idx, title ->
        Tab(
          selected = selectedTab == idx,
          onClick = { selectedTab = idx },
          text = { Text(title) },
          modifier = Modifier.height(48.dp),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (selectedTab) {
        0 -> {
          if (orders.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.Filled.ShoppingBag,
                title = "No WhatsApp Orders Yet",
                subtitle = "Tap Buy Now on any premium app to create a unique Order ID and pay via Admin WhatsApp (${PaymentAndLicenseService.ADMIN_WHATSAPP_INTL}).",
              )
            }
          } else {
            items(orders, key = { it.orderId }) { order ->
              val (statusBg, statusFg, statusLabel) = when (order.status) {
                "approved" -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "APPROVED — READY TO UNLOCK")
                "unlocked" -> Triple(WhatsAppGreen.copy(alpha = 0.16f), WhatsAppGreenDark, "UNLOCKED")
                "rejected" -> Triple(CoralAlert.copy(alpha = 0.14f), CoralAlert, "REJECTED")
                "revoked" -> Triple(CoralAlert.copy(alpha = 0.18f), CoralAlert, "ACCESS REVOKED")
                else -> Triple(AmberGold.copy(alpha = 0.18f), AmberGold, "PENDING ADMIN VERIFICATION")
              }

              StoreStyledCard(
                onClick = { onOpenAppDetail(order.appId) },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(order.appName, style = MaterialTheme.typography.titleMedium)
                      Text(
                        text = "Order ID: ${order.orderId}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = "₹${order.amountInr.toInt()}",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }

                  Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                      text = statusLabel,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = statusFg,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }

                  if (!order.paymentReference.isNullOrBlank()) {
                    Text("Payment Ref: ${order.paymentReference}", style = MaterialTheme.typography.bodySmall)
                  }
                  if (!order.adminNote.isNullOrBlank()) {
                    Text("Admin Note: ${order.adminNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    when (order.status) {
                      "approved" -> {
                        Button(
                          onClick = {
                            unlockTargetAppId = order.appId
                            unlockTargetAppName = order.appName
                            showUnlockDialog = true
                          },
                          modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                          Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Unlock Now")
                        }
                      }
                      "pending" -> {
                        OutlinedButton(
                          onClick = { paymentRefTarget = order },
                          modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                          Text(if (order.paymentReference.isNullOrBlank()) "Add Payment Ref" else "Update Ref")
                        }
                      }
                      "unlocked" -> {
                        Button(
                          onClick = { onOpenAppDetail(order.appId) },
                          modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Open App")
                        }
                      }
                    }

                    OutlinedButton(
                      onClick = { onContactAdminWhatsApp(order.orderId, order.appName) },
                      border = BorderStroke(1.dp, WhatsAppGreenDark),
                      modifier = Modifier.height(48.dp),
                    ) {
                      Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = WhatsAppGreenDark, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("Admin", color = WhatsAppGreenDark)
                    }
                  }
                }
              }
            }
          }
        }

        1 -> {
          if (purchases.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = "No Purchase History Yet",
                subtitle = "Completed & verified premium app purchases and receipts appear here.",
              )
            }
          } else {
            items(purchases, key = { it.id }) { purchase ->
              StoreStyledCard(onClick = { onOpenAppDetail(purchase.appId) }, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(purchase.appName, style = MaterialTheme.typography.titleMedium)
                    Text("₹${"%.2f".format(purchase.amountInr)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                  }
                  Text(
                    text = "Receipt #${purchase.receiptNumber} · ${purchase.paymentMethod.uppercase()} via ${purchase.gatewayProvider}",
                    style = MaterialTheme.typography.bodySmall,
                  )
                  Text(
                    text = "Status: ${purchase.status.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (purchase.status == "verified") WhatsAppGreenDark else CoralAlert,
                  )
                  if (purchase.status == "verified") {
                    OutlinedButton(
                      onClick = { refundTarget = purchase },
                      modifier = Modifier.height(48.dp),
                    ) {
                      Text("Request Refund")
                    }
                  }
                }
              }
            }
          }
          if (subscriptions.isNotEmpty()) {
            item {
              Text("Subscriptions", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
            }
            items(subscriptions, key = { it.id }) { sub ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(sub.appName, style = MaterialTheme.typography.titleMedium)
                  Text("${sub.planType} · ₹${"%.2f".format(sub.amountInr)} · ${sub.status.uppercase()}", style = MaterialTheme.typography.bodySmall)
                  if (sub.status == "active") {
                    OutlinedButton(
                      onClick = { onCancelSubscription(sub.id) },
                      modifier = Modifier.height(48.dp),
                    ) {
                      Text("Cancel Subscription")
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          if (premiumApps.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.Filled.WorkspacePremium,
                title = "No Premium Apps Published",
                subtitle = "Premium applications and subscriptions will appear here once published.",
              )
            }
          } else {
            items(premiumApps, key = { it.id }) { app ->
              val appLicenses = licenses.filter { it.appId == app.id }
              val hasActiveLicense = appLicenses.any { it.licenseStatus == "active" }
              val hasVerifiedPurchase = purchases.any { it.appId == app.id && it.status == "verified" }
              val isRevoked = appLicenses.any { it.licenseStatus == "revoked" } && !hasActiveLicense
              val unlocked = !isRevoked && (hasActiveLicense || hasVerifiedPurchase)

              StoreStyledCard(onClick = { onOpenAppDetail(app.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  DynamicAppIcon(
                    iconResKey = app.iconResKey,
                    accentColorHex = app.accentColorHex,
                    iconUrl = app.iconUrl,
                    appName = app.name,
                    size = 52.dp,
                  )
                  Spacer(Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(app.name, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                      PricePill(app)
                      Surface(
                        color = if (unlocked) WhatsAppGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Icon(
                            imageVector = if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (unlocked) WhatsAppGreenDark else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                          )
                          Spacer(Modifier.width(4.dp))
                          Text(
                            text = if (unlocked) "UNLOCKED" else if (isRevoked) "REVOKED" else "LOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unlocked) WhatsAppGreenDark else MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                    }
                  }
                  if (!unlocked) {
                    Button(
                      onClick = { onOpenAppDetail(app.id) },
                      colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                      modifier = Modifier.height(48.dp),
                    ) {
                      Text("Buy")
                    }
                  } else {
                    OutlinedButton(
                      onClick = { onOpenAppDetail(app.id) },
                      modifier = Modifier.height(48.dp),
                    ) {
                      Text("Install")
                    }
                  }
                }
              }
            }
          }
        }

        3 -> {
          if (downloads.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.Filled.Download,
                title = "No Downloads Yet",
                subtitle = "Apps you install from RaihanX Store appear here with SHA-256 verification status.",
              )
            }
          } else {
            items(downloads, key = { it.id }) { dl ->
              StoreStyledCard(onClick = { onOpenAppDetail(dl.appId) }, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(dl.appName, style = MaterialTheme.typography.titleMedium)
                    Text("v${dl.versionName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                  }
                  Text(dl.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    text = if (dl.integrityVerified) "SHA-256 Verified · ${dl.checksumSha256.take(20)}..." else "Checksum pending",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }
          }
        }

        4 -> {
          if (wishlist.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.Filled.Bookmark,
                title = "Wishlist is Empty",
                subtitle = "Tap the bookmark icon on any app to save it for later.",
              )
            }
          } else {
            items(wishlist, key = { it.appId }) { item ->
              BookmarkCard(item = item, onClick = { onOpenAppDetail(item.appId) })
            }
          }
        }

        5 -> {
          if (favorites.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.Filled.Favorite,
                title = "No Favorites Yet",
                subtitle = "Heart your favorite apps to keep them handy here.",
              )
            }
          } else {
            items(favorites, key = { it.appId }) { item ->
              BookmarkCard(item = item, onClick = { onOpenAppDetail(item.appId) })
            }
          }
        }

        6 -> {
          if (licenses.isEmpty()) {
            item {
              EmptyStoreState(
                icon = Icons.Filled.VerifiedUser,
                title = "No Active Licenses",
                subtitle = "Installing free apps or redeeming unlock codes issues cryptographic user-specific licenses.",
              )
            }
          } else {
            items(licenses, key = { it.id }) { lic ->
              StoreStyledCard(onClick = { onOpenAppDetail(lic.appId) }, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(lic.packageName, style = MaterialTheme.typography.titleMedium)
                  LicenseStatusBadge(status = lic.licenseStatus, offlineGraceDays = lic.offlineGraceDays)
                  Text("Token: ${lic.licenseToken}", style = MaterialTheme.typography.labelSmall)
                  if (!lic.unlockCode.isNullOrBlank()) {
                    Text("Code: ${lic.unlockCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                  }
                  if (!lic.revokedReason.isNullOrBlank()) {
                    Text("Reason: ${lic.revokedReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showUnlockDialog) {
    var codeInput by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showUnlockDialog = false },
      title = {
        Text(
          if (unlockTargetAppName.isNullOrBlank()) "Enter Unlock Code"
          else "Unlock $unlockTargetAppName"
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Paste the single-use activation code sent by RaihanX Store Admin on WhatsApp (${PaymentAndLicenseService.ADMIN_WHATSAPP_INTL}).",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = codeInput,
            onValueChange = { codeInput = it.uppercase() },
            label = { Text("Activation Code *") },
            placeholder = { Text("RX-XXXX-XXXX-XXXX") },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("library_unlock_code_input"),
          )
        }
      },
      confirmButton = {
        val clean = PaymentAndLicenseService.normalizeCode(codeInput)
        Button(
          onClick = {
            onRedeemUnlockCode(clean, unlockTargetAppId)
            showUnlockDialog = false
          },
          enabled = !isBusy && clean.length >= 8,
          modifier = Modifier.height(48.dp).testTag("library_confirm_unlock_button"),
        ) {
          Text("Verify & Unlock")
        }
      },
      dismissButton = {
        TextButton(onClick = { showUnlockDialog = false }, modifier = Modifier.height(48.dp)) {
          Text("Cancel")
        }
      },
    )
  }

  paymentRefTarget?.let { order ->
    var refInput by remember(order.orderId) { mutableStateOf(order.paymentReference ?: "") }
    AlertDialog(
      onDismissRequest = { paymentRefTarget = null },
      title = { Text("Update Payment Reference") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Order ID: ${order.orderId} · ₹${order.amountInr.toInt()}", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = refInput,
            onValueChange = { refInput = it },
            label = { Text("UPI Ref / UTR / Payment Note *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSubmitPaymentReference(order.orderId, refInput)
            paymentRefTarget = null
          },
          enabled = refInput.trim().isNotEmpty(),
          modifier = Modifier.height(48.dp),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { paymentRefTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
      },
    )
  }

  refundTarget?.let { purchase ->
    var reason by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { refundTarget = null },
      title = { Text("Request Refund for ${purchase.appName}") },
      text = {
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Reason for refund") },
          minLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRequestRefund(purchase, reason)
            refundTarget = null
          },
          enabled = reason.trim().length >= 4,
          modifier = Modifier.height(48.dp),
        ) {
          Text("Submit Request")
        }
      },
      dismissButton = {
        TextButton(onClick = { refundTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun BookmarkCard(item: UserAppBookmark, onClick: () -> Unit) {
  StoreStyledCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DynamicAppIcon(iconResKey = item.iconResKey, accentColorHex = "#00B887", appName = item.appName, size = 48.dp)
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(item.appName, style = MaterialTheme.typography.titleMedium)
        Text(item.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
