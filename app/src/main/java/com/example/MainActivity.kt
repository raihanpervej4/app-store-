package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.Coil
import coil.ImageLoader
import com.example.data.FirestoreMediaFetcher
import com.example.data.MarketplaceRepository
import com.example.data.UiState
import com.example.data.authStateFlow
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminManagementScreen
import com.example.ui.screens.AdminUploadStudioScreen
import com.example.ui.screens.AdminVisualEditorScreen
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.RaihanXTheme
import com.example.viewmodel.MarketplaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

object StoreRoutes {
  const val ROUTE_EXPLORE = "explore"
  const val ROUTE_SEARCH = "search"
  const val ROUTE_LIBRARY = "library"
  const val ROUTE_PROFILE = "profile"
  const val ROUTE_ADMIN_DASHBOARD = "admin_dashboard"
  const val ROUTE_APP_DETAIL = "app_detail/{appId}"
  const val ROUTE_ADMIN_UPLOAD = "admin_upload?appId={appId}"
  const val ROUTE_ADMIN_VISUAL = "admin_visual"
  const val ROUTE_ADMIN_MANAGEMENT = "admin_management/{tabIndex}"

  fun appDetail(appId: String) = "app_detail/$appId"
  fun adminUpload(appId: String? = null) =
    if (appId.isNullOrBlank()) "admin_upload" else "admin_upload?appId=$appId"
  fun adminManagement(tabIndex: Int = 0) = "admin_management/$tabIndex"
}

private data class TopLevelDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    Coil.setImageLoader {
      ImageLoader.Builder(applicationContext)
        .components {
          add(FirestoreMediaFetcher.Factory(applicationContext))
        }
        .crossfade(true)
        .build()
    }
    enableEdgeToEdge()
    setContent {
      val currentUser by remember {
        Firebase.auth.authStateFlow()
      }.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

      val user = currentUser
      if (user == null) {
        RaihanXTheme {
          AuthScreen(
            onAuthSuccess = {
              // StateFlow updates automatically when FirebaseAuth completes sign-in.
            },
          )
        }
      } else {
        key(user.uid) {
          RaihanXAuthenticatedApp(user = user)
        }
      }
    }
  }
}

@Composable
private fun RaihanXAuthenticatedApp(user: FirebaseUser) {
  val context = LocalContext.current
  val repository = remember(user.uid, context.applicationContext) {
    MarketplaceRepository(context.applicationContext)
  }
  val viewModel: MarketplaceViewModel = viewModel(
    key = user.uid,
    factory = viewModelFactory {
      initializer {
        MarketplaceViewModel(
          repository = repository,
          currentUserId = user.uid,
          currentUserEmail = user.email.orEmpty(),
          isEmailVerified = user.isEmailVerified,
        )
      }
    },
  )

  val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
  val localDarkOverride by viewModel.localDarkOverride.collectAsStateWithLifecycle()
  val publishedAppsState by viewModel.publishedAppsState.collectAsStateWithLifecycle()
  val categories by viewModel.categories.collectAsStateWithLifecycle()
  val activeBanners by viewModel.activeBanners.collectAsStateWithLifecycle()
  val notifications by viewModel.notifications.collectAsStateWithLifecycle()
  val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
  val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
  val favorites by viewModel.favorites.collectAsStateWithLifecycle()
  val userDownloads by viewModel.userDownloads.collectAsStateWithLifecycle()
  val userPurchases by viewModel.userPurchases.collectAsStateWithLifecycle()
  val userSubscriptions by viewModel.userSubscriptions.collectAsStateWithLifecycle()
  val userLicenses by viewModel.userLicenses.collectAsStateWithLifecycle()
  val userWhatsAppOrders by viewModel.userWhatsAppOrders.collectAsStateWithLifecycle()
  val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
  val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
  val selectedAppReviews by viewModel.selectedAppReviews.collectAsStateWithLifecycle()
  val selectedAppVersions by viewModel.selectedAppVersions.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

  // Admin streams (active only when viewModel.isAuthorizedAdmin == true)
  val adminStats by viewModel.adminStats.collectAsStateWithLifecycle()
  val adminAllApps by viewModel.adminAllApps.collectAsStateWithLifecycle()
  val adminAllReviews by viewModel.adminAllReviews.collectAsStateWithLifecycle()
  val adminAllBanners by viewModel.adminAllBanners.collectAsStateWithLifecycle()
  val adminAllPurchases by viewModel.adminAllPurchases.collectAsStateWithLifecycle()
  val adminAllRefunds by viewModel.adminAllRefunds.collectAsStateWithLifecycle()
  val adminAllLicenses by viewModel.adminAllLicenses.collectAsStateWithLifecycle()
  val adminAllUsers by viewModel.adminAllUsers.collectAsStateWithLifecycle()
  val adminAllReports by viewModel.adminAllReports.collectAsStateWithLifecycle()
  val adminLogs by viewModel.adminLogs.collectAsStateWithLifecycle()
  val adminStoreHistory by viewModel.adminStoreHistory.collectAsStateWithLifecycle()
  val adminAllOrders by viewModel.adminAllOrders.collectAsStateWithLifecycle()
  val adminAllUnlockCodes by viewModel.adminAllUnlockCodes.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(viewModel) {
    viewModel.uiMessage.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route

  val destinations = remember(viewModel.isAuthorizedAdmin) {
    buildList {
      add(
        TopLevelDestination(
          route = StoreRoutes.ROUTE_EXPLORE,
          label = "Explore",
          selectedIcon = Icons.Filled.Explore,
          unselectedIcon = Icons.Outlined.Explore,
          testTag = "nav_explore",
        )
      )
      add(
        TopLevelDestination(
          route = StoreRoutes.ROUTE_SEARCH,
          label = "Search",
          selectedIcon = Icons.Filled.Search,
          unselectedIcon = Icons.Outlined.Search,
          testTag = "nav_search",
        )
      )
      add(
        TopLevelDestination(
          route = StoreRoutes.ROUTE_LIBRARY,
          label = "Library",
          selectedIcon = Icons.AutoMirrored.Filled.LibraryBooks,
          unselectedIcon = Icons.AutoMirrored.Outlined.LibraryBooks,
          testTag = "nav_library",
        )
      )
      if (viewModel.isAuthorizedAdmin) {
        add(
          TopLevelDestination(
            route = StoreRoutes.ROUTE_ADMIN_DASHBOARD,
            label = "Admin",
            selectedIcon = Icons.Filled.AdminPanelSettings,
            unselectedIcon = Icons.Outlined.AdminPanelSettings,
            testTag = "nav_admin",
          )
        )
      }
      add(
        TopLevelDestination(
          route = StoreRoutes.ROUTE_PROFILE,
          label = "Profile",
          selectedIcon = Icons.Filled.Person,
          unselectedIcon = Icons.Outlined.Person,
          testTag = "nav_profile",
        )
      )
    }
  }

  val topLevelRoutes = remember(destinations) { destinations.map { it.route }.toSet() }
  val isTopLevelRoute = currentRoute in topLevelRoutes

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  RaihanXTheme(
    storeSettings = storeSettings,
    localDarkOverride = localDarkOverride,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (isTopLevelRoute) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
        snackbarHost = {
          SnackbarHost(
            hostState = snackbarHostState,
            modifier = if (isTopLevelRoute) Modifier else Modifier.navigationBarsPadding(),
          )
        },
        bottomBar = {
          if (isTopLevelRoute && !useRail) {
            NavigationBar(modifier = Modifier.testTag("bottom_nav_bar")) {
              destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTopLevel(dest.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = dest.label,
                    )
                  },
                  label = { Text(dest.label, maxLines = 1) },
                  modifier = Modifier.testTag(dest.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        ) {
          if (isTopLevelRoute && useRail) {
            NavigationRail(
              modifier = Modifier
                .fillMaxHeight()
                .testTag("side_nav_rail"),
            ) {
              Spacer(Modifier.weight(0.2f))
              destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateTopLevel(dest.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = dest.label,
                    )
                  },
                  label = { Text(dest.label, maxLines = 1) },
                  modifier = Modifier.testTag(dest.testTag),
                )
              }
              Spacer(Modifier.weight(1f))
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            NavHost(
              navController = navController,
              startDestination = StoreRoutes.ROUTE_EXPLORE,
            ) {
              composable(StoreRoutes.ROUTE_EXPLORE) {
                ExploreScreen(
                  appsState = publishedAppsState,
                  categories = categories,
                  banners = activeBanners,
                  storeSettings = storeSettings,
                  unreadNotifications = notifications.count { !it.read },
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  onOpenSearch = { categoryId ->
                    if (!categoryId.isNullOrBlank()) {
                      viewModel.updateSearchFilter { it.copy(categoryId = categoryId) }
                    }
                    navigateTopLevel(StoreRoutes.ROUTE_SEARCH)
                  },
                  onOpenAppDetail = { appId ->
                    navController.navigate(StoreRoutes.appDetail(appId))
                  },
                  onOpenNotifications = {
                    navigateTopLevel(StoreRoutes.ROUTE_PROFILE)
                  },
                  onOpenAdminStudio = {
                    if (viewModel.isAuthorizedAdmin) {
                      navigateTopLevel(StoreRoutes.ROUTE_ADMIN_DASHBOARD)
                    }
                  },
                  onToggleTheme = {
                    viewModel.toggleLocalTheme()
                  },
                )
              }

              composable(StoreRoutes.ROUTE_SEARCH) {
                SearchScreen(
                  filterState = searchFilter,
                  categories = categories,
                  results = filteredApps,
                  onUpdateFilter = { transform -> viewModel.updateSearchFilter(transform) },
                  onOpenAppDetail = { appId ->
                    navController.navigate(StoreRoutes.appDetail(appId))
                  },
                )
              }

              composable(StoreRoutes.ROUTE_LIBRARY) {
                val publishedList = (publishedAppsState as? UiState.Success)?.data ?: emptyList()
                LibraryScreen(
                  publishedApps = publishedList,
                  orders = userWhatsAppOrders,
                  downloads = userDownloads,
                  purchases = userPurchases,
                  wishlist = wishlist,
                  favorites = favorites,
                  subscriptions = userSubscriptions,
                  licenses = userLicenses,
                  isBusy = isBusy,
                  onOpenAppDetail = { appId ->
                    navController.navigate(StoreRoutes.appDetail(appId))
                  },
                  onRedeemUnlockCode = { code, expectedAppId ->
                    viewModel.redeemUnlockCode(code, expectedAppId)
                  },
                  onContactAdminWhatsApp = { orderId, appName ->
                    viewModel.contactAdminOnWhatsApp(context, orderId = orderId, appName = appName)
                  },
                  onSubmitPaymentReference = { orderId, ref ->
                    viewModel.updateOrderPaymentReference(orderId, ref)
                  },
                  onCancelSubscription = { subId ->
                    viewModel.cancelSubscription(subId)
                  },
                  onRequestRefund = { purchase, reason ->
                    viewModel.requestRefund(purchase, reason)
                  },
                )
              }

              composable(StoreRoutes.ROUTE_PROFILE) {
                ProfileScreen(
                  email = viewModel.currentUserEmail,
                  userProfile = userProfile,
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  notifications = notifications,
                  onMarkNotificationRead = { id -> viewModel.markNotificationRead(id) },
                  onOpenAdminDashboard = {
                    if (viewModel.isAuthorizedAdmin) {
                      navigateTopLevel(StoreRoutes.ROUTE_ADMIN_DASHBOARD)
                    }
                  },
                  onSignedOut = {
                    // Firebase Auth listener returns to AuthScreen automatically.
                  },
                )
              }

              composable(StoreRoutes.ROUTE_ADMIN_DASHBOARD) {
                AdminDashboardScreen(
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  adminEmail = viewModel.currentUserEmail,
                  stats = adminStats,
                  onOpenUploadStudio = {
                    if (viewModel.isAuthorizedAdmin) {
                      navController.navigate(StoreRoutes.adminUpload())
                    }
                  },
                  onOpenVisualEditor = {
                    if (viewModel.isAuthorizedAdmin) {
                      navController.navigate(StoreRoutes.ROUTE_ADMIN_VISUAL)
                    }
                  },
                  onOpenManagementTab = { tabIdx ->
                    if (viewModel.isAuthorizedAdmin) {
                      navController.navigate(StoreRoutes.adminManagement(tabIdx))
                    }
                  },
                )
              }

              composable(
                route = StoreRoutes.ROUTE_APP_DETAIL,
                arguments = listOf(navArgument("appId") { type = NavType.StringType }),
              ) { backStackEntry ->
                val appId = backStackEntry.arguments?.getString("appId").orEmpty()
                LaunchedEffect(appId) {
                  viewModel.setSelectedApp(appId)
                }
                val publishedList = (publishedAppsState as? UiState.Success)?.data ?: emptyList()
                val app = publishedList.firstOrNull { it.id == appId }
                  ?: adminAllApps.firstOrNull { it.id == appId }
                val userLicense = userLicenses.firstOrNull { it.appId == appId && it.licenseStatus == "active" }
                  ?: userLicenses.firstOrNull { it.appId == appId }
                val userPurchase = userPurchases.firstOrNull { it.appId == appId && it.status == "verified" }
                  ?: userPurchases.firstOrNull { it.appId == appId }
                val userOrdersForApp = userWhatsAppOrders.filter { it.appId == appId }
                val isWishlisted = wishlist.any { it.appId == appId }
                val isFavorited = favorites.any { it.appId == appId }

                AppDetailScreen(
                  app = app,
                  currentUserId = viewModel.currentUserId,
                  reviews = selectedAppReviews,
                  versions = selectedAppVersions,
                  isWishlisted = isWishlisted,
                  isFavorited = isFavorited,
                  userLicense = userLicense,
                  userPurchase = userPurchase,
                  userOrdersForApp = userOrdersForApp,
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  isBusy = isBusy,
                  onBack = { navController.popBackStack() },
                  onToggleWishlist = { if (app != null) viewModel.toggleWishlist(app) },
                  onToggleFavorite = { if (app != null) viewModel.toggleFavorite(app) },
                  onDownloadOrInstall = {
                    if (app != null) viewModel.downloadAndVerifyApp(context, app)
                  },
                  onBuyNowWhatsApp = { paymentRef ->
                    if (app != null) {
                      viewModel.createWhatsAppOrderAndOpenWhatsApp(
                        context = context,
                        app = app,
                        paymentReference = paymentRef,
                      )
                    }
                  },
                  onContactAdminWhatsApp = { orderId ->
                    viewModel.contactAdminOnWhatsApp(
                      context = context,
                      orderId = orderId,
                      appName = app?.name,
                    )
                  },
                  onRedeemUnlockCode = { code ->
                    if (app != null) {
                      viewModel.redeemUnlockCode(rawCode = code, expectedAppId = app.id)
                    }
                  },
                  onSubmitPaymentReference = { orderId, reference ->
                    viewModel.updateOrderPaymentReference(orderId, reference)
                  },
                  onSubmitReview = { rating, title, comment ->
                    if (app != null) viewModel.submitReview(app, rating, title, comment)
                  },
                  onSubmitReport = { reason ->
                    if (app != null) {
                      viewModel.submitReport(
                        targetType = "application",
                        targetId = app.id,
                        targetName = app.name,
                        reason = reason,
                      )
                    }
                  },
                  onAdminEditApp = {
                    if (viewModel.isAuthorizedAdmin && app != null) {
                      navController.navigate(StoreRoutes.adminUpload(app.id))
                    }
                  },
                )
              }

              composable(
                route = StoreRoutes.ROUTE_ADMIN_UPLOAD,
                arguments = listOf(
                  navArgument("appId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                  },
                ),
              ) { backStackEntry ->
                val editAppId = backStackEntry.arguments?.getString("appId")
                val existingApp = editAppId?.let { id ->
                  adminAllApps.firstOrNull { it.id == id }
                }
                AdminUploadStudioScreen(
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  existingApp = existingApp,
                  categories = categories,
                  isBusy = isBusy,
                  onInspectApk = { ctx, uri, idsigUri -> viewModel.inspectApk(ctx, uri, idsigUri) },
                  onUploadImage = { ctx, uri, slot -> viewModel.uploadAppImage(ctx, uri, slot) },
                  onDeleteImage = { ref -> viewModel.deleteAppImage(ref) },
                  onSaveApp = { app, isNew ->
                    viewModel.saveApplicationFromStudio(app, isNew) {
                      navController.popBackStack()
                    }
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable(StoreRoutes.ROUTE_ADMIN_VISUAL) {
                AdminVisualEditorScreen(
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  currentSettings = storeSettings,
                  history = adminStoreHistory,
                  isBusy = isBusy,
                  onPublishSettings = { draft ->
                    viewModel.saveAndPublishStoreDesign(draft)
                  },
                  onRestoreHistory = { snapshot ->
                    viewModel.restoreStoreDesign(snapshot)
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable(
                route = StoreRoutes.ROUTE_ADMIN_MANAGEMENT,
                arguments = listOf(navArgument("tabIndex") { type = NavType.IntType }),
              ) { backStackEntry ->
                val tabIndex = backStackEntry.arguments?.getInt("tabIndex") ?: 0
                AdminManagementScreen(
                  isAuthorizedAdmin = viewModel.isAuthorizedAdmin,
                  initialTab = tabIndex,
                  orders = adminAllOrders,
                  unlockCodes = adminAllUnlockCodes,
                  apps = adminAllApps,
                  reviews = adminAllReviews,
                  categories = categories,
                  banners = adminAllBanners,
                  purchases = adminAllPurchases,
                  refunds = adminAllRefunds,
                  licenses = adminAllLicenses,
                  users = adminAllUsers,
                  reports = adminAllReports,
                  logs = adminLogs,
                  onApproveOrderAndGenerateCode = { order, note, onIssued ->
                    viewModel.approveOrderAndGenerateCode(order, note, onIssued)
                  },
                  onRejectOrder = { order, reason ->
                    viewModel.rejectWhatsAppOrder(order, reason)
                  },
                  onRevokeOrderAccess = { order, reason ->
                    viewModel.revokePremiumAccessForOrder(order, reason)
                  },
                  onUpdateAppPricing = { app, model, price, discount ->
                    viewModel.updateAppPricing(app, model, price, discount)
                  },
                  onEditApp = { app ->
                    navController.navigate(StoreRoutes.adminUpload(app.id))
                  },
                  onTogglePublishApp = { app ->
                    val nextStatus = if (app.status == "published") "unpublished" else "published"
                    viewModel.updateAppFlags(
                      appId = app.id,
                      status = nextStatus,
                      featured = app.featured,
                      editorsChoice = app.editorsChoice,
                      trending = app.trending,
                    )
                  },
                  onToggleFeatureApp = { app ->
                    viewModel.updateAppFlags(
                      appId = app.id,
                      status = app.status,
                      featured = !app.featured,
                      editorsChoice = app.editorsChoice,
                      trending = app.trending,
                    )
                  },
                  onInspectApk = { ctx, uri, idsigUri -> viewModel.inspectApk(ctx, uri, idsigUri) },
                  onPushAppUpdate = { app, verName, verCode, sizeBytes, certSha, checksumSha, apkUrl, changelog ->
                    viewModel.publishNewAppVersion(
                      app = app,
                      versionName = verName,
                      versionCode = verCode,
                      fileSizeBytes = sizeBytes,
                      signingCertSha256 = certSha,
                      checksumSha256 = checksumSha,
                      apkUrl = apkUrl,
                      changelog = changelog,
                    )
                  },
                  onDeleteApp = { app ->
                    viewModel.deleteApp(app.id, app.name)
                  },
                  onModerateReview = { reviewId, status, reply ->
                    viewModel.moderateReview(reviewId, status, reply)
                  },
                  onSaveCategory = { name, iconName, accentHex, sortOrder ->
                    viewModel.saveCategory(name, iconName, accentHex, sortOrder)
                  },
                  onDeleteCategory = { catId ->
                    viewModel.deleteCategory(catId)
                  },
                  onSaveBanner = { banner ->
                    viewModel.saveBanner(banner)
                  },
                  onDeleteBanner = { bannerId ->
                    viewModel.deleteBanner(bannerId)
                  },
                  onProcessRefund = { refund, approve ->
                    viewModel.processRefund(refund, approve)
                  },
                  onUpdateLicenseStatus = { licenseId, newStatus, reason ->
                    viewModel.updateLicenseStatus(licenseId, newStatus, reason)
                  },
                  onUpdateUserStatus = { uid, status ->
                    viewModel.updateUserAccountStatus(uid, status)
                  },
                  onResolveReport = { reportId, status, notes ->
                    viewModel.resolveReport(reportId, status, notes)
                  },
                  onNotifyMessage = { msg ->
                    viewModel.clearMessage(msg)
                  },
                  onBack = { navController.popBackStack() },
                )
              }
            }
          }
        }
      }
    }
  }
}
