package phone.alidrisi.telecom

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phone.alidrisi.DaftarApplication
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.CallUiState
import phone.alidrisi.ui.theme.DaftarTheme
import phone.alidrisi.ui.theme.ThemeMode

class InCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenFlags()
        enableEdgeToEdge()

        val app = application as DaftarApplication

        setContent {
            val settings by app.settingsPreferences.settingsFlow.collectAsStateWithLifecycle(UserSettings())
            val callState by CallManager.callState.collectAsStateWithLifecycle()

            LaunchedEffect(callState.state) {
                if (callState.state == CallUiState.IDLE || callState.state == CallUiState.DISCONNECTED) {
                    CallManager.clearIfDisconnected()
                    finish()
                }
            }

            DaftarTheme(
                themeMode = ThemeMode.DARK,
                accentPalette = settings.accentPalette,
                dynamicColor = false,
                fontScale = settings.fontScale,
                isArabic = settings.isArabic
            ) {
                InCallScreen(
                    callState = callState,
                    isArabic = settings.isArabic,
                    useArabicNumerals = settings.useArabicNumerals,
                    contactsProvider = { emptyList() },
                    voiceChangerEngine = app.voiceChangerEngine,
                    onFinish = { finish() }
                )
            }
        }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
