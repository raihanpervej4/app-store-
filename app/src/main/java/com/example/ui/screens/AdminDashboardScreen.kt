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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AdminDashboardStats
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.StoreStyledCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.AmberGold

@Composable
fun AdminDashboardScreen(
  isAuthorizedAdmin: Boolean,
  adminEmail: String,
  stats: AdminDashboardStats,
  onOpenUploadStudio: () -> Unit,
  onOpenVisualEditor: () -> Unit,
  onOpenManagementTab: (Int) -> Unit,
) {
  if (!isAuthorizedAdmin) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      verticalArrangement = Arrangement.Center,
    ) {
      EmptyStoreState(
        icon = Icons.Filled.Lock,
        title = "Administrator Access Denied",
        subtitle = "Admin Control Center is restricted exclusively to verified authorized administrator accounts.",
      )
    }
    return
  }

  val kpis = listOf(
    "Pending Orders" to "${stats.pendingOrders}",
    "Approved Orders" to "${stats.approvedOrders}",
    "Rejected Orders" to "${stats.rejectedOrders}",
    "Total Apps" to "${stats.totalApplications}",
    "Published Apps" to "${stats.publishedApplications}",
    "Pending / Draft" to "${stats.pendingApplications}",
    "Total Users" to "${stats.totalUsers}",
    "Total Downloads" to formatCompactCount(stats.totalDownloads),
    "Total Purchases" to "${stats.totalPurchases}",
    "Total Revenue" to "₹${"%.0f".format(stats.totalRevenueInr)}",
    "Total Reviews" to "${stats.totalReviews}",
    "Active Subs" to "${stats.activeSubscriptions}",
  )

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("admin_dashboard_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(8.dp))
          Text("Admin Control Center", style = MaterialTheme.typography.headlineMedium)
        }
        Text(
          text = "Authenticated as Full Administrator: $adminEmail",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    if (stats.pendingOrders > 0) {
      item {
        Surface(
          onClick = { onOpenManagementTab(0) },
          color = AmberGold.copy(alpha = 0.16f),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth().testTag("pending_orders_alert_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = AmberGold)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${stats.pendingOrders} Pending WhatsApp Order(s)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              )
              Text(
                text = "Tap to manually verify payment & generate single-use unlock codes.",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }
    }

    // Primary Studio Actions
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onOpenUploadStudio,
          modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .testTag("open_upload_studio_button"),
        ) {
          Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Upload Studio")
        }
        Button(
          onClick = onOpenVisualEditor,
          modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .testTag("open_visual_editor_button"),
        ) {
          Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Visual Editor")
        }
      }
    }

    // 12-KPI Grid (3x4)
    item {
      Text("Marketplace & Order Overview", style = MaterialTheme.typography.titleLarge)
      Spacer(Modifier.height(8.dp))
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        kpis.chunked(3).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowItems.forEach { (label, value) ->
              StoreStyledCard(modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Management Modules
    item {
      Text("Management Modules", style = MaterialTheme.typography.titleLarge)
    }

    val modules = listOf(
      Triple(0, "WhatsApp Orders & Unlock Codes", "Approve/reject orders, generate single-use codes, send on WhatsApp & revoke access") to Icons.Filled.ShoppingBag,
      Triple(1, "Applications & Premium Prices", "Manage prices, publish, unpublish, feature, push APK updates, or delete listings") to Icons.Filled.Apps,
      Triple(2, "Reviews & Ratings", "Moderate reviews, inspect rating stats, remove spam, post replies") to Icons.Filled.RateReview,
      Triple(3, "Categories & Banners", "Configure store categories and promotional hero banners") to Icons.Filled.Category,
      Triple(4, "Purchase History, Refunds & Licenses", "Inspect verified purchases, process refunds, revoke/restore licenses") to Icons.Filled.Payments,
      Triple(5, "Users & Reports", "Inspect user accounts, suspend abuse, resolve user reports") to Icons.Filled.People,
      Triple(6, "Audit Logs", "Immutable trail of every administrator action") to Icons.Filled.History,
    )

    items(modules.size) { index ->
      val (info, icon) = modules[index]
      AdminModuleCard(
        icon = icon,
        title = info.second,
        subtitle = info.third,
        onClick = { onOpenManagementTab(info.first) },
      )
    }
  }
}

@Composable
private fun AdminModuleCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  StoreStyledCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.small,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier
            .padding(10.dp)
            .size(22.dp),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
