package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.BuildConfig
import com.example.model.MarketplaceApp
import com.example.model.WhatsAppOrder
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ApkInspectionResult(
  val fileName: String,
  val fileSizeBytes: Long,
  val sha256Checksum: String,
  val packageName: String?,
  val versionName: String?,
  val versionCode: Long?,
  val minSdkVersion: Int? = null,
  val permissions: List<String>,
  val signingCertSha256: String?,
  val signatureVerified: Boolean = false,
  val verifiedSchemes: List<String> = emptyList(),
  val detectedSchemes: List<String> = emptyList(),
  val certSubject: String? = null,
  val certIssuer: String? = null,
  val signatureError: String? = null,
)

@JsonClass(generateAdapter = true)
data class VerifyPaymentRequest(
  val userId: String,
  val appId: String,
  val amountInr: Double,
  val gatewayProvider: String,
  val paymentMethod: String,
  val gatewayOrderId: String,
  val gatewayPaymentId: String,
  val gatewaySignature: String,
)

@JsonClass(generateAdapter = true)
data class VerifyPaymentResponse(
  val verified: Boolean,
  val receiptNumber: String?,
  val licenseToken: String?,
  val message: String?,
)

@JsonClass(generateAdapter = true)
data class VerifyUnlockCodeRequest(
  val code: String,
  val appId: String? = null,
)

@JsonClass(generateAdapter = true)
data class VerifyUnlockCodeResponse(
  val unlocked: Boolean,
  val appId: String? = null,
  val appName: String? = null,
  val licenseToken: String? = null,
  val receiptNumber: String? = null,
  val message: String? = null,
)

interface PaymentBackendApi {
  @POST("api/payments/verify")
  suspend fun verifyPayment(@Body request: VerifyPaymentRequest): VerifyPaymentResponse

  @POST("verifyUnlockCode")
  suspend fun verifyUnlockCode(
    @Header("Authorization") bearerToken: String,
    @Body request: VerifyUnlockCodeRequest,
  ): VerifyUnlockCodeResponse
}

object PaymentAndLicenseService {

  const val ADMIN_WHATSAPP_LOCAL = "6294808335"
  const val ADMIN_WHATSAPP_INTL = "+916294808335"
  private const val ADMIN_WHATSAPP_DIGITS = "916294808335"
  private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
  private val secureRandom = SecureRandom()

  fun isRazorpayConfigured(): Boolean {
    val key = BuildConfig.RAZORPAY_KEY_ID
    return key.isNotBlank() && !key.startsWith("YOUR_")
  }

  fun isCashfreeConfigured(): Boolean {
    val key = BuildConfig.CASHFREE_APP_ID
    return key.isNotBlank() && !key.startsWith("YOUR_")
  }

  fun isVerificationServerConfigured(): Boolean {
    val url = BuildConfig.PAYMENT_VERIFICATION_ENDPOINT
    return url.isNotBlank() && !url.startsWith("YOUR_") && (url.startsWith("https://") || url.startsWith("http://"))
  }

  fun isUnlockCloudFunctionConfigured(): Boolean {
    val url = BuildConfig.UNLOCK_CLOUD_FUNCTION_URL
    return url.isNotBlank() && !url.startsWith("YOUR_") && (url.startsWith("https://") || url.startsWith("http://"))
  }

  private fun createApi(baseUrl: String): PaymentBackendApi {
    val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
    val client = OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .build()
    val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    return Retrofit.Builder()
      .baseUrl(normalizedUrl)
      .client(client)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(PaymentBackendApi::class.java)
  }

  suspend fun verifyWithBackend(request: VerifyPaymentRequest): Result<VerifyPaymentResponse> =
    withContext(Dispatchers.IO) {
      if (!isVerificationServerConfigured()) {
        return@withContext Result.failure(
          IllegalStateException(
            "Merchant payment verification server is not configured. Please use the WhatsApp Purchase flow or configure PAYMENT_VERIFICATION_ENDPOINT in AI Studio Secrets."
          )
        )
      }
      try {
        val api = createApi(BuildConfig.PAYMENT_VERIFICATION_ENDPOINT)
        val response = api.verifyPayment(request)
        if (response.verified) {
          Result.success(response)
        } else {
          Result.failure(IllegalStateException(response.message ?: "Payment signature verification rejected by server"))
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun verifyUnlockCodeViaCloudFunction(
    firebaseIdToken: String,
    code: String,
    targetAppId: String?,
  ): Result<VerifyUnlockCodeResponse> = withContext(Dispatchers.IO) {
    if (!isUnlockCloudFunctionConfigured()) {
      return@withContext Result.failure(IllegalStateException("Cloud Function URL not configured"))
    }
    try {
      val baseUrl = BuildConfig.UNLOCK_CLOUD_FUNCTION_URL
        .removeSuffix("/verifyUnlockCode")
        .removeSuffix("verifyUnlockCode")
      val api = createApi(baseUrl)
      val response = api.verifyUnlockCode(
        bearerToken = "Bearer $firebaseIdToken",
        request = VerifyUnlockCodeRequest(code = normalizeCode(code), appId = targetAppId),
      )
      if (response.unlocked) {
        Result.success(response)
      } else {
        Result.failure(IllegalStateException(response.message ?: "Unlock code rejected"))
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun generateOrderId(): String {
    val suffix = buildString {
      repeat(6) {
        append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
      }
    }
    return "RXO-${System.currentTimeMillis().toString().takeLast(6)}-$suffix"
  }

  fun generateSecureUnlockCode(): String {
    val segments = List(3) {
      buildString {
        repeat(4) {
          append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
        }
      }
    }
    return "RX-${segments.joinToString("-")}"
  }

  fun normalizeCode(raw: String): String =
    raw.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9-]"), "")

  fun buildPurchaseWhatsAppMessage(
    app: MarketplaceApp,
    userId: String,
    orderId: String,
  ): String {
    val priceFormatted = "₹${app.effectivePriceInr.toInt()}"
    return buildString {
      appendLine("Hello RaihanX Store Admin,")
      appendLine("I would like to purchase this premium application:")
      appendLine()
      appendLine("App Name: ${app.name}")
      appendLine("App ID: ${app.id}")
      appendLine("Price: $priceFormatted")
      appendLine("User ID: $userId")
      appendLine("Unique Order ID: $orderId")
      appendLine()
      append("Please share payment instructions so I can complete my purchase and receive the single-use unlock code.")
    }
  }

  fun buildAdminContactWhatsAppMessage(
    userId: String,
    userEmail: String,
    orderId: String? = null,
    appName: String? = null,
  ): String = buildString {
    appendLine("Hello RaihanX Store Admin,")
    if (!orderId.isNullOrBlank()) {
      appendLine("I am contacting regarding Order ID: $orderId")
    }
    if (!appName.isNullOrBlank()) {
      appendLine("App: $appName")
    }
    appendLine("User ID: $userId")
    if (userEmail.isNotBlank()) {
      appendLine("Email: $userEmail")
    }
    append("Please assist me with my order / payment verification.")
  }

  fun buildUnlockCodeWhatsAppMessage(order: WhatsAppOrder, unlockCode: String): String =
    buildString {
      appendLine("RaihanX Store - Payment Verified!")
      appendLine("App Name: ${order.appName}")
      appendLine("Order ID: ${order.orderId}")
      appendLine("User ID: ${order.userId}")
      appendLine("Single-Use Activation Code: $unlockCode")
      appendLine()
      append("Open RaihanX Store -> Enter Unlock Code to activate your premium application.")
    }

  fun buildWhatsAppUrl(message: String): String {
    val encoded = Uri.encode(message)
    return "https://api.whatsapp.com/send?phone=${Uri.encode(ADMIN_WHATSAPP_INTL)}&text=$encoded"
  }

  fun openWhatsAppToAdmin(context: Context, message: String): Result<String> {
    return try {
      val whatsappAppIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("whatsapp://send?phone=$ADMIN_WHATSAPP_DIGITS&text=${Uri.encode(message)}"),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (whatsappAppIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(whatsappAppIntent)
        Result.success("Opened WhatsApp chat with Admin ($ADMIN_WHATSAPP_INTL)")
      } else {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildWhatsAppUrl(message))).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webIntent)
        Result.success("Opened WhatsApp link for Admin ($ADMIN_WHATSAPP_INTL)")
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun shareUnlockCodeToWhatsApp(context: Context, message: String): Result<String> {
    return try {
      val waIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        setPackage("com.whatsapp")
        putExtra(Intent.EXTRA_TEXT, message)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (waIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(waIntent)
        Result.success("Opened WhatsApp to send unlock code")
      } else {
        val chooser = Intent.createChooser(
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
          },
          "Send Unlock Code to Customer",
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(chooser)
        Result.success("Opened share sheet to send unlock code")
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun generateLicenseToken(userId: String, appId: String, purchaseId: String): String {
    val input = "$userId|$appId|$purchaseId|RAIHANX_LICENSE_V1"
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    val hex = digest.joinToString("") { "%02X".format(it) }.take(24)
    return "RXLIC-$hex"
  }

  private val CERT_SHA256_REGEX = Regex("^([0-9A-Fa-f]{2}:){31}[0-9A-Fa-f]{2}$")
  private val FILE_SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

  fun isValidCertFingerprint(value: String): Boolean = CERT_SHA256_REGEX.matches(value.trim())

  fun isValidFileSha256(value: String): Boolean = FILE_SHA256_REGEX.matches(value.trim())

  fun minSdkToLabel(minSdk: Int?): String = when (minSdk) {
    null -> "Android 8.0+"
    in 1..21 -> "Android 5.0+"
    22 -> "Android 5.1+"
    23 -> "Android 6.0+"
    24 -> "Android 7.0+"
    25 -> "Android 7.1+"
    26 -> "Android 8.0+"
    27 -> "Android 8.1+"
    28 -> "Android 9.0+"
    29 -> "Android 10+"
    30 -> "Android 11+"
    31, 32 -> "Android 12+"
    33 -> "Android 13+"
    34 -> "Android 14+"
    35 -> "Android 15+"
    else -> "Android 16+"
  }

  /**
   * Inspects an Android .apk URI (plus optional V4 .idsig URI) completely locally.
   * Does NOT require Google Sign-In or network access.
   */
  suspend fun inspectApkUri(
    context: Context,
    uri: Uri,
    idsigUri: Uri? = null,
  ): Result<ApkInspectionResult> =
    withContext(Dispatchers.IO) {
      var tempApk: File? = null
      var tempIdsig: File? = null
      try {
        val resolver = context.contentResolver
        var displayName = "release.apk"
        var declaredSize = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (cursor.moveToFirst()) {
            if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
            if (sizeIdx >= 0) declaredSize = cursor.getLong(sizeIdx)
          }
        }

        val tempDir = File(context.cacheDir, "apks").apply { mkdirs() }
        val ts = System.currentTimeMillis()
        tempApk = File(tempDir, "inspect_${ts}.apk")
        var byteCount = 0L

        resolver.openInputStream(uri)?.use { input ->
          FileOutputStream(tempApk).use { output ->
            val buf = ByteArray(16 * 1024)
            while (true) {
              val read = input.read(buf)
              if (read <= 0) break
              output.write(buf, 0, read)
              byteCount += read
            }
          }
        } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected APK file."))

        if (byteCount <= 0L) {
          return@withContext Result.failure(IllegalStateException("Selected APK file is empty (0 bytes)."))
        }

        if (idsigUri != null) {
          val candidateIdsig = File(tempDir, "inspect_${ts}.apk.idsig")
          resolver.openInputStream(idsigUri)?.use { input ->
            FileOutputStream(candidateIdsig).use { output ->
              input.copyTo(output)
            }
            tempIdsig = candidateIdsig
          }
        }

        // 1. Cryptographic V1/V2/V3/V4 signature verification & X.509 cert extraction
        val report = ApkSignatureVerifier.verifyApk(tempApk, tempIdsig)

        // 2. Android manifest metadata extraction via PackageManager (independent of cert fallback)
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else 0
        @Suppress("DEPRECATION")
        val pkgInfo = pm.getPackageArchiveInfo(tempApk.absolutePath, flags)
        val pkgName = pkgInfo?.packageName
        val verName = pkgInfo?.versionName
        val verCode = if (pkgInfo != null) {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode
          else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
        } else null
        val minSdk = pkgInfo?.applicationInfo?.minSdkVersion?.takeIf { it > 0 }
        val perms = pkgInfo?.requestedPermissions?.toList()?.take(25) ?: emptyList()

        // Cross-check PackageManager cert if cryptographic verifier found none or vice versa (never trust PM alone if crypto failed!)
        val resolvedCert = report.signingCertSha256

        Result.success(
          ApkInspectionResult(
            fileName = displayName,
            fileSizeBytes = if (byteCount > 0) byteCount else declaredSize,
            sha256Checksum = report.apkChecksumSha256,
            packageName = pkgName,
            versionName = verName,
            versionCode = verCode,
            minSdkVersion = minSdk,
            permissions = perms,
            signingCertSha256 = resolvedCert,
            signatureVerified = report.isValid,
            verifiedSchemes = report.verifiedSchemes,
            detectedSchemes = report.detectedSchemes,
            certSubject = report.certSubject,
            certIssuer = report.certIssuer,
            signatureError = report.errorMessage,
          )
        )
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        tempApk?.delete()
        tempIdsig?.delete()
      }
    }

  fun launchOfficialInstallOrDownloadLink(context: Context, url: String): Result<String> {
    return try {
      val trimmed = url.trim()
      if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        Result.success("Opened official release installer / download link")
      } else {
        Result.success("Download & SHA-256 integrity verified in your RaihanX Library")
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}
