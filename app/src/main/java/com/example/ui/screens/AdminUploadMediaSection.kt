package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.components.StoreStyledCard

data class MediaSlotUploadState(
  val isUploading: Boolean = false,
  val progressLabel: String? = null,
  val errorMessage: String? = null,
)

@Composable
fun SingleMediaUploadCard(
  title: String,
  subtitle: String,
  addButtonLabel: String,
  replaceButtonLabel: String,
  currentRef: String,
  uploadState: MediaSlotUploadState,
  previewAspectRatio: Float,
  isSquareIcon: Boolean = false,
  buttonTestTag: String,
  onPickImage: () -> Unit,
  onRemoveImage: () -> Unit,
) {
  val hasImage = currentRef.isNotBlank()

  StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
          Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.width(10.dp))
        if (!hasImage) {
          Button(
            onClick = onPickImage,
            enabled = !uploadState.isUploading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag(buttonTestTag),
          ) {
            if (uploadState.isUploading) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(8.dp))
              Text("Uploading...")
            } else {
              Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(addButtonLabel)
            }
          }
        }
      }

      if (uploadState.isUploading) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          Text(
            text = uploadState.progressLabel ?: "Compressing and uploading to backend storage...",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      if (!uploadState.errorMessage.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.Error,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = uploadState.errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      if (hasImage) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val previewModifier = if (isSquareIcon) {
            Modifier
              .size(84.dp)
              .clip(RoundedCornerShape(18.dp))
          } else {
            Modifier
              .weight(1f)
              .aspectRatio(previewAspectRatio)
              .clip(RoundedCornerShape(14.dp))
          }
          Box(
            modifier = previewModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            AsyncImage(
              model = currentRef,
              contentDescription = "$title preview",
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )
          }

          Column(
            modifier = if (isSquareIcon) Modifier.weight(1f) else Modifier.width(128.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onPickImage,
              enabled = !uploadState.isUploading,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("${buttonTestTag}_replace"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(replaceButtonLabel, maxLines = 1)
            }
            OutlinedButton(
              onClick = onRemoveImage,
              enabled = !uploadState.isUploading,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("${buttonTestTag}_remove"),
            ) {
              Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Remove", maxLines = 1)
            }
          }
        }
      }
    }
  }
}

@Composable
fun ScreenshotsGalleryUploadCard(
  screenshots: List<String>,
  uploadState: MediaSlotUploadState,
  onPickMultipleScreenshots: () -> Unit,
  onMoveScreenshot: (fromIndex: Int, toIndex: Int) -> Unit,
  onRemoveScreenshot: (index: Int) -> Unit,
) {
  StoreStyledCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Screenshots (${screenshots.size}/10)",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
          text = "Pick up to 10 screenshots from your gallery. Reorder or remove any preview below.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Button(
        onClick = onPickMultipleScreenshots,
        enabled = !uploadState.isUploading && screenshots.size < 10,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("studio_pick_screenshots_button"),
      ) {
        if (uploadState.isUploading) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(8.dp))
          Text(uploadState.progressLabel ?: "Uploading screenshots...")
        } else {
          Icon(Icons.Filled.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            if (screenshots.size >= 10) "Maximum 10 Screenshots Reached"
            else "Select Screenshots via Photo Picker (${screenshots.size}/10)"
          )
        }
      }

      if (uploadState.isUploading) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }

      if (!uploadState.errorMessage.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.Error,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = uploadState.errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      if (screenshots.isNotEmpty()) {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          itemsIndexed(screenshots, key = { idx, item -> "$idx:$item" }) { index, ref ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              tonalElevation = 2.dp,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Column(
                modifier = Modifier
                  .width(172.dp)
                  .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                  AsyncImage(
                    model = ref,
                    contentDescription = "Screenshot ${index + 1}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                  )
                  Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(bottomEnd = 8.dp),
                    modifier = Modifier.align(Alignment.TopStart),
                  ) {
                    Text(
                      text = "#${index + 1}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.surface,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  IconButton(
                    onClick = { onMoveScreenshot(index, index - 1) },
                    enabled = index > 0 && !uploadState.isUploading,
                    modifier = Modifier.testTag("screenshot_move_left_$index"),
                  ) {
                    Icon(
                      Icons.AutoMirrored.Filled.ArrowBack,
                      contentDescription = "Move screenshot ${index + 1} left",
                    )
                  }
                  IconButton(
                    onClick = { onMoveScreenshot(index, index + 1) },
                    enabled = index < screenshots.lastIndex && !uploadState.isUploading,
                    modifier = Modifier.testTag("screenshot_move_right_$index"),
                  ) {
                    Icon(
                      Icons.AutoMirrored.Filled.ArrowForward,
                      contentDescription = "Move screenshot ${index + 1} right",
                    )
                  }
                  IconButton(
                    onClick = { onRemoveScreenshot(index) },
                    enabled = !uploadState.isUploading,
                    modifier = Modifier.testTag("screenshot_remove_$index"),
                  ) {
                    Icon(
                      Icons.Filled.Delete,
                      contentDescription = "Remove screenshot ${index + 1}",
                      tint = MaterialTheme.colorScheme.error,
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
