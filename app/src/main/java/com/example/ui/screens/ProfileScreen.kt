package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.signOut
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.StoreStyledCard

@Composable
fun ProfileScreen(
  email: String,
  userProfile: UserProfile?,
  isAuthorizedAdmin: Boolean,
  notifications: List<UserNotification>,
  onMarkNotificationRead: (String) -> Unit,
  onOpenAdminDashboard: () -> Unit,
  onSignedOut: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("profile_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text("Account & Security", style = MaterialTheme.typography.headlineMedium)
    }

    // Account Identity Card
    item {
      StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
            ) {
              Icon(
                imageVector = if (isAuthorizedAdmin) Icons.Filled.AdminPanelSettings else Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                  .padding(14.dp)
                  .size(28.dp),
              )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = userProfile?.displayName?.ifBlank { "RaihanX Member" } ?: "RaihanX Member",
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                text = email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Surface(
            color = if (isAuthorizedAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = if (isAuthorizedAdmin) Icons.Filled.AdminPanelSettings else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = if (isAuthorizedAdmin) "Permanent Full Administrator (Server Verified)" else "Verified Marketplace User",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }

          if (isAuthorizedAdmin) {
            Button(
              onClick = onOpenAdminDashboard,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("profile_open_admin_button"),
            ) {
              Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("Open Admin Control Center")
            }
          }
        }
      }
    }

    // Licensing & Security Info
    item {
      StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(12.dp))
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Zero-Trust Marketplace Protection", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Google OAuth + Firestore Security Rules enforce role isolation. Publishing & store customization are permanently restricted to authorized administrator accounts.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Notifications Inbox
    item {
      Text("Notifications (${notifications.count { !it.read }} unread)", style = MaterialTheme.typography.titleLarge)
    }

    if (notifications.isEmpty()) {
      item {
        EmptyStoreState(
          icon = Icons.Filled.NotificationsNone,
          title = "All Caught Up",
          subtitle = "App updates, purchase receipts, and license status notices appear here.",
        )
      }
    } else {
      items(notifications, key = { it.id }) { notif ->
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(notif.title, style = MaterialTheme.typography.titleSmall)
              Text(notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!notif.read) {
              TextButton(
                onClick = { onMarkNotificationRead(notif.id) },
                modifier = Modifier.height(48.dp),
              ) {
                Text("Mark Read")
              }
            }
          }
        }
      }
    }

    // Sign Out
    item {
      Spacer(Modifier.height(6.dp))
      OutlinedButton(
        onClick = {
          signOut(credentialManager = credentialManager, scope = scope, onSignOutComplete = onSignedOut)
        },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("sign_out_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Sign Out")
      }
      Spacer(Modifier.height(24.dp))
    }
  }
}
