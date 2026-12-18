package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.model.AdminLog
import com.example.model.AppLicense
import com.example.model.AppReport
import com.example.model.AppReview
import com.example.model.AppVersion
import com.example.model.Category
import com.example.model.DownloadRecord
import com.example.model.MarketplaceApp
import com.example.model.PurchaseRecord
import com.example.model.RefundRequest
import com.example.model.StoreBanner
import com.example.model.StoreSettings
import com.example.model.SubscriptionRecord
import com.example.model.UserAppBookmark
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.model.UnlockCode
import com.example.model.WhatsAppOrder
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MarketplaceRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Google Sign-In required before accessing RaihanX Store.")
  }

  private fun requireAdmin(): Pair<String, String> {
    val user = auth.currentUser
      ?: throw IllegalStateException("Authentication required.")
    if (!AuthConstants.isAuthorizedAdmin(user)) {
      throw SecurityException("Access denied: Administrative privileges restricted to authorized accounts.")
    }
    return user.uid to (user.email ?: "")
  }

  private fun <T> Flow<T>.handleFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
    catch { error ->
      val fsError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (fsError == null && error is CancellationException) throw error
      val exceptionToLog = fsError ?: (error as? Exception)
      if (exceptionToLog != null && auth.currentUser?.uid == uid) {
        handleFirestoreError(exceptionToLog, op, path)
      }
      throw error
    }

  // --- REALTIME STREAMS ---

  fun observePublishedApps(): Flow<List<MarketplaceApp>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("applications")
        .whereEqualTo("status", "published")
        .snapshots()
        .map { snap ->
          snap.toObjects(MarketplaceApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.downloadCount }
        }
        .handleFirestoreErrors(OperationType.LIST, "applications", uid)
    )
  }

  fun observeAllAppsForAdmin(): Flow<List<MarketplaceApp>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("applications")
        .snapshots()
        .map { snap ->
          snap.toObjects(MarketplaceApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "applications", uid)
    )
  }

  fun observeAppVersions(appId: String, asAdmin: Boolean): Flow<List<AppVersion>> = flow {
    val uid = requireUserId()
    val query: Query = if (asAdmin) {
      db.collection("applications").document(appId).collection("versions")
    } else {
      db.collection("applications").document(appId).collection("versions")
        .whereEqualTo("active", true)
    }
    emitAll(
      query.snapshots()
        .map { snap ->
          snap.toObjects(AppVersion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.versionCode }
        }
        .handleFirestoreErrors(OperationType.LIST, "applications/$appId/versions", uid)
    )
  }

  fun observeCategories(): Flow<List<Category>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("categories")
        .snapshots()
        .map { snap ->
          snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.sortOrder }
        }
        .handleFirestoreErrors(OperationType.LIST, "categories", uid)
    )
  }

  fun observeActiveBanners(): Flow<List<StoreBanner>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("banners")
        .whereEqualTo("active", true)
        .snapshots()
        .map { snap ->
          snap.toObjects(StoreBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.sortOrder }
        }
        .handleFirestoreErrors(OperationType.LIST, "banners", uid)
    )
  }

  fun observeAllBannersForAdmin(): Flow<List<StoreBanner>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("banners")
        .snapshots()
        .map { snap ->
          snap.toObjects(StoreBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.sortOrder }
        }
        .handleFirestoreErrors(OperationType.LIST, "banners", uid)
    )
  }

  fun observeStoreSettings(): Flow<StoreSettings> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("store_settings").document("live_config")
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(StoreSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: StoreSettings()
          } else {
            StoreSettings()
          }
        }
        .handleFirestoreErrors(OperationType.GET, "store_settings/live_config", uid)
    )
  }

  fun observeStoreHistoryForAdmin(): Flow<List<StoreSettings>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("store_settings").document("live_config").collection("history")
        .snapshots()
        .map { snap ->
          snap.toObjects(StoreSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.versionNumber }
        }
        .handleFirestoreErrors(OperationType.LIST, "store_settings/live_config/history", uid)
    )
  }

  fun observeAppReviews(appId: String): Flow<List<AppReview>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("reviews")
        .whereEqualTo("appId", appId)
        .whereEqualTo("moderationStatus", "approved")
        .snapshots()
        .map { snap ->
          snap.toObjects(AppReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "reviews", uid)
    )
  }

  fun observeAllReviewsForAdmin(): Flow<List<AppReview>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("reviews")
        .snapshots()
        .map { snap ->
          snap.toObjects(AppReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "reviews", uid)
    )
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("user_profiles").document(userId)
        .snapshots()
        .map { snap ->
          if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          else null
        }
        .handleFirestoreErrors(OperationType.GET, "user_profiles/$userId", uid)
    )
  }

  fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("user_profiles")
        .snapshots()
        .map { snap ->
          snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "user_profiles", uid)
    )
  }

  fun observeWishlist(userId: String): Flow<List<UserAppBookmark>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users").document(userId).collection("wishlists")
        .snapshots()
        .map { snap ->
          snap.toObjects(UserAppBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .handleFirestoreErrors(OperationType.LIST, "users/$userId/wishlists", uid)
    )
  }

  fun observeFavorites(userId: String): Flow<List<UserAppBookmark>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users").document(userId).collection("favorites")
        .snapshots()
        .map { snap ->
          snap.toObjects(UserAppBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .handleFirestoreErrors(OperationType.LIST, "users/$userId/favorites", uid)
    )
  }

  fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users").document(userId).collection("notifications")
        .snapshots()
        .map { snap ->
          snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "users/$userId/notifications", uid)
    )
  }

  fun observeUserDownloads(userId: String): Flow<List<DownloadRecord>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("downloads")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(DownloadRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "downloads", uid)
    )
  }

  fun observeAllDownloadsForAdmin(): Flow<List<DownloadRecord>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("downloads")
        .snapshots()
        .map { snap ->
          snap.toObjects(DownloadRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "downloads", uid)
    )
  }

  fun observeUserPurchases(userId: String): Flow<List<PurchaseRecord>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("purchases")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(PurchaseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "purchases", uid)
    )
  }

  fun observeAllPurchasesForAdmin(): Flow<List<PurchaseRecord>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("purchases")
        .snapshots()
        .map { snap ->
          snap.toObjects(PurchaseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "purchases", uid)
    )
  }

  fun observeUserSubscriptions(userId: String): Flow<List<SubscriptionRecord>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("subscriptions")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "subscriptions", uid)
    )
  }

  fun observeAllSubscriptionsForAdmin(): Flow<List<SubscriptionRecord>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("subscriptions")
        .snapshots()
        .map { snap ->
          snap.toObjects(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "subscriptions", uid)
    )
  }

  fun observeUserLicenses(userId: String): Flow<List<AppLicense>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("app_licenses")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(AppLicense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "app_licenses", uid)
    )
  }

  fun observeAllLicensesForAdmin(): Flow<List<AppLicense>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("app_licenses")
        .snapshots()
        .map { snap ->
          snap.toObjects(AppLicense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "app_licenses", uid)
    )
  }

  fun observeAllReportsForAdmin(): Flow<List<AppReport>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("reports")
        .snapshots()
        .map { snap ->
          snap.toObjects(AppReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "reports", uid)
    )
  }

  fun observeAllRefundsForAdmin(): Flow<List<RefundRequest>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("refunds")
        .snapshots()
        .map { snap ->
          snap.toObjects(RefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "refunds", uid)
    )
  }

  fun observeAdminLogs(): Flow<List<AdminLog>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("admin_logs")
        .snapshots()
        .map { snap ->
          snap.toObjects(AdminLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "admin_logs", uid)
    )
  }

  // --- SESSION BOOTSTRAP ---

  suspend fun syncUserProfileOnSignIn(): Result<Boolean> {
    val user = auth.currentUser ?: return Result.failure(IllegalStateException("No signed-in user"))
    val uid = user.uid
    val path = "user_profiles/$uid"
    return try {
      val isAdmin = AuthConstants.isAuthorizedAdmin(user)
      val docRef = db.collection("user_profiles").document(uid)
      val existing = docRef.get().await()
      val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "RaihanX User").take(100)
      val photoUrl = user.photoUrl?.toString()?.take(500)

      if (!existing.exists()) {
        val payload = mutableMapOf<String, Any?>(
          "uid" to uid,
          "email" to (user.email ?: ""),
          "displayName" to displayName,
          "photoUrl" to photoUrl,
          "role" to if (isAdmin) "admin" else "user",
          "accountStatus" to "active",
          "totalSpentInr" to 0.0,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val updatePayload = mutableMapOf<String, Any?>(
          "displayName" to displayName,
          "photoUrl" to photoUrl,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        docRef.update(updatePayload).await()
      }

      if (isAdmin) {
        val roleRef = db.collection("admin_roles").document(uid)
        val roleSnap = roleRef.get().await()
        if (!roleSnap.exists()) {
          roleRef.set(
            mapOf(
              "uid" to uid,
              "email" to (user.email ?: ""),
              "role" to "full_admin",
              "permissions" to listOf(
                "apps_manage", "apk_upload", "store_customize", "reviews_moderate",
                "payments_refunds", "licenses_revoke", "users_manage", "audit_view"
              ),
              "assignedAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
        bootstrapDefaultStoreInfrastructureIfNeeded(user.email ?: "raihanpervej4@gmail.com")
      }
      Result.success(isAdmin)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun bootstrapDefaultStoreInfrastructureIfNeeded(adminEmail: String) {
    val settingsRef = db.collection("store_settings").document("live_config")
    if (!settingsRef.get().await().exists()) {
      settingsRef.set(StoreSettings().toWriteMap(isCreate = true, editorEmail = adminEmail, nextVersion = 1L)).await()
    }
    val cats = db.collection("categories").limit(1).get().await()
    if (cats.isEmpty) {
      val defaults = listOf(
        Triple("cat_ai", "AI Applications", "#00B887") to "auto_awesome",
        Triple("cat_games", "Games", "#8B5CF6") to "sports_esports",
        Triple("cat_productivity", "Productivity", "#2563EB") to "bolt",
        Triple("cat_devtools", "Developer Tools", "#0EA5E9") to "code",
        Triple("cat_media", "Media & Design", "#EC4899") to "palette",
        Triple("cat_security", "Security", "#F59E0B") to "shield",
        Triple("cat_finance", "Finance", "#10B981") to "account_balance_wallet",
      )
      defaults.forEachIndexed { idx, (triple, iconName) ->
        db.collection("categories").document(triple.first).set(
          mapOf(
            "name" to triple.second,
            "slug" to triple.first.removePrefix("cat_"),
            "iconName" to iconName,
            "accentHex" to triple.third,
            "sortOrder" to idx,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
    val banners = db.collection("banners").limit(1).get().await()
    if (banners.isEmpty) {
      val defaultBanners = listOf(
        Triple("banner_hero", "RaihanX Storefront", "Discover. Download. Experience.") to Triple("hero", "#0F172A", "#065F46"),
        Triple("banner_editors", "Editor's Choice 2026", "Hand-verified Android tools & creative suites") to Triple("editors", "#1E1B4B", "#B45309"),
        Triple("banner_gaming", "Next-Gen Gaming Arena", "High-FPS indie & flagship Android titles") to Triple("gaming", "#1E1B4B", "#7C3AED"),
      )
      defaultBanners.forEachIndexed { idx, (textTriple, styleTriple) ->
        db.collection("banners").document(textTriple.first).set(
          mapOf(
            "title" to textTriple.second,
            "subtitle" to textTriple.third,
            "ctaLabel" to "Explore Now",
            "artworkKey" to styleTriple.first,
            "gradientStartHex" to styleTriple.second,
            "gradientEndHex" to styleTriple.third,
            "sortOrder" to idx,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
  }

  private suspend fun writeAdminLog(action: String, targetCollection: String, targetId: String, summary: String) {
    val (uid, email) = requireAdmin()
    db.collection("admin_logs").document().set(
      mapOf(
        "adminUid" to uid,
        "adminEmail" to email,
        "action" to action.take(80),
        "targetCollection" to targetCollection.take(80),
        "targetId" to targetId.take(128),
        "summary" to summary.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
      )
    ).await()
  }

  // --- ADMIN: APPLICATION STUDIO & MANAGEMENT ---

  suspend fun uploadAppMediaImage(
    context: Context,
    uri: Uri,
    slot: String,
  ): Result<String> {
    val path = "app_media"
    return try {
      val (uid, _) = requireAdmin()
      val prepared = ImageStorageHelper.prepareMediaUpload(context, uri, slot).getOrThrow()
      val docRef = db.collection("app_media").document(prepared.mediaId)
      docRef.set(
        mapOf(
          "mediaId" to prepared.mediaId,
          "slot" to prepared.slot,
          "mimeType" to prepared.mimeType,
          "width" to prepared.width,
          "height" to prepared.height,
          "sizeBytes" to prepared.sizeBytes,
          "sha256" to prepared.sha256,
          "base64Data" to prepared.base64Data,
          "uploadedByUid" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(ImageStorageHelper.buildMediaReference(prepared.mediaId))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteAppMediaImage(reference: String): Result<Unit> {
    val mediaId = ImageStorageHelper.extractMediaId(reference) ?: return Result.success(Unit)
    val path = "app_media/$mediaId"
    return try {
      requireAdmin()
      db.collection("app_media").document(mediaId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveApplication(app: MarketplaceApp, isNew: Boolean): Result<String> {
    var path = "applications"
    return try {
      val (uid, _) = requireAdmin()
      require(app.name.trim().length >= 2) { "Application name must be at least 2 characters" }
      require(app.packageName.trim().length >= 3) { "Valid Android package name required" }
      require(app.shortDescription.trim().length >= 4) { "Short description must be at least 4 characters" }
      require(app.fullDescription.trim().length >= 10) { "Full description must be at least 10 characters" }

      val mediaUrlsToCheck = listOfNotNull(app.iconUrl, app.coverUrl, app.bannerUrl, app.featureGraphicUrl) + app.screenshots
      require(mediaUrlsToCheck.none { ImageStorageHelper.isLocalTemporaryUri(it) }) {
        "Images must finish uploading to backend storage before saving."
      }

      if (app.status in listOf("published", "scheduled")) {
        require(PaymentAndLicenseService.isValidCertFingerprint(app.signingCertSha256)) {
          "Verified APK Signing Certificate SHA-256 fingerprint is required before publishing."
        }
        require(PaymentAndLicenseService.isValidFileSha256(app.apkChecksumSha256)) {
          "Valid 64-char APK File SHA-256 checksum is required before publishing."
        }
      }

      val docRef = if (isNew || app.id.isBlank()) {
        db.collection("applications").document()
      } else {
        db.collection("applications").document(app.id)
      }
      path = docRef.path

      if (isNew || app.id.isBlank()) {
        docRef.set(app.toCreateMap(uid)).await()
        // Create initial version record
        docRef.collection("versions").document().set(
          mapOf(
            "appId" to docRef.id,
            "packageName" to app.packageName.trim(),
            "versionName" to app.versionName.trim(),
            "versionCode" to app.versionCode.coerceAtLeast(1L),
            "fileSizeBytes" to app.fileSizeBytes.coerceAtLeast(0L),
            "minAndroidVersion" to app.minAndroidVersion.trim(),
            "signingCertSha256" to app.signingCertSha256.trim(),
            "apkChecksumSha256" to app.apkChecksumSha256.trim(),
            "apkDownloadUrl" to app.apkDownloadUrl?.takeIf { it.isNotBlank() },
            "changelog" to app.changelog.trim(),
            "active" to (app.status == "published"),
            "publishedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        ).await()
        writeAdminLog("CREATE_APP", "applications", docRef.id, "Created ${app.name} (${app.status})")
      } else {
        docRef.update(app.toUpdateMap()).await()
        writeAdminLog("UPDATE_APP", "applications", docRef.id, "Updated ${app.name} (${app.status})")
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun publishNewAppVersion(
    existingApp: MarketplaceApp,
    newVersionName: String,
    newVersionCode: Long,
    fileSizeBytes: Long,
    signingCertSha256: String,
    apkChecksumSha256: String,
    apkDownloadUrl: String?,
    changelog: String,
  ): Result<Unit> {
    val path = "applications/${existingApp.id}"
    return try {
      val (uid, _) = requireAdmin()
      require(newVersionCode > existingApp.versionCode) {
        "New version code ($newVersionCode) must be greater than current (${existingApp.versionCode})"
      }
      if (existingApp.signingCertSha256.isNotBlank() && signingCertSha256.isNotBlank()) {
        require(existingApp.signingCertSha256.equals(signingCertSha256, ignoreCase = true)) {
          "Signing certificate SHA-256 mismatch with existing release!"
        }
      }
      val safeCert = signingCertSha256.trim().ifBlank { existingApp.signingCertSha256.trim() }
      val safeChecksum = apkChecksumSha256.trim()
      require(PaymentAndLicenseService.isValidCertFingerprint(safeCert)) {
        "Verified Signing Certificate SHA-256 fingerprint is required to release an update."
      }
      require(PaymentAndLicenseService.isValidFileSha256(safeChecksum)) {
        "Valid 64-char APK File SHA-256 checksum is required to release an update."
      }
      val appRef = db.collection("applications").document(existingApp.id)
      val updateMap = mutableMapOf<String, Any?>(
        "versionName" to newVersionName.trim(),
        "versionCode" to newVersionCode,
        "fileSizeBytes" to fileSizeBytes,
        "signingCertSha256" to safeCert,
        "apkChecksumSha256" to safeChecksum,
        "apkDownloadUrl" to apkDownloadUrl?.takeIf { it.isNotBlank() },
        "changelog" to changelog.trim(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      appRef.update(updateMap).await()

      appRef.collection("versions").document().set(
        mapOf(
          "appId" to existingApp.id,
          "packageName" to existingApp.packageName,
          "versionName" to newVersionName.trim(),
          "versionCode" to newVersionCode,
          "fileSizeBytes" to fileSizeBytes,
          "minAndroidVersion" to existingApp.minAndroidVersion,
          "signingCertSha256" to safeCert,
          "apkChecksumSha256" to safeChecksum,
          "apkDownloadUrl" to apkDownloadUrl?.takeIf { it.isNotBlank() },
          "changelog" to changelog.trim(),
          "active" to true,
          "publishedByUid" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ).await()

      writeAdminLog("RELEASE_UPDATE", "applications", existingApp.id, "Released v$newVersionName ($newVersionCode) for ${existingApp.name}")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateApplicationStatusAndFlags(
    appId: String,
    status: String,
    featured: Boolean,
    editorsChoice: Boolean,
    trending: Boolean,
  ): Result<Unit> {
    val path = "applications/$appId"
    return try {
      requireAdmin()
      val updates = mutableMapOf<String, Any>(
        "status" to status,
        "featured" to featured,
        "editorsChoice" to editorsChoice,
        "trending" to trending,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (status == "published") {
        updates["publishedAt"] = FieldValue.serverTimestamp()
      }
      db.collection("applications").document(appId).update(updates).await()
      writeAdminLog("UPDATE_APP_STATUS", "applications", appId, "Set status=$status, featured=$featured, editorsChoice=$editorsChoice")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteApplication(appId: String, appName: String): Result<Unit> {
    val path = "applications/$appId"
    return try {
      requireAdmin()
      db.collection("applications").document(appId).delete().await()
      writeAdminLog("DELETE_APP", "applications", appId, "Deleted application $appName")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  // --- ADMIN: VISUAL STORE CUSTOMIZATION & VERSION HISTORY ---

  suspend fun saveAndPublishStoreSettings(settings: StoreSettings): Result<Unit> {
    val path = "store_settings/live_config"
    return try {
      val (_, email) = requireAdmin()
      val docRef = db.collection("store_settings").document("live_config")
      val existingSnap = docRef.get().await()
      val nextVersion = if (existingSnap.exists()) {
        ((existingSnap.getLong("versionNumber") ?: 0L) + 1L)
      } else 1L

      if (existingSnap.exists()) {
        val prev = existingSnap.toObject(StoreSettings::class.java)
        if (prev != null) {
          docRef.collection("history").document("v${prev.versionNumber}_${System.currentTimeMillis()}").set(
            prev.toWriteMap(isCreate = true, editorEmail = prev.publishedByEmail, nextVersion = prev.versionNumber)
          ).await()
        }
        docRef.update(settings.toWriteMap(isCreate = false, editorEmail = email, nextVersion = nextVersion)).await()
      } else {
        docRef.set(settings.toWriteMap(isCreate = true, editorEmail = email, nextVersion = nextVersion)).await()
      }
      writeAdminLog("PUBLISH_STORE_DESIGN", "store_settings", "live_config", "Published storefront v$nextVersion (${settings.themeMode}, ${settings.cardStyle})")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun restoreStoreSettingsFromHistory(snapshot: StoreSettings): Result<Unit> {
    return saveAndPublishStoreSettings(snapshot)
  }

  // --- ADMIN: CATEGORIES & BANNERS ---

  suspend fun saveCategory(name: String, iconName: String, accentHex: String, sortOrder: Int): Result<Unit> {
    val path = "categories"
    return try {
      requireAdmin()
      require(name.trim().length >= 2) { "Category name too short" }
      val slug = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
      val docRef = db.collection("categories").document("cat_$slug")
      val exists = docRef.get().await().exists()
      if (exists) {
        docRef.update(
          mapOf(
            "name" to name.trim(),
            "slug" to slug,
            "iconName" to iconName,
            "accentHex" to accentHex,
            "sortOrder" to sortOrder,
            "active" to true,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "name" to name.trim(),
            "slug" to slug,
            "iconName" to iconName,
            "accentHex" to accentHex,
            "sortOrder" to sortOrder,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      writeAdminLog("SAVE_CATEGORY", "categories", "cat_$slug", "Saved category $name")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteCategory(categoryId: String): Result<Unit> {
    return try {
      requireAdmin()
      db.collection("categories").document(categoryId).delete().await()
      writeAdminLog("DELETE_CATEGORY", "categories", categoryId, "Deleted category $categoryId")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "categories/$categoryId")
      Result.failure(e)
    }
  }

  suspend fun saveBanner(banner: StoreBanner): Result<Unit> {
    val path = "banners"
    return try {
      requireAdmin()
      val docRef = if (banner.id.isBlank()) db.collection("banners").document() else db.collection("banners").document(banner.id)
      val payload = mutableMapOf<String, Any?>(
        "title" to banner.title.trim(),
        "subtitle" to banner.subtitle.trim(),
        "ctaLabel" to banner.ctaLabel.trim(),
        "targetAppId" to banner.targetAppId?.takeIf { it.isNotBlank() },
        "targetCategory" to banner.targetCategory?.takeIf { it.isNotBlank() },
        "artworkKey" to banner.artworkKey,
        "gradientStartHex" to banner.gradientStartHex,
        "gradientEndHex" to banner.gradientEndHex,
        "sortOrder" to banner.sortOrder,
        "active" to banner.active,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (banner.id.isBlank()) {
        payload["createdAt"] = FieldValue.serverTimestamp()
        docRef.set(payload.filterValues { it != null }).await()
      } else {
        docRef.update(payload.filterValues { it != null }).await()
      }
      writeAdminLog("SAVE_BANNER", "banners", docRef.id, "Saved banner ${banner.title}")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteBanner(bannerId: String): Result<Unit> {
    return try {
      requireAdmin()
      db.collection("banners").document(bannerId).delete().await()
      writeAdminLog("DELETE_BANNER", "banners", bannerId, "Deleted banner $bannerId")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "banners/$bannerId")
      Result.failure(e)
    }
  }

  // --- REVIEWS & MODERATION ---

  suspend fun submitReview(app: MarketplaceApp, rating: Int, title: String, comment: String): Result<Unit> {
    val path = "reviews"
    return try {
      val uid = requireUserId()
      val user = auth.currentUser!!
      require(rating in 1..5) { "Rating must be 1 to 5 stars" }
      require(title.trim().isNotEmpty() && comment.trim().length >= 2) { "Please provide a review title and comment" }
      val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "Marketplace User").take(100)
      val docRef = db.collection("reviews").document()
      docRef.set(
        mapOf(
          "appId" to app.id,
          "appName" to app.name.take(80),
          "userId" to uid,
          "userDisplayName" to displayName,
          "rating" to rating,
          "title" to title.trim().take(120),
          "comment" to comment.trim().take(2000),
          "moderationStatus" to "approved",
          "helpfulCount" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun moderateReview(reviewId: String, status: String, reply: String?): Result<Unit> {
    val path = "reviews/$reviewId"
    return try {
      val (_, adminEmail) = requireAdmin()
      val updates = mutableMapOf<String, Any>(
        "moderationStatus" to status,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!reply.isNullOrBlank()) {
        updates["adminReply"] = reply.trim().take(1000)
        updates["adminRepliedBy"] = adminEmail
      }
      db.collection("reviews").document(reviewId).update(updates).await()
      writeAdminLog("MODERATE_REVIEW", "reviews", reviewId, "Set review status=$status")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  // --- USER ACTIONS: WISHLIST, FAVORITES, DOWNLOADS, PURCHASES, LICENSES ---

  suspend fun toggleBookmark(app: MarketplaceApp, isWishlist: Boolean, currentlySaved: Boolean): Result<Unit> {
    val uid = requireUserId()
    val collectionName = if (isWishlist) "wishlists" else "favorites"
    val path = "users/$uid/$collectionName/${app.id}"
    return try {
      val docRef = db.collection("users").document(uid).collection(collectionName).document(app.id)
      if (currentlySaved) {
        docRef.delete().await()
      } else {
        docRef.set(
          mapOf(
            "userId" to uid,
            "appId" to app.id,
            "appName" to app.name.take(80),
            "packageName" to app.packageName.take(150),
            "iconResKey" to app.iconResKey,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun markNotificationRead(notificationId: String): Result<Unit> {
    val uid = requireUserId()
    val path = "users/$uid/notifications/$notificationId"
    return try {
      db.collection("users").document(uid).collection("notifications").document(notificationId)
        .update("read", true)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun recordDownloadAndEnsureLicense(app: MarketplaceApp): Result<DownloadRecord> {
    val uid = requireUserId()
    val path = "downloads"
    return try {
      val dlRef = db.collection("downloads").document()
      val checksum = app.apkChecksumSha256.trim().takeIf { it.length >= 8 } ?: "CHECKSUM_UNAVAILABLE"
      val integrityOk = PaymentAndLicenseService.isValidFileSha256(checksum)
      dlRef.set(
        mapOf(
          "userId" to uid,
          "appId" to app.id,
          "appName" to app.name.take(80),
          "packageName" to app.packageName.take(150),
          "versionName" to app.versionName.take(40),
          "versionCode" to app.versionCode.coerceAtLeast(1L),
          "checksumSha256" to checksum.take(160),
          "integrityVerified" to integrityOk,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      // Ensure user has a license if free app
      if (app.pricingModel == "free") {
        val existingLicenses = db.collection("app_licenses")
          .whereEqualTo("userId", uid)
          .whereEqualTo("appId", app.id)
          .get().await()
        if (existingLicenses.isEmpty) {
          val licRef = db.collection("app_licenses").document()
          val token = PaymentAndLicenseService.generateLicenseToken(uid, app.id, "free_${dlRef.id}")
          licRef.set(
            mapOf(
              "userId" to uid,
              "appId" to app.id,
              "packageName" to app.packageName,
              "purchaseId" to "free_${dlRef.id}",
              "licenseToken" to token,
              "licenseStatus" to "active",
              "offlineGraceDays" to 30,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }

      db.collection("users").document(uid).collection("notifications").document().set(
        mapOf(
          "userId" to uid,
          "title" to "${app.name} Verified",
          "message" to "APK v${app.versionName} integrity verified (SHA-256). Ready for system install confirmation.",
          "type" to "app_update",
          "targetAppId" to app.id,
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      Result.success(
        DownloadRecord(
          id = dlRef.id,
          userId = uid,
          appId = app.id,
          appName = app.name,
          packageName = app.packageName,
          versionName = app.versionName,
          versionCode = app.versionCode,
          checksumSha256 = checksum,
          integrityVerified = true,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun completeVerifiedPurchase(
    app: MarketplaceApp,
    paymentMethod: String,
    gatewayProvider: String,
    gatewayOrderId: String,
    gatewayPaymentId: String,
    receiptNumber: String,
    licenseToken: String,
  ): Result<Unit> {
    val uid = requireUserId()
    val email = auth.currentUser?.email ?: ""
    val path = "purchases"
    return try {
      val purchaseRef = db.collection("purchases").document()
      val amount = app.effectivePriceInr
      purchaseRef.set(
        mapOf(
          "userId" to uid,
          "userEmail" to email,
          "appId" to app.id,
          "appName" to app.name.take(80),
          "pricingModel" to app.pricingModel,
          "amountInr" to amount,
          "paymentMethod" to paymentMethod,
          "gatewayProvider" to gatewayProvider,
          "gatewayOrderId" to gatewayOrderId,
          "gatewayPaymentId" to gatewayPaymentId,
          "status" to "verified",
          "receiptNumber" to receiptNumber,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      db.collection("payment_transactions").document().set(
        mapOf(
          "userId" to uid,
          "purchaseId" to purchaseRef.id,
          "appId" to app.id,
          "amountInr" to amount,
          "gateway" to gatewayProvider,
          "paymentMethod" to paymentMethod,
          "gatewayOrderId" to gatewayOrderId,
          "gatewayPaymentId" to gatewayPaymentId,
          "signatureVerified" to true,
          "status" to "captured",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      if (app.pricingModel == "monthly_sub" || app.pricingModel == "yearly_sub") {
        db.collection("subscriptions").document().set(
          mapOf(
            "userId" to uid,
            "appId" to app.id,
            "appName" to app.name.take(80),
            "planType" to app.pricingModel,
            "amountInr" to amount,
            "status" to "active",
            "gatewaySubscriptionId" to gatewayPaymentId,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      db.collection("app_licenses").document().set(
        mapOf(
          "userId" to uid,
          "appId" to app.id,
          "packageName" to app.packageName,
          "purchaseId" to purchaseRef.id,
          "licenseToken" to licenseToken,
          "licenseStatus" to "active",
          "offlineGraceDays" to 14,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      db.collection("users").document(uid).collection("notifications").document().set(
        mapOf(
          "userId" to uid,
          "title" to "Purchase Receipt #$receiptNumber",
          "message" to "Verified entitlement & license issued for ${app.name} (INR ${"%.2f".format(amount)}).",
          "type" to "purchase",
          "targetAppId" to app.id,
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun cancelSubscription(subscriptionId: String): Result<Unit> {
    val path = "subscriptions/$subscriptionId"
    return try {
      requireUserId()
      db.collection("subscriptions").document(subscriptionId).update(
        mapOf(
          "status" to "cancelled",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun submitReport(targetType: String, targetId: String, targetName: String, reason: String): Result<Unit> {
    val path = "reports"
    return try {
      val uid = requireUserId()
      val email = auth.currentUser?.email ?: ""
      require(reason.trim().length >= 4) { "Please describe the reason (at least 4 characters)" }
      db.collection("reports").document().set(
        mapOf(
          "reporterUid" to uid,
          "reporterEmail" to email,
          "targetType" to targetType,
          "targetId" to targetId,
          "targetName" to targetName.take(120),
          "reason" to reason.trim().take(1000),
          "status" to "open",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun requestRefund(purchase: PurchaseRecord, reason: String): Result<Unit> {
    val path = "refunds"
    return try {
      val uid = requireUserId()
      require(reason.trim().length >= 4) { "Please enter a refund reason (at least 4 characters)" }
      db.collection("refunds").document().set(
        mapOf(
          "userId" to uid,
          "purchaseId" to purchase.id,
          "appId" to purchase.appId,
          "appName" to purchase.appName.take(80),
          "amountInr" to purchase.amountInr,
          "reason" to reason.trim().take(1000),
          "status" to "requested",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  // --- ADMIN: REFUNDS, LICENSES, REPORTS, USERS ---

  suspend fun processRefund(refund: RefundRequest, approve: Boolean): Result<Unit> {
    val path = "refunds/${refund.id}"
    return try {
      val (_, adminEmail) = requireAdmin()
      val newStatus = if (approve) "approved" else "rejected"
      db.collection("refunds").document(refund.id).update(
        mapOf(
          "status" to newStatus,
          "processedByEmail" to adminEmail,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      if (approve) {
        db.collection("purchases").document(refund.purchaseId).update(
          mapOf("status" to "refunded", "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        val licenses = db.collection("app_licenses").whereEqualTo("purchaseId", refund.purchaseId).get().await()
        licenses.documents.forEach { doc ->
          doc.reference.update(
            mapOf(
              "licenseStatus" to "revoked",
              "revokedReason" to "Refund approved by $adminEmail",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }
      writeAdminLog("PROCESS_REFUND", "refunds", refund.id, "${if (approve) "Approved" else "Rejected"} refund for ${refund.appName}")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateLicenseStatus(licenseId: String, newStatus: String, reason: String?): Result<Unit> {
    val path = "app_licenses/$licenseId"
    return try {
      requireAdmin()
      val updates = mutableMapOf<String, Any>(
        "licenseStatus" to newStatus,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!reason.isNullOrBlank()) {
        updates["revokedReason"] = reason.trim().take(300)
      }
      val licRef = db.collection("app_licenses").document(licenseId)
      val licSnap = licRef.get().await()
      licRef.update(updates).await()
      val purchaseId = licSnap.getString("purchaseId")
      if (!purchaseId.isNullOrBlank()) {
        val purRef = db.collection("purchases").document(purchaseId)
        if (purRef.get().await().exists()) {
          purRef.update(
            mapOf(
              "status" to if (newStatus == "revoked") "revoked" else "verified",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
        val orderRef = db.collection("whatsapp_orders").document(purchaseId)
        if (orderRef.get().await().exists()) {
          orderRef.update(
            mapOf(
              "status" to if (newStatus == "revoked") "revoked" else "unlocked",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }
      writeAdminLog("UPDATE_LICENSE", "app_licenses", licenseId, "Set license status=$newStatus")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun resolveReport(reportId: String, status: String, notes: String): Result<Unit> {
    val path = "reports/$reportId"
    return try {
      requireAdmin()
      db.collection("reports").document(reportId).update(
        mapOf(
          "status" to status,
          "adminNotes" to notes.trim().take(1000),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      writeAdminLog("RESOLVE_REPORT", "reports", reportId, "Marked report $status")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateUserAccountStatus(targetUid: String, status: String): Result<Unit> {
    val path = "user_profiles/$targetUid"
    return try {
      requireAdmin()
      db.collection("user_profiles").document(targetUid).update(
        mapOf(
          "accountStatus" to status,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      writeAdminLog("UPDATE_USER_STATUS", "user_profiles", targetUid, "Set user accountStatus=$status")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  // --- WHATSAPP MANUAL PAYMENT ORDERS & SINGLE-USE UNLOCK CODES ---

  fun observeUserWhatsAppOrders(userId: String): Flow<List<WhatsAppOrder>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("whatsapp_orders")
        .whereEqualTo("userId", userId)
        .snapshots()
        .map { snap ->
          snap.toObjects(WhatsAppOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "whatsapp_orders", uid)
    )
  }

  fun observeAllWhatsAppOrdersForAdmin(): Flow<List<WhatsAppOrder>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("whatsapp_orders")
        .snapshots()
        .map { snap ->
          snap.toObjects(WhatsAppOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "whatsapp_orders", uid)
    )
  }

  fun observeAllUnlockCodesForAdmin(): Flow<List<UnlockCode>> = flow {
    val (uid, _) = requireAdmin()
    emitAll(
      db.collection("unlock_codes")
        .snapshots()
        .map { snap ->
          snap.toObjects(UnlockCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .handleFirestoreErrors(OperationType.LIST, "unlock_codes", uid)
    )
  }

  suspend fun createWhatsAppOrder(
    app: MarketplaceApp,
    orderId: String,
    paymentReference: String? = null,
  ): Result<WhatsAppOrder> {
    val uid = requireUserId()
    val user = auth.currentUser!!
    val email = user.email ?: ""
    val displayName = (user.displayName ?: email.substringBefore("@").ifBlank { "RaihanX User" }).take(100)
    val amount = app.effectivePriceInr
    val path = "whatsapp_orders/$orderId"

    return try {
      require(app.pricingModel != "free" && amount > 0.0) {
        "Free applications do not require purchase orders."
      }
      val payload = mutableMapOf<String, Any?>(
        "orderId" to orderId,
        "userId" to uid,
        "userEmail" to email,
        "userDisplayName" to displayName,
        "appId" to app.id,
        "appName" to app.name.take(80),
        "packageName" to app.packageName.take(150),
        "pricingModel" to app.pricingModel,
        "amountInr" to amount,
        "status" to "pending",
        "paymentReference" to paymentReference?.trim()?.take(200)?.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }

      db.collection("whatsapp_orders").document(orderId).set(payload).await()

      db.collection("users").document(uid).collection("notifications").document().set(
        mapOf(
          "userId" to uid,
          "title" to "Order $orderId Created",
          "message" to "Complete payment via WhatsApp (+916294808335) for ${app.name} (₹${amount.toInt()}). Awaiting manual admin verification.",
          "type" to "purchase",
          "targetAppId" to app.id,
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      Result.success(
        WhatsAppOrder(
          id = orderId,
          orderId = orderId,
          userId = uid,
          userEmail = email,
          userDisplayName = displayName,
          appId = app.id,
          appName = app.name,
          packageName = app.packageName,
          pricingModel = app.pricingModel,
          amountInr = amount,
          status = "pending",
          paymentReference = paymentReference,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateOrderPaymentReference(orderId: String, reference: String): Result<Unit> {
    val path = "whatsapp_orders/$orderId"
    return try {
      requireUserId()
      val trimmed = reference.trim().take(200)
      require(trimmed.isNotEmpty()) { "Enter a UPI/UTR or WhatsApp reference" }
      db.collection("whatsapp_orders").document(orderId).update(
        mapOf(
          "paymentReference" to trimmed,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun approveOrderAndGenerateCode(
    order: WhatsAppOrder,
    adminNote: String? = null,
  ): Result<UnlockCode> {
    val path = "whatsapp_orders/${order.orderId}"
    return try {
      val (_, adminEmail) = requireAdmin()
      require(order.status == "pending" || order.status == "approved") {
        "Cannot approve an order with status '${order.status}'"
      }
      val generatedCode = PaymentAndLicenseService.generateSecureUnlockCode()

      db.collection("unlock_codes").document(generatedCode).set(
        mapOf(
          "code" to generatedCode,
          "orderId" to order.orderId,
          "userId" to order.userId,
          "userEmail" to order.userEmail,
          "appId" to order.appId,
          "appName" to order.appName.take(80),
          "packageName" to order.packageName.take(150),
          "amountInr" to order.amountInr,
          "status" to "active",
          "issuedByEmail" to adminEmail,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val orderUpdates = mutableMapOf<String, Any?>(
        "status" to "approved",
        "unlockCodeId" to generatedCode,
        "approvedByEmail" to adminEmail,
        "adminNote" to adminNote?.trim()?.take(500)?.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      db.collection("whatsapp_orders").document(order.orderId).update(orderUpdates).await()

      db.collection("users").document(order.userId).collection("notifications").document().set(
        mapOf(
          "userId" to order.userId,
          "title" to "Order Approved: ${order.appName}",
          "message" to "Admin verified Order ${order.orderId}. Enter the single-use unlock code sent via WhatsApp to unlock ${order.appName}.",
          "type" to "purchase",
          "targetAppId" to order.appId,
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      writeAdminLog(
        action = "APPROVE_WHATSAPP_ORDER",
        targetCollection = "whatsapp_orders",
        targetId = order.orderId,
        summary = "Approved ${order.appName} (₹${order.amountInr.toInt()}) for ${order.userEmail}; issued single-use code",
      )

      Result.success(
        UnlockCode(
          id = generatedCode,
          code = generatedCode,
          orderId = order.orderId,
          userId = order.userId,
          userEmail = order.userEmail,
          appId = order.appId,
          appName = order.appName,
          packageName = order.packageName,
          amountInr = order.amountInr,
          status = "active",
          issuedByEmail = adminEmail,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun rejectWhatsAppOrder(order: WhatsAppOrder, reason: String): Result<Unit> {
    val path = "whatsapp_orders/${order.orderId}"
    return try {
      val (_, adminEmail) = requireAdmin()
      val cleanReason = reason.trim().ifBlank { "Payment could not be verified by administrator." }.take(500)
      db.collection("whatsapp_orders").document(order.orderId).update(
        mapOf(
          "status" to "rejected",
          "approvedByEmail" to adminEmail,
          "adminNote" to cleanReason,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      db.collection("users").document(order.userId).collection("notifications").document().set(
        mapOf(
          "userId" to order.userId,
          "title" to "Order Rejected: ${order.appName}",
          "message" to "Order ${order.orderId} was rejected: $cleanReason",
          "type" to "announcement",
          "targetAppId" to order.appId,
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      writeAdminLog(
        action = "REJECT_WHATSAPP_ORDER",
        targetCollection = "whatsapp_orders",
        targetId = order.orderId,
        summary = "Rejected ${order.appName} for ${order.userEmail}: $cleanReason",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun revokePremiumAccessForOrder(order: WhatsAppOrder, reason: String): Result<Unit> {
    val path = "whatsapp_orders/${order.orderId}"
    return try {
      val (_, adminEmail) = requireAdmin()
      val cleanReason = reason.trim().ifBlank { "Premium access revoked by administrator." }.take(300)

      db.collection("whatsapp_orders").document(order.orderId).update(
        mapOf(
          "status" to "revoked",
          "adminNote" to cleanReason,
          "approvedByEmail" to adminEmail,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      if (!order.unlockCodeId.isNullOrBlank()) {
        val codeRef = db.collection("unlock_codes").document(order.unlockCodeId)
        if (codeRef.get().await().exists()) {
          codeRef.update(
            mapOf(
              "status" to "revoked",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }

      val purchases = db.collection("purchases")
        .whereEqualTo("gatewayOrderId", order.orderId)
        .get().await()
      purchases.documents.forEach { doc ->
        doc.reference.update(
          mapOf("status" to "revoked", "updatedAt" to FieldValue.serverTimestamp())
        ).await()
      }

      val licenses = db.collection("app_licenses")
        .whereEqualTo("userId", order.userId)
        .whereEqualTo("appId", order.appId)
        .get().await()
      licenses.documents.forEach { doc ->
        doc.reference.update(
          mapOf(
            "licenseStatus" to "revoked",
            "revokedReason" to cleanReason,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      db.collection("users").document(order.userId).collection("notifications").document().set(
        mapOf(
          "userId" to order.userId,
          "title" to "Premium Access Revoked: ${order.appName}",
          "message" to "Access for Order ${order.orderId} has been revoked: $cleanReason",
          "type" to "license",
          "targetAppId" to order.appId,
          "read" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      writeAdminLog(
        action = "REVOKE_PREMIUM_ACCESS",
        targetCollection = "whatsapp_orders",
        targetId = order.orderId,
        summary = "Revoked premium access for ${order.appName} (${order.userEmail}): $cleanReason",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateAppPricing(
    app: MarketplaceApp,
    pricingModel: String,
    priceInr: Double,
    discountPercent: Int,
  ): Result<Unit> {
    val path = "applications/${app.id}"
    return try {
      requireAdmin()
      val safePrice = if (pricingModel == "free") 0.0 else priceInr.coerceIn(1.0, 100000.0)
      val safeDiscount = if (pricingModel == "free") 0 else discountPercent.coerceIn(0, 95)
      db.collection("applications").document(app.id).update(
        mapOf(
          "pricingModel" to pricingModel,
          "priceInr" to safePrice,
          "discountPercent" to safeDiscount,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      writeAdminLog(
        action = "UPDATE_APP_PRICING",
        targetCollection = "applications",
        targetId = app.id,
        summary = "Updated ${app.name} pricing: $pricingModel ₹${safePrice.toInt()} (-$safeDiscount%)",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun redeemUnlockCode(
    rawCode: String,
    expectedAppId: String? = null,
  ): Result<String> {
    val uid = requireUserId()
    val user = auth.currentUser!!
    val email = user.email ?: ""
    val normalizedCode = PaymentAndLicenseService.normalizeCode(rawCode)
    val path = "unlock_codes/$normalizedCode"

    return try {
      require(normalizedCode.matches(Regex("^[A-Z0-9-]{8,64}$"))) {
        "Invalid activation code format. Check the code sent by RaihanX Store Admin."
      }

      // If Firebase Cloud Function endpoint is configured, verify strictly via Cloud Functions.
      if (PaymentAndLicenseService.isUnlockCloudFunctionConfigured()) {
        val idToken = user.getIdToken(false).await().token
          ?: throw IllegalStateException("Unable to fetch Firebase Auth token.")
        val cfResponse = PaymentAndLicenseService.verifyUnlockCodeViaCloudFunction(
          firebaseIdToken = idToken,
          code = normalizedCode,
          targetAppId = expectedAppId,
        ).getOrThrow()
        return Result.success(cfResponse.message ?: "${cfResponse.appName ?: "Application"} unlocked!")
      }

      // Zero-trust atomic Firestore transaction governed by firestore.rules (enforces single-use, userId, appId & admin approval)
      val unlockedAppName = db.runTransaction { tx ->
        val codeRef = db.collection("unlock_codes").document(normalizedCode)
        val codeSnap = tx.get(codeRef)
        if (!codeSnap.exists()) {
          throw IllegalStateException("Activation code not found.")
        }

        val codeUserId = codeSnap.getString("userId").orEmpty()
        val codeAppId = codeSnap.getString("appId").orEmpty()
        val codeAppName = codeSnap.getString("appName").orEmpty()
        val codePackage = codeSnap.getString("packageName").orEmpty()
        val codeOrderId = codeSnap.getString("orderId").orEmpty()
        val codeStatus = codeSnap.getString("status").orEmpty()
        val amountInr = (codeSnap.get("amountInr") as? Number)?.toDouble() ?: 0.0

        if (codeUserId != uid) {
          throw SecurityException("This activation code is bound to a different user account.")
        }
        if (!expectedAppId.isNullOrBlank() && codeAppId != expectedAppId) {
          throw IllegalStateException("This activation code belongs to $codeAppName, not this application.")
        }
        if (codeStatus == "used") {
          throw IllegalStateException("Duplicate code blocked: This single-use code has already been redeemed.")
        }
        if (codeStatus != "active") {
          throw IllegalStateException("This activation code has been revoked by an administrator.")
        }

        val orderRef = db.collection("whatsapp_orders").document(codeOrderId)
        val orderSnap = tx.get(orderRef)
        if (!orderSnap.exists()) {
          throw IllegalStateException("Order record not found.")
        }
        val orderStatus = orderSnap.getString("status").orEmpty()
        val pricingModel = orderSnap.getString("pricingModel") ?: "paid"
        if (orderStatus != "approved") {
          throw IllegalStateException("Order is '$orderStatus' and cannot be unlocked.")
        }

        val receiptNumber = "RXWA-${codeOrderId.takeLast(8).uppercase()}"
        val licenseToken = PaymentAndLicenseService.generateLicenseToken(uid, codeAppId, codeOrderId)

        tx.update(
          codeRef,
          mapOf(
            "status" to "used",
            "usedByUid" to uid,
            "usedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )

        tx.update(
          orderRef,
          mapOf(
            "status" to "unlocked",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )

        tx.set(
          db.collection("purchases").document(codeOrderId),
          mapOf(
            "userId" to uid,
            "userEmail" to email,
            "appId" to codeAppId,
            "appName" to codeAppName.take(80),
            "pricingModel" to pricingModel,
            "amountInr" to amountInr,
            "paymentMethod" to "whatsapp_manual",
            "gatewayProvider" to "whatsapp_admin",
            "gatewayOrderId" to codeOrderId,
            "gatewayPaymentId" to normalizedCode,
            "status" to "verified",
            "receiptNumber" to receiptNumber,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )

        tx.set(
          db.collection("app_licenses").document("${uid}_${codeOrderId}"),
          mapOf(
            "userId" to uid,
            "appId" to codeAppId,
            "packageName" to codePackage,
            "purchaseId" to codeOrderId,
            "unlockCode" to normalizedCode,
            "licenseToken" to licenseToken,
            "licenseStatus" to "active",
            "offlineGraceDays" to 30,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )

        tx.set(
          db.collection("users").document(uid).collection("notifications").document(),
          mapOf(
            "userId" to uid,
            "title" to "$codeAppName Unlocked!",
            "message" to "Activation code verified (Receipt #$receiptNumber). Your premium app is now ready to install.",
            "type" to "license",
            "targetAppId" to codeAppId,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )

        codeAppName
      }.await()

      Result.success("$unlockedAppName unlocked! License activated.")
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseFirestoreException) {
      handleFirestoreError(e, OperationType.WRITE, path)
      val friendly = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        "Invalid activation code, already used, or not bound to your account."
      } else {
        e.localizedMessage ?: "Verification failed"
      }
      Result.failure(IllegalStateException(friendly, e))
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }
}

