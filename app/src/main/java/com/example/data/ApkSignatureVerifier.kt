package com.example.data

import java.io.ByteArrayInputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PSSParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Locale
import java.util.jar.JarEntry
import java.util.jar.JarFile
import kotlin.math.min

/**
 * Pure Kotlin / JDK cryptographic APK signature verifier & certificate extractor.
 *
 * Supports:
 * - APK File SHA-256 checksum (64 lowercase hex chars, kept strictly separate from cert fingerprint)
 * - APK Signature Scheme v1 (JAR META-INF/ signing + X-Android-APK-Signed rollback protection)
 * - APK Signature Scheme v2 (0x7109871a, 1 MB chunked digest + RSA/ECDSA/DSA verification)
 * - APK Signature Scheme v3 (0xf05368c0) & v3.1 (0x1b93ad61)
 * - APK Signature Scheme v4 (.idsig companion signature + 4KB Merkle root hash verification)
 *
 * Completely independent of Google Sign-In or Firebase Auth.
 */
object ApkSignatureVerifier {

  private const val EOCD_SIGNATURE = 0x06054b50
  private const val EOCD_MIN_LEN = 22
  private const val MAX_ZIP_COMMENT_LEN = 65535

  private val APK_SIG_BLOCK_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
  private const val APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871a
  private const val APK_SIGNATURE_SCHEME_V3_BLOCK_ID = 0xf05368c0.toInt()
  private const val APK_SIGNATURE_SCHEME_V31_BLOCK_ID = 0x1b93ad61

  private const val CHUNK_SIZE_BYTES = 1024 * 1024 // 1 MB

  private const val CONTENT_DIGEST_CHUNKED_SHA256 = 1
  private const val CONTENT_DIGEST_CHUNKED_SHA512 = 2
  private const val CONTENT_DIGEST_VERITY_CHUNKED_SHA256 = 3

  // Supported Signature Algorithms
  private const val SIG_RSA_PSS_WITH_SHA256 = 0x0101
  private const val SIG_RSA_PSS_WITH_SHA512 = 0x0102
  private const val SIG_RSA_PKCS1_V1_5_WITH_SHA256 = 0x0103
  private const val SIG_RSA_PKCS1_V1_5_WITH_SHA512 = 0x0104
  private const val SIG_ECDSA_WITH_SHA256 = 0x0201
  private const val SIG_ECDSA_WITH_SHA512 = 0x0202
  private const val SIG_DSA_WITH_SHA256 = 0x0301
  private const val SIG_VERITY_RSA_PKCS1_V1_5_WITH_SHA256 = 0x0421
  private const val SIG_VERITY_ECDSA_WITH_SHA256 = 0x0423
  private const val SIG_VERITY_DSA_WITH_SHA256 = 0x0425

  data class VerificationReport(
    val isValid: Boolean,
    val apkChecksumSha256: String,
    val signingCertSha256: String?,
    val certSubject: String?,
    val certIssuer: String?,
    val certSerialNumber: String?,
    val verifiedSchemes: List<String>,
    val detectedSchemes: List<String>,
    val errorMessage: String?,
  )

  private data class SchemeVerificationResult(
    val schemeLabel: String,
    val present: Boolean,
    val verified: Boolean,
    val certificates: List<X509Certificate>,
    val primaryDigest: ByteArray?,
    val error: String?,
  )

  private data class ZipSections(
    val signingBlockStartOffset: Long,
    val centralDirOffset: Long,
    val centralDirSize: Long,
    val eocdOffset: Long,
    val eocdBytes: ByteArray,
    val blocks: Map<Int, ByteArray>,
  )

  fun verifyApk(apkFile: File, idsigFile: File? = null): VerificationReport {
    if (!apkFile.exists() || !apkFile.isFile || apkFile.length() < EOCD_MIN_LEN) {
      return VerificationReport(
        isValid = false,
        apkChecksumSha256 = "",
        signingCertSha256 = null,
        certSubject = null,
        certIssuer = null,
        certSerialNumber = null,
        verifiedSchemes = emptyList(),
        detectedSchemes = emptyList(),
        errorMessage = "Invalid or empty APK file.",
      )
    }

    val apkFileSha256 = computeFileSha256Hex(apkFile)

    val zipSections = try {
      parseZipAndSigningBlock(apkFile)
    } catch (e: Exception) {
      return VerificationReport(
        isValid = false,
        apkChecksumSha256 = apkFileSha256,
        signingCertSha256 = null,
        certSubject = null,
        certIssuer = null,
        certSerialNumber = null,
        verifiedSchemes = emptyList(),
        detectedSchemes = emptyList(),
        errorMessage = "Corrupted APK archive: ${e.message ?: "ZIP End of Central Directory not found"}",
      )
    }

    val detectedSchemes = mutableListOf<String>()
    val verifiedSchemes = mutableListOf<String>()
    val errors = mutableListOf<String>()
    var preferredCert: X509Certificate? = null
    var v2OrV3PrimaryDigest: ByteArray? = null

    // 1. Check V3.1 (0x1b93ad61)
    val v31Block = zipSections.blocks[APK_SIGNATURE_SCHEME_V31_BLOCK_ID]
    if (v31Block != null) {
      detectedSchemes.add("V3.1")
      val res = verifyV2OrV3Block(apkFile, zipSections, v31Block, isV3 = true, label = "V3.1")
      if (res.verified) {
        verifiedSchemes.add("V3.1")
        if (preferredCert == null) preferredCert = res.certificates.lastOrNull()
        if (v2OrV3PrimaryDigest == null) v2OrV3PrimaryDigest = res.primaryDigest
      } else if (res.error != null) {
        errors.add("V3.1: ${res.error}")
      }
    }

    // 2. Check V3 (0xf05368c0)
    val v3Block = zipSections.blocks[APK_SIGNATURE_SCHEME_V3_BLOCK_ID]
    if (v3Block != null) {
      detectedSchemes.add("V3")
      val res = verifyV2OrV3Block(apkFile, zipSections, v3Block, isV3 = true, label = "V3")
      if (res.verified) {
        verifiedSchemes.add("V3")
        preferredCert = res.certificates.lastOrNull() ?: preferredCert
        v2OrV3PrimaryDigest = res.primaryDigest ?: v2OrV3PrimaryDigest
      } else if (res.error != null) {
        errors.add("V3: ${res.error}")
      }
    }

    // 3. Check V2 (0x7109871a)
    val v2Block = zipSections.blocks[APK_SIGNATURE_SCHEME_V2_BLOCK_ID]
    if (v2Block != null) {
      detectedSchemes.add("V2")
      val res = verifyV2OrV3Block(apkFile, zipSections, v2Block, isV3 = false, label = "V2")
      if (res.verified) {
        verifiedSchemes.add("V2")
        if (preferredCert == null) preferredCert = res.certificates.firstOrNull()
        if (v2OrV3PrimaryDigest == null) v2OrV3PrimaryDigest = res.primaryDigest
      } else if (res.error != null) {
        errors.add("V2: ${res.error}")
      }
    }

    // 4. Check V1 (JAR META-INF/*)
    val v1Res = verifyV1JarSignature(apkFile)
    if (v1Res.present) {
      detectedSchemes.add("V1")
      if (v1Res.verified) {
        verifiedSchemes.add("V1")
        if (preferredCert == null) preferredCert = v1Res.certificates.firstOrNull()
      } else if (v1Res.error != null) {
        errors.add("V1: ${v1Res.error}")
      }
    }

    // Check Android V1 rollback protection header X-Android-APK-Signed
    val requiredRollbackSchemes = readRequiredSchemesFromSfHeader(apkFile)
    if (requiredRollbackSchemes.contains(2) && !verifiedSchemes.contains("V2") && !verifiedSchemes.contains("V3")) {
      errors.add("APK declares X-Android-APK-Signed=2 in V1 manifest, but no valid V2/V3 signature verified.")
    }
    if (requiredRollbackSchemes.contains(3) && !verifiedSchemes.contains("V3")) {
      errors.add("APK declares X-Android-APK-Signed=3 in V1 manifest, but no valid V3 signature verified.")
    }

    // 5. Check V4 (.idsig companion file if provided or adjacent <apk>.idsig exists)
    val resolvedIdsig = idsigFile?.takeIf { it.exists() && it.isFile }
      ?: File("${apkFile.absolutePath}.idsig").takeIf { it.exists() && it.isFile }
    if (resolvedIdsig != null) {
      detectedSchemes.add("V4")
      val v4Res = verifyV4Signature(apkFile, resolvedIdsig, v2OrV3PrimaryDigest)
      if (v4Res.verified) {
        verifiedSchemes.add("V4")
        if (preferredCert == null) preferredCert = v4Res.certificates.firstOrNull()
      } else if (v4Res.error != null) {
        errors.add("V4: ${v4Res.error}")
      }
    }

    // Strict validation:
    // - If any detected scheme failed cryptographic verification, reject the APK.
    // - Must have at least one verified scheme AND a non-null X509Certificate.
    val hasSchemeFailure = errors.isNotEmpty()
    val cert = preferredCert
    val isValid = !hasSchemeFailure && verifiedSchemes.isNotEmpty() && cert != null

    val certFingerprint = cert?.let { formatCertSha256(it.encoded) }

    val finalError = when {
      isValid -> null
      errors.isNotEmpty() -> errors.joinToString(" | ")
      detectedSchemes.isEmpty() -> "Unsigned APK: no V1, V2, V3, or V4 digital signature found."
      else -> "APK signature verification failed: unable to extract a valid X.509 signing certificate."
    }

    return VerificationReport(
      isValid = isValid,
      apkChecksumSha256 = apkFileSha256,
      signingCertSha256 = if (isValid) certFingerprint else null,
      certSubject = cert?.subjectX500Principal?.name,
      certIssuer = cert?.issuerX500Principal?.name,
      certSerialNumber = cert?.serialNumber?.toString(16)?.uppercase(Locale.US),
      verifiedSchemes = verifiedSchemes.distinct(),
      detectedSchemes = detectedSchemes.distinct(),
      errorMessage = finalError,
    )
  }

  fun computeFileSha256Hex(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
      val buf = ByteArray(16 * 1024)
      while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        md.update(buf, 0, read)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  fun formatCertSha256(encodedCert: ByteArray): String {
    return MessageDigest.getInstance("SHA-256")
      .digest(encodedCert)
      .joinToString(":") { "%02X".format(it) }
  }

  // --- ZIP & APK SIGNING BLOCK PARSER ---

  private fun parseZipAndSigningBlock(apkFile: File): ZipSections {
    RandomAccessFile(apkFile, "r").use { raf ->
      val fileLen = raf.length()
      require(fileLen >= EOCD_MIN_LEN) { "File shorter than ZIP EoCD" }

      val searchLen = min(fileLen, (MAX_ZIP_COMMENT_LEN + EOCD_MIN_LEN).toLong()).toInt()
      val tailStart = fileLen - searchLen
      val tail = ByteArray(searchLen)
      raf.seek(tailStart)
      raf.readFully(tail)

      var eocdRelOffset = -1
      for (i in (searchLen - EOCD_MIN_LEN) downTo 0) {
        if (tail[i] == 0x50.toByte() &&
          tail[i + 1] == 0x4b.toByte() &&
          tail[i + 2] == 0x05.toByte() &&
          tail[i + 3] == 0x06.toByte()
        ) {
          val commentLen = u16le(tail, i + 20)
          if (i + EOCD_MIN_LEN + commentLen == searchLen) {
            eocdRelOffset = i
            break
          }
        }
      }
      require(eocdRelOffset >= 0) { "ZIP End of Central Directory not found" }

      val eocdOffset = tailStart + eocdRelOffset
      val eocdBytes = tail.copyOfRange(eocdRelOffset, searchLen)
      val cdSize = u32le(eocdBytes, 12)
      val cdOffset = u32le(eocdBytes, 16)
      require(cdOffset != 0xffffffffL && cdSize != 0xffffffffL) { "ZIP64 is not supported" }
      require(cdOffset + cdSize <= eocdOffset) { "ZIP Central Directory overlaps or exceeds EoCD" }

      val blocks = mutableMapOf<Int, ByteArray>()
      var signingBlockStartOffset = cdOffset

      if (cdOffset >= 32) {
        val footer = ByteArray(24)
        raf.seek(cdOffset - 24)
        raf.readFully(footer)
        val footerMagic = footer.copyOfRange(8, 24)
        if (footerMagic.contentEquals(APK_SIG_BLOCK_MAGIC)) {
          val footerSize = i64le(footer, 0)
          require(footerSize >= 24 && footerSize <= cdOffset - 8) { "Invalid APK Signing Block size" }
          val totalBlockSize = footerSize + 8
          val blockStart = cdOffset - totalBlockSize
          val headerSizeBytes = ByteArray(8)
          raf.seek(blockStart)
          raf.readFully(headerSizeBytes)
          val headerSize = i64le(headerSizeBytes, 0)
          require(headerSize == footerSize) { "APK Signing Block header/footer size mismatch" }

          val pairsLen = (footerSize - 24).toInt()
          val pairsBytes = ByteArray(pairsLen)
          raf.seek(blockStart + 8)
          raf.readFully(pairsBytes)

          val buf = ByteBuffer.wrap(pairsBytes).order(ByteOrder.LITTLE_ENDIAN)
          while (buf.hasRemaining()) {
            require(buf.remaining() >= 8) { "Truncated APK Signing Block pair" }
            val pairLen = buf.long
            require(pairLen >= 4 && pairLen <= buf.remaining()) { "Malformed APK Signing Block pair length" }
            val id = buf.int
            val value = ByteArray((pairLen - 4).toInt())
            buf.get(value)
            blocks[id] = value
          }
          signingBlockStartOffset = blockStart
        }
      }

      return ZipSections(
        signingBlockStartOffset = signingBlockStartOffset,
        centralDirOffset = cdOffset,
        centralDirSize = cdSize,
        eocdOffset = eocdOffset,
        eocdBytes = eocdBytes,
        blocks = blocks,
      )
    }
  }

  // --- V2 & V3 / V3.1 CRYPTOGRAPHIC VERIFICATION ---

  private fun verifyV2OrV3Block(
    apkFile: File,
    zipSections: ZipSections,
    blockValue: ByteArray,
    isV3: Boolean,
    label: String,
  ): SchemeVerificationResult {
    return try {
      val rootBuf = ByteBuffer.wrap(blockValue).order(ByteOrder.LITTLE_ENDIAN)
      val signersSeq = readLengthPrefixedSlice(rootBuf)
      val certsOut = mutableListOf<X509Certificate>()
      val computedContentDigests = mutableMapOf<Int, ByteArray>()
      var firstDigestOut: ByteArray? = null
      var signerCount = 0

      while (signersSeq.hasRemaining()) {
        signerCount++
        val signerBuf = readLengthPrefixedSlice(signersSeq)
        val signedDataBytes = readLengthPrefixedBytes(signerBuf)
        if (isV3) {
          // minSdk (4 bytes), maxSdk (4 bytes)
          require(signerBuf.remaining() >= 8) { "Missing V3 signer SDK range" }
          signerBuf.int
          signerBuf.int
        }
        val signaturesSeq = readLengthPrefixedSlice(signerBuf)
        val publicKeyBytes = readLengthPrefixedBytes(signerBuf)

        val candidates = mutableListOf<Pair<Int, ByteArray>>()
        while (signaturesSeq.hasRemaining()) {
          val sigEntry = readLengthPrefixedSlice(signaturesSeq)
          val sigAlgId = sigEntry.int
          val sigBytes = readLengthPrefixedBytes(sigEntry)
          candidates.add(sigAlgId to sigBytes)
        }
        if (candidates.isEmpty()) {
          return SchemeVerificationResult(label, true, false, emptyList(), null, "Signer #$signerCount has no signatures")
        }

        // Select strongest supported algorithm
        val chosen = candidates
          .filter { isSupportedSigAlgorithm(it.first) }
          .maxByOrNull { algorithmPriority(it.first) }
          ?: return SchemeVerificationResult(label, true, false, emptyList(), null, "Unsupported signature algorithm in signer #$signerCount")

        val sigValid = verifySignature(
          sigAlgId = chosen.first,
          publicKeyBytes = publicKeyBytes,
          signedData = signedDataBytes,
          signatureBytes = chosen.second,
        )
        if (!sigValid) {
          return SchemeVerificationResult(label, true, false, emptyList(), null, "Cryptographic signature verification failed for signer #$signerCount")
        }

        // Parse signedData: digests, certificates
        val signedBuf = ByteBuffer.wrap(signedDataBytes).order(ByteOrder.LITTLE_ENDIAN)
        val digestsSeq = readLengthPrefixedSlice(signedBuf)
        val signerDigests = mutableMapOf<Int, ByteArray>()
        while (digestsSeq.hasRemaining()) {
          val dEntry = readLengthPrefixedSlice(digestsSeq)
          val dAlg = dEntry.int
          val dBytes = readLengthPrefixedBytes(dEntry)
          signerDigests[dAlg] = dBytes
        }

        val certsSeq = readLengthPrefixedSlice(signedBuf)
        val certFactory = CertificateFactory.getInstance("X.509")
        val signerCerts = mutableListOf<X509Certificate>()
        while (certsSeq.hasRemaining()) {
          val certBytes = readLengthPrefixedBytes(certsSeq)
          val cert = certFactory.generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
          signerCerts.add(cert)
        }
        if (signerCerts.isEmpty()) {
          return SchemeVerificationResult(label, true, false, emptyList(), null, "No X.509 certificate in signer #$signerCount")
        }
        val leafCert = signerCerts.first()
        if (!leafCert.publicKey.encoded.contentEquals(publicKeyBytes)) {
          return SchemeVerificationResult(label, true, false, emptyList(), null, "Signing certificate public key does not match signer public key")
        }
        certsOut.add(leafCert)

        val expectedContentDigestType = contentDigestAlgorithmForSig(chosen.first)
        val expectedDigest = signerDigests[chosen.first]
          ?: return SchemeVerificationResult(label, true, false, emptyList(), null, "Missing required content digest for algorithm 0x${chosen.first.toString(16)}")

        val actualDigest = computedContentDigests.getOrPut(expectedContentDigestType) {
          computeApkChunkedContentDigest(apkFile, zipSections, expectedContentDigestType)
        }
        if (!actualDigest.contentEquals(expectedDigest)) {
          return SchemeVerificationResult(label, true, false, emptyList(), null, "APK content digest mismatch (file tampered or corrupted)")
        }
        if (firstDigestOut == null) {
          firstDigestOut = expectedDigest
        }
      }

      if (signerCount == 0) {
        return SchemeVerificationResult(label, true, false, emptyList(), null, "No signers found in $label block")
      }
      SchemeVerificationResult(label, true, true, certsOut, firstDigestOut, null)
    } catch (e: Exception) {
      SchemeVerificationResult(label, true, false, emptyList(), null, e.message ?: "Invalid $label block")
    }
  }

  private fun computeApkChunkedContentDigest(
    apkFile: File,
    zipSections: ZipSections,
    contentDigestAlg: Int,
  ): ByteArray {
    if (contentDigestAlg == CONTENT_DIGEST_VERITY_CHUNKED_SHA256) {
      // Standard 4KB fs-verity Merkle tree root over sections 1, 3, 4 (zero-padded signing block)
      return computeVerityDigestWithApkSections(apkFile, zipSections)
    }

    val jcaAlg = when (contentDigestAlg) {
      CONTENT_DIGEST_CHUNKED_SHA256 -> "SHA-256"
      CONTENT_DIGEST_CHUNKED_SHA512 -> "SHA-512"
      else -> throw IllegalArgumentException("Unsupported content digest type: $contentDigestAlg")
    }

    val mdChunk = MessageDigest.getInstance(jcaAlg)
    val digestSize = mdChunk.digestLength

    // Patch EoCD centralDirOffset to signingBlockStartOffset
    val patchedEocd = zipSections.eocdBytes.copyOf()
    ByteBuffer.wrap(patchedEocd, 16, 4).order(ByteOrder.LITTLE_ENDIAN)
      .putInt(zipSections.signingBlockStartOffset.toInt())

    val sec1Len = zipSections.signingBlockStartOffset
    val sec3Len = zipSections.eocdOffset - zipSections.centralDirOffset
    val sec4Len = patchedEocd.size.toLong()

    val chunkCount = countChunks(sec1Len) + countChunks(sec3Len) + countChunks(sec4Len)
    val topLevelInput = ByteArray(5 + chunkCount * digestSize)
    topLevelInput[0] = 0x5a.toByte()
    putIntLe(topLevelInput, 1, chunkCount)

    var outPos = 5
    val buf = ByteArray(CHUNK_SIZE_BYTES)
    val prefix = ByteArray(5).apply { this[0] = 0xa5.toByte() }

    RandomAccessFile(apkFile, "r").use { raf ->
      // Section 1: [0 .. signingBlockStartOffset)
      outPos = hashRangeIntoChunks(raf, 0L, sec1Len, mdChunk, buf, prefix, topLevelInput, outPos)
      // Section 3: [centralDirOffset .. eocdOffset)
      outPos = hashRangeIntoChunks(raf, zipSections.centralDirOffset, sec3Len, mdChunk, buf, prefix, topLevelInput, outPos)
    }

    // Section 4: patched EoCD
    var s4Offset = 0
    while (s4Offset < patchedEocd.size) {
      val len = min(CHUNK_SIZE_BYTES, patchedEocd.size - s4Offset)
      putIntLe(prefix, 1, len)
      mdChunk.reset()
      mdChunk.update(prefix)
      mdChunk.update(patchedEocd, s4Offset, len)
      System.arraycopy(mdChunk.digest(), 0, topLevelInput, outPos, digestSize)
      outPos += digestSize
      s4Offset += len
    }

    return MessageDigest.getInstance(jcaAlg).digest(topLevelInput)
  }

  private fun hashRangeIntoChunks(
    raf: RandomAccessFile,
    startOffset: Long,
    totalLen: Long,
    md: MessageDigest,
    buf: ByteArray,
    prefix: ByteArray,
    outArray: ByteArray,
    startOutPos: Int,
  ): Int {
    var pos = startOffset
    var remaining = totalLen
    var outPos = startOutPos
    val digestSize = md.digestLength
    raf.seek(pos)
    while (remaining > 0) {
      val chunkLen = min(CHUNK_SIZE_BYTES.toLong(), remaining).toInt()
      raf.readFully(buf, 0, chunkLen)
      putIntLe(prefix, 1, chunkLen)
      md.reset()
      md.update(prefix)
      md.update(buf, 0, chunkLen)
      System.arraycopy(md.digest(), 0, outArray, outPos, digestSize)
      outPos += digestSize
      pos += chunkLen
      remaining -= chunkLen
    }
    return outPos
  }

  private fun countChunks(byteCount: Long): Int =
    if (byteCount <= 0L) 0 else ((byteCount + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).toInt()

  // --- V1 JAR VERIFICATION ---

  private fun verifyV1JarSignature(apkFile: File): SchemeVerificationResult {
    return try {
      JarFile(apkFile, true).use { jar ->
        val hasSignatureBlockFiles = jar.entries().asSequence().any { entry ->
          val upper = entry.name.uppercase(Locale.US)
          upper.startsWith("META-INF/") && (upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC"))
        }
        if (!hasSignatureBlockFiles) {
          return SchemeVerificationResult("V1", present = false, verified = false, emptyList(), null, null)
        }

        val buffer = ByteArray(16 * 1024)
        var verifiedEntries = 0
        var firstCerts: List<X509Certificate>? = null

        val entries = jar.entries()
        while (entries.hasMoreElements()) {
          val entry: JarEntry = entries.nextElement()
          if (entry.isDirectory) continue

          // Must completely read entry stream to trigger JarVerifier cryptographic digest & signature check
          jar.getInputStream(entry).use { input ->
            while (input.read(buffer) > 0) {
              // drain
            }
          }

          val upper = entry.name.uppercase(Locale.US)
          val isMetaInfControl = upper.startsWith("META-INF/") &&
            (upper == "META-INF/MANIFEST.MF" ||
              upper.endsWith(".SF") ||
              upper.endsWith(".RSA") ||
              upper.endsWith(".DSA") ||
              upper.endsWith(".EC"))

          if (!isMetaInfControl) {
            val certs = entry.certificates?.filterIsInstance<X509Certificate>()
              ?: entry.codeSigners?.flatMap { it.signerCertPath.certificates }?.filterIsInstance<X509Certificate>()
              ?: emptyList()
            if (certs.isEmpty()) {
              return SchemeVerificationResult("V1", present = true, verified = false, emptyList(), null, "Unsigned entry found: ${entry.name}")
            }
            if (firstCerts == null) {
              firstCerts = listOf(certs.first())
            }
            verifiedEntries++
          }
        }

        if (verifiedEntries == 0 || firstCerts == null) {
          return SchemeVerificationResult("V1", present = true, verified = false, emptyList(), null, "No signed entries verified in V1 JAR")
        }

        SchemeVerificationResult("V1", present = true, verified = true, firstCerts, null, null)
      }
    } catch (e: SecurityException) {
      SchemeVerificationResult("V1", present = true, verified = false, emptyList(), null, "JAR signature or digest mismatch: ${e.message}")
    } catch (e: Exception) {
      SchemeVerificationResult("V1", present = true, verified = false, emptyList(), null, e.message ?: "V1 JAR verification failed")
    }
  }

  private fun readRequiredSchemesFromSfHeader(apkFile: File): Set<Int> {
    val schemes = mutableSetOf<Int>()
    try {
      JarFile(apkFile, false).use { jar ->
        val sfEntry = jar.entries().asSequence().firstOrNull { entry ->
          val upper = entry.name.uppercase(Locale.US)
          upper.startsWith("META-INF/") && upper.endsWith(".SF")
        } ?: return schemes
        val text = jar.getInputStream(sfEntry).bufferedReader().use { it.readText() }
        val line = text.lineSequence().firstOrNull { it.startsWith("X-Android-APK-Signed:", ignoreCase = true) }
          ?: return schemes
        val value = line.substringAfter(":").trim()
        value.split(",").forEach { part ->
          part.trim().toIntOrNull()?.let { schemes.add(it) }
        }
      }
    } catch (_: Exception) {
      // Ignore header read failures; signature verification itself handles Archive integrity
    }
    return schemes
  }

  // --- V4 (.idsig) CRYPTOGRAPHIC VERIFICATION ---

  private fun verifyV4Signature(
    apkFile: File,
    idsigFile: File,
    v2OrV3Digest: ByteArray?,
  ): SchemeVerificationResult {
    return try {
      val bytes = idsigFile.readBytes()
      val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
      require(buf.remaining() >= 8) { "Truncated .idsig file" }
      val version = buf.int
      require(version == 2) { "Unsupported V4 signature version: $version" }

      // hashingInfo
      val hashingInfoLen = buf.int
      require(hashingInfoLen in 1..buf.remaining()) { "Invalid V4 hashingInfo length" }
      val hashingStart = buf.position()
      val hashAlg = buf.int
      val log2BlockSize = buf.get().toInt() and 0xFF
      val salt = readLengthPrefixedBytes(buf)
      val rawRootHash = readLengthPrefixedBytes(buf)
      require(buf.position() - hashingStart == hashingInfoLen) { "Malformed V4 hashingInfo section" }
      require(hashAlg == 1 && log2BlockSize == 12) { "Unsupported V4 hashing parameters" }

      // signingInfo
      val signingInfoLen = buf.int
      require(signingInfoLen in 1..buf.remaining()) { "Invalid V4 signingInfo length" }
      val apkDigest = readLengthPrefixedBytes(buf)
      val certBytes = readLengthPrefixedBytes(buf)
      val additionalData = readLengthPrefixedBytes(buf)
      val publicKeyBytes = readLengthPrefixedBytes(buf)
      val sigAlgId = buf.int
      val sigBytes = readLengthPrefixedBytes(buf)

      val cert = CertificateFactory.getInstance("X.509")
        .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
      if (!cert.publicKey.encoded.contentEquals(publicKeyBytes)) {
        return SchemeVerificationResult("V4", true, false, emptyList(), null, "V4 certificate public key mismatch")
      }

      // Build AOSP V4SigningInfo signed data payload
      val signedDataSize = 4 + 8 + 4 + 1 + (4 + salt.size) + (4 + rawRootHash.size) +
        (4 + apkDigest.size) + (4 + certBytes.size) + (4 + additionalData.size)
      val signedData = ByteBuffer.allocate(signedDataSize).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(signedDataSize)
        putLong(apkFile.length())
        putInt(hashAlg)
        put(log2BlockSize.toByte())
        putInt(salt.size); put(salt)
        putInt(rawRootHash.size); put(rawRootHash)
        putInt(apkDigest.size); put(apkDigest)
        putInt(certBytes.size); put(certBytes)
        putInt(additionalData.size); put(additionalData)
      }.array()

      if (!isSupportedSigAlgorithm(sigAlgId)) {
        return SchemeVerificationResult("V4", true, false, emptyList(), null, "Unsupported V4 signature algorithm: 0x${sigAlgId.toString(16)}")
      }
      if (!verifySignature(sigAlgId, publicKeyBytes, signedData, sigBytes)) {
        return SchemeVerificationResult("V4", true, false, emptyList(), null, "V4 cryptographic signature verification failed")
      }

      // Verify V4 APK digest matches V2/V3 APK digest when present
      if (v2OrV3Digest != null && !v2OrV3Digest.contentEquals(apkDigest)) {
        return SchemeVerificationResult("V4", true, false, emptyList(), null, "V4 apkDigest does not match APK V2/V3 content digest")
      }

      // Verify 4KB fs-verity root hash over the entire APK file
      val computedVerityRoot = compute4KbFsVerityRootHash(apkFile, salt)
      if (!computedVerityRoot.contentEquals(rawRootHash)) {
        return SchemeVerificationResult("V4", true, false, emptyList(), null, "V4 Merkle tree root hash mismatch against APK bytes")
      }

      SchemeVerificationResult("V4", true, true, listOf(cert), apkDigest, null)
    } catch (e: Exception) {
      SchemeVerificationResult("V4", true, false, emptyList(), null, e.message ?: "Invalid V4 .idsig file")
    }
  }

  private fun compute4KbFsVerityRootHash(apkFile: File, salt: ByteArray): ByteArray {
    val blockSize = 4096
    val hashesPerBlock = blockSize / 32 // 128 SHA-256 hashes per 4KB level block
    val md = MessageDigest.getInstance("SHA-256")
    val fileLen = apkFile.length()

    var currentLevel = ArrayList<ByteArray>(((fileLen + blockSize - 1) / blockSize).toInt().coerceAtLeast(1))
    apkFile.inputStream().buffered().use { input ->
      val chunk = ByteArray(blockSize)
      var totalRead = 0L
      while (totalRead < fileLen) {
        chunk.fill(0)
        var filled = 0
        while (filled < blockSize && totalRead + filled < fileLen) {
          val n = input.read(chunk, filled, blockSize - filled)
          if (n <= 0) break
          filled += n
        }
        totalRead += filled
        md.reset()
        if (salt.isNotEmpty()) md.update(salt)
        md.update(chunk)
        currentLevel.add(md.digest())
      }
    }

    if (currentLevel.isEmpty()) {
      md.reset()
      if (salt.isNotEmpty()) md.update(salt)
      md.update(ByteArray(blockSize))
      return md.digest()
    }

    while (currentLevel.size > 1) {
      val nextLevel = ArrayList<ByteArray>((currentLevel.size + hashesPerBlock - 1) / hashesPerBlock)
      var idx = 0
      val levelBlock = ByteArray(blockSize)
      while (idx < currentLevel.size) {
        levelBlock.fill(0)
        var pos = 0
        var count = 0
        while (count < hashesPerBlock && idx < currentLevel.size) {
          System.arraycopy(currentLevel[idx], 0, levelBlock, pos, 32)
          pos += 32
          count++
          idx++
        }
        md.reset()
        if (salt.isNotEmpty()) md.update(salt)
        md.update(levelBlock)
        nextLevel.add(md.digest())
      }
      currentLevel = nextLevel
    }
    return currentLevel.first()
  }

  private fun computeVerityDigestWithApkSections(apkFile: File, zipSections: ZipSections): ByteArray {
    // Minimal Verity support (4KB tree over Sec1 + zeroed Signing Block + Sec3 + Patched EoCD, appended with LE64 size)
    val patchedEocd = zipSections.eocdBytes.copyOf()
    ByteBuffer.wrap(patchedEocd, 16, 4).order(ByteOrder.LITTLE_ENDIAN)
      .putInt(zipSections.signingBlockStartOffset.toInt())

    val sigBlockSize = zipSections.centralDirOffset - zipSections.signingBlockStartOffset
    val dataSize = zipSections.eocdOffset + patchedEocd.size
    val blockSize = 4096
    val md = MessageDigest.getInstance("SHA-256")
    val level0 = ArrayList<ByteArray>()
    val chunk = ByteArray(blockSize)

    RandomAccessFile(apkFile, "r").use { raf ->
      var pos = 0L
      while (pos < dataSize) {
        chunk.fill(0)
        val chunkLen = min(blockSize.toLong(), dataSize - pos).toInt()
        for (i in 0 until chunkLen) {
          val absPos = pos + i
          chunk[i] = when {
            absPos < zipSections.signingBlockStartOffset -> {
              raf.seek(absPos)
              raf.readByte()
            }
            absPos < zipSections.centralDirOffset -> 0
            absPos < zipSections.eocdOffset -> {
              raf.seek(absPos)
              raf.readByte()
            }
            else -> patchedEocd[(absPos - zipSections.eocdOffset).toInt()]
          }
        }
        md.reset()
        md.update(chunk)
        level0.add(md.digest())
        pos += chunkLen
      }
    }

    var current = level0
    while (current.size > 1) {
      val next = ArrayList<ByteArray>()
      var idx = 0
      val blk = ByteArray(blockSize)
      while (idx < current.size) {
        blk.fill(0)
        var p = 0
        var c = 0
        while (c < 128 && idx < current.size) {
          System.arraycopy(current[idx], 0, blk, p, 32)
          p += 32; c++; idx++
        }
        md.reset(); md.update(blk); next.add(md.digest())
      }
      current = next
    }
    val root = current.first()
    val result = ByteArray(root.size + 8)
    System.arraycopy(root, 0, result, 0, root.size)
    ByteBuffer.wrap(result, root.size, 8).order(ByteOrder.LITTLE_ENDIAN).putLong(dataSize)
    val _unused = sigBlockSize
    return result
  }

  // --- CRYPTOGRAPHIC SIGNATURE VERIFICATION ---

  private fun isSupportedSigAlgorithm(sigAlgId: Int): Boolean = when (sigAlgId) {
    SIG_RSA_PSS_WITH_SHA256,
    SIG_RSA_PSS_WITH_SHA512,
    SIG_RSA_PKCS1_V1_5_WITH_SHA256,
    SIG_RSA_PKCS1_V1_5_WITH_SHA512,
    SIG_ECDSA_WITH_SHA256,
    SIG_ECDSA_WITH_SHA512,
    SIG_DSA_WITH_SHA256,
    SIG_VERITY_RSA_PKCS1_V1_5_WITH_SHA256,
    SIG_VERITY_ECDSA_WITH_SHA256,
    SIG_VERITY_DSA_WITH_SHA256 -> true
    else -> false
  }

  private fun algorithmPriority(sigAlgId: Int): Int = when (sigAlgId) {
    SIG_RSA_PSS_WITH_SHA512, SIG_ECDSA_WITH_SHA512 -> 100
    SIG_RSA_PSS_WITH_SHA256, SIG_ECDSA_WITH_SHA256 -> 90
    SIG_RSA_PKCS1_V1_5_WITH_SHA512 -> 80
    SIG_RSA_PKCS1_V1_5_WITH_SHA256, SIG_DSA_WITH_SHA256 -> 70
    SIG_VERITY_ECDSA_WITH_SHA256, SIG_VERITY_RSA_PKCS1_V1_5_WITH_SHA256, SIG_VERITY_DSA_WITH_SHA256 -> 50
    else -> 0
  }

  private fun contentDigestAlgorithmForSig(sigAlgId: Int): Int = when (sigAlgId) {
    SIG_RSA_PSS_WITH_SHA512,
    SIG_RSA_PKCS1_V1_5_WITH_SHA512,
    SIG_ECDSA_WITH_SHA512 -> CONTENT_DIGEST_CHUNKED_SHA512
    SIG_VERITY_RSA_PKCS1_V1_5_WITH_SHA256,
    SIG_VERITY_ECDSA_WITH_SHA256,
    SIG_VERITY_DSA_WITH_SHA256 -> CONTENT_DIGEST_VERITY_CHUNKED_SHA256
    else -> CONTENT_DIGEST_CHUNKED_SHA256
  }

  private fun verifySignature(
    sigAlgId: Int,
    publicKeyBytes: ByteArray,
    signedData: ByteArray,
    signatureBytes: ByteArray,
  ): Boolean {
    val keyAlg = when (sigAlgId) {
      SIG_RSA_PSS_WITH_SHA256,
      SIG_RSA_PSS_WITH_SHA512,
      SIG_RSA_PKCS1_V1_5_WITH_SHA256,
      SIG_RSA_PKCS1_V1_5_WITH_SHA512,
      SIG_VERITY_RSA_PKCS1_V1_5_WITH_SHA256 -> "RSA"
      SIG_ECDSA_WITH_SHA256,
      SIG_ECDSA_WITH_SHA512,
      SIG_VERITY_ECDSA_WITH_SHA256 -> "EC"
      SIG_DSA_WITH_SHA256,
      SIG_VERITY_DSA_WITH_SHA256 -> "DSA"
      else -> throw IllegalArgumentException("Unsupported algorithm 0x${sigAlgId.toString(16)}")
    }
    val publicKey = KeyFactory.getInstance(keyAlg).generatePublic(X509EncodedKeySpec(publicKeyBytes))

    val sig = when (sigAlgId) {
      SIG_RSA_PSS_WITH_SHA256 -> createPssSignature("SHA-256", MGF1ParameterSpec.SHA256, 32)
      SIG_RSA_PSS_WITH_SHA512 -> createPssSignature("SHA-512", MGF1ParameterSpec.SHA512, 64)
      SIG_RSA_PKCS1_V1_5_WITH_SHA256, SIG_VERITY_RSA_PKCS1_V1_5_WITH_SHA256 -> Signature.getInstance("SHA256withRSA")
      SIG_RSA_PKCS1_V1_5_WITH_SHA512 -> Signature.getInstance("SHA512withRSA")
      SIG_ECDSA_WITH_SHA256, SIG_VERITY_ECDSA_WITH_SHA256 -> Signature.getInstance("SHA256withECDSA")
      SIG_ECDSA_WITH_SHA512 -> Signature.getInstance("SHA512withECDSA")
      SIG_DSA_WITH_SHA256, SIG_VERITY_DSA_WITH_SHA256 -> Signature.getInstance("SHA256withDSA")
      else -> throw IllegalArgumentException("Unsupported signature ID 0x${sigAlgId.toString(16)}")
    }
    sig.initVerify(publicKey)
    sig.update(signedData)
    return sig.verify(signatureBytes)
  }

  private fun createPssSignature(mdName: String, mgfSpec: MGF1ParameterSpec, saltLen: Int): Signature {
    val paramSpec = PSSParameterSpec(mdName, "MGF1", mgfSpec, saltLen, 1)
    val candidates = if (mdName == "SHA-256") listOf("SHA256withRSA/PSS", "RSASSA-PSS") else listOf("SHA512withRSA/PSS", "RSASSA-PSS")
    var lastError: Exception? = null
    for (alg in candidates) {
      try {
        val sig = Signature.getInstance(alg)
        sig.setParameter(paramSpec)
        return sig
      } catch (e: Exception) {
        lastError = e
      }
    }
    throw lastError ?: IllegalStateException("No RSA-PSS provider available")
  }

  // --- BYTE UTILITIES ---

  private fun readLengthPrefixedSlice(buf: ByteBuffer): ByteBuffer {
    require(buf.remaining() >= 4) { "Truncated length prefix" }
    val len = buf.int
    require(len >= 0 && len <= buf.remaining()) { "Invalid length prefix $len (remaining=${buf.remaining()})" }
    val slice = buf.slice().order(ByteOrder.LITTLE_ENDIAN)
    slice.limit(len)
    buf.position(buf.position() + len)
    return slice
  }

  private fun readLengthPrefixedBytes(buf: ByteBuffer): ByteArray {
    require(buf.remaining() >= 4) { "Truncated byte-array length prefix" }
    val len = buf.int
    require(len >= 0 && len <= buf.remaining()) { "Invalid byte-array length $len (remaining=${buf.remaining()})" }
    val out = ByteArray(len)
    buf.get(out)
    return out
  }

  private fun u16le(arr: ByteArray, off: Int): Int =
    (arr[off].toInt() and 0xFF) or ((arr[off + 1].toInt() and 0xFF) shl 8)

  private fun u32le(arr: ByteArray, off: Int): Long =
    (arr[off].toLong() and 0xFFL) or
      ((arr[off + 1].toLong() and 0xFFL) shl 8) or
      ((arr[off + 2].toLong() and 0xFFL) shl 16) or
      ((arr[off + 3].toLong() and 0xFFL) shl 24)

  private fun i64le(arr: ByteArray, off: Int): Long =
    ByteBuffer.wrap(arr, off, 8).order(ByteOrder.LITTLE_ENDIAN).long

  private fun putIntLe(arr: ByteArray, off: Int, value: Int) {
    arr[off] = (value and 0xFF).toByte()
    arr[off + 1] = ((value ushr 8) and 0xFF).toByte()
    arr[off + 2] = ((value ushr 16) and 0xFF).toByte()
    arr[off + 3] = ((value ushr 24) and 0xFF).toByte()
  }
}
