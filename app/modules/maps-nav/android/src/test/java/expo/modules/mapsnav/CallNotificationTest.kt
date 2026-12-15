package expo.modules.mapsnav

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallNotificationTest {
  @Test
  fun `incoming notification is accepted`() {
    assertTrue(CallNotificationParser.shouldShow(1, false, false, false))
  }

  @Test
  fun `ongoing VoIP notification is rejected`() {
    assertFalse(CallNotificationParser.shouldShow(2, false, false, false))
  }

  @Test
  fun `samsung ongoing notification is accepted while ringing`() {
    assertTrue(CallNotificationParser.shouldShow(2, false, true, false))
  }

  @Test
  fun `screening call is rejected`() {
    assertFalse(CallNotificationParser.shouldShow(3, true, true, false))
  }

  @Test
  fun `unknown type needs an answer action or telephony source`() {
    assertFalse(CallNotificationParser.shouldShow(0, false, false, false))
    assertTrue(CallNotificationParser.shouldShow(0, true, false, false))
    assertTrue(CallNotificationParser.shouldShow(0, false, true, false))
  }

  @Test
  fun `offhook telephony rejects call notifications`() {
    assertFalse(CallNotificationParser.shouldShow(1, true, true, true))
    assertFalse(CallNotificationParser.shouldShow(2, true, true, true))
  }

  @Test
  fun `incallui packages count as telephony`() {
    assertTrue(CallNotificationParser.isTelephonyPackage("com.samsung.android.incallui", "com.samsung.android.dialer"))
    assertTrue(CallNotificationParser.isTelephonyPackage("com.samsung.android.dialer", "com.samsung.android.dialer"))
    assertFalse(CallNotificationParser.isTelephonyPackage("com.whatsapp", "com.samsung.android.dialer"))
  }
}
