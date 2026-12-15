package expo.modules.mapsnav

import org.junit.Assert.assertEquals
import org.junit.Test

class CallerLabelTest {
  @Test
  fun `contact name is preferred`() {
    assertEquals("Asha Rao", CallerLabel.resolve("Asha Rao", "98765", "+91 98765"))
  }

  @Test
  fun `notified name is used without a contact`() {
    assertEquals("Rahul", CallerLabel.resolve(null, "  Rahul  ", "+91 98765"))
  }

  @Test
  fun `number is used when no usable name exists`() {
    assertEquals("+91 98765", CallerLabel.resolve("\u0930\u093e\u0939\u0941\u0932", null, "+91 98765"))
  }

  @Test
  fun `unknown caller is the final fallback`() {
    assertEquals(CallerLabel.UNKNOWN, CallerLabel.resolve(null, "\u0930\u093e\u0939\u0941\u0932", null))
  }

  @Test
  fun `whitespace is normalized`() {
    assertEquals("Asha Rao", CallerLabel.resolve("  Asha \n Rao ", null, null))
  }
}
