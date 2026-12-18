package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import okio.Buffer

/**
 * Custom Coil Fetcher resolving persistent `firestore-media://{mediaId}` image references
 * directly from Firestore's `/app_media/{mediaId}` collection so images remain available across
 * app restarts and devices without relying on temporary local content:// URIs.
 */
class FirestoreMediaFetcher(
  private val context: Context,
  private val mediaId: String,
) : Fetcher {

  override suspend fun fetch(): FetchResult {
    val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    val snap = db.collection("app_media").document(mediaId).get().await()
    if (!snap.exists()) {
      throw IllegalStateException("Media asset $mediaId not found in backend storage.")
    }
    val base64 = snap.getString("base64Data")
      ?: throw IllegalStateException("Media asset $mediaId has empty payload.")
    val mimeType = snap.getString("mimeType") ?: "image/jpeg"
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    val buffer = Buffer().write(bytes)
    return SourceResult(
      source = ImageSource(source = buffer, context = context),
      mimeType = mimeType,
      dataSource = DataSource.NETWORK,
    )
  }

  class Factory(private val appContext: Context) : Fetcher.Factory<Uri> {
    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
      if (data.scheme != ImageStorageHelper.MEDIA_SCHEME) return null
      val mediaId = ImageStorageHelper.extractMediaId(data.toString()) ?: return null
      return FirestoreMediaFetcher(appContext, mediaId)
    }
  }
}
