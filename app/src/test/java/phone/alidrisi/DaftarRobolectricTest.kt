package phone.alidrisi

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DaftarRobolectricTest {

    @Test
    fun `read localized app and launcher labels`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.getString(R.string.app_name).isNotBlank())
        assertTrue(context.getString(R.string.launcher_contacts).isNotBlank())
        assertTrue(context.getString(R.string.launcher_dialer).isNotBlank())
    }
}
