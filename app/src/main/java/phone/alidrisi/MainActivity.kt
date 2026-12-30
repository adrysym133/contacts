package phone.alidrisi

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phone.alidrisi.core.PermissionsHelper
import phone.alidrisi.ui.DaftarApp
import phone.alidrisi.ui.theme.DaftarTheme
import phone.alidrisi.viewmodel.DaftarViewModel
import phone.alidrisi.viewmodel.MainTab

class MainActivity : ComponentActivity() {
    private val viewModel: DaftarViewModel by viewModels()

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAll()
    }

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshAll()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleLaunchIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            DaftarTheme(
                themeMode = settings.themeMode,
                accentPalette = settings.accentPalette,
                dynamicColor = settings.dynamicColor,
                fontScale = settings.fontScale,
                isArabic = settings.isArabic
            ) {
                DaftarApp(
                    viewModel = viewModel,
                    onRequestPermissions = {
                        permissionsLauncher.launch(PermissionsHelper.coreRuntimePermissions())
                    },
                    onRequestDefaultDialer = {
                        val roleIntent = PermissionsHelper.createDefaultDialerIntent(this)
                        if (roleIntent != null) {
                            runCatching { roleLauncher.launch(roleIntent) }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val componentName = intent.component?.className.orEmpty()
        when {
            componentName.endsWith("DialerLauncher") -> {
                viewModel.selectTab(MainTab.DIALER)
            }
            intent.action == Intent.ACTION_DIAL || intent.action == Intent.ACTION_VIEW -> {
                val tel = intent.data?.schemeSpecificPart
                if (!tel.isNullOrBlank()) {
                    viewModel.updateDialedNumber(tel)
                }
                viewModel.selectTab(MainTab.DIALER)
            }
            intent.action == Intent.ACTION_CALL_BUTTON -> {
                viewModel.selectTab(MainTab.DIALER)
            }
            componentName.endsWith("MainActivity") && intent.action == Intent.ACTION_MAIN -> {
                // Primary launcher icon is labeled "جهات الاتصال" (Contacts)
                viewModel.selectTab(MainTab.CONTACTS)
            }
        }
    }
}
