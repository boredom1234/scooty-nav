package expo.modules.mapsnav

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallNotificationTest {
  @Test
  fun `incoming call type is accepted`() {
    assertTrue(CallNotificationParser.isIncomingCallType(1, false))
  }

  @Test
  fun `ongoing and screening calls are rejected`() {
    assertFalse(CallNotificationParser.isIncomingCallType(2, true))
    assertFalse(CallNotificationParser.isIncomingCallType(3, true))
  }

  @Test
  fun `unknown call type needs an answer action`() {
    assertFalse(CallNotificationParser.isIncomingCallType(0, false))
    assertTrue(CallNotificationParser.isIncomingCallType(0, true))
  }
}
