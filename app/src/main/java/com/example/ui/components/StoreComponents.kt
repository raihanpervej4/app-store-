package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AppReview
import com.example.model.MarketplaceApp
import com.example.model.StoreBanner
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.LocalStoreDesignTokens
import com.example.ui.theme.parseHexColor
import java.util.Locale

fun iconForKey(key: String): ImageVector = when (key.lowercase()) {
  "auto_awesome", "icon_ai" -> Icons.Filled.AutoAwesome
  "sports_esports", "icon_games" -> Icons.Filled.SportsEsports
  "bolt", "icon_productivity" -> Icons.Filled.Bolt
  "code", "icon_devtools" -> Icons.Filled.Code
  "palette", "icon_media" -> Icons.Filled.Palette
  "shield", "icon_security" -> Icons.Filled.Shield
  "account_balance_wallet", "icon_finance" -> Icons.Filled.AccountBalanceWallet
  else -> Icons.Filled.Apps
}

fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return "18.4 MB"
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
  else String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
}

fun formatCompactCount(count: Long): String = when {
  count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
  count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
  else -> count.toString()
}

fun formatPriceLabel(app: MarketplaceApp): String {
  return when (app.pricingModel) {
    "free" -> "Free"
    "monthly_sub" -> "₹${app.effectivePriceInr.toInt()}/mo"
    "yearly_sub" -> "₹${app.effectivePriceInr.toInt()}/yr"
    else -> if (app.effectivePriceInr <= 0.0) "Free" else "₹${app.effectivePriceInr.toInt()}"
  }
}

@Composable
fun StoreStyledCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val tokens = LocalStoreDesignTokens.current
  val shape = RoundedCornerShape(tokens.cardCornerRadiusDp.dp)
  val border = when (tokens.cardStyle) {
    "outlined" -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    "glass" -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    else -> null
  }
  val containerColor = when (tokens.cardStyle) {
    "glass" -> MaterialTheme.colorScheme.surface.copy(alpha = if (tokens.isDark) 0.78f else 0.92f)
    else -> MaterialTheme.colorScheme.surface
  }
  val elevation = if (tokens.cardStyle == "elevated") 2.dp else 0.dp

  if (onClick != null) {
    Card(
      onClick = onClick,
      modifier = modifier,
      shape = shape,
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = border,
      elevation = CardDefaults.cardElevation(defaultElevation = elevation),
      content = content,
    )
  } else {
    Card(
      modifier = modifier,
      shape = shape,
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = border,
      elevation = CardDefaults.cardElevation(defaultElevation = elevation),
      content = content,
    )
  }
}

@Composable
fun DynamicAppIcon(
  iconResKey: String,
  accentColorHex: String,
  iconUrl: String? = null,
  appName: String = "",
  size: Dp = 56.dp,
) {
  val baseColor = parseHexColor(accentColorHex, MaterialTheme.colorScheme.primary)
  val shape = RoundedCornerShape((size.value * 0.26f).dp)
  Box(
    modifier = Modifier
      .size(size)
      .clip(shape)
      .background(
        Brush.linearGradient(
          listOf(baseColor, baseColor.copy(alpha = 0.65f))
        )
      ),
    contentAlignment = Alignment.Center,
  ) {
    if (!iconUrl.isNullOrBlank()) {
      AsyncImage(
        model = iconUrl,
        contentDescription = "$appName icon",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
    } else {
      Icon(
        imageVector = iconForKey(iconResKey),
        contentDescription = "$appName icon",
        tint = Color.White,
        modifier = Modifier.size(size * 0.54f),
      )
    }
  }
}

@Composable
fun AppGridCard(
  app: MarketplaceApp,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  StoreStyledCard(
    onClick = onClick,
    modifier = modifier
      .width(164.dp)
      .testTag("app_card_${app.id}"),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        DynamicAppIcon(
          iconResKey = app.iconResKey,
          accentColorHex = app.accentColorHex,
          iconUrl = app.iconUrl,
          appName = app.name,
          size = 56.dp,
        )
        if (app.editorsChoice) {
          Surface(
            color = AmberGold.copy(alpha = 0.16f),
            shape = CircleShape,
          ) {
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = "Editor's Choice",
              tint = AmberGold,
              modifier = Modifier
                .padding(5.dp)
                .size(16.dp),
            )
          }
        }
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = app.name,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = app.categoryName,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = AmberGold,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(3.dp))
          Text(
            text = if (app.reviewCount > 0) String.format(Locale.US, "%.1f", app.averageRating) else "New",
            style = MaterialTheme.typography.labelMedium,
          )
        }
        PricePill(app)
      }
    }
  }
}

@Composable
fun AppRowCard(
  app: MarketplaceApp,
  rank: Int? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  StoreStyledCard(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .testTag("app_row_${app.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (rank != null) {
        Text(
          text = "$rank",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.width(26.dp),
        )
      }
      DynamicAppIcon(
        iconResKey = app.iconResKey,
        accentColorHex = app.accentColorHex,
        iconUrl = app.iconUrl,
        appName = app.name,
        size = 56.dp,
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = app.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (app.editorsChoice) {
            Spacer(Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = "Editor's Choice",
              tint = AmberGold,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = "${app.developerName} · ${app.categoryName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(2.dp))
            Text(
              text = if (app.reviewCount > 0) String.format(Locale.US, "%.1f", app.averageRating) else "New",
              style = MaterialTheme.typography.labelMedium,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Filled.Download,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(2.dp))
            Text(
              text = formatCompactCount(app.downloadCount),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = formatBytes(app.fileSizeBytes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Spacer(Modifier.width(8.dp))
      PricePill(app)
    }
  }
}

@Composable
fun PricePill(app: MarketplaceApp) {
  val isDiscounted = app.pricingModel != "free" && app.discountPercent > 0
  Surface(
    color = if (app.pricingModel == "free") {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.secondaryContainer
    },
    shape = RoundedCornerShape(10.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (isDiscounted) {
        Text(
          text = "₹${app.priceInr.toInt()}",
          style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.LineThrough),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = formatPriceLabel(app),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (app.pricingModel == "free") {
          MaterialTheme.colorScheme.onPrimaryContainer
        } else {
          MaterialTheme.colorScheme.onSecondaryContainer
        },
      )
    }
  }
}

@Composable
fun HeroBannerCard(
  banner: StoreBanner,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val artworkRes = when (banner.artworkKey.lowercase()) {
    "editors" -> R.drawable.banner_editors_choice_1797503750101
    "gaming" -> R.drawable.banner_gaming_arena_1797503751061
    else -> R.drawable.banner_raihanx_hero_1797503748518
  }
  val start = parseHexColor(banner.gradientStartHex, Color(0xFF0F172A))
  val end = parseHexColor(banner.gradientEndHex, Color(0xFF065F46))
  val radius = LocalStoreDesignTokens.current.cardCornerRadiusDp.dp

  Box(
    modifier = modifier
      .height(176.dp)
      .clip(RoundedCornerShape(radius + 4.dp))
      .clickable(onClick = onClick)
      .testTag("banner_card_${banner.id}"),
  ) {
    Image(
      painter = painterResource(id = artworkRes),
      contentDescription = banner.title,
      modifier = Modifier.fillMaxSize(),
      contentScale = ContentScale.Crop,
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.horizontalGradient(
            listOf(start.copy(alpha = 0.88f), end.copy(alpha = 0.45f))
          )
        )
    )
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(18.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Surface(
          color = Color.White.copy(alpha = 0.16f),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "FEATURED",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        Spacer(Modifier.height(8.dp))
        Text(
          text = banner.title,
          style = MaterialTheme.typography.headlineSmall,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = banner.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.88f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Button(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier.height(48.dp),
      ) {
        Text(banner.ctaLabel, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
      }
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  subtitle: String? = null,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleLarge)
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (actionLabel != null && onAction != null) {
      TextButton(onClick = onAction, modifier = Modifier.height(48.dp)) {
        Text(actionLabel)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
      }
    }
  }
}

@Composable
fun RatingStars(rating: Int, size: Dp = 16.dp) {
  Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    for (i in 1..5) {
      Icon(
        imageVector = if (i <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
        contentDescription = null,
        tint = if (i <= rating) AmberGold else MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(size),
      )
    }
  }
}

@Composable
fun RatingHistogram(reviews: List<AppReview>) {
  val total = reviews.size.coerceAtLeast(1)
  val avg = if (reviews.isEmpty()) 0.0 else reviews.map { it.rating }.average()
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = if (reviews.isEmpty()) "0.0" else String.format(Locale.US, "%.1f", avg),
        style = MaterialTheme.typography.displaySmall,
      )
      RatingStars(rating = avg.toInt().coerceIn(0, 5), size = 14.dp)
      Spacer(Modifier.height(4.dp))
      Text(
        text = "${reviews.size} reviews",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      for (star in 5 downTo 1) {
        val count = reviews.count { it.rating == star }
        val progress = if (reviews.isEmpty()) 0f else count.toFloat() / total.toFloat()
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("$star", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(14.dp))
          Spacer(Modifier.width(6.dp))
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .weight(1f)
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
          )
        }
      }
    }
  }
}

@Composable
fun LicenseStatusBadge(status: String, offlineGraceDays: Int) {
  val (bg, fg, label, icon) = when (status) {
    "active" -> Quad(
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.onPrimaryContainer,
      "Active License · ${offlineGraceDays}d Offline Grace",
      Icons.Filled.Verified,
    )
    "revoked" -> Quad(
      CoralAlert.copy(alpha = 0.16f),
      CoralAlert,
      "License Revoked",
      Icons.Filled.Warning,
    )
    else -> Quad(
      MaterialTheme.colorScheme.surfaceVariant,
      MaterialTheme.colorScheme.onSurfaceVariant,
      "License Expired",
      Icons.Filled.Security,
    )
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
  }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
fun EmptyStoreState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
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
            .padding(14.dp)
            .size(28.dp),
        )
      }
      Spacer(Modifier.height(12.dp))
      Text(title, style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(4.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(Modifier.height(14.dp))
        Button(onClick = onAction, modifier = Modifier.height(48.dp)) {
          Text(actionLabel)
        }
      }
    }
  }
}
