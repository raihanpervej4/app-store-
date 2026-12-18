package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.StoreSettings
import com.example.ui.components.EmptyStoreState
import com.example.ui.components.StoreStyledCard
import com.example.ui.theme.RaihanXTheme
import com.example.ui.theme.parseHexColor

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminVisualEditorScreen(
  isAuthorizedAdmin: Boolean,
  currentSettings: StoreSettings,
  history: List<StoreSettings>,
  isBusy: Boolean,
  onPublishSettings: (StoreSettings) -> Unit,
  onRestoreHistory: (StoreSettings) -> Unit,
  onBack: () -> Unit,
) {
  if (!isAuthorizedAdmin) {
    EmptyStoreState(
      icon = Icons.Filled.Lock,
      title = "Admin Access Denied",
      subtitle = "Visual Store Editor is restricted to authorized RaihanX Store administrators.",
    )
    return
  }

  var draft by remember(currentSettings) { mutableStateOf(currentSettings) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Visual Store Editor") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          Button(
            onClick = { onPublishSettings(draft) },
            enabled = !isBusy,
            modifier = Modifier
              .padding(end = 8.dp)
              .height(48.dp)
              .testTag("visual_editor_publish_button"),
          ) {
            Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Publish")
          }
        },
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("admin_visual_editor_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Live Preview Card
      item {
        Text("Live Storefront Preview", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        RaihanXTheme(storeSettings = draft) {
          Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(draft.cardCornerRadiusDp.dp),
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(draft.cardCornerRadiusDp.dp))
                  .background(
                    Brush.horizontalGradient(
                      listOf(
                        parseHexColor(draft.gradientStartHex, Color(0xFF0F172A)),
                        parseHexColor(draft.gradientEndHex, Color(0xFF065F46)),
                      )
                    )
                  )
                  .padding(14.dp),
              ) {
                Column {
                  Text(draft.storeName.ifBlank { "RaihanX Store" }, style = MaterialTheme.typography.titleLarge, color = Color.White)
                  Text(draft.tagline.ifBlank { "Discover. Download. Experience." }, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
              }
              StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text("Sample App Card (${draft.cardStyle})", style = MaterialTheme.typography.titleSmall)
                    Text("Corner radius: ${draft.cardCornerRadiusDp}dp · Font: ${draft.fontScaleLabel}", style = MaterialTheme.typography.bodySmall)
                  }
                  Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                    Text("GET", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                  }
                }
              }
            }
          }
        }
      }

      // Branding
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Store Branding", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
              value = draft.storeName,
              onValueChange = { draft = draft.copy(storeName = it) },
              label = { Text("Store Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = draft.tagline,
              onValueChange = { draft = draft.copy(tagline = it) },
              label = { Text("Store Tagline") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Theme, Colors & Gradients
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Theme, Colors & Gradients", style = MaterialTheme.typography.titleMedium)

            Text("Theme Mode", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("system" to "System", "light" to "Light White", "dark" to "Dark Obsidian").forEach { (key, label) ->
                FilterChip(
                  selected = draft.themeMode == key,
                  onClick = { draft = draft.copy(themeMode = key) },
                  label = { Text(label) },
                  modifier = Modifier.height(48.dp),
                )
              }
            }

            Text("Primary Accent", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("#00B887" to "Emerald", "#2563EB" to "Cobalt", "#7C3AED" to "Violet", "#EA580C" to "Sunset", "#DB2777" to "Magenta").forEach { (hex, label) ->
                FilterChip(
                  selected = draft.primaryColorHex == hex,
                  onClick = { draft = draft.copy(primaryColorHex = hex) },
                  label = { Text(label) },
                  modifier = Modifier.height(48.dp),
                )
              }
            }

            Text("Hero Gradient Preset", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                Triple("#0F172A", "#065F46", "Emerald Slate"),
                Triple("#1E1B4B", "#4338CA", "Indigo Night"),
                Triple("#18181B", "#B45309", "Obsidian Gold"),
                Triple("#0F172A", "#BE185D", "Cyber Rose"),
              ).forEach { (sHex, eHex, label) ->
                FilterChip(
                  selected = draft.gradientStartHex == sHex && draft.gradientEndHex == eHex,
                  onClick = { draft = draft.copy(gradientStartHex = sHex, gradientEndHex = eHex) },
                  label = { Text(label) },
                  modifier = Modifier.height(48.dp),
                )
              }
            }
          }
        }
      }

      // Cards & Typography
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("App Cards & Typography", style = MaterialTheme.typography.titleMedium)

            Text("Card Style", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("elevated" to "Elevated", "glass" to "Glass", "outlined" to "Outlined").forEach { (key, label) ->
                FilterChip(
                  selected = draft.cardStyle == key,
                  onClick = { draft = draft.copy(cardStyle = key) },
                  label = { Text(label) },
                  modifier = Modifier.height(48.dp),
                )
              }
            }

            Text("Card Corner Radius: ${draft.cardCornerRadiusDp}dp", style = MaterialTheme.typography.titleSmall)
            Slider(
              value = draft.cardCornerRadiusDp.toFloat(),
              onValueChange = { draft = draft.copy(cardCornerRadiusDp = it.toInt()) },
              valueRange = 6f..28f,
            )

            Text("Typography Scale", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("compact" to "Compact", "standard" to "Standard", "editorial" to "Editorial").forEach { (key, label) ->
                FilterChip(
                  selected = draft.fontScaleLabel == key,
                  onClick = { draft = draft.copy(fontScaleLabel = key) },
                  label = { Text(label) },
                  modifier = Modifier.height(48.dp),
                )
              }
            }
          }
        }
      }

      // Homepage Sections & Ordering
      item {
        StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Homepage Sections & Ordering", style = MaterialTheme.typography.titleMedium)
            SectionToggleRow("Hero Banners", draft.showHeroBanner) { draft = draft.copy(showHeroBanner = it) }
            SectionToggleRow("Categories Strip", draft.showCategoriesRow) { draft = draft.copy(showCategoriesRow = it) }
            SectionToggleRow("Featured Applications", draft.showFeaturedCollection) { draft = draft.copy(showFeaturedCollection = it) }
            SectionToggleRow("Trending Now", draft.showTrending) { draft = draft.copy(showTrending = it) }
            SectionToggleRow("Editor's Choice", draft.showEditorsChoice) { draft = draft.copy(showEditorsChoice = it) }
            SectionToggleRow("AI Applications Spotlight", draft.showAiSpotlight) { draft = draft.copy(showAiSpotlight = it) }
            SectionToggleRow("Games Spotlight", draft.showGamesSpotlight) { draft = draft.copy(showGamesSpotlight = it) }

            Spacer(Modifier.height(6.dp))
            Text("Section Order", style = MaterialTheme.typography.titleSmall)
            draft.sectionOrder.forEachIndexed { idx, key ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("${idx + 1}. ${key.replace('_', ' ').replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.bodyMedium)
                Row {
                  IconButton(
                    onClick = {
                      if (idx > 0) {
                        val mutable = draft.sectionOrder.toMutableList()
                        val item = mutable.removeAt(idx)
                        mutable.add(idx - 1, item)
                        draft = draft.copy(sectionOrder = mutable)
                      }
                    },
                    enabled = idx > 0,
                  ) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up") }
                  IconButton(
                    onClick = {
                      if (idx < draft.sectionOrder.lastIndex) {
                        val mutable = draft.sectionOrder.toMutableList()
                        val item = mutable.removeAt(idx)
                        mutable.add(idx + 1, item)
                        draft = draft.copy(sectionOrder = mutable)
                      }
                    },
                    enabled = idx < draft.sectionOrder.lastIndex,
                  ) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down") }
                }
              }
            }
          }
        }
      }

      // Version History & Restore
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(8.dp))
          Text("Design Version History (${history.size})", style = MaterialTheme.typography.titleLarge)
        }
      }

      if (history.isEmpty()) {
        item {
          Text(
            text = "Previous published storefront designs appear here so you can restore anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        items(history, key = { it.id }) { snap ->
          StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("v${snap.versionNumber} · ${snap.storeName}", style = MaterialTheme.typography.titleSmall)
                Text(
                  text = "${snap.themeMode} · ${snap.cardStyle} · by ${snap.publishedByEmail}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = { onRestoreHistory(snap) },
                modifier = Modifier.height(48.dp),
              ) {
                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SectionToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
