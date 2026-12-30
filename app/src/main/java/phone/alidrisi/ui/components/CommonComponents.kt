package phone.alidrisi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.ui.theme.EncryptedShieldGold
import phone.alidrisi.ui.theme.Sim1Blue
import phone.alidrisi.ui.theme.Sim2Gold

private val avatarPalette = listOf(
    Color(0xFF0B6E4F),
    Color(0xFF1F5D70),
    Color(0xFF8C6226),
    Color(0xFF5D426E),
    Color(0xFF2B6777),
    Color(0xFF7B3E3E)
)

@Composable
fun ContactAvatar(
    name: String,
    photoUri: String?,
    showPhoto: Boolean,
    isEncrypted: Boolean,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val bgColor = avatarPalette[(name.hashCode() and 0x7FFFFFFF) % avatarPalette.size]
    val initial = name.trim().take(1).ifEmpty { "؟" }

    Box(modifier = modifier.size(size)) {
        if (showPhoto && !photoUri.isNullOrBlank()) {
            AsyncImage(
                model = photoUri,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(bgColor)
            )
        } else {
            Surface(
                color = bgColor.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(size)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initial,
                        color = bgColor,
                        style = if (size >= 64.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        if (isEncrypted) {
            Surface(
                color = EncryptedShieldGold,
                shape = CircleShape,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .size((size.value * 0.36f).coerceIn(16f, 26f).dp)
                    .align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFF1F1604),
                        modifier = Modifier.size((size.value * 0.22f).coerceIn(10f, 15f).dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SimBadge(
    slotIndex: Int,
    carrierName: String = "",
    isArabic: Boolean = true,
    useArabicNumerals: Boolean = false
) {
    val tint = if (slotIndex == 0) Sim1Blue else Sim2Gold
    val label = if (isArabic) {
        "شريحة ${ArabicTextUtils.formatDigits((slotIndex + 1).toString(), useArabicNumerals)}"
    } else {
        "SIM ${slotIndex + 1}"
    }
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SimCard,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = if (carrierName.isNotBlank()) "$label • $carrierName" else label,
                color = tint,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EncryptedChip(isArabic: Boolean) {
    Surface(
        color = EncryptedShieldGold.copy(alpha = 0.18f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = Color(0xFF9C7228),
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isArabic) "مشفّر" else "Encrypted",
                color = Color(0xFF9C7228),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = CircleShape,
            modifier = Modifier.size(76.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
