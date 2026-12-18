package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.PaymentAndLicenseService
import com.example.model.AppLicense
import com.example.model.AppReview
import com.example.model.AppVersion
import com.example.model.MarketplaceApp
import com.example.model.PurchaseRecord
import com.example.model.WhatsAppOrder
import com.example.ui.components.DynamicAppIcon
import com.example.ui.components.LicenseStatusBadge
import com.example.ui.components.PricePill
import com.example.ui.components.RatingHistogram
import com.example.ui.components.RatingStars
import com.example.ui.components.StoreStyledCard
import com.example.ui.components.formatBytes
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatPriceLabel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppGreenDark
import com.example.ui.theme.parseHexColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
  app: MarketplaceApp?,
  currentUserId: String,
  reviews: List<AppReview>,
  versions: List<AppVersion>,
  isWishlisted: Boolean,
  isFavorited: Boolean,
  userLicense: AppLicense?,
  userPurchase: PurchaseRecord?,
  userOrdersForApp: List<WhatsAppOrder>,
  isAuthorizedAdmin: Boolean,
  isBusy: Boolean,
  onBack: () -> Unit,
  onToggleWishlist: () -> Unit,
  onToggleFavorite: () -> Unit,
  onDownloadOrInstall: () -> Unit,
  onBuyNowWhatsApp: (paymentReference: String?) -> Unit,
  onContactAdminWhatsApp: (orderId: String?) -> Unit,
  onRedeemUnlockCode: (code: String) -> Unit,
  onSubmitPaymentReference: (orderId: String, reference: String) -> Unit,
  onSubmitReview: (rating: Int, title: String, comment: String) -> Unit,
  onSubmitReport: (reason: String) -> Unit,
  onAdminEditApp: () -> Unit,
) {
  var showCheckoutDialog by remember { mutableStateOf(false) }
  var checkoutInitialTab by remember { mutableIntStateOf(0) }
  var paymentRefTarget by remember { mutableStateOf<WhatsAppOrder?>(null) }
  var showReviewDialog by remember { mutableStateOf(false) }
  var showReportDialog by remember { mutableStateOf(false) }
  var showVersionsDialog by remember { mutableStateOf(false) }

  if (app == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Application") },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
        )
      }
    ) { padding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }
    }
    return
  }

  val isLicenseRevoked = userLicense?.licenseStatus == "revoked"
  val hasEntitlement = app.pricingModel == "free" || (
    !isLicenseRevoked && (
      userLicense?.licenseStatus == "active" ||
      userPurchase?.status == "verified"
    )
  )
  val latestOrder = userOrdersForApp.firstOrNull()
  val accent = parseHexColor(app.accentColorHex, MaterialTheme.colorScheme.primary)

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(app.name, maxLines = 1) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = onToggleWishlist, modifier = Modifier.testTag("wishlist_button")) {
            Icon(
              imageVector = if (isWishlisted) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
              contentDescription = "Wishlist",
              tint = if (isWishlisted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("favorite_button")) {
            Icon(
              imageVector = if (isFavorited) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
              contentDescription = "Favorite",
              tint = if (isFavorited) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
          }
          if (isAuthorizedAdmin) {
            IconButton(onClick = onAdminEditApp, modifier = Modifier.testTag("admin_edit_app_button")) {
              Icon(Icons.Filled.Edit, contentDescription = "Edit in Admin Studio")
            }
          }
          IconButton(onClick = { showReportDialog = true }, modifier = Modifier.testTag("report_app_button")) {
            Icon(Icons.Filled.Flag, contentDescription = "Report app")
          }
        },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("app_detail_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero Header
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              DynamicAppIcon(
                iconResKey = app.iconResKey,
                accentColorHex = app.accentColorHex,
                iconUrl = app.iconUrl,
                appName = app.name,
                size = 76.dp,
              )
              Spacer(Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(app.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                  text = app.developerName,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = app.categoryName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  PricePill(app)
                }
              }
            }

            // Metrics Strip
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.08f))
                .padding(vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              MetricColumn(
                value = if (reviews.isNotEmpty()) String.format("%.1f ★", reviews.map { it.rating }.average())
                else if (app.reviewCount > 0) String.format("%.1f ★", app.averageRating) else "New",
                label = "${maxOf(reviews.size, app.reviewCount.toInt())} reviews",
              )
              MetricColumn(value = formatBytes(app.fileSizeBytes), label = "APK Size")
              MetricColumn(value = formatCompactCount(app.downloadCount), label = "Downloads")
              MetricColumn(value = app.minAndroidVersion, label = "Min OS")
            }

            // License Badge if user has one
            if (userLicense != null) {
              LicenseStatusBadge(
                status = userLicense.licenseStatus,
                offlineGraceDays = userLicense.offlineGraceDays,
              )
              if (isLicenseRevoked && !userLicense.revokedReason.isNullOrBlank()) {
                Text(
                  text = "Revocation reason: ${userLicense.revokedReason}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }

            // WhatsApp Order Status Banner (if user placed a manual order)
            AnimatedVisibility(visible = latestOrder != null && (!hasEntitlement || isLicenseRevoked)) {
              latestOrder?.let { order ->
                val bannerColor = when (order.status) {
                  "approved" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                  "rejected", "revoked" -> CoralAlert.copy(alpha = 0.14f)
                  else -> AmberGold.copy(alpha = 0.16f)
                }
                Surface(
                  color = bannerColor,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(
                    1.dp,
                    when (order.status) {
                      "approved" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                      "rejected", "revoked" -> CoralAlert.copy(alpha = 0.45f)
                      else -> AmberGold.copy(alpha = 0.45f)
                    },
                  ),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = "Order ${order.orderId}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      )
                      Text(
                        text = when (order.status) {
                          "pending" -> "AWAITING ADMIN VERIFICATION"
                          "approved" -> "APPROVED — READY TO UNLOCK"
                          "rejected" -> "REJECTED"
                          "revoked" -> "ACCESS REVOKED"
                          else -> order.status.uppercase()
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      )
                    }
                    if (!order.paymentReference.isNullOrBlank()) {
                      Text("Payment Ref: ${order.paymentReference}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!order.adminNote.isNullOrBlank()) {
                      Text("Admin Note: ${order.adminNote}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      if (order.status == "approved") {
                        Button(
                          onClick = {
                            checkoutInitialTab = 1
                            showCheckoutDialog = true
                          },
                          modifier = Modifier.height(48.dp),
                        ) {
                          Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(Modifier.width(6.dp))
                          Text("Enter Unlock Code")
                        }
                      } else if (order.status == "pending") {
                        OutlinedButton(
                          onClick = { paymentRefTarget = order },
                          modifier = Modifier.height(48.dp),
                        ) {
                          Text(if (order.paymentReference.isNullOrBlank()) "Add Payment Ref" else "Update Ref")
                        }
                      }
                    }
                  }
                }
              }
            }

            // Primary Install / Buy Now CTA
            if (hasEntitlement && !isLicenseRevoked) {
              Button(
                onClick = onDownloadOrInstall,
                enabled = !isBusy,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .testTag("primary_install_purchase_button"),
              ) {
                if (isBusy) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                } else {
                  Icon(Icons.Filled.Download, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Install Verified APK (v${app.versionName})")
                }
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isLicenseRevoked) {
                  Surface(
                    color = CoralAlert.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Filled.Lock, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(8.dp))
                      Text(
                        text = "Premium access revoked by Administrator. Contact Admin or place a new order to restore access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralAlert,
                      )
                    }
                  }
                }

                Button(
                  onClick = {
                    checkoutInitialTab = 0
                    showCheckoutDialog = true
                  },
                  enabled = !isBusy,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppGreen,
                    contentColor = Color.White,
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("primary_install_purchase_button"),
                ) {
                  if (isBusy) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      color = Color.White,
                      strokeWidth = 2.dp,
                    )
                  } else {
                    Icon(Icons.Filled.ShoppingBag, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buy Now · ${formatPriceLabel(app)} via WhatsApp")
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      checkoutInitialTab = 1
                      showCheckoutDialog = true
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                      .weight(1f)
                      .height(48.dp)
                      .testTag("enter_unlock_code_button"),
                  ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enter Unlock Code", maxLines = 1)
                  }

                  OutlinedButton(
                    onClick = { onContactAdminWhatsApp(latestOrder?.orderId) },
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, WhatsAppGreenDark),
                    modifier = Modifier
                      .weight(1f)
                      .height(48.dp)
                      .testTag("contact_admin_whatsapp_button"),
                  ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = WhatsAppGreenDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Contact Admin", color = WhatsAppGreenDark, maxLines = 1)
                  }
                }

                Text(
                  text = "Admin WhatsApp: ${PaymentAndLicenseService.ADMIN_WHATSAPP_INTL} · Manual payment verification required before code issuance.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Uploaded Cover / Banner / Feature Graphic Showcase
      val heroVisuals = listOfNotNull(
        app.bannerUrl?.takeIf { it.isNotBlank() }?.let { "Promotional Banner" to it },
        app.featureGraphicUrl?.takeIf { it.isNotBlank() }?.let { "Feature Graphic" to it },
        app.coverUrl?.takeIf { it.isNotBlank() }?.let { "Cover Image" to it },
      )
      if (heroVisuals.isNotEmpty()) {
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(heroVisuals) { (label, mediaRef) ->
              Box(
                modifier = Modifier
                  .width(280.dp)
                  .height(152.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(accent.copy(alpha = 0.14f)),
              ) {
                AsyncImage(
                  model = mediaRef,
                  contentDescription = "${app.name} $label",
                  modifier = Modifier.fillMaxSize(),
                  contentScale = ContentScale.Crop,
                )
              }
            }
          }
        }
      }

      // Screenshots Carousel
      if (app.screenshots.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Screenshots", style = MaterialTheme.typography.titleLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(app.screenshots) { url ->
                Box(
                  modifier = Modifier
                    .width(210.dp)
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                      Brush.linearGradient(listOf(accent.copy(alpha = 0.25f), MaterialTheme.colorScheme.surfaceVariant))
                    ),
                ) {
                  AsyncImage(
                    model = url,
                    contentDescription = "${app.name} screenshot",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                  )
                }
              }
            }
          }
        }
      }

      // About & What's New
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("About this app", style = MaterialTheme.typography.titleLarge)
            Text(app.shortDescription, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(app.fullDescription, style = MaterialTheme.typography.bodyMedium)

            if (app.changelog.isNotBlank()) {
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("What's New · v${app.versionName}", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showVersionsDialog = true }, modifier = Modifier.height(48.dp)) {
                  Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Version History (${versions.size})")
                }
              }
              Text(app.changelog, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }

      // APK Security & Integrity Verification
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.width(8.dp))
              Text("APK Integrity & Package Metadata", style = MaterialTheme.typography.titleMedium)
            }
            DetailMonoRow("Package ID", app.packageName)
            DetailMonoRow("Version", "${app.versionName} (code ${app.versionCode})")
            DetailMonoRow("SHA-256", app.apkChecksumSha256.ifBlank { "Pending checksum" })
            DetailMonoRow("Signing Cert", app.signingCertSha256.ifBlank { "Pending signature" })

            if (app.permissionsList.isNotEmpty()) {
              Spacer(Modifier.height(4.dp))
              Text("Declared Permissions", style = MaterialTheme.typography.titleSmall)
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                app.permissionsList.forEach { perm ->
                  AssistChip(onClick = {}, label = { Text(perm, style = MaterialTheme.typography.labelSmall) })
                }
              }
            }
          }
        }
      }

      // Ratings & Genuine User Reviews
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Ratings & Reviews", style = MaterialTheme.typography.titleLarge)
              OutlinedButton(
                onClick = { showReviewDialog = true },
                modifier = Modifier
                  .height(48.dp)
                  .testTag("write_review_button"),
              ) {
                Icon(Icons.Filled.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Write Review")
              }
            }

            RatingHistogram(reviews)

            if (reviews.isEmpty()) {
              Text(
                text = "No verified user reviews yet. Be the first to share genuine feedback!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              reviews.forEach { rev ->
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(rev.userDisplayName, style = MaterialTheme.typography.titleSmall)
                    RatingStars(rev.rating, size = 14.dp)
                  }
                  Text(rev.title, style = MaterialTheme.typography.labelLarge)
                  Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                  if (!rev.adminReply.isNullOrBlank()) {
                    Surface(
                      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    ) {
                      Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                          text = "Developer / Admin Response",
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.primary,
                        )
                        Text(rev.adminReply, style = MaterialTheme.typography.bodySmall)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCheckoutDialog) {
    CheckoutDialog(
      app = app,
      currentUserId = currentUserId,
      latestOrder = latestOrder,
      initialTab = checkoutInitialTab,
      isBusy = isBusy,
      onDismiss = { showCheckoutDialog = false },
      onBuyNowWhatsApp = { paymentRef ->
        showCheckoutDialog = false
        onBuyNowWhatsApp(paymentRef)
      },
      onContactAdminWhatsApp = { orderId ->
        onContactAdminWhatsApp(orderId)
      },
      onRedeemUnlockCode = { code ->
        showCheckoutDialog = false
        onRedeemUnlockCode(code)
      },
    )
  }

  paymentRefTarget?.let { order ->
    var refInput by remember(order.orderId) { mutableStateOf(order.paymentReference ?: "") }
    AlertDialog(
      onDismissRequest = { paymentRefTarget = null },
      title = { Text("Payment Reference (${order.orderId})") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Submit your UPI / transaction reference ID. Admin will manually verify payment before issuing an unlock code.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = refInput,
            onValueChange = { refInput = it },
            label = { Text("UPI Ref / UTR / Note *") },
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
          Text("Submit Reference")
        }
      },
      dismissButton = {
        TextButton(onClick = { paymentRefTarget = null }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
      },
    )
  }

  if (showReviewDialog) {
    WriteReviewDialog(
      appName = app.name,
      onDismiss = { showReviewDialog = false },
      onSubmit = { rating, title, comment ->
        showReviewDialog = false
        onSubmitReview(rating, title, comment)
      },
    )
  }

  if (showReportDialog) {
    ReportDialog(
      targetName = app.name,
      onDismiss = { showReportDialog = false },
      onSubmit = { reason ->
        showReportDialog = false
        onSubmitReport(reason)
      },
    )
  }

  if (showVersionsDialog) {
    AlertDialog(
      onDismissRequest = { showVersionsDialog = false },
      title = { Text("Release Version History") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (versions.isEmpty()) {
            Text("Current version: v${app.versionName} (${app.versionCode})")
          } else {
            versions.forEach { ver ->
              Column {
                Text("v${ver.versionName} (code ${ver.versionCode})", style = MaterialTheme.typography.titleSmall)
                Text(ver.changelog.ifBlank { "Release build" }, style = MaterialTheme.typography.bodySmall)
                Text(
                  "SHA-256: ${ver.apkChecksumSha256.take(24)}...",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showVersionsDialog = false }) { Text("Close") }
      },
    )
  }
}

@Composable
private fun MetricColumn(value: String, label: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun DetailMonoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall,
      maxLines = 1,
    )
  }
}

@Composable
private fun WriteReviewDialog(
  appName: String,
  onDismiss: () -> Unit,
  onSubmit: (Int, String, String) -> Unit,
) {
  var rating by remember { mutableIntStateOf(5) }
  var title by remember { mutableStateOf("") }
  var comment by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Rate $appName") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          for (star in 1..5) {
            IconButton(onClick = { rating = star }) {
              Icon(
                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = "$star stars",
                tint = if (star <= rating) AmberGold else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(30.dp),
              )
            }
          }
        }
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Review headline") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = comment,
          onValueChange = { comment = it },
          label = { Text("Your genuine experience") },
          minLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(rating, title, comment) },
        enabled = title.trim().isNotEmpty() && comment.trim().length >= 2,
      ) {
        Text("Publish Review")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun ReportDialog(
  targetName: String,
  onDismiss: () -> Unit,
  onSubmit: (String) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Report $targetName") },
    text = {
      OutlinedTextField(
        value = reason,
        onValueChange = { reason = it },
        label = { Text("Describe policy or safety concern") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(reason) },
        enabled = reason.trim().length >= 4,
      ) {
        Text("Submit Report")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
