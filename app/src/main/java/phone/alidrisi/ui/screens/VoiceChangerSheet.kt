package phone.alidrisi.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phone.alidrisi.core.PermissionsHelper
import phone.alidrisi.core.VoiceChangerEngine
import phone.alidrisi.data.model.VoiceEffectPreset

@Composable
fun VoiceChangerSheetContent(
    selectedPreset: VoiceEffectPreset,
    isArabic: Boolean,
    engine: VoiceChangerEngine,
    onSelectPreset: (VoiceEffectPreset) -> Unit,
    onClose: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isRecording by engine.isRecordingPreview.collectAsStateWithLifecycle()
    val isPlaying by engine.isPlayingPreview.collectAsStateWithLifecycle()
    val level by engine.inputLevel.collectAsStateWithLifecycle()
    var hasClip by remember { mutableStateOf(engine.hasRecordedClip()) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            engine.startRecordPreview(maxSeconds = 5) { saved -> hasClip = saved }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Column {
                Text(
                    text = if (isArabic) "تغيير صوت المتصل (معاينة خصوصية)" else "Caller Voice Changer",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (isArabic) "اختر نبرة الصوت المفضلة واختبرها فوراً" else "Choose and preview voice masking presets",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Honest Android Hardware Notice
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isArabic) {
                        "ملاحظة تقنية: يعزل نظام أندرويد قناة بث صوت المكالمات الخلوية على الأجهزة غير المروّتة لحماية الشبكة، لذا يعمل مغيّر الصوت هنا كملف تعريف داخل واجهة المكالمة مع معالجة حقيقية لاختبار الصوت وتسجيل المعاينة."
                    } else {
                        "Technical note: Android isolates live cellular uplink audio on non-rooted devices. Presets are stored with the call UI and run full real-time DSP audio testing inside this studio."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        // Presets list
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VoiceEffectPreset.entries.forEach { preset ->
                val isSelected = preset == selectedPreset
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_preset_${preset.id}")
                        .clickable { onSelectPreset(preset) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) preset.titleAr else preset.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isArabic) preset.descAr else preset.descEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Live DSP Record & Test Controls
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isArabic) "اختبار التأثير الصوتي (٥ ثوانٍ)" else "Live DSP Voice Test (5s)",
                    style = MaterialTheme.typography.titleSmall
                )
                if (isRecording) {
                    LinearProgressIndicator(
                        progress = { level },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isRecording) {
                                engine.stopRecordingEarly()
                            } else {
                                if (PermissionsHelper.hasPermission(context, Manifest.permission.RECORD_AUDIO)) {
                                    engine.startRecordPreview(maxSeconds = 5) { saved -> hasClip = saved }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("voice_record_test_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) {
                                if (isArabic) "إيقاف" else "Stop"
                            } else {
                                if (isArabic) "سجّل صوتك" else "Record"
                            }
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            if (isPlaying) engine.stopAll()
                            else engine.playWithPreset(selectedPreset)
                        },
                        enabled = hasClip && !isRecording,
                        modifier = Modifier.weight(1f).testTag("voice_play_test_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPlaying) {
                                if (isArabic) "إيقاف" else "Stop"
                            } else {
                                if (isArabic) "استماع" else "Play"
                            }
                        )
                    }
                }
            }
        }

        if (onClose != null) {
            Button(
                onClick = {
                    engine.stopAll()
                    onClose()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isArabic) "اعتماد وإغلاق" else "Done")
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
