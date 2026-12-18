package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val uid: String = "",
  val email: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  val role: String = "user",
  val accountStatus: String = "active",
  val totalSpentInr: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminRole(
  @DocumentId val id: String = "",
  val uid: String = "",
  val email: String = "",
  val role: String = "full_admin",
  val permissions: List<String> = emptyList(),
  @ServerTimestamp val assignedAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Category(
  @DocumentId val id: String = "",
  val name: String = "",
  val slug: String = "",
  val iconName: String = "apps",
  val accentHex: String = "#00B887",
  val sortOrder: Int = 0,
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MarketplaceApp(
  @DocumentId val id: String = "",
  val name: String = "",
  val packageName: String = "",
  val shortDescription: String = "",
  val fullDescription: String = "",
  val categoryId: String = "",
  val categoryName: String = "",
  val developerName: String = "",
  val iconResKey: String = "icon_apps",
  val iconUrl: String? = null,
  val coverUrl: String? = null,
  val bannerUrl: String? = null,
  val featureGraphicUrl: String? = null,
  val accentColorHex: String = "#00B887",
  val screenshots: List<String> = emptyList(),
  val versionName: String = "1.0.0",
  val versionCode: Long = 1L,
  val fileSizeBytes: Long = 0L,
  val minAndroidVersion: String = "Android 8.0+",
  val signingCertSha256: String = "",
  val apkDownloadUrl: String? = null,
  val apkChecksumSha256: String = "",
  val permissionsList: List<String> = emptyList(),
  val changelog: String = "",
  val pricingModel: String = "free", // free, paid, monthly_sub, yearly_sub
  val priceInr: Double = 0.0,
  val discountPercent: Int = 0,
  val status: String = "draft", // draft, pending, scheduled, published, unpublished
  val featured: Boolean = false,
  val editorsChoice: Boolean = false,
  val trending: Boolean = false,
  val recommended: Boolean = false,
  val scheduledPublishAt: Timestamp? = null,
  val publishedAt: Timestamp? = null,
  val downloadCount: Long = 0L,
  val averageRating: Double = 0.0,
  val reviewCount: Long = 0L,
  val purchaseCount: Long = 0L,
  val createdByUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val effectivePriceInr: Double
    get() = if (pricingModel == "free" || priceInr <= 0.0) 0.0
    else (priceInr * (100 - discountPercent.coerceIn(0, 95)) / 100.0)

  fun toCreateMap(creatorUid: String): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
      "name" to name.trim(),
      "packageName" to packageName.trim(),
      "shortDescription" to shortDescription.trim(),
      "fullDescription" to fullDescription.trim(),
      "categoryId" to categoryId,
      "categoryName" to categoryName,
      "developerName" to developerName.trim(),
      "iconResKey" to iconResKey,
      "iconUrl" to iconUrl?.takeIf { it.isNotBlank() },
      "coverUrl" to coverUrl?.takeIf { it.isNotBlank() },
      "bannerUrl" to bannerUrl?.takeIf { it.isNotBlank() },
      "featureGraphicUrl" to featureGraphicUrl?.takeIf { it.isNotBlank() },
      "accentColorHex" to accentColorHex,
      "screenshots" to screenshots.take(10),
      "versionName" to versionName.trim(),
      "versionCode" to versionCode.coerceAtLeast(1L),
      "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
      "minAndroidVersion" to minAndroidVersion.trim(),
      "signingCertSha256" to signingCertSha256.trim(),
      "apkDownloadUrl" to apkDownloadUrl?.takeIf { it.isNotBlank() },
      "apkChecksumSha256" to apkChecksumSha256.trim(),
      "permissionsList" to permissionsList.take(25),
      "changelog" to changelog.trim(),
      "pricingModel" to pricingModel,
      "priceInr" to if (pricingModel == "free") 0.0 else priceInr.coerceAtLeast(0.0),
      "discountPercent" to discountPercent.coerceIn(0, 95),
      "status" to status,
      "featured" to featured,
      "editorsChoice" to editorsChoice,
      "trending" to trending,
      "recommended" to recommended,
      "scheduledPublishAt" to scheduledPublishAt,
      "publishedAt" to if (status == "published") FieldValue.serverTimestamp() else publishedAt,
      "downloadCount" to downloadCount.coerceAtLeast(0L),
      "averageRating" to averageRating.coerceIn(0.0, 5.0),
      "reviewCount" to reviewCount.coerceAtLeast(0L),
      "purchaseCount" to purchaseCount.coerceAtLeast(0L),
      "createdByUid" to creatorUid,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
  }

  fun toUpdateMap(): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
      "name" to name.trim(),
      "packageName" to packageName.trim(),
      "shortDescription" to shortDescription.trim(),
      "fullDescription" to fullDescription.trim(),
      "categoryId" to categoryId,
      "categoryName" to categoryName,
      "developerName" to developerName.trim(),
      "iconResKey" to iconResKey,
      "iconUrl" to iconUrl?.takeIf { it.isNotBlank() },
      "coverUrl" to coverUrl?.takeIf { it.isNotBlank() },
      "bannerUrl" to bannerUrl?.takeIf { it.isNotBlank() },
      "featureGraphicUrl" to featureGraphicUrl?.takeIf { it.isNotBlank() },
      "accentColorHex" to accentColorHex,
      "screenshots" to screenshots.take(10),
      "versionName" to versionName.trim(),
      "versionCode" to versionCode.coerceAtLeast(1L),
      "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
      "minAndroidVersion" to minAndroidVersion.trim(),
      "signingCertSha256" to signingCertSha256.trim(),
      "apkDownloadUrl" to apkDownloadUrl?.takeIf { it.isNotBlank() },
      "apkChecksumSha256" to apkChecksumSha256.trim(),
      "permissionsList" to permissionsList.take(25),
      "changelog" to changelog.trim(),
      "pricingModel" to pricingModel,
      "priceInr" to if (pricingModel == "free") 0.0 else priceInr.coerceAtLeast(0.0),
      "discountPercent" to discountPercent.coerceIn(0, 95),
      "status" to status,
      "featured" to featured,
      "editorsChoice" to editorsChoice,
      "trending" to trending,
      "recommended" to recommended,
      "scheduledPublishAt" to scheduledPublishAt,
      "publishedAt" to if (status == "published" && publishedAt == null) FieldValue.serverTimestamp() else publishedAt,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
  }
}

@Keep
@IgnoreExtraProperties
data class AppVersion(
  @DocumentId val id: String = "",
  val appId: String = "",
  val packageName: String = "",
  val versionName: String = "",
  val versionCode: Long = 1L,
  val fileSizeBytes: Long = 0L,
  val minAndroidVersion: String = "Android 8.0+",
  val signingCertSha256: String = "",
  val apkChecksumSha256: String = "",
  val apkDownloadUrl: String? = null,
  val changelog: String = "",
  val active: Boolean = true,
  val publishedByUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppReview(
  @DocumentId val id: String = "",
  val appId: String = "",
  val appName: String = "",
  val userId: String = "",
  val userDisplayName: String = "",
  val rating: Int = 5,
  val title: String = "",
  val comment: String = "",
  val moderationStatus: String = "approved", // approved, flagged, spam_removed
  val adminReply: String? = null,
  val adminRepliedBy: String? = null,
  val helpfulCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoreBanner(
  @DocumentId val id: String = "",
  val title: String = "",
  val subtitle: String = "",
  val ctaLabel: String = "Explore",
  val targetAppId: String? = null,
  val targetCategory: String? = null,
  val artworkKey: String = "hero",
  val gradientStartHex: String = "#0F172A",
  val gradientEndHex: String = "#065F46",
  val sortOrder: Int = 0,
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoreSettings(
  @DocumentId val id: String = "",
  val storeName: String = "RaihanX Store",
  val tagline: String = "Discover. Download. Experience.",
  val themeMode: String = "system", // system, light, dark
  val primaryColorHex: String = "#00B887",
  val secondaryColorHex: String = "#2563EB",
  val gradientStartHex: String = "#0F172A",
  val gradientEndHex: String = "#065F46",
  val cardCornerRadiusDp: Int = 18,
  val cardStyle: String = "elevated", // elevated, glass, outlined
  val fontScaleLabel: String = "standard", // compact, standard, editorial
  val sectionOrder: List<String> = listOf(
    "featured",
    "trending",
    "editors_choice",
    "top_rated",
    "ai_apps",
    "games",
    "new_releases",
    "discounted"
  ),
  val showHeroBanner: Boolean = true,
  val showCategoriesRow: Boolean = true,
  val showFeaturedCollection: Boolean = true,
  val showEditorsChoice: Boolean = true,
  val showTrending: Boolean = true,
  val showGamesSpotlight: Boolean = true,
  val showAiSpotlight: Boolean = true,
  val versionNumber: Long = 1L,
  val publishedByEmail: String = "raihanpervej4@gmail.com",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toWriteMap(isCreate: Boolean, editorEmail: String, nextVersion: Long): Map<String, Any> {
    val map = mutableMapOf<String, Any?>(
      "storeName" to storeName.trim().ifBlank { "RaihanX Store" },
      "tagline" to tagline.trim().ifBlank { "Discover. Download. Experience." },
      "themeMode" to themeMode,
      "primaryColorHex" to primaryColorHex,
      "secondaryColorHex" to secondaryColorHex,
      "gradientStartHex" to gradientStartHex,
      "gradientEndHex" to gradientEndHex,
      "cardCornerRadiusDp" to cardCornerRadiusDp.coerceIn(4, 32),
      "cardStyle" to cardStyle,
      "fontScaleLabel" to fontScaleLabel,
      "sectionOrder" to sectionOrder.take(15),
      "showHeroBanner" to showHeroBanner,
      "showCategoriesRow" to showCategoriesRow,
      "showFeaturedCollection" to showFeaturedCollection,
      "showEditorsChoice" to showEditorsChoice,
      "showTrending" to showTrending,
      "showGamesSpotlight" to showGamesSpotlight,
      "showAiSpotlight" to showAiSpotlight,
      "versionNumber" to nextVersion,
      "publishedByEmail" to editorEmail,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (isCreate) {
      map["createdAt"] = FieldValue.serverTimestamp()
    }
    @Suppress("UNCHECKED_CAST")
    return map.filterValues { it != null } as Map<String, Any>
  }
}

@Keep
@IgnoreExtraProperties
data class UserAppBookmark(
  @DocumentId val id: String = "",
  val userId: String = "",
  val appId: String = "",
  val appName: String = "",
  val packageName: String = "",
  val iconResKey: String = "icon_apps",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val message: String = "",
  val type: String = "announcement", // app_update, purchase, license, announcement
  val targetAppId: String? = null,
  val read: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DownloadRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val appId: String = "",
  val appName: String = "",
  val packageName: String = "",
  val versionName: String = "",
  val versionCode: Long = 1L,
  val checksumSha256: String = "",
  val integrityVerified: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val userEmail: String = "",
  val appId: String = "",
  val appName: String = "",
  val pricingModel: String = "paid",
  val amountInr: Double = 0.0,
  val paymentMethod: String = "upi",
  val gatewayProvider: String = "razorpay",
  val gatewayOrderId: String = "",
  val gatewayPaymentId: String = "",
  val status: String = "verified", // verified, refunded, revoked
  val receiptNumber: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val appId: String = "",
  val appName: String = "",
  val planType: String = "monthly_sub",
  val amountInr: Double = 0.0,
  val status: String = "active", // active, cancelled, expired, revoked
  val gatewaySubscriptionId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppLicense(
  @DocumentId val id: String = "",
  val userId: String = "",
  val appId: String = "",
  val packageName: String = "",
  val purchaseId: String = "",
  val unlockCode: String? = null,
  val licenseToken: String = "",
  val licenseStatus: String = "active", // active, revoked, expired
  val offlineGraceDays: Int = 7,
  val revokedReason: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WhatsAppOrder(
  @DocumentId val id: String = "",
  val orderId: String = "",
  val userId: String = "",
  val userEmail: String = "",
  val userDisplayName: String = "",
  val appId: String = "",
  val appName: String = "",
  val packageName: String = "",
  val pricingModel: String = "paid",
  val amountInr: Double = 0.0,
  val status: String = "pending", // pending, approved, rejected, unlocked, revoked
  val unlockCodeId: String? = null,
  val paymentReference: String? = null,
  val adminNote: String? = null,
  val approvedByEmail: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UnlockCode(
  @DocumentId val id: String = "",
  val code: String = "",
  val orderId: String = "",
  val userId: String = "",
  val userEmail: String = "",
  val appId: String = "",
  val appName: String = "",
  val packageName: String = "",
  val amountInr: Double = 0.0,
  val status: String = "active", // active, used, revoked
  val issuedByEmail: String = "",
  val usedByUid: String? = null,
  val usedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppReport(
  @DocumentId val id: String = "",
  val reporterUid: String = "",
  val reporterEmail: String = "",
  val targetType: String = "application", // application, review
  val targetId: String = "",
  val targetName: String = "",
  val reason: String = "",
  val status: String = "open", // open, resolved, dismissed
  val adminNotes: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RefundRequest(
  @DocumentId val id: String = "",
  val userId: String = "",
  val purchaseId: String = "",
  val appId: String = "",
  val appName: String = "",
  val amountInr: Double = 0.0,
  val reason: String = "",
  val status: String = "requested", // requested, approved, rejected
  val processedByEmail: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminLog(
  @DocumentId val id: String = "",
  val adminUid: String = "",
  val adminEmail: String = "",
  val action: String = "",
  val targetCollection: String = "",
  val targetId: String = "",
  val summary: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class AdminDashboardStats(
  val totalApplications: Int = 0,
  val publishedApplications: Int = 0,
  val totalUsers: Int = 0,
  val totalDownloads: Long = 0L,
  val totalPurchases: Int = 0,
  val totalRevenueInr: Double = 0.0,
  val totalReviews: Int = 0,
  val pendingApplications: Int = 0,
  val activeSubscriptions: Int = 0,
  val pendingOrders: Int = 0,
  val approvedOrders: Int = 0,
  val rejectedOrders: Int = 0,
)
