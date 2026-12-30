package phone.alidrisi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.DevicePermissionStatus
import phone.alidrisi.ui.theme.CallAcceptGreen
import phone.alidrisi.ui.theme.EncryptedShieldGold

private data class PermissionDocRow(
    val code: String,
    val titleAr: String,
    val descAr: String,
    val titleEn: String,
    val descEn: String,
    val granted: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsGuideScreen(
    status: DevicePermissionStatus,
    settings: UserSettings,
    onBack: () -> Unit,
    onRequestAll: () -> Unit,
    onRequestDefaultDialer: () -> Unit
) {
    BackHandler { onBack() }
    val isArabic = settings.isArabic

    val rows = listOf(
        PermissionDocRow(
            "ROLE_DIALER",
            "دور تطبيق الهاتف الافتراضي",
            "مطلوب لعمل خدمة InCallService وعرض شاشة المكالمات الواردة والجارية.",
            "Default Dialer Role",
            "Required for InCallService and incoming/active call UI.",
            status.isDefaultDialer
        ),
        PermissionDocRow(
            "READ_CONTACTS",
            "قراءة جهات الاتصال",
            "لعرض الأسماء، البحث الفوري، وفك تشفير الأسماء المحمية داخل دفتر.",
            "Read Contacts",
            "Displays contacts, instant search, and decrypts protected names inside Daftar.",
            status.hasContactsRead
        ),
        PermissionDocRow(
            "WRITE_CONTACTS",
            "تعديل جهات الاتصال",
            "لإنشاء وتعديل وحذف الجهات وتطبيق التشفير وحفظ الدمج والمفضلة.",
            "Write Contacts",
            "Creates, edits, deletes, merges, and writes encrypted names to ContactsContract.",
            status.hasContactsWrite
        ),
        PermissionDocRow(
            "READ_PHONE_STATE",
            "قراءة حالة الهاتف والشرائح",
            "لاكتشاف بطاقتي SIM وeSIM النشطتين واسم المشغّل تلقائياً.",
            "Read Phone State",
            "Auto-detects active physical SIM and eSIM cards and carrier names.",
            status.hasPhoneState
        ),
        PermissionDocRow(
            "READ_PHONE_NUMBERS",
            "قراءة أرقام الشرائح",
            "لعرض رقم كل شريحة داخل قائمة اختيار الشريحة عند الاتصال.",
            "Read Phone Numbers",
            "Shows each SIM phone number inside the dual-SIM picker.",
            status.hasPhoneNumbers
        ),
        PermissionDocRow(
            "CALL_PHONE",
            "إجراء المكالمات",
            "للاتصال المباشر من لوحة الأرقام وسجل المكالمات واختيار الشريحة.",
            "Call Phone",
            "Places direct calls with the chosen SIM account handle.",
            status.hasCallPhone
        ),
        PermissionDocRow(
            "ANSWER_PHONE_CALLS",
            "الرد على المكالمات",
            "لتمكين زر الرد الفوري من شاشة المكالمة الواردة والإشعارات.",
            "Answer Phone Calls",
            "Enables answering incoming calls from the UI and notifications.",
            status.hasAnswerCalls
        ),
        PermissionDocRow(
            "READ_CALL_LOG",
            "قراءة سجل المكالمات",
            "لعرض المكالمات الصادرة والواردة والفائتة ومطابقتها بالأسماء المشفّرة.",
            "Read Call Log",
            "Displays incoming, outgoing, and missed calls matched with decrypted names.",
            status.hasCallLogRead
        ),
        PermissionDocRow(
            "WRITE_CALL_LOG",
            "تعديل وحذف سجل المكالمات",
            "لحذف سجلات فردية أو مسح السجل بالكامل.",
            "Write Call Log",
            "Deletes individual entries or clears call history.",
            status.hasCallLogWrite
        ),
        PermissionDocRow(
            "POST_NOTIFICATIONS",
            "الإشعارات",
            "لإشعارات المكالمات الواردة وإشعارات المكالمات الفائتة القابلة للتخصيص.",
            "Notifications",
            "Incoming call full-screen alerts and customizable missed-call notifications.",
            status.hasNotifications
        ),
        PermissionDocRow(
            "RECORD_AUDIO",
            "الميكروفون (اختياري)",
            "يُستخدم فقط لاختبار ميزة تغيير الصوت ومعاينته داخل استوديو الصوت.",
            "Microphone (Optional)",
            "Used solely to record and preview effects in the Voice Changer Studio.",
            status.hasRecordAudio
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isArabic) "توثيق الصلاحيات والأدوار" else "Permissions & Roles Guide") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(onClick = onRequestDefaultDialer, modifier = Modifier.weight(1f)) {
                        Text(if (isArabic) "طلب دور الهاتف" else "Request Role")
                    }
                    Button(onClick = onRequestAll, modifier = Modifier.weight(1f)) {
                        Text(if (isArabic) "طلب الصلاحيات" else "Grant All")
                    }
                }
            }
            items(rows, key = { it.code }) { row ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (row.granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (row.granted) CallAcceptGreen else EncryptedShieldGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isArabic) row.titleAr else row.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = row.code,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isArabic) row.descAr else row.descEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (row.granted) (if (isArabic) "ممنوحة" else "OK")
                            else (if (isArabic) "ناقصة" else "Off"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.granted) CallAcceptGreen else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
