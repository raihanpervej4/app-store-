package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.ApkInspectionResult
import com.example.data.PaymentAndLicenseService
import kotlinx.coroutines.launch
import com.example.model.AdminLog
import com.example.model.AppLicense
import com.example.model.AppReport
import com.example.model.AppReview
import com.example.model.Category
import com.example.model.MarketplaceApp
import com.example.model.PurchaseRecord
import com.example.model.RefundRequest
import com.example.model.StoreBanner
import com.example.model.UnlockCode
import com.example.model.UserProfile
import com.example.model.WhatsAppOrder
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.LicenseStatusBadge
import com.example.ui.components.PricePill
import com.example.ui.components.RatingHistogram
import com.example.ui.components.RatingStars
import com.example.ui.components.StoreStyledCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenDark

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminManagementScreen(
  isAuthorizedAdmin: Boolean,
  initialTab: Int,
  orders: List<WhatsAppOrder>,
  unlockCodes: List<UnlockCode>,
  apps: List<MarketplaceApp>,
  reviews: List<AppReview>,
  categories: List<Category>,
  banners: List<StoreBanner>,
  purchases: List<PurchaseRecord>,
  refunds: List<RefundRequest>,
  licenses: List<AppLicense>,
  users: List<UserProfile>,
  reports: List<AppReport>,
  logs: List<AdminLog>,
  onApproveOrderAndGenerateCode: (order: WhatsAppOrder, adminNote: String?, onIssued: (UnlockCode) -> Unit) -> Unit,
  onRejectOrder: (order: WhatsAppOrder, reason: String) -> Unit,
  onRevokeOrderAccess: (order: WhatsAppOrder, reason: String) -> Unit,
  onUpdateAppPricing: (app: MarketplaceApp, pricingModel: String, priceInr: Double, discountPercent: Int) -> Unit,
  onEditApp: (MarketplaceApp) -> Unit,
  onTogglePublishApp: (MarketplaceApp) -> Unit,
  onToggleFeatureApp: (MarketplaceApp) -> Unit,
  onInspectApk: suspend (Context, Uri, Uri?) -> Result<ApkInspectionResult>,
  onPushAppUpdate: (MarketplaceApp, String, Long, Long, String, String, String?, String) -> Unit,
  onDeleteApp: (MarketplaceApp) -> Unit,
  onModerateReview: (String, String, String?) -> Unit,
  onSaveCategory: (String, String, String, Int) -> Unit,
  onDeleteCategory: (String) -> Unit,
  onSaveBanner: (StoreBanner) -> Unit,
  onDeleteBanner: (String) -> Unit,
  onProcessRefund: (RefundRequest, Boolean) -> Unit,
  onUpdateLicenseStatus: (String, String, String?) -> Unit,
  onUpdateUserStatus: (String, String) -> Unit,
  onResolveReport: (String, String, String) -> Unit,
  onNotifyMessage: (String) -> Unit,
  onBack: () -> Unit,
) {
  if (!isAuthorizedAdmin) {
    EmptyStoreState(
      icon = Icons.Filled.Lock,
      title = "Administrator Access Required",
      subtitle = "Unauthorized accounts cannot access administrative modules.",
    )
    return
  }

  val context = LocalContext.current
  @Suppress("DEPRECATION")
  val clipboard = LocalClipboardManager.current

  var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 6)) }
  val tabs = listOf(
    "Orders & Codes (${orders.count { it.status == "pending" }})",
    "Apps (${apps.size})",
    "Reviews (${reviews.size})",
    "Categories & Banners",
    "Purchases & Licenses",
    "Users & Reports",
    "Audit Logs",
  )

  var orderFilter by remember { mutableStateOf("all") }
  var rejectTarget by remember { mutableStateOf<WhatsAppOrder?>(null) }
  var revokeTarget by remember { mutableStateOf<WhatsAppOrder?>(null) }
  var priceEditTarget by remember { mutableStateOf<MarketplaceApp?>(null) }
  var updateTarget by remember { mutableStateOf<MarketplaceApp?>(null) }
  var replyTarget by remember { mutableStateOf<AppReview?>(null) }
  var showAddCategory by remember { mutableStateOf(false) }
  var showAddBanner by remember { mutableStateOf(false) }

  val codeMap = remember(unlockCodes) { unlockCodes.associateBy { it.id } }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Store Management") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("admin_management_screen"),
    ) {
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
          // 0: WHATSAPP ORDERS & UNLOCK CODES
          0 -> {
            item {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                val filterItems = listOf(
                  "all" to "All (${orders.size})",
                  "pending" to "Pending (${orders.count { it.status == "pending" }})",
                  "approved" to "Approved (${orders.count { it.status == "approved" }})",
                  "unlocked" to "Unlocked (${orders.count { it.status == "unlocked" }})",
                  "rejected" to "Rejected (${orders.count { it.status == "rejected" }})",
                  "revoked" to "Revoked (${orders.count { it.status == "revoked" }})",
                )
                filterItems.forEach { (key, label) ->
                  FilterChip(
                    selected = orderFilter == key,
                    onClick = { orderFilter = key },
                    label = { Text(label) },
                    modifier = Modifier.height(48.dp),
                  )
                }
              }
            }

            val visibleOrders = if (orderFilter == "all") orders else orders.filter { it.status == orderFilter }
            if (visibleOrders.isEmpty()) {
              item {
                EmptyStoreState(
                  icon = Icons.Filled.ShoppingBag,
                  title = "No Orders in This Filter",
                  subtitle = "Customer WhatsApp orders requiring manual verification appear here.",
                )
              }
            } else {
              items(visibleOrders, key = { it.orderId }) { order ->
                val linkedCode = order.unlockCodeId?.let { codeMap[it] }
                val (statusBg, statusFg) = when (order.status) {
                  "approved" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                  "unlocked" -> WhatsAppGreen.copy(alpha = 0.16f) to WhatsAppGreenDark
                  "rejected", "revoked" -> CoralAlert.copy(alpha = 0.14f) to CoralAlert
                  else -> AmberGold.copy(alpha = 0.18f) to AmberGold
                }

                StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(order.appName, style = MaterialTheme.typography.titleMedium)
                        Text(
                          text = "Order: ${order.orderId} · ₹${order.amountInr.toInt()}",
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                      Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                          text = order.status.uppercase(),
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = statusFg,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                      }
                    }

                    Text("Customer: ${order.userDisplayName} (${order.userEmail})", style = MaterialTheme.typography.bodySmall)
                    Text("User ID: ${order.userId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (!order.paymentReference.isNullOrBlank()) {
                      Text("Payment Ref / Note: ${order.paymentReference}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!order.adminNote.isNullOrBlank()) {
                      Text("Admin Note: ${order.adminNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (!order.unlockCodeId.isNullOrBlank()) {
                      Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(10.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Column(modifier = Modifier.weight(1f)) {
                            Text(
                              text = "Unlock Code (${linkedCode?.status?.uppercase() ?: "ISSUED"})",
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                              text = order.unlockCodeId,
                              style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                            )
                          }
                          IconButton(
                            onClick = {
                              clipboard.setText(AnnotatedString(order.unlockCodeId))
                              onNotifyMessage("Copied code ${order.unlockCodeId}")
                            },
                          ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy unlock code")
                          }
                        }
                      }
                    }

                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      if (order.status == "pending") {
                        Button(
                          onClick = {
                            onApproveOrderAndGenerateCode(order, "Manually verified via WhatsApp") { issued ->
                              val msg = PaymentAndLicenseService.buildUnlockCodeWhatsAppMessage(order, issued.code)
                              PaymentAndLicenseService.shareUnlockCodeToWhatsApp(context, msg)
                            }
                          },
                          modifier = Modifier.height(48.dp),
                        ) {
                          Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Approve & Generate Code")
                        }
                        OutlinedButton(
                          onClick = { rejectTarget = order },
                          modifier = Modifier.height(48.dp),
                        ) {
                          Icon(Icons.Filled.Block, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Reject", color = CoralAlert)
                        }
                      }

                      if ((order.status == "approved" || order.status == "unlocked") && !order.unlockCodeId.isNullOrBlank()) {
                        Button(
                          onClick = {
                            val msg = PaymentAndLicenseService.buildUnlockCodeWhatsAppMessage(order, order.unlockCodeId)
                            PaymentAndLicenseService.shareUnlockCodeToWhatsApp(context, msg)
                              .onFailure { onNotifyMessage("Could not open share sheet: ${it.localizedMessage}") }
                          },
                          colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                          modifier = Modifier.height(48.dp),
                        ) {
                          Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Send Code on WhatsApp")
                        }
                        OutlinedButton(
                          onClick = { revokeTarget = order },
                          modifier = Modifier.height(48.dp),
                        ) {
                          Icon(Icons.Filled.Block, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Revoke Access", color = CoralAlert)
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          // 1: APPLICATIONS & PREMIUM PRICING
          1 -> {
            items(apps, key = { it.id }) { app ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(app.name, style = MaterialTheme.typography.titleMedium)
                      Text("${app.packageName} · v${app.versionName} (${app.versionCode})", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(app.status.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                      PricePill(app)
                    }
                  }
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    OutlinedButton(onClick = { onTogglePublishApp(app) }, modifier = Modifier.height(48.dp)) {
                      Text(if (app.status == "published") "Unpublish" else "Publish")
                    }
                    OutlinedButton(onClick = { onToggleFeatureApp(app) }, modifier = Modifier.height(48.dp)) {
                      Text(if (app.featured) "Unfeature" else "Feature")
                    }
                    OutlinedButton(onClick = { priceEditTarget = app }, modifier = Modifier.height(48.dp)) {
                      Icon(Icons.Filled.AttachMoney, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("Price")
                    }
                    IconButton(onClick = { onEditApp(app) }) {
                      Icon(Icons.Filled.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { updateTarget = app }) {
                      Icon(Icons.Filled.SystemUpdate, contentDescription = "Push APK Update")
                    }
                    IconButton(onClick = { onDeleteApp(app) }) {
                      Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                  }
                }
              }
            }
          }

          // 2: REVIEWS & RATINGS
          2 -> {
            item {
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                  Text("Marketplace Rating Statistics", style = MaterialTheme.typography.titleMedium)
                  Spacer(Modifier.height(8.dp))
                  RatingHistogram(reviews)
                }
              }
            }
            items(reviews, key = { it.id }) { rev ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${rev.appName} · ${rev.userDisplayName}", style = MaterialTheme.typography.titleSmall)
                    RatingStars(rev.rating, size = 14.dp)
                  }
                  Text(rev.title, style = MaterialTheme.typography.labelLarge)
                  Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                  Text("Status: ${rev.moderationStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { replyTarget = rev }, modifier = Modifier.height(48.dp)) { Text("Reply") }
                    OutlinedButton(onClick = { onModerateReview(rev.id, "flagged", rev.adminReply) }, modifier = Modifier.height(48.dp)) { Text("Flag") }
                    OutlinedButton(onClick = { onModerateReview(rev.id, "spam_removed", rev.adminReply) }, modifier = Modifier.height(48.dp)) { Text("Remove Spam") }
                  }
                }
              }
            }
          }

          // 3: CATEGORIES & BANNERS
          3 -> {
            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Categories (${categories.size})", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { showAddCategory = true }, modifier = Modifier.height(48.dp)) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Add Category")
                }
              }
            }
            items(categories, key = { it.id }) { cat ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text(cat.name, style = MaterialTheme.typography.titleSmall)
                    Text("${cat.slug} · order ${cat.sortOrder}", style = MaterialTheme.typography.bodySmall)
                  }
                  IconButton(onClick = { onDeleteCategory(cat.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
            item {
              Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Banners (${banners.size})", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { showAddBanner = true }, modifier = Modifier.height(48.dp)) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Add Banner")
                }
              }
            }
            items(banners, key = { it.id }) { banner ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(banner.title, style = MaterialTheme.typography.titleSmall)
                    Text(banner.subtitle, style = MaterialTheme.typography.bodySmall)
                  }
                  IconButton(onClick = { onDeleteBanner(banner.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete banner", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }

          // 4: PURCHASE HISTORY, REFUNDS & LICENSES
          4 -> {
            item { Text("Purchase History (${purchases.size})", style = MaterialTheme.typography.titleLarge) }
            items(purchases, key = { it.id }) { p ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.appName, style = MaterialTheme.typography.titleSmall)
                    Text("₹${"%.2f".format(p.amountInr)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                  }
                  Text("${p.userEmail} · #${p.receiptNumber} · ${p.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                  Text(
                    text = "Status: ${p.status.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (p.status == "verified") WhatsAppGreenDark else CoralAlert,
                  )
                }
              }
            }
            item { Text("Issued Licenses (${licenses.size})", style = MaterialTheme.typography.titleLarge) }
            items(licenses, key = { it.id }) { lic ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(lic.packageName, style = MaterialTheme.typography.titleSmall)
                  LicenseStatusBadge(lic.licenseStatus, lic.offlineGraceDays)
                  Text("User: ${lic.userId} · Token: ${lic.licenseToken}", style = MaterialTheme.typography.labelSmall)
                  if (!lic.unlockCode.isNullOrBlank()) {
                    Text("Code: ${lic.unlockCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lic.licenseStatus != "revoked") {
                      OutlinedButton(
                        onClick = { onUpdateLicenseStatus(lic.id, "revoked", "Revoked by Admin") },
                        modifier = Modifier.height(48.dp),
                      ) { Text("Revoke License") }
                    } else {
                      Button(
                        onClick = { onUpdateLicenseStatus(lic.id, "active", "Restored by Admin") },
                        modifier = Modifier.height(48.dp),
                      ) { Text("Restore License") }
                    }
                  }
                }
              }
            }
            item { Text("Refund Requests (${refunds.size})", style = MaterialTheme.typography.titleLarge) }
            items(refunds, key = { it.id }) { ref ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("${ref.appName} · ₹${"%.2f".format(ref.amountInr)}", style = MaterialTheme.typography.titleSmall)
                  Text("Reason: ${ref.reason} · Status: ${ref.status}", style = MaterialTheme.typography.bodySmall)
                  if (ref.status == "requested") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(onClick = { onProcessRefund(ref, true) }, modifier = Modifier.height(48.dp)) { Text("Approve & Revoke") }
                      OutlinedButton(onClick = { onProcessRefund(ref, false) }, modifier = Modifier.height(48.dp)) { Text("Reject") }
                    }
                  }
                }
              }
            }
          }

          // 5: USERS & REPORTS
          5 -> {
            item { Text("Registered Users (${users.size})", style = MaterialTheme.typography.titleLarge) }
            items(users, key = { it.uid }) { user ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${user.displayName} (${user.role})", style = MaterialTheme.typography.titleSmall)
                    Text("${user.email} · ${user.accountStatus}", style = MaterialTheme.typography.bodySmall)
                    Text("UID: ${user.uid}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  if (user.role != "admin") {
                    OutlinedButton(
                      onClick = {
                        val next = if (user.accountStatus == "active") "suspended" else "active"
                        onUpdateUserStatus(user.uid, next)
                      },
                      modifier = Modifier.height(48.dp),
                    ) {
                      Text(if (user.accountStatus == "active") "Suspend" else "Activate")
                    }
                  }
                }
              }
            }
            item { Text("Reports (${reports.size})", style = MaterialTheme.typography.titleLarge) }
            items(reports, key = { it.id }) { rep ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("${rep.targetType.uppercase()}: ${rep.targetName}", style = MaterialTheme.typography.titleSmall)
                  Text("Reason: ${rep.reason} · Status: ${rep.status}", style = MaterialTheme.typography.bodySmall)
                  if (rep.status == "open") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(onClick = { onResolveReport(rep.id, "resolved", "Action taken by admin") }, modifier = Modifier.height(48.dp)) { Text("Resolve") }
                      OutlinedButton(onClick = { onResolveReport(rep.id, "dismissed", "Dismissed") }, modifier = Modifier.height(48.dp)) { Text("Dismiss") }
                    }
                  }
                }
              }
            }
          }

          // 6: AUDIT LOGS
          6 -> {
            item { Text("Immutable Audit Logs (${logs.size})", style = MaterialTheme.typography.titleLarge) }
            items(logs, key = { it.id }) { log ->
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("${log.action} · ${log.targetCollection}/${log.targetId}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                  Text(log.summary, style = MaterialTheme.typography.bodySmall)
                  Text("By ${log.adminEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }
      }
    }
  }

  rejectTarget?.let { order ->
    var reason by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { rejectTarget = null },
      title = { Text("Reject Order ${order.orderId}") },
      text = {
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text("Rejection reason *") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRejectOrder(order, reason)
            rejectTarget = null
          },
          enabled = reason.trim().length >= 3,
          colors = ButtonDefaults.buttonColors(containerColor = CoralAlert, contentColor = Color.White),
          modifier = Modifier.height(48.dp),
        ) {
          Text("Reject Order")
        }
      },
      dismissButton = {
        TextButton(onClick = { rejectTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
      },
    )
  }

  revokeTarget?.let { order ->
    var reason by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { revokeTarget = null },
      title = { Text("Revoke Premium Access (${order.appName})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "This immediately disables the unlock code, order, verified purchase, and user license for ${order.userEmail}.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Revocation reason *") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onRevokeOrderAccess(order, reason)
            revokeTarget = null
          },
          enabled = reason.trim().length >= 3,
          colors = ButtonDefaults.buttonColors(containerColor = CoralAlert, contentColor = Color.White),
          modifier = Modifier.height(48.dp),
        ) {
          Text("Revoke Access")
        }
      },
      dismissButton = {
        TextButton(onClick = { revokeTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
      },
    )
  }

  priceEditTarget?.let { app ->
    var pricingModel by remember(app.id) { mutableStateOf(app.pricingModel) }
    var priceStr by remember(app.id) { mutableStateOf(if (app.priceInr > 0) app.priceInr.toInt().toString() else "199") }
    var discountStr by remember(app.id) { mutableStateOf(app.discountPercent.toString()) }
    AlertDialog(
      onDismissRequest = { priceEditTarget = null },
      title = { Text("Manage Price: ${app.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("free" to "Free", "paid" to "Paid", "monthly_sub" to "Monthly", "yearly_sub" to "Yearly").forEach { (k, lbl) ->
              FilterChip(
                selected = pricingModel == k,
                onClick = { pricingModel = k },
                label = { Text(lbl) },
                modifier = Modifier.height(48.dp),
              )
            }
          }
          if (pricingModel != "free") {
            OutlinedTextField(
              value = priceStr,
              onValueChange = { priceStr = it.filter { ch -> ch.isDigit() } },
              label = { Text("Price (INR ₹) *") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = discountStr,
              onValueChange = { discountStr = it.filter { ch -> ch.isDigit() }.take(2) },
              label = { Text("Discount % (0-95)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        val parsedPrice = priceStr.toDoubleOrNull() ?: 0.0
        val parsedDiscount = discountStr.toIntOrNull()?.coerceIn(0, 95) ?: 0
        Button(
          onClick = {
            onUpdateAppPricing(app, pricingModel, parsedPrice, parsedDiscount)
            priceEditTarget = null
          },
          enabled = pricingModel == "free" || parsedPrice >= 1.0,
          modifier = Modifier.height(48.dp),
        ) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Save Price")
        }
      },
      dismissButton = {
        TextButton(onClick = { priceEditTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
      },
    )
  }

  updateTarget?.let { app ->
    val scope = rememberCoroutineScope()
    var verName by remember(app.id) { mutableStateOf("") }
    var verCode by remember(app.id) { mutableStateOf((app.versionCode + 1).toString()) }
    var updateSizeBytes by remember(app.id) { mutableStateOf(app.fileSizeBytes) }
    var certSha by remember(app.id) { mutableStateOf("") }
    var checksum by remember(app.id) { mutableStateOf("") }
    var apkUrl by remember(app.id) { mutableStateOf(app.apkDownloadUrl ?: "") }
    var notes by remember(app.id) { mutableStateOf("") }
    var isInspecting by remember(app.id) { mutableStateOf(false) }
    var sigVerified by remember(app.id) { mutableStateOf(false) }
    var inspectStatus by remember(app.id) { mutableStateOf<String?>(null) }
    var inspectError by remember(app.id) { mutableStateOf<String?>(null) }

    val updateApkPicker = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        scope.launch {
          isInspecting = true
          inspectError = null
          onInspectApk(context, uri, null)
            .onSuccess { res ->
              updateSizeBytes = res.fileSizeBytes
              checksum = res.sha256Checksum
              if (!res.versionName.isNullOrBlank()) verName = res.versionName
              if (res.versionCode != null && res.versionCode > app.versionCode) {
                verCode = res.versionCode.toString()
              }
              if (res.signatureVerified && !res.signingCertSha256.isNullOrBlank()) {
                val matchesExisting = app.signingCertSha256.isBlank() ||
                  app.signingCertSha256.equals(res.signingCertSha256, ignoreCase = true)
                certSha = res.signingCertSha256
                if (matchesExisting) {
                  sigVerified = true
                  inspectStatus = "Verified ${res.verifiedSchemes.joinToString("/")} · Cert matches app signing key"
                } else {
                  sigVerified = false
                  inspectError = "Signing certificate SHA-256 does NOT match the published release key!"
                }
              } else {
                certSha = ""
                sigVerified = false
                inspectError = res.signatureError ?: "APK signature verification failed."
              }
            }
            .onFailure {
              sigVerified = false
              inspectError = "Failed to inspect APK: ${it.localizedMessage}"
            }
          isInspecting = false
        }
      }
    }

    val canRelease = sigVerified &&
      PaymentAndLicenseService.isValidCertFingerprint(certSha) &&
      PaymentAndLicenseService.isValidFileSha256(checksum) &&
      verName.isNotBlank() &&
      (verCode.toLongOrNull() ?: 0L) > app.versionCode &&
      notes.isNotBlank() &&
      !isInspecting

    AlertDialog(
      onDismissRequest = { updateTarget = null },
      title = { Text("Publish Update: ${app.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Current: v${app.versionName} (${app.versionCode})", style = MaterialTheme.typography.bodySmall)
          Button(
            onClick = { updateApkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) },
            enabled = !isInspecting,
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            if (isInspecting) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              Spacer(Modifier.width(8.dp))
              Text("Verifying APK...")
            } else {
              Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Select Signed Update .APK *")
            }
          }
          if (!inspectError.isNullOrBlank()) {
            Text(inspectError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          } else if (!inspectStatus.isNullOrBlank()) {
            Text(inspectStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
          }
          OutlinedTextField(value = verName, onValueChange = { verName = it }, label = { Text("New Version Name *") }, singleLine = true)
          OutlinedTextField(value = verCode, onValueChange = { verCode = it.filter { c -> c.isDigit() } }, label = { Text("New Version Code (> ${app.versionCode}) *") }, singleLine = true)
          OutlinedTextField(value = certSha, onValueChange = {}, readOnly = true, label = { Text("Signing Certificate SHA-256 *") }, singleLine = true)
          OutlinedTextField(value = checksum, onValueChange = {}, readOnly = true, label = { Text("APK File SHA-256 Checksum *") }, singleLine = true)
          OutlinedTextField(value = apkUrl, onValueChange = { apkUrl = it }, label = { Text("APK Download URL") }, singleLine = true)
          OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Changelog *") }, minLines = 2)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onPushAppUpdate(
              app,
              verName.trim(),
              verCode.toLongOrNull() ?: (app.versionCode + 1),
              updateSizeBytes,
              certSha.trim(),
              checksum.trim(),
              apkUrl.trim().ifBlank { null },
              notes.trim(),
            )
            updateTarget = null
          },
          enabled = canRelease,
          modifier = Modifier.height(48.dp),
        ) { Text("Release Update") }
      },
      dismissButton = { TextButton(onClick = { updateTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") } },
    )
  }

  replyTarget?.let { rev ->
    var replyText by remember { mutableStateOf(rev.adminReply ?: "") }
    AlertDialog(
      onDismissRequest = { replyTarget = null },
      title = { Text("Reply to ${rev.userDisplayName}") },
      text = {
        OutlinedTextField(
          value = replyText,
          onValueChange = { replyText = it },
          label = { Text("Official Admin Response") },
          minLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onModerateReview(rev.id, "approved", replyText)
            replyTarget = null
          },
          enabled = replyText.isNotBlank(),
          modifier = Modifier.height(48.dp),
        ) { Text("Post Reply") }
      },
      dismissButton = { TextButton(onClick = { replyTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") } },
    )
  }

  if (showAddCategory) {
    var catName by remember { mutableStateOf("") }
    var catAccent by remember { mutableStateOf("#00B887") }
    AlertDialog(
      onDismissRequest = { showAddCategory = false },
      title = { Text("New Category") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("Category Name") }, singleLine = true)
          OutlinedTextField(value = catAccent, onValueChange = { catAccent = it }, label = { Text("Accent Hex") }, singleLine = true)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveCategory(catName, "apps", catAccent, categories.size)
            showAddCategory = false
          },
          enabled = catName.trim().length >= 2,
          modifier = Modifier.height(48.dp),
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showAddCategory = false }, modifier = Modifier.height(48.dp)) { Text("Cancel") } },
    )
  }

  if (showAddBanner) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var cta by remember { mutableStateOf("Explore Now") }
    var artKey by remember { mutableStateOf("hero") }
    AlertDialog(
      onDismissRequest = { showAddBanner = false },
      title = { Text("New Promotional Banner") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Banner Title") }, singleLine = true)
          OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle") }, singleLine = true)
          OutlinedTextField(value = cta, onValueChange = { cta = it }, label = { Text("Button Label") }, singleLine = true)
          OutlinedTextField(value = artKey, onValueChange = { artKey = it }, label = { Text("Artwork Key (hero / editors / gaming)") }, singleLine = true)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveBanner(
              StoreBanner(
                title = title,
                subtitle = subtitle,
                ctaLabel = cta,
                artworkKey = artKey,
                sortOrder = banners.size,
                active = true,
              )
            )
            showAddBanner = false
          },
          enabled = title.trim().length >= 2 && subtitle.trim().length >= 2,
          modifier = Modifier.height(48.dp),
        ) { Text("Create Banner") }
      },
      dismissButton = { TextButton(onClick = { showAddBanner = false }, modifier = Modifier.height(48.dp)) { Text("Cancel") } },
    )
  }
}
