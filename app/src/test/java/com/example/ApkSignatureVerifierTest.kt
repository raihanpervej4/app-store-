package com.example

import com.example.data.ApkSignatureVerifier
import com.example.data.PaymentAndLicenseService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ApkSignatureVerifierTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private fun findApksigner(): String {
    val sdkRoot = System.getenv("ANDROID_SDK_ROOT") ?: "/opt/android/sdk"
    val candidates = listOf(
      File(sdkRoot, "build-tools/36.0.0/apksigner"),
      File(sdkRoot, "build-tools/37.0.0/apksigner"),
      File("/opt/android/sdk/build-tools/36.0.0/apksigner"),
    )
    return candidates.firstOrNull { it.exists() && it.canExecute() }?.absolutePath
      ?: error("apksigner binary not found in $sdkRoot")
  }

  private fun createUnsignedSampleApk(dest: File) {
    ZipOutputStream(FileOutputStream(dest)).use { zos ->
      zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
      zos.write(ByteArray(256) { (it and 0xFF).toByte() })
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("classes.dex"))
      zos.write("DEX\n035\u0000".toByteArray() + ByteArray(4096) { ((it * 7) and 0xFF).toByte() })
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("resources.arsc"))
      zos.write(ByteArray(512) { 0x42 })
      zos.closeEntry()
    }
  }

  private fun createTestKeystore(ksFile: File): String {
    val pb = ProcessBuilder(
      "keytool", "-genkeypair", "-v",
      "-keystore", ksFile.absolutePath,
      "-storetype", "PKCS12",
      "-storepass", "testpass123",
      "-keypass", "testpass123",
      "-alias", "raihanx_test",
      "-keyalg", "RSA",
      "-keysize", "2048",
      "-validity", "365",
      "-dname", "CN=RaihanX Labs, OU=Security, O=RaihanX, L=Kolkata, C=IN",
    ).redirectErrorStream(true)
    val proc = pb.start()
    val output = proc.inputStream.bufferedReader().readText()
    val exit = proc.waitFor()
    check(exit == 0) { "keytool failed ($exit): $output" }

    val ks = KeyStore.getInstance("PKCS12")
    ksFile.inputStream().use { ks.load(it, "testpass123".toCharArray()) }
    val cert = ks.getCertificate("raihanx_test") as X509Certificate
    return ApkSignatureVerifier.formatCertSha256(cert.encoded)
  }

  private fun signApk(
    apksigner: String,
    ksFile: File,
    inputApk: File,
    outputApk: File,
    v1: Boolean,
    v2: Boolean,
    v3: Boolean,
    v4: Boolean = false,
  ) {
    val cmd = mutableListOf(
      apksigner, "sign",
      "--ks", ksFile.absolutePath,
      "--ks-pass", "pass:testpass123",
      "--ks-key-alias", "raihanx_test",
      "--key-pass", "pass:testpass123",
      "--min-sdk-version", "24",
      "--v1-signing-enabled", v1.toString(),
      "--v2-signing-enabled", v2.toString(),
      "--v3-signing-enabled", v3.toString(),
      "--v4-signing-enabled", v4.toString(),
      "--out", outputApk.absolutePath,
      inputApk.absolutePath,
    )
    val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val out = proc.inputStream.bufferedReader().readText()
    val code = proc.waitFor()
    check(code == 0) { "apksigner failed ($code): $out" }
  }

  @Test
  fun unsignedApk_isRejectedWithClearErrorAndRealFileChecksumOnly() {
    val unsigned = tempFolder.newFile("unsigned.apk")
    createUnsignedSampleApk(unsigned)

    val report = ApkSignatureVerifier.verifyApk(unsigned)

    assertFalse(report.isValid)
    assertNull(report.signingCertSha256)
    assertTrue(PaymentAndLicenseService.isValidFileSha256(report.apkChecksumSha256))
    assertTrue(report.verifiedSchemes.isEmpty())
    assertTrue(report.errorMessage?.contains("Unsigned", ignoreCase = true) == true)
  }

  @Test
  fun v1OnlySignedApk_verifiesAndExtractsRealCertSha256() {
    val apksigner = findApksigner()
    val ks = File(tempFolder.root, "test_v1.p12")
    val expectedCertSha = createTestKeystore(ks)
    val unsigned = File(tempFolder.root, "base_v1.apk").also(::createUnsignedSampleApk)
    val signedV1 = File(tempFolder.root, "signed_v1.apk")

    signApk(apksigner, ks, unsigned, signedV1, v1 = true, v2 = false, v3 = false)

    val report = ApkSignatureVerifier.verifyApk(signedV1)

    assertTrue("Expected V1 valid, got error: ${report.errorMessage}", report.isValid)
    assertEquals(expectedCertSha, report.signingCertSha256)
    assertTrue(report.verifiedSchemes.contains("V1"))
    assertTrue(PaymentAndLicenseService.isValidCertFingerprint(report.signingCertSha256!!))
    assertTrue(PaymentAndLicenseService.isValidFileSha256(report.apkChecksumSha256))
    assertNotEquals(report.apkChecksumSha256, report.signingCertSha256)
  }

  @Test
  fun v2AndV3SignedApk_verifiesAndExtractsRealCertSha256() {
    val apksigner = findApksigner()
    val ks = File(tempFolder.root, "test_v23.p12")
    val expectedCertSha = createTestKeystore(ks)
    val unsigned = File(tempFolder.root, "base_v23.apk").also(::createUnsignedSampleApk)
    val signedV23 = File(tempFolder.root, "signed_v23.apk")

    signApk(apksigner, ks, unsigned, signedV23, v1 = false, v2 = true, v3 = true)

    val report = ApkSignatureVerifier.verifyApk(signedV23)

    assertTrue("Expected V2/V3 valid, got error: ${report.errorMessage}", report.isValid)
    assertEquals(expectedCertSha, report.signingCertSha256)
    assertTrue(report.verifiedSchemes.contains("V2"))
    assertTrue(report.verifiedSchemes.contains("V3"))
    assertFalse(report.verifiedSchemes.contains("V1"))
  }

  @Test
  fun v4IdsigSignedApk_verifiesAllFourSchemes() {
    val apksigner = findApksigner()
    val ks = File(tempFolder.root, "test_v4.p12")
    val expectedCertSha = createTestKeystore(ks)
    val unsigned = File(tempFolder.root, "base_v4.apk").also(::createUnsignedSampleApk)
    val signedV4 = File(tempFolder.root, "signed_v4.apk")

    signApk(apksigner, ks, unsigned, signedV4, v1 = true, v2 = true, v3 = true, v4 = true)
    val idsig = File("${signedV4.absolutePath}.idsig")
    assertTrue("Expected apksigner to output .idsig", idsig.exists())

    val report = ApkSignatureVerifier.verifyApk(signedV4, idsig)

    assertTrue("Expected V1+V2+V3+V4 valid, got error: ${report.errorMessage}", report.isValid)
    assertEquals(expectedCertSha, report.signingCertSha256)
    assertTrue(report.verifiedSchemes.contains("V1"))
    assertTrue(report.verifiedSchemes.contains("V2"))
    assertTrue(report.verifiedSchemes.contains("V3"))
    assertTrue(report.verifiedSchemes.contains("V4"))
  }

  @Test
  fun tamperedSignedApk_failsCryptographicVerification() {
    val apksigner = findApksigner()
    val ks = File(tempFolder.root, "test_tamper.p12")
    createTestKeystore(ks)
    val unsigned = File(tempFolder.root, "base_tamper.apk").also(::createUnsignedSampleApk)
    val signed = File(tempFolder.root, "signed_tamper.apk")

    signApk(apksigner, ks, unsigned, signed, v1 = true, v2 = true, v3 = true)

    // Flip 1 byte inside section 1 (ZIP entry data before signing block)
    RandomAccessFile(signed, "rw").use { raf ->
      raf.seek(120)
      val b = raf.readByte()
      raf.seek(120)
      raf.writeByte((b.toInt() xor 0x55))
    }

    val report = ApkSignatureVerifier.verifyApk(signed)

    assertFalse(report.isValid)
    assertNull(report.signingCertSha256)
    assertTrue(report.errorMessage?.isNotBlank() == true)
  }
}
