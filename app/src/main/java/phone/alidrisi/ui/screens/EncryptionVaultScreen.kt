package phone.alidrisi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import phone.alidrisi.R
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.ContactNameCrypto
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.ui.theme.EncryptedShieldGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EncryptionVaultScreen(
    contacts: List<ContactItem>,
    settings: UserSettings,
    onBack: () -> Unit,
    onToggleAutoEncrypt: (Boolean) -> Unit,
    onBulkEncrypt: (Boolean) -> Unit
) {
    BackHandler { onBack() }
    val isArabic = settings.isArabic
    val useArDigits = settings.useArabicNumerals

    val encryptedCount = contacts.count { it.isEncrypted }
    val plainCount = contacts.size - encryptedCount
    var demoInput by remember { mutableStateOf(if (isArabic) "أحمد العتيبي" else "Ahmed Al-Otaibi") }
    val demoEncrypted = remember(demoInput) {
        if (demoInput.isBlank()) "" else ContactNameCrypto.encryptName(demoInput)
    }
    var confirmAction by remember { mutableStateOf<Boolean?>(null) } // true=encrypt all, false=decrypt all

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isArabic) "خزنة تشفير الأسماء" else "Name Encryption Vault") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Visual Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.vault_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xD90E1513), Color(0x800E1513), Color(0x330E1513))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = EncryptedShieldGold, modifier = Modifier.size(32.dp))
                    Text(
                        text = if (isArabic) "حماية قصوى للخصوصية" else "Zero-Leak Contact Privacy",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) {
                            "${ArabicTextUtils.formatDigits(encryptedCount.toString(), useArDigits)} مشفّر • ${
                                ArabicTextUtils.formatDigits(plainCount.toString(), useArDigits)
                            } غير مشفّر"
                        } else {
                            "$encryptedCount encrypted • $plainCount plain"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = EncryptedShieldGold
                    )
                }
            }

            // Explanation Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isArabic) {
                        "عند تفعيل تشفير الأسماء، يُحفظ كل اسم في دفتر أندرويد بنص عشوائي طويل جداً مشفّر بـ AES-256-GCM وترميز Base64، فلا تستطيع تطبيقات واتساب أو كاشفات الأرقام معرفة الاسم الحقيقي، بينما يعرضه لك «دفتر» بوضوح كامل."
                    } else {
                        "Encrypted contacts are saved into Android's shared ContactsContract as a long high-entropy AES-256-GCM + Base64 string. External apps cannot read real names, while Daftar decrypts them seamlessly for you."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }

            // Auto-encrypt toggle
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "تشفير الأسماء الجديدة تلقائياً" else "Auto-encrypt new contacts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isArabic) "تفعيل الحماية افتراضياً عند حفظ أي اسم جديد" else "Enabled by default when creating contacts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoEncryptNewContacts,
                        onCheckedChange = onToggleAutoEncrypt,
                        modifier = Modifier.testTag("vault_auto_encrypt_switch")
                    )
                }
            }

            // Bulk Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { confirmAction = true },
                    enabled = plainCount > 0,
                    modifier = Modifier.weight(1f).testTag("vault_encrypt_all_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "تشفير الكل" else "Encrypt All")
                }
                OutlinedButton(
                    onClick = { confirmAction = false },
                    enabled = encryptedCount > 0,
                    modifier = Modifier.weight(1f).testTag("vault_decrypt_all_button")
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "فك الكل" else "Decrypt All")
                }
            }

            // Live Encryption Preview Lab
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) "تجربة فورية لشكل الاسم المشفّر" else "Live Cipher Preview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = demoInput,
                        onValueChange = { demoInput = it },
                        label = { Text(if (isArabic) "اكتب أي اسم للتجربة" else "Type any name to preview") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vault_demo_input")
                    )
                    if (demoEncrypted.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isArabic) {
                                        "الطول الناتج: ${ArabicTextUtils.formatDigits(demoEncrypted.length.toString(), useArDigits)} حرفاً"
                                    } else {
                                        "Output length: ${demoEncrypted.length} characters"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = demoEncrypted,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    confirmAction?.let { encrypt ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = {
                Text(
                    if (encrypt) (if (isArabic) "تشفير جميع الأسماء" else "Encrypt all names")
                    else (if (isArabic) "فك تشفير جميع الأسماء" else "Decrypt all names")
                )
            },
            text = {
                Text(
                    if (encrypt) {
                        if (isArabic) "سيتم تحويل $plainCount اسم إلى نصوص مشفّرة طويلة في جهات اتصال الجهاز."
                        else "$plainCount contact names will be encrypted into long opaque strings."
                    } else {
                        if (isArabic) "سيتم إرجاع $encryptedCount اسم إلى نص عادي مقروء لجميع التطبيقات."
                        else "$encryptedCount contact names will be restored to readable text."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmAction = null
                    onBulkEncrypt(encrypt)
                }) {
                    Text(if (isArabic) "تنفيذ" else "Proceed")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
