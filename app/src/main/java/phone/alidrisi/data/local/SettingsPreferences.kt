package phone.alidrisi.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import phone.alidrisi.data.model.ContactSortOrder
import phone.alidrisi.data.model.DefaultSimPreference
import phone.alidrisi.data.model.VoiceEffectPreset
import phone.alidrisi.ui.theme.AccentPalette
import phone.alidrisi.ui.theme.ThemeMode

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "daftar_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.EMERALD,
    val dynamicColor: Boolean = false,
    val fontScale: Float = 1.0f,
    val isArabic: Boolean = true,
    val useArabicNumerals: Boolean = false,
    val showContactPhotos: Boolean = true,
    val sortOrder: ContactSortOrder = ContactSortOrder.FIRST_NAME,
    val defaultSim: DefaultSimPreference = DefaultSimPreference.ASK_EVERY_TIME,
    val autoEncryptNewContacts: Boolean = true,
    val dialpadVibrate: Boolean = true,
    val ringtoneVibrate: Boolean = true,
    val ringtoneTitle: String = "",
    val ringtoneUri: String = "",
    val missedCallNotifEnabled: Boolean = true,
    val missedCallHighPriority: Boolean = true,
    val missedCallQuickReply: Boolean = true,
    val defaultVoicePreset: VoiceEffectPreset = VoiceEffectPreset.NORMAL
)

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_palette")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val IS_ARABIC = booleanPreferencesKey("is_arabic")
        val ARABIC_NUMERALS = booleanPreferencesKey("arabic_numerals")
        val SHOW_PHOTOS = booleanPreferencesKey("show_photos")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val DEFAULT_SIM = intPreferencesKey("default_sim")
        val AUTO_ENCRYPT = booleanPreferencesKey("auto_encrypt_new_contacts")
        val DIALPAD_VIBRATE = booleanPreferencesKey("dialpad_vibrate")
        val RINGTONE_VIBRATE = booleanPreferencesKey("ringtone_vibrate")
        val RINGTONE_TITLE = stringPreferencesKey("ringtone_title")
        val RINGTONE_URI = stringPreferencesKey("ringtone_uri")
        val MISSED_NOTIF_ENABLED = booleanPreferencesKey("missed_notif_enabled")
        val MISSED_NOTIF_HIGH = booleanPreferencesKey("missed_notif_high")
        val MISSED_QUICK_REPLY = booleanPreferencesKey("missed_quick_reply")
        val DEFAULT_VOICE_PRESET = stringPreferencesKey("default_voice_preset")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            accentPalette = prefs[Keys.ACCENT]?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() }
                ?: AccentPalette.EMERALD,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            isArabic = prefs[Keys.IS_ARABIC] ?: true,
            useArabicNumerals = prefs[Keys.ARABIC_NUMERALS] ?: false,
            showContactPhotos = prefs[Keys.SHOW_PHOTOS] ?: true,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { ContactSortOrder.valueOf(it) }.getOrNull() }
                ?: ContactSortOrder.FIRST_NAME,
            defaultSim = DefaultSimPreference.fromValue(prefs[Keys.DEFAULT_SIM] ?: -1),
            autoEncryptNewContacts = prefs[Keys.AUTO_ENCRYPT] ?: true,
            dialpadVibrate = prefs[Keys.DIALPAD_VIBRATE] ?: true,
            ringtoneVibrate = prefs[Keys.RINGTONE_VIBRATE] ?: true,
            ringtoneTitle = prefs[Keys.RINGTONE_TITLE].orEmpty(),
            ringtoneUri = prefs[Keys.RINGTONE_URI].orEmpty(),
            missedCallNotifEnabled = prefs[Keys.MISSED_NOTIF_ENABLED] ?: true,
            missedCallHighPriority = prefs[Keys.MISSED_NOTIF_HIGH] ?: true,
            missedCallQuickReply = prefs[Keys.MISSED_QUICK_REPLY] ?: true,
            defaultVoicePreset = prefs[Keys.DEFAULT_VOICE_PRESET]?.let { id ->
                VoiceEffectPreset.entries.firstOrNull { it.id == id }
            } ?: VoiceEffectPreset.NORMAL
        )
    }

    suspend fun update(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val current = UserSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                accentPalette = prefs[Keys.ACCENT]?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() } ?: AccentPalette.EMERALD,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
                fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
                isArabic = prefs[Keys.IS_ARABIC] ?: true,
                useArabicNumerals = prefs[Keys.ARABIC_NUMERALS] ?: false,
                showContactPhotos = prefs[Keys.SHOW_PHOTOS] ?: true,
                sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { ContactSortOrder.valueOf(it) }.getOrNull() } ?: ContactSortOrder.FIRST_NAME,
                defaultSim = DefaultSimPreference.fromValue(prefs[Keys.DEFAULT_SIM] ?: -1),
                autoEncryptNewContacts = prefs[Keys.AUTO_ENCRYPT] ?: true,
                dialpadVibrate = prefs[Keys.DIALPAD_VIBRATE] ?: true,
                ringtoneVibrate = prefs[Keys.RINGTONE_VIBRATE] ?: true,
                ringtoneTitle = prefs[Keys.RINGTONE_TITLE].orEmpty(),
                ringtoneUri = prefs[Keys.RINGTONE_URI].orEmpty(),
                missedCallNotifEnabled = prefs[Keys.MISSED_NOTIF_ENABLED] ?: true,
                missedCallHighPriority = prefs[Keys.MISSED_NOTIF_HIGH] ?: true,
                missedCallQuickReply = prefs[Keys.MISSED_QUICK_REPLY] ?: true,
                defaultVoicePreset = prefs[Keys.DEFAULT_VOICE_PRESET]?.let { id ->
                    VoiceEffectPreset.entries.firstOrNull { it.id == id }
                } ?: VoiceEffectPreset.NORMAL
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.ACCENT] = next.accentPalette.name
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.FONT_SCALE] = next.fontScale
            prefs[Keys.IS_ARABIC] = next.isArabic
            prefs[Keys.ARABIC_NUMERALS] = next.useArabicNumerals
            prefs[Keys.SHOW_PHOTOS] = next.showContactPhotos
            prefs[Keys.SORT_ORDER] = next.sortOrder.name
            prefs[Keys.DEFAULT_SIM] = next.defaultSim.value
            prefs[Keys.AUTO_ENCRYPT] = next.autoEncryptNewContacts
            prefs[Keys.DIALPAD_VIBRATE] = next.dialpadVibrate
            prefs[Keys.RINGTONE_VIBRATE] = next.ringtoneVibrate
            prefs[Keys.RINGTONE_TITLE] = next.ringtoneTitle
            prefs[Keys.RINGTONE_URI] = next.ringtoneUri
            prefs[Keys.MISSED_NOTIF_ENABLED] = next.missedCallNotifEnabled
            prefs[Keys.MISSED_NOTIF_HIGH] = next.missedCallHighPriority
            prefs[Keys.MISSED_QUICK_REPLY] = next.missedCallQuickReply
            prefs[Keys.DEFAULT_VOICE_PRESET] = next.defaultVoicePreset.id
        }
    }
}
