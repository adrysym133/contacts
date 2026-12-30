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
import androidx.compose.material.icons.filled.MergeType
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
import phone.alidrisi.data.model.DuplicateCluster
import phone.alidrisi.ui.components.EmptyStateView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateMergerScreen(
    clusters: List<DuplicateCluster>,
    settings: UserSettings,
    onBack: () -> Unit,
    onMerge: (DuplicateCluster) -> Unit
) {
    BackHandler { onBack() }
    val isArabic = settings.isArabic

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isArabic) "دمج جهات الاتصال المكررة" else "Merge Duplicates") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (clusters.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.MergeType,
                title = if (isArabic) "لا توجد جهات مكررة" else "No duplicates found",
                subtitle = if (isArabic) "قائمة جهات الاتصال الخاصة بك منظّمة وخالية من التكرار." else "Your contact list is clean.",
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(clusters, key = { it.key }) { cluster ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = cluster.reason,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            cluster.contacts.forEach { c ->
                                Text(
                                    text = "• ${c.displayName} (${c.primaryPhone})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(onClick = { onMerge(cluster) }) {
                                    Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isArabic) "دمج في جهة واحدة" else "Merge")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
