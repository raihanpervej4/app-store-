package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UiState
import com.example.model.Category
import com.example.model.MarketplaceApp
import com.example.model.StoreBanner
import com.example.model.StoreSettings
import com.example.ui.components.AppGridCard
import com.example.ui.components.AppRowCard
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.iconForKey
import com.example.ui.theme.LocalStoreDesignTokens

@Composable
fun ExploreScreen(
  appsState: UiState<List<MarketplaceApp>>,
  categories: List<Category>,
  banners: List<StoreBanner>,
  storeSettings: StoreSettings,
  unreadNotifications: Int,
  isAuthorizedAdmin: Boolean,
  onOpenSearch: (String?) -> Unit,
  onOpenAppDetail: (String) -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenAdminStudio: () -> Unit,
  onToggleTheme: () -> Unit,
) {
  var selectedCategoryId by remember { mutableStateOf<String?>(null) }
  val tokens = LocalStoreDesignTokens.current

  val displayBanners = remember(banners) {
    banners.ifEmpty {
      listOf(
        StoreBanner(
          id = "default_hero",
          title = storeSettings.storeName,
          subtitle = storeSettings.tagline,
          ctaLabel = "Explore Store",
          artworkKey = "hero",
          gradientStartHex = storeSettings.gradientStartHex,
          gradientEndHex = storeSettings.gradientEndHex,
        ),
        StoreBanner(
          id = "default_editors",
          title = "Editor's Choice",
          subtitle = "Curated high-craft Android experiences",
          ctaLabel = "Browse Picks",
          artworkKey = "editors",
          gradientStartHex = "#1E1B4B",
          gradientEndHex = "#B45309",
        ),
      )
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("explore_screen"),
    contentPadding = PaddingValues(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // Header Bar
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              listOf(
                tokens.gradientStart.copy(alpha = if (tokens.isDark) 0.45f else 0.12f),
                MaterialTheme.colorScheme.background,
              )
            )
          )
          .padding(horizontal = 16.dp, vertical = 14.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Image(
                painter = painterResource(id = R.drawable.app_icon_foreground_1797503748751),
                contentDescription = "Store Logo",
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(11.dp)),
              )
              Spacer(Modifier.width(10.dp))
              Column {
                Text(
                  text = storeSettings.storeName,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text = storeSettings.tagline,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button"),
              ) {
                Icon(
                  imageVector = if (tokens.isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                  contentDescription = "Toggle Light or Dark theme",
                )
              }
              IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("notifications_button"),
              ) {
                BadgedBox(
                  badge = {
                    if (unreadNotifications > 0) {
                      Badge { Text("$unreadNotifications") }
                    }
                  }
                ) {
                  Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                }
              }
            }
          }

          // Search Bar Trigger
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 2.dp,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable { onOpenSearch(selectedCategoryId) }
              .testTag("home_search_bar"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.width(12.dp))
              Text(
                text = "Search apps, games, packages, developers...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Admin Quick Entry Banner (Visible ONLY to verified raihanpervej4@gmail.com / rejuanm518@gmail.com)
    if (isAuthorizedAdmin) {
      item {
        Surface(
          onClick = onOpenAdminStudio,
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("admin_quick_entry"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
              Icon(
                Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                  .padding(8.dp)
                  .size(20.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Admin Control Center Unlocked",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "Upload APKs, customize storefront, moderate reviews & licenses",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }
      }
    }

    // Hero Banners Carousel
    if (storeSettings.showHeroBanner) {
      item {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(displayBanners, key = { it.id }) { banner ->
            HeroBannerCard(
              banner = banner,
              onClick = {
                if (!banner.targetAppId.isNullOrBlank()) {
                  onOpenAppDetail(banner.targetAppId)
                } else {
                  onOpenSearch(banner.targetCategory)
                }
              },
              modifier = Modifier.width(316.dp),
            )
          }
        }
      }
    }

    // Category Chips
    if (storeSettings.showCategoriesRow && categories.isNotEmpty()) {
      item {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item {
            FilterChip(
              selected = selectedCategoryId == null,
              onClick = { selectedCategoryId = null },
              label = { Text("All Apps") },
              leadingIcon = { Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp)) },
              modifier = Modifier.height(48.dp),
            )
          }
          items(categories.filter { it.active }, key = { it.id }) { category ->
            FilterChip(
              selected = selectedCategoryId == category.id,
              onClick = {
                selectedCategoryId = if (selectedCategoryId == category.id) null else category.id
              },
              label = { Text(category.name) },
              leadingIcon = {
                Icon(iconForKey(category.iconName), contentDescription = null, modifier = Modifier.size(16.dp))
              },
              modifier = Modifier.height(48.dp),
            )
          }
        }
      }
    }

    // Marketplace Catalog Content
    when (appsState) {
      is UiState.Loading -> {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(48.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            EmptyStoreState(
              icon = Icons.Filled.Storefront,
              title = "Unable to load catalog",
              subtitle = appsState.message,
            )
          }
        }
      }
      is UiState.Success -> {
        val allPublished = appsState.data
        val scopedApps = if (selectedCategoryId == null) {
          allPublished
        } else {
          allPublished.filter { it.categoryId == selectedCategoryId }
        }

        if (scopedApps.isEmpty()) {
          item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
              EmptyStoreState(
                icon = Icons.Filled.Storefront,
                title = "No Published Apps Yet",
                subtitle = if (isAuthorizedAdmin) {
                  "Open the App Upload Studio in Admin Control Center to publish your first Android APK to RaihanX Store."
                } else {
                  "Store administrators haven't published apps in this section yet. Check back soon!"
                },
                actionLabel = if (isAuthorizedAdmin) "Open App Upload Studio" else null,
                onAction = if (isAuthorizedAdmin) onOpenAdminStudio else null,
              )
            }
          }
        } else {
          val orderedSections = storeSettings.sectionOrder.ifEmpty {
            listOf("featured", "trending", "editors_choice", "top_rated", "ai_apps", "games", "new_releases", "discounted")
          }

          orderedSections.forEach { sectionKey ->
            when (sectionKey) {
              "featured" -> if (storeSettings.showFeaturedCollection) {
                val list = scopedApps.filter { it.featured }.ifEmpty { scopedApps.take(6) }
                if (list.isNotEmpty()) {
                  item(key = "sec_featured") {
                    HorizontalAppSection(
                      title = "Featured Applications",
                      subtitle = "Handpicked flagship experiences",
                      apps = list,
                      onSeeAll = { onOpenSearch(selectedCategoryId) },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "trending" -> if (storeSettings.showTrending) {
                val list = scopedApps.filter { it.trending }.ifEmpty { scopedApps.sortedByDescending { it.downloadCount }.take(6) }
                if (list.isNotEmpty()) {
                  item(key = "sec_trending") {
                    HorizontalAppSection(
                      title = "Trending Now",
                      subtitle = "Rising rapidly across RaihanX Store",
                      apps = list,
                      onSeeAll = { onOpenSearch(selectedCategoryId) },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "editors_choice" -> if (storeSettings.showEditorsChoice) {
                val list = scopedApps.filter { it.editorsChoice }
                if (list.isNotEmpty()) {
                  item(key = "sec_editors") {
                    HorizontalAppSection(
                      title = "Editor's Choice",
                      subtitle = "Verified design & performance excellence",
                      apps = list,
                      onSeeAll = { onOpenSearch(selectedCategoryId) },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "ai_apps" -> if (storeSettings.showAiSpotlight) {
                val list = scopedApps.filter {
                  it.categoryId == "cat_ai" || it.categoryName.contains("AI", ignoreCase = true)
                }
                if (list.isNotEmpty()) {
                  item(key = "sec_ai") {
                    HorizontalAppSection(
                      title = "AI Applications",
                      subtitle = "Next-gen intelligent mobile assistants & studios",
                      apps = list,
                      onSeeAll = { onOpenSearch("cat_ai") },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "games" -> if (storeSettings.showGamesSpotlight) {
                val list = scopedApps.filter {
                  it.categoryId == "cat_games" || it.categoryName.contains("Game", ignoreCase = true)
                }
                if (list.isNotEmpty()) {
                  item(key = "sec_games") {
                    HorizontalAppSection(
                      title = "Popular Games",
                      subtitle = "Action, strategy & high-FPS indie worlds",
                      apps = list,
                      onSeeAll = { onOpenSearch("cat_games") },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "new_releases" -> {
                val list = scopedApps.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(6)
                if (list.isNotEmpty()) {
                  item(key = "sec_new") {
                    HorizontalAppSection(
                      title = "New Releases & Recently Updated",
                      subtitle = "Fresh APKs & latest version drops",
                      apps = list,
                      onSeeAll = { onOpenSearch(selectedCategoryId) },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "discounted" -> {
                val list = scopedApps.filter { it.discountPercent > 0 }
                if (list.isNotEmpty()) {
                  item(key = "sec_deals") {
                    HorizontalAppSection(
                      title = "Discounted & Premium Deals",
                      subtitle = "Limited-time savings on pro apps",
                      apps = list,
                      onSeeAll = { onOpenSearch(selectedCategoryId) },
                      onOpenApp = onOpenAppDetail,
                    )
                  }
                }
              }

              "top_rated" -> {
                val topCharts = scopedApps.sortedByDescending { it.averageRating * 10 + it.downloadCount }.take(5)
                if (topCharts.isNotEmpty()) {
                  item(key = "sec_top_charts_header") {
                    SectionHeader(
                      title = "Top Charts & Most Downloaded",
                      subtitle = "Highest rated across all categories",
                      actionLabel = "View All",
                      onAction = { onOpenSearch(selectedCategoryId) },
                    )
                  }
                  itemsIndexed(topCharts, key = { _, app -> "chart_${app.id}" }) { index, app ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                      AppRowCard(
                        app = app,
                        rank = index + 1,
                        onClick = { onOpenAppDetail(app.id) },
                      )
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

@Composable
private fun HorizontalAppSection(
  title: String,
  subtitle: String,
  apps: List<MarketplaceApp>,
  onSeeAll: () -> Unit,
  onOpenApp: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SectionHeader(
      title = title,
      subtitle = subtitle,
      actionLabel = "More",
      onAction = onSeeAll,
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(apps, key = { "${title}_${it.id}" }) { app ->
        AppGridCard(
          app = app,
          onClick = { onOpenApp(app.id) },
        )
      }
    }
  }
}
