package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkInspectionResult
import com.example.data.AuthConstants
import com.example.data.MarketplaceRepository
import com.example.data.PaymentAndLicenseService
import com.example.data.UiState
import com.example.data.VerifyPaymentRequest
import com.example.model.AdminDashboardStats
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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOption(val label: String) {
  MOST_DOWNLOADED("Most Downloaded"),
  TOP_RATED("Top Rated"),
  NEWEST("New Releases"),
  RECENTLY_UPDATED("Recently Updated"),
  PRICE_LOW_HIGH("Price: Low to High"),
}

enum class PricingFilter(val label: String) {
  ALL("All"),
  FREE("Free"),
  PAID("Paid"),
  SUBSCRIPTION("Subscription"),
  DISCOUNTED("Discounted"),
}

data class SearchFilterState(
  val query: String = "",
  val categoryId: String? = null,
  val pricingFilter: PricingFilter = PricingFilter.ALL,
  val minRating: Double = 0.0,
  val sortOption: SortOption = SortOption.MOST_DOWNLOADED,
)

class MarketplaceViewModel(
  private val repository: MarketplaceRepository,
  val currentUserId: String,
  val currentUserEmail: String,
  val isEmailVerified: Boolean,
) : ViewModel() {

  val isAuthorizedAdmin: Boolean =
    AuthConstants.isAuthorizedAdminEmail(currentUserEmail, isEmailVerified)

  private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _localDarkOverride = MutableStateFlow<Boolean?>(null)
  val localDarkOverride: StateFlow<Boolean?> = _localDarkOverride.asStateFlow()

  private val _searchFilter = MutableStateFlow(SearchFilterState())
  val searchFilter: StateFlow<SearchFilterState> = _searchFilter.asStateFlow()

  private val _selectedAppId = MutableStateFlow<String?>(null)

  init {
    viewModelScope.launch {
      repository.syncUserProfileOnSignIn().onFailure { err ->
        Log.w(TAG, "Profile sync warning: ${err.message}")
      }
    }
  }

  private fun <T> Flow<T>.toSafeUiState(
    label: String,
    initial: UiState<T> = UiState.Loading,
  ): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = initial,
      )

  private fun <T> Flow<T>.toSafeListState(
    label: String,
    defaultValue: T,
  ): StateFlow<T> =
    catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      Log.w(TAG, "Error observing $label", firestoreError ?: error)
      emit(defaultValue)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
      initialValue = defaultValue,
    )

  // --- PUBLIC STORE STREAMS ---

  val publishedAppsState: StateFlow<UiState<List<MarketplaceApp>>> =
    repository.observePublishedApps().toSafeUiState("published apps")

  val categories: StateFlow<List<Category>> =
    repository.observeCategories().toSafeListState("categories", emptyList())

  val activeBanners: StateFlow<List<StoreBanner>> =
    repository.observeActiveBanners().toSafeListState("banners", emptyList())

  val storeSettings: StateFlow<StoreSettings> =
    repository.observeStoreSettings().toSafeListState("store settings", StoreSettings())

  val userProfile: StateFlow<UserProfile?> =
    repository.observeUserProfile(currentUserId).toSafeListState("user profile", null)

  val wishlist: StateFlow<List<UserAppBookmark>> =
    repository.observeWishlist(currentUserId).toSafeListState("wishlist", emptyList())

  val favorites: StateFlow<List<UserAppBookmark>> =
    repository.observeFavorites(currentUserId).toSafeListState("favorites", emptyList())

  val notifications: StateFlow<List<UserNotification>> =
    repository.observeNotifications(currentUserId).toSafeListState("notifications", emptyList())

  val userDownloads: StateFlow<List<DownloadRecord>> =
    repository.observeUserDownloads(currentUserId).toSafeListState("downloads", emptyList())

  val userPurchases: StateFlow<List<PurchaseRecord>> =
    repository.observeUserPurchases(currentUserId).toSafeListState("purchases", emptyList())

  val userSubscriptions: StateFlow<List<SubscriptionRecord>> =
    repository.observeUserSubscriptions(currentUserId).toSafeListState("subscriptions", emptyList())

  val userLicenses: StateFlow<List<AppLicense>> =
    repository.observeUserLicenses(currentUserId).toSafeListState("licenses", emptyList())

  val userWhatsAppOrders: StateFlow<List<WhatsAppOrder>> =
    repository.observeUserWhatsAppOrders(currentUserId).toSafeListState("whatsapp orders", emptyList())

  @OptIn(ExperimentalCoroutinesApi::class)
  val selectedAppReviews: StateFlow<List<AppReview>> =
    _selectedAppId.flatMapLatest { appId ->
      if (appId.isNullOrBlank()) flowOf(emptyList())
      else repository.observeAppReviews(appId).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  @OptIn(ExperimentalCoroutinesApi::class)
  val selectedAppVersions: StateFlow<List<AppVersion>> =
    _selectedAppId.flatMapLatest { appId ->
      if (appId.isNullOrBlank()) flowOf(emptyList())
      else repository.observeAppVersions(appId, isAuthorizedAdmin).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  val filteredApps: StateFlow<List<MarketplaceApp>> =
    combine(publishedAppsState, _searchFilter) { appsUi, filter ->
      val apps = (appsUi as? UiState.Success)?.data ?: emptyList()
      apps.filter { app ->
        val matchesQuery = filter.query.isBlank() ||
          app.name.contains(filter.query, ignoreCase = true) ||
          app.packageName.contains(filter.query, ignoreCase = true) ||
          app.developerName.contains(filter.query, ignoreCase = true) ||
          app.shortDescription.contains(filter.query, ignoreCase = true) ||
          app.categoryName.contains(filter.query, ignoreCase = true)

        val matchesCategory = filter.categoryId.isNullOrBlank() ||
          app.categoryId == filter.categoryId ||
          app.categoryName.equals(filter.categoryId, ignoreCase = true)

        val matchesPricing = when (filter.pricingFilter) {
          PricingFilter.ALL -> true
          PricingFilter.FREE -> app.pricingModel == "free"
          PricingFilter.PAID -> app.pricingModel == "paid"
          PricingFilter.SUBSCRIPTION -> app.pricingModel == "monthly_sub" || app.pricingModel == "yearly_sub"
          PricingFilter.DISCOUNTED -> app.discountPercent > 0
        }

        val matchesRating = app.averageRating >= filter.minRating

        matchesQuery && matchesCategory && matchesPricing && matchesRating
      }.let { filtered ->
        when (filter.sortOption) {
          SortOption.MOST_DOWNLOADED -> filtered.sortedByDescending { it.downloadCount }
          SortOption.TOP_RATED -> filtered.sortedByDescending { it.averageRating }
          SortOption.NEWEST -> filtered.sortedByDescending { it.createdAt?.seconds ?: 0L }
          SortOption.RECENTLY_UPDATED -> filtered.sortedByDescending { it.updatedAt?.seconds ?: 0L }
          SortOption.PRICE_LOW_HIGH -> filtered.sortedBy { it.effectivePriceInr }
        }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

  // --- ADMIN-ONLY REALTIME STREAMS (Never attached for non-admin accounts) ---

  val adminAllApps: StateFlow<List<MarketplaceApp>> =
    (if (isAuthorizedAdmin) repository.observeAllAppsForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin apps", emptyList())

  val adminAllUsers: StateFlow<List<UserProfile>> =
    (if (isAuthorizedAdmin) repository.observeAllUsersForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin users", emptyList())

  val adminAllReviews: StateFlow<List<AppReview>> =
    (if (isAuthorizedAdmin) repository.observeAllReviewsForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin reviews", emptyList())

  val adminAllPurchases: StateFlow<List<PurchaseRecord>> =
    (if (isAuthorizedAdmin) repository.observeAllPurchasesForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin purchases", emptyList())

  val adminAllDownloads: StateFlow<List<DownloadRecord>> =
    (if (isAuthorizedAdmin) repository.observeAllDownloadsForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin downloads", emptyList())

  val adminAllSubscriptions: StateFlow<List<SubscriptionRecord>> =
    (if (isAuthorizedAdmin) repository.observeAllSubscriptionsForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin subscriptions", emptyList())

  val adminAllLicenses: StateFlow<List<AppLicense>> =
    (if (isAuthorizedAdmin) repository.observeAllLicensesForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin licenses", emptyList())

  val adminAllReports: StateFlow<List<AppReport>> =
    (if (isAuthorizedAdmin) repository.observeAllReportsForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin reports", emptyList())

  val adminAllRefunds: StateFlow<List<RefundRequest>> =
    (if (isAuthorizedAdmin) repository.observeAllRefundsForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin refunds", emptyList())

  val adminLogs: StateFlow<List<AdminLog>> =
    (if (isAuthorizedAdmin) repository.observeAdminLogs() else flowOf(emptyList()))
      .toSafeListState("admin logs", emptyList())

  val adminAllBanners: StateFlow<List<StoreBanner>> =
    (if (isAuthorizedAdmin) repository.observeAllBannersForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin banners", emptyList())

  val adminStoreHistory: StateFlow<List<StoreSettings>> =
    (if (isAuthorizedAdmin) repository.observeStoreHistoryForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin store history", emptyList())

  val adminAllOrders: StateFlow<List<WhatsAppOrder>> =
    (if (isAuthorizedAdmin) repository.observeAllWhatsAppOrdersForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin orders", emptyList())

  val adminAllUnlockCodes: StateFlow<List<UnlockCode>> =
    (if (isAuthorizedAdmin) repository.observeAllUnlockCodesForAdmin() else flowOf(emptyList()))
      .toSafeListState("admin unlock codes", emptyList())

  val adminStats: StateFlow<AdminDashboardStats> =
    if (!isAuthorizedAdmin) {
      MutableStateFlow(AdminDashboardStats()).asStateFlow()
    } else {
      combine(
        adminAllApps,
        adminAllUsers,
        adminAllDownloads,
        adminAllPurchases,
        adminAllReviews,
        adminAllSubscriptions,
        adminAllOrders,
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        val apps = values[0] as List<MarketplaceApp>
        @Suppress("UNCHECKED_CAST")
        val users = values[1] as List<UserProfile>
        @Suppress("UNCHECKED_CAST")
        val downloads = values[2] as List<DownloadRecord>
        @Suppress("UNCHECKED_CAST")
        val purchases = values[3] as List<PurchaseRecord>
        @Suppress("UNCHECKED_CAST")
        val reviews = values[4] as List<AppReview>
        @Suppress("UNCHECKED_CAST")
        val subs = values[5] as List<SubscriptionRecord>
        @Suppress("UNCHECKED_CAST")
        val orders = values[6] as List<WhatsAppOrder>

        val verifiedPurchases = purchases.filter { it.status == "verified" }
        AdminDashboardStats(
          totalApplications = apps.size,
          publishedApplications = apps.count { it.status == "published" },
          totalUsers = users.size,
          totalDownloads = maxOf(downloads.size.toLong(), apps.sumOf { it.downloadCount }),
          totalPurchases = verifiedPurchases.size,
          totalRevenueInr = verifiedPurchases.sumOf { it.amountInr },
          totalReviews = reviews.size,
          pendingApplications = apps.count { it.status == "pending" || it.status == "draft" || it.status == "scheduled" },
          activeSubscriptions = subs.count { it.status == "active" },
          pendingOrders = orders.count { it.status == "pending" },
          approvedOrders = orders.count { it.status == "approved" || it.status == "unlocked" },
          rejectedOrders = orders.count { it.status == "rejected" },
        )
      }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminDashboardStats())
    }

  // --- UI ACTIONS ---

  fun setSelectedApp(appId: String?) {
    _selectedAppId.value = appId
  }

  fun toggleLocalTheme() {
    val currentDark = _localDarkOverride.value
    _localDarkOverride.value = when (currentDark) {
      null -> true
      true -> false
      false -> null
    }
  }

  fun updateSearchFilter(transform: (SearchFilterState) -> SearchFilterState) {
    _searchFilter.value = transform(_searchFilter.value)
  }

  fun clearMessage(msg: String) {
    viewModelScope.launch { _uiMessage.emit(msg) }
  }

  fun toggleWishlist(app: MarketplaceApp) {
    val saved = wishlist.value.any { it.appId == app.id }
    viewModelScope.launch {
      repository.toggleBookmark(app, isWishlist = true, currentlySaved = saved)
        .onSuccess {
          _uiMessage.emit(if (saved) "Removed from Wishlist" else "Saved to Wishlist")
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Wishlist update failed") }
    }
  }

  fun toggleFavorite(app: MarketplaceApp) {
    val saved = favorites.value.any { it.appId == app.id }
    viewModelScope.launch {
      repository.toggleBookmark(app, isWishlist = false, currentlySaved = saved)
        .onSuccess {
          _uiMessage.emit(if (saved) "Removed from Favorites" else "Added to Favorites")
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Favorites update failed") }
    }
  }

  fun markNotificationRead(id: String) {
    viewModelScope.launch {
      repository.markNotificationRead(id)
    }
  }

  fun downloadAndVerifyApp(context: Context, app: MarketplaceApp) {
    viewModelScope.launch {
      _isBusy.value = true
      val license = userLicenses.value.firstOrNull { it.appId == app.id }
      if (license?.licenseStatus == "revoked") {
        _isBusy.value = false
        _uiMessage.emit("License revoked: ${license.revokedReason ?: "Access disabled by administrator"}")
        return@launch
      }
      repository.recordDownloadAndEnsureLicense(app)
        .onSuccess {
          val url = app.apkDownloadUrl.orEmpty()
          PaymentAndLicenseService.launchOfficialInstallOrDownloadLink(context, url)
            .onSuccess { info -> _uiMessage.emit(info) }
            .onFailure { _uiMessage.emit("Download recorded; open installer link failed: ${it.message}") }
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Download failed") }
      _isBusy.value = false
    }
  }

  fun verifyAndCompletePurchase(
    app: MarketplaceApp,
    paymentMethod: String,
    gatewayProvider: String,
    gatewayOrderId: String,
    gatewayPaymentId: String,
    gatewaySignature: String,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val request = VerifyPaymentRequest(
        userId = currentUserId,
        appId = app.id,
        amountInr = app.effectivePriceInr,
        gatewayProvider = gatewayProvider,
        paymentMethod = paymentMethod,
        gatewayOrderId = gatewayOrderId,
        gatewayPaymentId = gatewayPaymentId,
        gatewaySignature = gatewaySignature,
      )
      PaymentAndLicenseService.verifyWithBackend(request)
        .onSuccess { response ->
          val receipt = response.receiptNumber ?: "RX-${System.currentTimeMillis() % 1000000}"
          val token = response.licenseToken
            ?: PaymentAndLicenseService.generateLicenseToken(currentUserId, app.id, gatewayPaymentId)
          repository.completeVerifiedPurchase(
            app = app,
            paymentMethod = paymentMethod,
            gatewayProvider = gatewayProvider,
            gatewayOrderId = gatewayOrderId,
            gatewayPaymentId = gatewayPaymentId,
            receiptNumber = receipt,
            licenseToken = token,
          ).onSuccess {
            _uiMessage.emit("Payment verified! License issued (#$receipt)")
          }.onFailure {
            _uiMessage.emit(it.localizedMessage ?: "Failed to record verified purchase")
          }
        }
        .onFailure { err ->
          _uiMessage.emit(err.localizedMessage ?: "Payment verification failed")
        }
      _isBusy.value = false
    }
  }

  fun cancelSubscription(subscriptionId: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.cancelSubscription(subscriptionId)
        .onSuccess { _uiMessage.emit("Subscription cancelled") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to cancel subscription") }
      _isBusy.value = false
    }
  }

  fun submitReview(app: MarketplaceApp, rating: Int, title: String, comment: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.submitReview(app, rating, title, comment)
        .onSuccess { _uiMessage.emit("Review published") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Unable to submit review") }
      _isBusy.value = false
    }
  }

  fun submitReport(targetType: String, targetId: String, targetName: String, reason: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.submitReport(targetType, targetId, targetName, reason)
        .onSuccess { _uiMessage.emit("Report submitted for admin review") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Report submission failed") }
      _isBusy.value = false
    }
  }

  fun requestRefund(purchase: PurchaseRecord, reason: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.requestRefund(purchase, reason)
        .onSuccess { _uiMessage.emit("Refund request sent to administrators") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Refund request failed") }
      _isBusy.value = false
    }
  }

  // --- ADMIN ACTIONS ---

  suspend fun inspectApk(context: Context, uri: Uri, idsigUri: Uri? = null): Result<ApkInspectionResult> {
    return PaymentAndLicenseService.inspectApkUri(context, uri, idsigUri)
  }

  suspend fun uploadAppImage(context: Context, uri: Uri, slot: String): Result<String> {
    if (!isAuthorizedAdmin) {
      return Result.failure(SecurityException("Only authorized administrators can upload application images."))
    }
    return repository.uploadAppMediaImage(context, uri, slot)
  }

  fun deleteAppImage(reference: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.deleteAppMediaImage(reference)
    }
  }

  fun saveApplicationFromStudio(app: MarketplaceApp, isNew: Boolean, onSaved: (String) -> Unit) {
    if (!isAuthorizedAdmin) {
      viewModelScope.launch { _uiMessage.emit("Unauthorized: Admin access required") }
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      repository.saveApplication(app, isNew)
        .onSuccess { id ->
          _uiMessage.emit(
            when (app.status) {
              "published" -> "${app.name} published to RaihanX Store"
              "scheduled" -> "${app.name} scheduled for publication"
              else -> "${app.name} saved as ${app.status}"
            }
          )
          onSaved(id)
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to save application") }
      _isBusy.value = false
    }
  }

  fun publishNewAppVersion(
    app: MarketplaceApp,
    versionName: String,
    versionCode: Long,
    fileSizeBytes: Long,
    signingCertSha256: String,
    checksumSha256: String,
    apkUrl: String?,
    changelog: String,
  ) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.publishNewAppVersion(
        app, versionName, versionCode, fileSizeBytes, signingCertSha256, checksumSha256, apkUrl, changelog
      )
        .onSuccess { _uiMessage.emit("Released v$versionName ($versionCode) for ${app.name}") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to publish update") }
      _isBusy.value = false
    }
  }

  fun updateAppFlags(appId: String, status: String, featured: Boolean, editorsChoice: Boolean, trending: Boolean) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.updateApplicationStatusAndFlags(appId, status, featured, editorsChoice, trending)
        .onSuccess { _uiMessage.emit("Application listing updated") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to update app") }
    }
  }

  fun deleteApp(appId: String, appName: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.deleteApplication(appId, appName)
        .onSuccess { _uiMessage.emit("Deleted $appName") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to delete app") }
    }
  }

  fun saveAndPublishStoreDesign(settings: StoreSettings) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.saveAndPublishStoreSettings(settings)
        .onSuccess { _uiMessage.emit("Storefront design published live!") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to publish storefront design") }
      _isBusy.value = false
    }
  }

  fun restoreStoreDesign(historySnapshot: StoreSettings) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.restoreStoreSettingsFromHistory(historySnapshot)
        .onSuccess { _uiMessage.emit("Restored storefront design v${historySnapshot.versionNumber}") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Restore failed") }
      _isBusy.value = false
    }
  }

  fun saveCategory(name: String, iconName: String, accentHex: String, sortOrder: Int) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.saveCategory(name, iconName, accentHex, sortOrder)
        .onSuccess { _uiMessage.emit("Category '$name' saved") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to save category") }
    }
  }

  fun deleteCategory(categoryId: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.deleteCategory(categoryId)
        .onSuccess { _uiMessage.emit("Category deleted") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to delete category") }
    }
  }

  fun saveBanner(banner: StoreBanner) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.saveBanner(banner)
        .onSuccess { _uiMessage.emit("Banner '${banner.title}' saved") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to save banner") }
    }
  }

  fun deleteBanner(bannerId: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.deleteBanner(bannerId)
        .onSuccess { _uiMessage.emit("Banner deleted") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to delete banner") }
    }
  }

  fun moderateReview(reviewId: String, status: String, reply: String?) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.moderateReview(reviewId, status, reply)
        .onSuccess { _uiMessage.emit("Review updated ($status)") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Moderation failed") }
    }
  }

  fun processRefund(refund: RefundRequest, approve: Boolean) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.processRefund(refund, approve)
        .onSuccess { _uiMessage.emit("Refund ${if (approve) "approved & license revoked" else "rejected"}") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Refund processing failed") }
    }
  }

  fun updateLicenseStatus(licenseId: String, newStatus: String, reason: String?) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.updateLicenseStatus(licenseId, newStatus, reason)
        .onSuccess { _uiMessage.emit("License status updated to $newStatus") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "License update failed") }
    }
  }

  fun resolveReport(reportId: String, status: String, notes: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.resolveReport(reportId, status, notes)
        .onSuccess { _uiMessage.emit("Report marked $status") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to resolve report") }
    }
  }

  fun updateUserAccountStatus(targetUid: String, status: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      repository.updateUserAccountStatus(targetUid, status)
        .onSuccess { _uiMessage.emit("User account updated to $status") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to update user") }
    }
  }

  // --- WHATSAPP PURCHASE & UNLOCK CODE ACTIONS ---

  fun createWhatsAppOrderAndOpenWhatsApp(
    context: Context,
    app: MarketplaceApp,
    paymentReference: String? = null,
    onOrderCreated: (WhatsAppOrder) -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val orderId = PaymentAndLicenseService.generateOrderId()
      repository.createWhatsAppOrder(app, orderId, paymentReference)
        .onSuccess { order ->
          val msg = PaymentAndLicenseService.buildPurchaseWhatsAppMessage(app, currentUserId, order.orderId)
          PaymentAndLicenseService.openWhatsAppToAdmin(context, msg)
            .onSuccess { _uiMessage.emit("Order ${order.orderId} created! Complete payment with Admin on WhatsApp.") }
            .onFailure { _uiMessage.emit("Order ${order.orderId} created. Contact Admin at +916294808335.") }
          onOrderCreated(order)
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Could not create purchase order") }
      _isBusy.value = false
    }
  }

  fun contactAdminOnWhatsApp(context: Context, orderId: String? = null, appName: String? = null) {
    val msg = PaymentAndLicenseService.buildAdminContactWhatsAppMessage(
      userId = currentUserId,
      userEmail = currentUserEmail,
      orderId = orderId,
      appName = appName,
    )
    PaymentAndLicenseService.openWhatsAppToAdmin(context, msg)
      .onFailure { err ->
        viewModelScope.launch { _uiMessage.emit("WhatsApp error: ${err.localizedMessage}") }
      }
  }

  fun updateOrderPaymentReference(orderId: String, reference: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.updateOrderPaymentReference(orderId, reference)
        .onSuccess { _uiMessage.emit("Payment reference updated for $orderId (awaiting manual admin check)") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to update payment reference") }
      _isBusy.value = false
    }
  }

  fun redeemUnlockCode(rawCode: String, expectedAppId: String? = null, onUnlocked: () -> Unit = {}) {
    viewModelScope.launch {
      _isBusy.value = true
      repository.redeemUnlockCode(rawCode, expectedAppId)
        .onSuccess { msg ->
          _uiMessage.emit(msg)
          onUnlocked()
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Unlock code verification failed") }
      _isBusy.value = false
    }
  }

  fun approveOrderAndGenerateCode(
    order: WhatsAppOrder,
    adminNote: String? = null,
    onCodeIssued: (UnlockCode) -> Unit = {},
  ) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.approveOrderAndGenerateCode(order, adminNote)
        .onSuccess { code ->
          _uiMessage.emit("Order ${order.orderId} approved! Code: ${code.code}")
          onCodeIssued(code)
        }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Order approval failed") }
      _isBusy.value = false
    }
  }

  fun rejectWhatsAppOrder(order: WhatsAppOrder, reason: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.rejectWhatsAppOrder(order, reason)
        .onSuccess { _uiMessage.emit("Order ${order.orderId} rejected") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to reject order") }
      _isBusy.value = false
    }
  }

  fun revokePremiumAccessForOrder(order: WhatsAppOrder, reason: String) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.revokePremiumAccessForOrder(order, reason)
        .onSuccess { _uiMessage.emit("Premium access revoked for ${order.appName}") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to revoke premium access") }
      _isBusy.value = false
    }
  }

  fun updateAppPricing(
    app: MarketplaceApp,
    pricingModel: String,
    priceInr: Double,
    discountPercent: Int,
  ) {
    if (!isAuthorizedAdmin) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.updateAppPricing(app, pricingModel, priceInr, discountPercent)
        .onSuccess { _uiMessage.emit("Updated pricing for ${app.name}") }
        .onFailure { _uiMessage.emit(it.localizedMessage ?: "Failed to update pricing") }
      _isBusy.value = false
    }
  }

  companion object {
    private const val TAG = "MarketplaceVM"
    private const val STOP_TIMEOUT_MS = 5000L
  }
}
