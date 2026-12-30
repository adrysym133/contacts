package phone.alidrisi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.ContactNameCrypto

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DaftarCoreUnitTest {

    @Test
    fun arabicNormalizationAndT9Work() {
        assertEquals("احمد علي", ArabicTextUtils.normalizeForSearch("أَحْمَدُ عَلِيّ"))
        assertEquals("٠٥٠١٢٣", ArabicTextUtils.formatDigits("050123", true))
        assertEquals("050123", ArabicTextUtils.toWesternDigits("٠٥٠١٢٣"))
        assertEquals("501234567", ArabicTextUtils.phoneMatchKey("+966 50 123 4567"))
        assertEquals("501234567", ArabicTextUtils.phoneMatchKey("0501234567"))
        assertTrue(ArabicTextUtils.toT9Digits("أحمد").isNotEmpty())
    }

    @Test
    fun contactNameEncryptionProducesLongOpaqueStrings() {
        ContactNameCrypto.setTestKeyForUnitTests(ByteArray(32) { (it + 7).toByte() })
        val original = "محمد الإدريسي"
        val enc1 = ContactNameCrypto.encryptName(original)
        val enc2 = ContactNameCrypto.encryptName(original)

        assertTrue("Expected encrypted prefix", ContactNameCrypto.isEncrypted(enc1))
        assertTrue("Expected long opaque string > 120 chars, got ${enc1.length}", enc1.length > 120)
        assertNotEquals("Randomized IV/padding should differ", enc1, enc2)
        assertEquals(original, ContactNameCrypto.decryptNameOrNull(enc1))
        assertEquals(original, ContactNameCrypto.decryptNameOrNull(enc2))
    }

    @Test
    fun portablePassphraseEncryptionRoundTrips() {
        val original = "فاطمة سالم"
        val pass = "MySecret2026"
        val blob = ContactNameCrypto.encryptPortable(original, pass)
        assertEquals(original, ContactNameCrypto.decryptPortable(blob, pass))
        assertEquals(null, ContactNameCrypto.decryptPortable(blob, "WrongPass"))
    }
}
