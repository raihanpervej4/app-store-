package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Category
import com.example.model.MarketplaceApp
import com.example.ui.components.AppRowCard
import com.example.ui.components.EmptyStoreState
import com.example.viewmodel.PricingFilter
import com.example.viewmodel.SearchFilterState
import com.example.viewmodel.SortOption

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
  filterState: SearchFilterState,
  categories: List<Category>,
  results: List<MarketplaceApp>,
  onUpdateFilter: ((SearchFilterState) -> SearchFilterState) -> Unit,
  onOpenAppDetail: (String) -> Unit,
) {
  var showFilterSheet by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .testTag("search_screen"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Discover & Filter", style = MaterialTheme.typography.headlineMedium)
        TextButton(
          onClick = { showFilterSheet = true },
          modifier = Modifier
            .height(48.dp)
            .testTag("open_filters_button"),
        ) {
          Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Sort & Filter")
        }
      }

      OutlinedTextField(
        value = filterState.query,
        onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
        placeholder = { Text("Search apps, package IDs, developers...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
          if (filterState.query.isNotEmpty()) {
            IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
              Icon(Icons.Filled.Clear, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("search_input"),
      )

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(PricingFilter.entries) { pricing ->
          FilterChip(
            selected = filterState.pricingFilter == pricing,
            onClick = { onUpdateFilter { it.copy(pricingFilter = pricing) } },
            label = { Text(pricing.label) },
            modifier = Modifier.height(48.dp),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Text(
          text = "${results.size} applications · Sorted by ${filterState.sortOption.label}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (results.isEmpty()) {
        item {
          EmptyStoreState(
            icon = Icons.Filled.SearchOff,
            title = "No matching apps",
            subtitle = "Try clearing filters or searching by package name or developer.",
            actionLabel = "Reset Filters",
            onAction = { onUpdateFilter { SearchFilterState() } },
          )
        }
      } else {
        items(results, key = { it.id }) { app ->
          AppRowCard(
            app = app,
            onClick = { onOpenAppDetail(app.id) },
          )
        }
      }
    }
  }

  if (showFilterSheet) {
    ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text("Sort & Filter Marketplace", style = MaterialTheme.typography.titleLarge)

        Text("Sort By", style = MaterialTheme.typography.titleSmall)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SortOption.entries.forEach { sort ->
            FilterChip(
              selected = filterState.sortOption == sort,
              onClick = { onUpdateFilter { it.copy(sortOption = sort) } },
              label = { Text(sort.label) },
              modifier = Modifier.height(48.dp),
            )
          }
        }

        if (categories.isNotEmpty()) {
          Text("Category", style = MaterialTheme.typography.titleSmall)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = filterState.categoryId == null,
              onClick = { onUpdateFilter { it.copy(categoryId = null) } },
              label = { Text("All Categories") },
              modifier = Modifier.height(48.dp),
            )
            categories.filter { it.active }.forEach { cat ->
              FilterChip(
                selected = filterState.categoryId == cat.id,
                onClick = { onUpdateFilter { it.copy(categoryId = cat.id) } },
                label = { Text(cat.name) },
                modifier = Modifier.height(48.dp),
              )
            }
          }
        }

        Text("Minimum Rating", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0.0 to "Any", 4.0 to "4.0+", 4.5 to "4.5+").forEach { (minR, label) ->
            FilterChip(
              selected = filterState.minRating == minR,
              onClick = { onUpdateFilter { it.copy(minRating = minR) } },
              label = { Text(label) },
              modifier = Modifier.height(48.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          TextButton(
            onClick = {
              onUpdateFilter { SearchFilterState() }
              showFilterSheet = false
            },
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
          ) {
            Text("Reset All")
          }
          Button(
            onClick = { showFilterSheet = false },
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
          ) {
            Text("Apply")
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}
