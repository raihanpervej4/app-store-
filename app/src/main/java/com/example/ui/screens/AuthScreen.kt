package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontFamily
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.ApkInspectionResult
import com.example.data.PaymentAndLicenseService
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.StoreStyledCard
import com.example.ui.components.formatBytes
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var showApkInspector by remember { mutableStateOf(false) }
  var isInspectingApk by remember { mutableStateOf(false) }
  var apkResult by remember { mutableStateOf<ApkInspectionResult?>(null) }
  var apkError by remember { mutableStateOf<String?>(null) }

  val authApkPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isInspectingApk = true
        apkError = null
        PaymentAndLicenseService.inspectApkUri(context, uri)
          .onSuccess { res ->
            apkResult = res
            apkError = if (!res.signatureVerified) res.signatureError else null
          }
          .onFailure { err ->
            apkResult = null
            apkError = err.localizedMessage ?: "Failed to inspect APK"
          }
        isInspectingApk = false
      }
    }
  }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = onAuthSuccess,
      onUnauthenticated = {},
      scope = scope,
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(Color(0xFF080D18), Color(0xFF0B1F24), Color(0xFF090D16))
        )
      )
      .systemBarsPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(24.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Spacer(Modifier.height(12.dp))
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(24.dp)),
        ) {
          Image(
            painter = painterResource(id = R.drawable.banner_raihanx_hero_1797503748518),
            contentDescription = "RaihanX Storefront Banner",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(Color.Transparent, Color(0xCC090D16))
                )
              )
          )
          Row(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Image(
              painter = painterResource(id = R.drawable.app_icon_foreground_1797503748751),
              contentDescription = "RaihanX Store Icon",
              modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column {
              Text(
                text = "RAIHANX STORE",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
              Text(
                text = "Discover. Download. Experience.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA7F3D0),
              )
            }
          }
        }

        Spacer(Modifier.height(24.dp))
        Text(
          text = "Verified Android App Marketplace",
          style = MaterialTheme.typography.headlineMedium,
          color = Color.White,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = "Browse curated Android releases, verify APK SHA-256 integrity, manage licenses, and publish securely.",
          style = MaterialTheme.typography.bodyLarge,
          color = Color(0xFF94A3B8),
        )
        Spacer(Modifier.height(20.dp))

        FeatureHighlightRow(
          icon = Icons.Filled.Security,
          title = "SHA-256 Verified Releases",
          subtitle = "Official Android install confirmation & signing consistency.",
        )
        Spacer(Modifier.height(12.dp))
        FeatureHighlightRow(
          icon = Icons.Filled.VerifiedUser,
          title = "Server-Side Role Enforcement",
          subtitle = "Google OAuth + Firestore rules lock publishing to authorized admins.",
        )
        Spacer(Modifier.height(12.dp))
        FeatureHighlightRow(
          icon = Icons.Filled.Apps,
          title = "Dynamic Storefront & Licensing",
          subtitle = "Live theme customization, verified purchases, and offline grace tokens.",
        )
      }

      Column(modifier = Modifier.padding(top = 24.dp)) {
        if (!errorMessage.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 12.dp),
          ) {
            Text(
              text = errorMessage!!,
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFFCA5A5),
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Button(
          onClick = {
            errorMessage = null
            isLoading = true
            onGoogleSignInClicked(
              context = context,
              credentialManager = credentialManager,
              onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
              },
              onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
              },
              scope = scope,
              onAuthCancelled = {
                isLoading = false
              },
            )
          },
          enabled = !isLoading,
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF00C896),
            contentColor = Color(0xFF042F24),
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button"),
        ) {
          if (isLoading) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = Color(0xFF042F24),
              strokeWidth = 2.5.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text("Signing in...", style = MaterialTheme.typography.titleMedium)
          } else {
            Text("Continue with Google", style = MaterialTheme.typography.titleMedium)
          }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showApkInspector = true },
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, Color(0xFF00C896).copy(alpha = 0.55f)),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("auth_inspect_apk_button"),
        ) {
          Icon(Icons.Filled.Security, contentDescription = null, tint = Color(0xFFA7F3D0), modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Inspect APK Certificate (No Sign-In Required)",
            color = Color(0xFFA7F3D0),
          )
        }

        Spacer(Modifier.height(10.dp))
        Text(
          text = "All accounts authenticate securely via Google Sign-In. Administrative tools unlock exclusively for authorized store administrators.",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF64748B),
        )
      }
    }
  }

  if (showApkInspector) {
    AlertDialog(
      onDismissRequest = { showApkInspector = false },
      title = { Text("APK Signature & SHA-256 Inspector") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Verify V1, V2, V3, or V4 APK digital signatures and extract real X.509 SHA-256 fingerprints locally without signing in.",
            style = MaterialTheme.typography.bodySmall,
          )
          Button(
            onClick = { authApkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) },
            enabled = !isInspectingApk,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_pick_apk_button"),
          ) {
            if (isInspectingApk) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
              Spacer(Modifier.width(8.dp))
              Text("Inspecting APK...")
            } else {
              Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Choose .APK File")
            }
          }

          if (!apkError.isNullOrBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.errorContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(apkError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
              }
            }
          }

          apkResult?.let { res ->
            Text(
              text = "${res.fileName} (${formatBytes(res.fileSizeBytes)})",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
              text = if (res.signatureVerified) "Verified Schemes: ${res.verifiedSchemes.joinToString(", ")}" else "Signature Status: INVALID / UNSIGNED",
              style = MaterialTheme.typography.bodySmall,
              color = if (res.signatureVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Text(
              text = "Signing Cert SHA-256:\n${res.signingCertSha256 ?: "Unavailable (unsigned/invalid)"}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            )
            Text(
              text = "APK File SHA-256:\n${res.sha256Checksum}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showApkInspector = false }, modifier = Modifier.height(48.dp)) {
          Text("Close")
        }
      },
    )
  }
}

@Composable
private fun FeatureHighlightRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
) {
  StoreStyledCard(
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier
            .padding(10.dp)
            .size(20.dp),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
