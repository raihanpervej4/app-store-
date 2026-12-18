package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApkInspectionResult
import com.example.data.ImageStorageHelper
import com.example.data.PaymentAndLicenseService
import com.example.model.Category
import com.example.model.MarketplaceApp
import com.example.ui.components.AppRowCard
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.StoreStyledCard
import com.example.ui.components.formatBytes
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminUploadStudioScreen(
  isAuthorizedAdmin: Boolean,
  existingApp: MarketplaceApp?,
  categories: List<Category>,
  isBusy: Boolean,
  onInspectApk: suspend (Context, Uri, Uri?) -> Result<ApkInspectionResult>,
  onUploadImage: suspend (Context, Uri, String) -> Result<String>,
  onDeleteImage: (String) -> Unit,
  onSaveApp: (MarketplaceApp, Boolean) -> Unit,
  onBack: () -> Unit,
) {
  if (!isAuthorizedAdmin) {
    EmptyStoreState(
      icon = Icons.Filled.Lock,
      title = "Admin Access Required",
      subtitle = "Only authorized RaihanX Store administrators can upload or publish applications.",
    )
    return
  }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var currentStep by remember { mutableIntStateOf(0) }
  val steps = listOf("1. Basic Info", "2. Design", "3. APK Info", "4. Pricing", "5. Publish")

  // Step 1: Basic Info
  var name by remember(existingApp) { mutableStateOf(existingApp?.name ?: "") }
  var packageName by remember(existingApp) { mutableStateOf(existingApp?.packageName ?: "") }
  var shortDesc by remember(existingApp) { mutableStateOf(existingApp?.shortDescription ?: "") }
  var fullDesc by remember(existingApp) { mutableStateOf(existingApp?.fullDescription ?: "") }
  var developerName by remember(existingApp) { mutableStateOf(existingApp?.developerName ?: "RaihanX Labs") }
  var selectedCategoryId by remember(existingApp, categories) {
    mutableStateOf(existingApp?.categoryId?.ifBlank { null } ?: categories.firstOrNull()?.id ?: "cat_ai")
  }
  var selectedCategoryName by remember(existingApp, categories) {
    mutableStateOf(existingApp?.categoryName?.ifBlank { null } ?: categories.firstOrNull()?.name ?: "AI Applications")
  }

  // Step 2: App Design (100% Native Gallery / Photo Picker + Backend Storage, ZERO URL Inputs)
  var iconResKey by remember(existingApp) { mutableStateOf(existingApp?.iconResKey ?: "icon_ai") }
  var accentColorHex by remember(existingApp) { mutableStateOf(existingApp?.accentColorHex ?: "#00B887") }
  var iconUrl by remember(existingApp) { mutableStateOf(existingApp?.iconUrl ?: "") }
  var coverUrl by remember(existingApp) { mutableStateOf(existingApp?.coverUrl ?: "") }
  var bannerUrl by remember(existingApp) { mutableStateOf(existingApp?.bannerUrl ?: "") }
  var featureGraphicUrl by remember(existingApp) { mutableStateOf(existingApp?.featureGraphicUrl ?: "") }
  var screenshots by remember(existingApp) { mutableStateOf(existingApp?.screenshots ?: emptyList()) }

  var iconUploadState by remember { mutableStateOf(MediaSlotUploadState()) }
  var coverUploadState by remember { mutableStateOf(MediaSlotUploadState()) }
  var bannerUploadState by remember { mutableStateOf(MediaSlotUploadState()) }
  var featureUploadState by remember { mutableStateOf(MediaSlotUploadState()) }
  var screenshotsUploadState by remember { mutableStateOf(MediaSlotUploadState()) }

  val anyImageUploading = iconUploadState.isUploading ||
    coverUploadState.isUploading ||
    bannerUploadState.isUploading ||
    featureUploadState.isUploading ||
    screenshotsUploadState.isUploading

  // Step 3: APK Info & Cryptographic Signature Verification (V1/V2/V3/V4)
  var versionName by remember(existingApp) { mutableStateOf(existingApp?.versionName ?: "1.0.0") }
  var versionCodeText by remember(existingApp) { mutableStateOf((existingApp?.versionCode ?: 1L).toString()) }
  var fileSizeBytes by remember(existingApp) { mutableStateOf(existingApp?.fileSizeBytes ?: 0L) }
  var minAndroid by remember(existingApp) { mutableStateOf(existingApp?.minAndroidVersion ?: "Android 8.0+") }
  var signingCert by remember(existingApp) { mutableStateOf(existingApp?.signingCertSha256 ?: "") }
  var checksumSha256 by remember(existingApp) { mutableStateOf(existingApp?.apkChecksumSha256 ?: "") }
  var apkDownloadUrl by remember(existingApp) { mutableStateOf(existingApp?.apkDownloadUrl ?: "") }
  var permissionsText by remember(existingApp) {
    mutableStateOf(existingApp?.permissionsList?.joinToString(", ") ?: "INTERNET")
  }
  var changelog by remember(existingApp) { mutableStateOf(existingApp?.changelog ?: "Initial marketplace release") }

  val hasExistingVerifiedSignature = remember(existingApp) {
    val c = existingApp?.signingCertSha256.orEmpty()
    val d = existingApp?.apkChecksumSha256.orEmpty()
    PaymentAndLicenseService.isValidCertFingerprint(c) && PaymentAndLicenseService.isValidFileSha256(d)
  }
  var isInspectingApk by remember { mutableStateOf(false) }
  var apkSignatureVerified by remember(existingApp) { mutableStateOf(hasExistingVerifiedSignature) }
  var apkVerifiedSchemes by remember(existingApp) { mutableStateOf<List<String>>(emptyList()) }
  var apkCertSubject by remember(existingApp) { mutableStateOf<String?>(null) }
  var apkInspectError by remember(existingApp) { mutableStateOf<String?>(null) }
  var apkInspectFileName by remember(existingApp) { mutableStateOf<String?>(null) }
  var lastApkUri by remember { mutableStateOf<Uri?>(null) }
  var lastIdsigUri by remember { mutableStateOf<Uri?>(null) }

  // Step 4: Pricing
  var pricingModel by remember(existingApp) { mutableStateOf(existingApp?.pricingModel ?: "free") }
  var priceText by remember(existingApp) { mutableStateOf((existingApp?.priceInr ?: 0.0).toInt().toString()) }
  var discountText by remember(existingApp) { mutableStateOf((existingApp?.discountPercent ?: 0).toString()) }

  // Step 5: Publishing
  var featured by remember(existingApp) { mutableStateOf(existingApp?.featured ?: true) }
  var editorsChoice by remember(existingApp) { mutableStateOf(existingApp?.editorsChoice ?: false) }
  var trending by remember(existingApp) { mutableStateOf(existingApp?.trending ?: true) }
  var recommended by remember(existingApp) { mutableStateOf(existingApp?.recommended ?: true) }
  var validationMessages by remember { mutableStateOf<List<Pair<Boolean, String>>>(emptyList()) }

  fun uploadSingleSlot(
    uri: Uri,
    slot: String,
    previousRef: String,
    setState: (MediaSlotUploadState) -> Unit,
    onSuccessUrl: (String) -> Unit,
  ) {
    scope.launch {
      setState(MediaSlotUploadState(isUploading = true, progressLabel = "Optimizing & uploading to backend..."))
      onUploadImage(context, uri, slot)
        .onSuccess { persistentRef ->
          if (previousRef.isNotBlank() && previousRef != persistentRef) {
            onDeleteImage(previousRef)
          }
          onSuccessUrl(persistentRef)
          setState(MediaSlotUploadState())
        }
        .onFailure { err ->
          setState(
            MediaSlotUploadState(
              isUploading = false,
              errorMessage = err.localizedMessage ?: "Failed to upload image. Please try another file.",
            )
          )
        }
    }
  }

  val iconPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      uploadSingleSlot(uri, ImageStorageHelper.SLOT_ICON, iconUrl, { iconUploadState = it }) { iconUrl = it }
    }
  }

  val coverPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      uploadSingleSlot(uri, ImageStorageHelper.SLOT_COVER, coverUrl, { coverUploadState = it }) { coverUrl = it }
    }
  }

  val bannerPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      uploadSingleSlot(uri, ImageStorageHelper.SLOT_BANNER, bannerUrl, { bannerUploadState = it }) { bannerUrl = it }
    }
  }

  val featurePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      uploadSingleSlot(
        uri,
        ImageStorageHelper.SLOT_FEATURE_GRAPHIC,
        featureGraphicUrl,
        { featureUploadState = it },
      ) { featureGraphicUrl = it }
    }
  }

  val screenshotsPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
  ) { uris ->
    if (uris.isEmpty()) return@rememberLauncherForActivityResult
    val availableSlots = (10 - screenshots.size).coerceAtLeast(0)
    if (availableSlots == 0) {
      screenshotsUploadState = MediaSlotUploadState(errorMessage = "Maximum of 10 screenshots allowed.")
      return@rememberLauncherForActivityResult
    }
    val toUpload = uris.take(availableSlots)
    scope.launch {
      val uploadedRefs = mutableListOf<String>()
      var lastErr: String? = null
      toUpload.forEachIndexed { idx, uri ->
        screenshotsUploadState = MediaSlotUploadState(
          isUploading = true,
          progressLabel = "Uploading screenshot ${idx + 1} of ${toUpload.size}...",
        )
        onUploadImage(context, uri, ImageStorageHelper.SLOT_SCREENSHOT)
          .onSuccess { ref -> uploadedRefs.add(ref) }
          .onFailure { err -> lastErr = err.localizedMessage ?: "Screenshot #${idx + 1} upload failed" }
      }
      if (uploadedRefs.isNotEmpty()) {
        screenshots = (screenshots + uploadedRefs).take(10)
      }
      screenshotsUploadState = MediaSlotUploadState(isUploading = false, errorMessage = lastErr)
    }
  }

  fun runApkInspection(apkUri: Uri, idsigUri: Uri?) {
    scope.launch {
      isInspectingApk = true
      apkInspectError = null
      onInspectApk(context, apkUri, idsigUri)
        .onSuccess { res ->
          apkInspectFileName = res.fileName
          fileSizeBytes = res.fileSizeBytes
          checksumSha256 = res.sha256Checksum
          if (!res.packageName.isNullOrBlank()) packageName = res.packageName
          if (!res.versionName.isNullOrBlank()) versionName = res.versionName
          if (res.versionCode != null && res.versionCode > 0) versionCodeText = res.versionCode.toString()
          if (res.minSdkVersion != null) minAndroid = PaymentAndLicenseService.minSdkToLabel(res.minSdkVersion)
          if (res.permissions.isNotEmpty()) permissionsText = res.permissions.joinToString(", ")

          apkVerifiedSchemes = res.verifiedSchemes
          apkCertSubject = res.certSubject
          if (res.signatureVerified && !res.signingCertSha256.isNullOrBlank()) {
            signingCert = res.signingCertSha256
            apkSignatureVerified = true
            apkInspectError = null
          } else {
            signingCert = ""
            apkSignatureVerified = false
            apkInspectError = res.signatureError ?: "APK is unsigned or digital signature verification failed."
          }
        }
        .onFailure { err ->
          apkSignatureVerified = false
          signingCert = ""
          checksumSha256 = ""
          apkVerifiedSchemes = emptyList()
          apkInspectError = "APK inspection failed: ${err.localizedMessage ?: "Unable to read APK"}"
        }
      isInspectingApk = false
    }
  }

  val apkPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      lastApkUri = uri
      runApkInspection(uri, lastIdsigUri)
    }
  }

  val idsigPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      lastIdsigUri = uri
      lastApkUri?.let { apk -> runApkInspection(apk, uri) }
    }
  }

  fun buildDraftModel(targetStatus: String): MarketplaceApp {
    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val parsedDiscount = (discountText.toIntOrNull() ?: 0).coerceIn(0, 95)
    val parsedVerCode = (versionCodeText.toLongOrNull() ?: 1L).coerceAtLeast(1L)
    val perms = permissionsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(25)

    return MarketplaceApp(
      id = existingApp?.id ?: "",
      name = name.trim(),
      packageName = packageName.trim(),
      shortDescription = shortDesc.trim(),
      fullDescription = fullDesc.trim(),
      categoryId = selectedCategoryId,
      categoryName = selectedCategoryName,
      developerName = developerName.trim(),
      iconResKey = iconResKey,
      iconUrl = iconUrl.trim().ifBlank { null },
      coverUrl = coverUrl.trim().ifBlank { null },
      bannerUrl = bannerUrl.trim().ifBlank { null },
      featureGraphicUrl = featureGraphicUrl.trim().ifBlank { null },
      accentColorHex = accentColorHex,
      screenshots = screenshots,
      versionName = versionName.trim().ifBlank { "1.0.0" },
      versionCode = parsedVerCode,
      fileSizeBytes = fileSizeBytes,
      minAndroidVersion = minAndroid.trim().ifBlank { "Android 8.0+" },
      signingCertSha256 = signingCert.trim(),
      apkDownloadUrl = apkDownloadUrl.trim().ifBlank { null },
      apkChecksumSha256 = checksumSha256.trim(),
      permissionsList = perms,
      changelog = changelog.trim(),
      pricingModel = pricingModel,
      priceInr = if (pricingModel == "free") 0.0 else parsedPrice,
      discountPercent = if (pricingModel == "free") 0 else parsedDiscount,
      status = targetStatus,
      featured = featured,
      editorsChoice = editorsChoice,
      trending = trending,
      recommended = recommended,
      scheduledPublishAt = if (targetStatus == "scheduled") Timestamp(Date(System.currentTimeMillis() + 86_400_000L)) else null,
      publishedAt = existingApp?.publishedAt,
      downloadCount = existingApp?.downloadCount ?: 0L,
      averageRating = existingApp?.averageRating ?: 0.0,
      reviewCount = existingApp?.reviewCount ?: 0L,
      purchaseCount = existingApp?.purchaseCount ?: 0L,
      createdByUid = existingApp?.createdByUid ?: "",
    )
  }

  fun computeValidationChecks(): List<Pair<Boolean, String>> {
    val certOk = apkSignatureVerified && PaymentAndLicenseService.isValidCertFingerprint(signingCert)
    val fileShaOk = PaymentAndLicenseService.isValidFileSha256(checksumSha256)
    val distinctChecksums = certOk && fileShaOk && !signingCert.equals(checksumSha256, ignoreCase = true)
    val noLocalTempUris = (listOf(iconUrl, coverUrl, bannerUrl, featureGraphicUrl) + screenshots)
      .filter { it.isNotBlank() }
      .none { ImageStorageHelper.isLocalTemporaryUri(it) }

    return listOf(
      (name.trim().length >= 2) to "Application name >= 2 chars",
      (packageName.trim().contains(".") && packageName.trim().length >= 3) to "Valid reverse-DNS package name",
      (shortDesc.trim().length >= 4) to "Short description >= 4 chars",
      (fullDesc.trim().length >= 10) to "Full description >= 10 chars",
      (versionName.trim().isNotEmpty() && (versionCodeText.toLongOrNull() ?: 0L) >= 1L) to "Valid version name & code",
      (!anyImageUploading && noLocalTempUris) to "Design images uploaded to persistent backend storage",
      fileShaOk to "APK File SHA-256 checksum computed (64-hex digest)",
      certOk to "APK digital signature verified & X.509 cert SHA-256 extracted",
      distinctChecksums to "Signing certificate SHA-256 and APK file SHA-256 kept separate",
    )
  }

  val publishChecklist = computeValidationChecks()
  val canPublish = publishChecklist.all { it.first } && !isBusy && !isInspectingApk

  fun runValidation(): Boolean {
    val checks = computeValidationChecks()
    validationMessages = checks
    return checks.all { it.first }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(if (existingApp == null) "App Upload Studio" else "Edit: ${existingApp.name}") },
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
        .testTag("admin_upload_studio_screen"),
    ) {
      LinearProgressIndicator(
        progress = { (currentStep + 1) / 5f },
        modifier = Modifier.fillMaxWidth(),
      )
      FlowRow(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        steps.forEachIndexed { idx, label ->
          FilterChip(
            selected = currentStep == idx,
            onClick = { currentStep = idx },
            label = { Text(label) },
            modifier = Modifier.height(48.dp),
          )
        }
      }

      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when (currentStep) {
          0 -> {
            item { Text("Step 1: Basic Information", style = MaterialTheme.typography.titleLarge) }
            item {
              OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Application Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_app_name"),
              )
            }
            item {
              OutlinedTextField(
                value = packageName,
                onValueChange = { packageName = it },
                label = { Text("Package Name (e.g. com.raihanx.app) *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_package_name"),
              )
            }
            item {
              OutlinedTextField(
                value = developerName,
                onValueChange = { developerName = it },
                label = { Text("Developer Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            item {
              Text("Category", style = MaterialTheme.typography.titleSmall)
              Spacer(Modifier.height(6.dp))
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val cats = categories.ifEmpty {
                  listOf(
                    Category(id = "cat_ai", name = "AI Applications"),
                    Category(id = "cat_games", name = "Games"),
                    Category(id = "cat_productivity", name = "Productivity"),
                    Category(id = "cat_devtools", name = "Developer Tools"),
                  )
                }
                cats.forEach { cat ->
                  FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = {
                      selectedCategoryId = cat.id
                      selectedCategoryName = cat.name
                    },
                    label = { Text(cat.name) },
                    modifier = Modifier.height(48.dp),
                  )
                }
              }
            }
            item {
              OutlinedTextField(
                value = shortDesc,
                onValueChange = { shortDesc = it },
                label = { Text("Short Description (4-180 chars) *") },
                modifier = Modifier.fillMaxWidth().testTag("studio_short_desc"),
              )
            }
            item {
              OutlinedTextField(
                value = fullDesc,
                onValueChange = { fullDesc = it },
                label = { Text("Full Description (>= 10 chars) *") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("studio_full_desc"),
              )
            }
          }

          1 -> {
            item { Text("Step 2: App Design & Visuals", style = MaterialTheme.typography.titleLarge) }
            item {
              Text("Fallback Icon Style & Store Accent", style = MaterialTheme.typography.titleSmall)
              Spacer(Modifier.height(6.dp))
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                  "icon_ai" to "AI",
                  "icon_games" to "Games",
                  "icon_productivity" to "Bolt",
                  "icon_devtools" to "Code",
                  "icon_media" to "Media",
                  "icon_security" to "Shield",
                  "icon_finance" to "Finance",
                ).forEach { (key, label) ->
                  FilterChip(
                    selected = iconResKey == key,
                    onClick = { iconResKey = key },
                    label = { Text(label) },
                    modifier = Modifier.height(48.dp),
                  )
                }
              }
            }
            item {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                  "#00B887" to "Emerald",
                  "#2563EB" to "Cobalt",
                  "#8B5CF6" to "Violet",
                  "#F59E0B" to "Amber",
                  "#EC4899" to "Rose",
                ).forEach { (hex, label) ->
                  FilterChip(
                    selected = accentColorHex == hex,
                    onClick = { accentColorHex = hex },
                    label = { Text(label) },
                    modifier = Modifier.height(48.dp),
                  )
                }
              }
            }
            item {
              SingleMediaUploadCard(
                title = "App Icon",
                subtitle = "Square 1:1 launcher icon uploaded from device gallery",
                addButtonLabel = "Add App Icon",
                replaceButtonLabel = "Change",
                currentRef = iconUrl,
                uploadState = iconUploadState,
                previewAspectRatio = 1f,
                isSquareIcon = true,
                buttonTestTag = "studio_add_app_icon_button",
                onPickImage = {
                  iconPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = {
                  val old = iconUrl
                  iconUrl = ""
                  iconUploadState = MediaSlotUploadState()
                  if (old.isNotBlank()) onDeleteImage(old)
                },
              )
            }
            item {
              SingleMediaUploadCard(
                title = "Cover Image",
                subtitle = "Store listing cover artwork (16:10 landscape)",
                addButtonLabel = "Add Cover Image",
                replaceButtonLabel = "Replace",
                currentRef = coverUrl,
                uploadState = coverUploadState,
                previewAspectRatio = 1.6f,
                buttonTestTag = "studio_add_cover_image_button",
                onPickImage = {
                  coverPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = {
                  val old = coverUrl
                  coverUrl = ""
                  coverUploadState = MediaSlotUploadState()
                  if (old.isNotBlank()) onDeleteImage(old)
                },
              )
            }
            item {
              SingleMediaUploadCard(
                title = "Promotional Banner",
                subtitle = "Hero promotional banner for spotlight carousels (16:9)",
                addButtonLabel = "Add Banner",
                replaceButtonLabel = "Change",
                currentRef = bannerUrl,
                uploadState = bannerUploadState,
                previewAspectRatio = 16f / 9f,
                buttonTestTag = "studio_add_banner_button",
                onPickImage = {
                  bannerPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = {
                  val old = bannerUrl
                  bannerUrl = ""
                  bannerUploadState = MediaSlotUploadState()
                  if (old.isNotBlank()) onDeleteImage(old)
                },
              )
            }
            item {
              SingleMediaUploadCard(
                title = "Feature Graphic",
                subtitle = "Play-style wide feature graphic showcased on App Details",
                addButtonLabel = "Add Feature Graphic",
                replaceButtonLabel = "Replace",
                currentRef = featureGraphicUrl,
                uploadState = featureUploadState,
                previewAspectRatio = 2f,
                buttonTestTag = "studio_add_feature_graphic_button",
                onPickImage = {
                  featurePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = {
                  val old = featureGraphicUrl
                  featureGraphicUrl = ""
                  featureUploadState = MediaSlotUploadState()
                  if (old.isNotBlank()) onDeleteImage(old)
                },
              )
            }
            item {
              ScreenshotsGalleryUploadCard(
                screenshots = screenshots,
                uploadState = screenshotsUploadState,
                onPickMultipleScreenshots = {
                  screenshotsPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                onMoveScreenshot = { from, to ->
                  if (from in screenshots.indices && to in screenshots.indices) {
                    val mutable = screenshots.toMutableList()
                    val moved = mutable.removeAt(from)
                    mutable.add(to, moved)
                    screenshots = mutable
                  }
                },
                onRemoveScreenshot = { index ->
                  if (index in screenshots.indices) {
                    val removed = screenshots[index]
                    screenshots = screenshots.toMutableList().apply { removeAt(index) }
                    onDeleteImage(removed)
                  }
                },
              )
            }
          }

          2 -> {
            item { Text("Step 3: APK Information & Signature Verification", style = MaterialTheme.typography.titleLarge) }
            item {
              Button(
                onClick = { apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) },
                enabled = !isInspectingApk,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_select_apk_button"),
              ) {
                if (isInspectingApk) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(Modifier.width(10.dp))
                  Text("Verifying APK Signature & Extracting SHA-256...")
                } else {
                  Icon(Icons.Filled.UploadFile, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Select .APK File (Auto-Verify V1/V2/V3/V4 & SHA-256)")
                }
              }
            }
            item {
              OutlinedButton(
                onClick = { idsigPickerLauncher.launch(arrayOf("*/*")) },
                enabled = !isInspectingApk && lastApkUri != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_select_idsig_button"),
              ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                  if (lastIdsigUri != null) "V4 .idsig Attached — Tap to Change"
                  else "Optional: Attach V4 .idsig Signature File"
                )
              }
            }
            if (!apkInspectError.isNullOrBlank()) {
              item {
                Surface(
                  color = MaterialTheme.colorScheme.errorContainer,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                  modifier = Modifier.fillMaxWidth().testTag("apk_signature_error_banner"),
                ) {
                  Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                      Icons.Filled.Error,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(
                        "APK Signature Verification Failed",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                      Text(
                        apkInspectError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                      Text(
                        "Publishing is blocked until a validly signed APK is verified.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                      )
                    }
                  }
                }
              }
            } else if (apkSignatureVerified && signingCert.isNotBlank()) {
              item {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                  modifier = Modifier.fillMaxWidth().testTag("apk_signature_verified_banner"),
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Filled.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                      Spacer(Modifier.width(8.dp))
                      Text(
                        text = buildString {
                          append("Digital Signature Verified")
                          if (!apkInspectFileName.isNullOrBlank()) {
                            append(" · $apkInspectFileName (${formatBytes(fileSizeBytes)})")
                          }
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      )
                    }
                    if (apkVerifiedSchemes.isNotEmpty()) {
                      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        apkVerifiedSchemes.forEach { scheme ->
                          AssistChip(
                            onClick = {},
                            label = { Text("Scheme $scheme Verified") },
                          )
                        }
                      }
                    }
                    if (!apkCertSubject.isNullOrBlank()) {
                      Text(
                        text = "Signer: $apkCertSubject",
                        style = MaterialTheme.typography.bodySmall,
                      )
                    }
                  }
                }
              }
            }
            item {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = versionName,
                  onValueChange = { versionName = it },
                  label = { Text("Version Name *") },
                  modifier = Modifier.weight(1f),
                  singleLine = true,
                )
                OutlinedTextField(
                  value = versionCodeText,
                  onValueChange = { versionCodeText = it.filter { c -> c.isDigit() } },
                  label = { Text("Version Code *") },
                  modifier = Modifier.weight(1f),
                  singleLine = true,
                )
              }
            }
            item {
              OutlinedTextField(
                value = minAndroid,
                onValueChange = { minAndroid = it },
                label = { Text("Minimum Android Version") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
              )
            }
            item {
              OutlinedTextField(
                value = signingCert,
                onValueChange = {},
                readOnly = true,
                label = { Text("Signing Certificate SHA-256 (Auto-Extracted, Read-Only) *") },
                placeholder = { Text("Automatically extracted from signed APK certificate") },
                supportingText = {
                  Text(
                    if (PaymentAndLicenseService.isValidCertFingerprint(signingCert)) {
                      "Verified X.509 certificate SHA-256 fingerprint"
                    } else {
                      "Select a validly signed .APK above to extract certificate SHA-256"
                    }
                  )
                },
                isError = !apkInspectError.isNullOrBlank(),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().testTag("studio_signing_cert_field"),
              )
            }
            item {
              OutlinedTextField(
                value = checksumSha256,
                onValueChange = {},
                readOnly = true,
                label = { Text("APK File SHA-256 Checksum (Auto-Computed, Read-Only) *") },
                placeholder = { Text("Automatically computed over raw .APK file bytes") },
                supportingText = {
                  Text("Kept separate from Signing Certificate SHA-256 fingerprint")
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().testTag("studio_apk_checksum_field"),
              )
            }
            item {
              OutlinedTextField(
                value = apkDownloadUrl,
                onValueChange = { apkDownloadUrl = it },
                label = { Text("Signed APK Storage / Release URL (Optional)") },
                modifier = Modifier.fillMaxWidth(),
              )
            }
            item {
              OutlinedTextField(
                value = permissionsText,
                onValueChange = { permissionsText = it },
                label = { Text("Permissions (comma-separated)") },
                modifier = Modifier.fillMaxWidth(),
              )
            }
            item {
              OutlinedTextField(
                value = changelog,
                onValueChange = { changelog = it },
                label = { Text("Release Changelog") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          3 -> {
            item { Text("Step 4: Pricing & Monetization", style = MaterialTheme.typography.titleLarge) }
            item {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                  "free" to "Free App",
                  "paid" to "Paid App",
                  "monthly_sub" to "Monthly Subscription",
                  "yearly_sub" to "Yearly Subscription",
                ).forEach { (key, label) ->
                  FilterChip(
                    selected = pricingModel == key,
                    onClick = { pricingModel = key },
                    label = { Text(label) },
                    modifier = Modifier.height(48.dp),
                  )
                }
              }
            }
            if (pricingModel != "free") {
              item {
                OutlinedTextField(
                  value = priceText,
                  onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                  label = { Text("Price (INR ₹)") },
                  modifier = Modifier.fillMaxWidth(),
                  singleLine = true,
                )
              }
              item {
                OutlinedTextField(
                  value = discountText,
                  onValueChange = { discountText = it.filter { c -> c.isDigit() } },
                  label = { Text("Discount % (0 - 95)") },
                  modifier = Modifier.fillMaxWidth(),
                  singleLine = true,
                )
              }
            }
          }

          4 -> {
            item { Text("Step 5: Validate, Preview & Publish", style = MaterialTheme.typography.titleLarge) }
            item {
              Text("Storefront Preview", style = MaterialTheme.typography.titleSmall)
              Spacer(Modifier.height(6.dp))
              AppRowCard(app = buildDraftModel("published"), onClick = {})
            }
            item {
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text("Placement Flags", style = MaterialTheme.typography.titleSmall)
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = featured, onCheckedChange = { featured = it })
                    Text("Featured Application")
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = editorsChoice, onCheckedChange = { editorsChoice = it })
                    Text("Editor's Choice")
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = trending, onCheckedChange = { trending = it })
                    Text("Trending")
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = recommended, onCheckedChange = { recommended = it })
                    Text("Recommended")
                  }
                }
              }
            }
            item {
              OutlinedButton(
                onClick = { runValidation() },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("studio_validate_button"),
              ) {
                Text("Validate APK Signature & Listing Metadata")
              }
            }
            val displayedChecks = if (validationMessages.isNotEmpty()) validationMessages else publishChecklist
            item {
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  displayedChecks.forEach { (passed, msg) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(
                        imageVector = if (passed) Icons.Filled.CheckCircle else Icons.Filled.Error,
                        contentDescription = null,
                        tint = if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(Modifier.width(8.dp))
                      Text(msg, style = MaterialTheme.typography.bodySmall)
                    }
                  }
                }
              }
            }
            if (!canPublish) {
              item {
                Surface(
                  color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "Publish & Schedule remain disabled until all listing checks, image uploads, and cryptographic APK signature verification pass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }
            }
            item {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  OutlinedButton(
                    onClick = {
                      onSaveApp(buildDraftModel("draft"), existingApp == null)
                    },
                    enabled = !isBusy && !anyImageUploading && !isInspectingApk,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_save_draft_button"),
                  ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Draft")
                  }
                  OutlinedButton(
                    onClick = {
                      if (runValidation()) {
                        onSaveApp(buildDraftModel("scheduled"), existingApp == null)
                      }
                    },
                    enabled = canPublish,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_schedule_button"),
                  ) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Schedule (+24h)")
                  }
                }
                Button(
                  onClick = {
                    if (runValidation()) {
                      onSaveApp(buildDraftModel("published"), existingApp == null)
                    }
                  },
                  enabled = canPublish,
                  modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_publish_now_button"),
                ) {
                  if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Filled.Publish, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Publish Now to RaihanX Store")
                  }
                }
              }
            }
          }
        }
      }

      // Bottom Step Nav
      Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          OutlinedButton(
            onClick = { if (currentStep > 0) currentStep-- },
            enabled = currentStep > 0,
            modifier = Modifier.height(48.dp),
          ) {
            Text("Previous")
          }
          Button(
            onClick = { if (currentStep < 4) currentStep++ },
            enabled = currentStep < 4,
            modifier = Modifier.height(48.dp),
          ) {
            Text("Next Step")
          }
        }
      }
    }
  }
}
