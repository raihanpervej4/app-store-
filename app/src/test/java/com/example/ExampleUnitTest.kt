package com.example

import com.example.data.AuthConstants
import com.example.data.PaymentAndLicenseService
import com.example.model.MarketplaceApp
import com.example.model.StoreSettings
import com.example.model.WhatsAppOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun adminAuthorization_allowsOnlyTwoVerifiedEmails() {
    assertTrue(AuthConstants.isAuthorizedAdminEmail("raihanpervej4@gmail.com", true))
    assertTrue(AuthConstants.isAuthorizedAdminEmail("rejuanm518@gmail.com", true))
    assertTrue(AuthConstants.isAuthorizedAdminEmail("  REJUANM518@GMAIL.COM ", true))

    // Unverified emails MUST be denied
    assertFalse(AuthConstants.isAuthorizedAdminEmail("raihanpervej4@gmail.com", false))
    assertFalse(AuthConstants.isAuthorizedAdminEmail("rejuanm518@gmail.com", false))

    // Unauthorized accounts MUST be denied
    assertFalse(AuthConstants.isAuthorizedAdminEmail("normal.user@gmail.com", true))
    assertFalse(AuthConstants.isAuthorizedAdminEmail("raihanpervej4@outlook.com", true))
    assertFalse(AuthConstants.isAuthorizedAdminEmail(null, true))
    assertFalse(AuthConstants.isAuthorizedAdminEmail("", true))
  }

  @Test
  fun marketplacePricing_computesDiscountsAndFreeAppsCorrectly() {
    val freeApp = MarketplaceApp(pricingModel = "free", priceInr = 499.0, discountPercent = 20)
    assertEquals(0.0, freeApp.effectivePriceInr, 0.001)

    val paidApp = MarketplaceApp(pricingModel = "paid", priceInr = 1000.0, discountPercent = 25)
    assertEquals(750.0, paidApp.effectivePriceInr, 0.001)

    val clampedDiscount = MarketplaceApp(pricingModel = "paid", priceInr = 1000.0, discountPercent = 99)
    assertEquals(50.0, clampedDiscount.effectivePriceInr, 0.001)
  }

  @Test
  fun licenseToken_isDeterministicAndRuleCompliant() {
    val tokenA1 = PaymentAndLicenseService.generateLicenseToken("uid1", "app1", "pur1")
    val tokenA2 = PaymentAndLicenseService.generateLicenseToken("uid1", "app1", "pur1")
    val tokenB = PaymentAndLicenseService.generateLicenseToken("uid2", "app1", "pur1")

    assertEquals(tokenA1, tokenA2)
    assertNotEquals(tokenA1, tokenB)
    assertTrue(tokenA1.startsWith("RXLIC-"))
    assertTrue(tokenA1.length >= 16)
  }

  @Test
  fun storeSettings_defaultsMatchRaihanXBranding() {
    val settings = StoreSettings()
    assertEquals("RaihanX Store", settings.storeName)
    assertEquals("Discover. Download. Experience.", settings.tagline)
    assertTrue(settings.sectionOrder.contains("featured"))
    assertTrue(settings.sectionOrder.contains("ai_apps"))
    assertTrue(settings.sectionOrder.contains("games"))
  }

  @Test
  fun whatsappOrderAndUnlockCode_formattingAndSecurityInvariants() {
    assertEquals("6294808335", PaymentAndLicenseService.ADMIN_WHATSAPP_LOCAL)
    assertEquals("+916294808335", PaymentAndLicenseService.ADMIN_WHATSAPP_INTL)

    val orderId1 = PaymentAndLicenseService.generateOrderId()
    val orderId2 = PaymentAndLicenseService.generateOrderId()
    assertTrue(orderId1.startsWith("RXO-"))
    assertNotEquals(orderId1, orderId2)

    val code1 = PaymentAndLicenseService.generateSecureUnlockCode()
    val code2 = PaymentAndLicenseService.generateSecureUnlockCode()
    assertTrue(code1.matches(Regex("^RX-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")))
    assertNotEquals(code1, code2)

    assertEquals("RX-AB12-CD34-EF56", PaymentAndLicenseService.normalizeCode("  rx-ab12-cd34-ef56 \n"))

    val app = MarketplaceApp(
      id = "app_pro_99",
      name = "Pro Kernel Tuner",
      pricingModel = "paid",
      priceInr = 299.0,
    )
    val msg = PaymentAndLicenseService.buildPurchaseWhatsAppMessage(app, "user_xyz", orderId1)
    assertTrue(msg.contains("Pro Kernel Tuner"))
    assertTrue(msg.contains("app_pro_99"))
    assertTrue(msg.contains("₹299"))
    assertTrue(msg.contains("user_xyz"))
    assertTrue(msg.contains(orderId1))

    val waOrder = WhatsAppOrder(
      orderId = orderId1,
      userId = "user_xyz",
      appName = "Pro Kernel Tuner",
    )
    val codeMsg = PaymentAndLicenseService.buildUnlockCodeWhatsAppMessage(waOrder, code1)
    assertTrue(codeMsg.contains(code1))
    assertTrue(codeMsg.contains(orderId1))
    assertTrue(codeMsg.contains("Pro Kernel Tuner"))
  }

  @Test
  fun sha256Validators_andMediaReferenceHelpers_rejectFakeValuesAndLocalUris() {
    val realCert = (0 until 32).joinToString(":") { "%02X".format(it) }
    val realFileSha = "a".repeat(64)

    assertTrue(PaymentAndLicenseService.isValidCertFingerprint(realCert))
    assertTrue(PaymentAndLicenseService.isValidFileSha256(realFileSha))

    // Fake placeholders must be rejected
    assertFalse(PaymentAndLicenseService.isValidCertFingerprint("SHA256-CERT-PENDING"))
    assertFalse(PaymentAndLicenseService.isValidCertFingerprint(realFileSha))
    assertFalse(PaymentAndLicenseService.isValidFileSha256("SHA256-DIGEST-PENDING"))
    assertFalse(PaymentAndLicenseService.isValidFileSha256(realCert))

    // Backend media references vs local temp URIs
    val ref = com.example.data.ImageStorageHelper.buildMediaReference("media_icon_abcdef_123")
    assertEquals("firestore-media://media_icon_abcdef_123", ref)
    assertEquals("media_icon_abcdef_123", com.example.data.ImageStorageHelper.extractMediaId(ref))
    assertFalse(com.example.data.ImageStorageHelper.isLocalTemporaryUri(ref))
    assertTrue(com.example.data.ImageStorageHelper.isLocalTemporaryUri("content://media/external/images/media/42"))
    assertTrue(com.example.data.ImageStorageHelper.isLocalTemporaryUri("file:///storage/emulated/0/DCIM/img.jpg"))
  }
}
