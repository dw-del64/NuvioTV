package com.nuvio.tv.ui.screens.downloads

import android.app.DownloadManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.R
import com.nuvio.tv.core.downloads.CatalogDownload
import com.nuvio.tv.core.downloads.CatalogDownloads
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.ui.screens.settings.SettingsActionRow
import com.nuvio.tv.ui.screens.settings.SettingsDetailHeader
import com.nuvio.tv.ui.screens.settings.SettingsGroupCard
import com.nuvio.tv.ui.theme.NuvioTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import javax.inject.Inject
import android.widget.Toast

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloads: CatalogDownloads,
    private val profiles: ProfileManager
) : ViewModel() {
    val activeProfileId = profiles.activeProfileId

    fun entries(profileId: Int): List<CatalogDownload> = downloads.entries(profileId)
    fun retry(profileId: Int, id: Long): String? = downloads.retry(profileId, id)
    fun remove(profileId: Int, id: Long) = downloads.remove(profileId, id)
}

@Composable
fun DownloadsScreen(
    onPlay: (CatalogDownload) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val profileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    var entries by remember(profileId) { mutableStateOf(emptyList<CatalogDownload>()) }
    val context = LocalContext.current

    LaunchedEffect(profileId) {
        while (true) {
            entries = viewModel.entries(profileId)
            delay(1_000)
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
        SettingsDetailHeader(
            title = stringResource(R.string.nav_downloads),
            subtitle = stringResource(R.string.downloads_offline_subtitle)
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            if (entries.isEmpty()) {
                item {
                    SettingsGroupCard {
                        SettingsActionRow(
                            title = stringResource(R.string.downloads_empty_title),
                            subtitle = stringResource(R.string.downloads_empty_subtitle),
                            leadingIcon = Icons.Default.Download,
                            onClick = {}
                        )
                    }
                }
            }
            items(entries, key = { it.id }) { item ->
                SettingsGroupCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsActionRow(
                            title = item.title,
                            subtitle = listOfNotNull(
                                item.contentName.takeIf { it.isNotBlank() && it != item.title },
                                statusText(item)
                            ).joinToString(" - "),
                            leadingIcon = when (item.status) {
                                DownloadManager.STATUS_SUCCESSFUL -> Icons.Default.PlayArrow
                                DownloadManager.STATUS_FAILED -> Icons.Default.Refresh
                                else -> Icons.Default.Download
                            },
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (item.status == DownloadManager.STATUS_SUCCESSFUL && item.uri != null) {
                                    onPlay(item)
                                } else if (item.status == DownloadManager.STATUS_FAILED) {
                                    viewModel.retry(profileId, item.id)?.let { message ->
                                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                        IconButton(onClick = { viewModel.remove(profileId, item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.downloads_remove))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun statusText(item: CatalogDownload): String = when (item.status) {
    DownloadManager.STATUS_SUCCESSFUL -> stringResource(R.string.downloads_complete)
    DownloadManager.STATUS_FAILED -> stringResource(R.string.downloads_failed)
    DownloadManager.STATUS_PENDING -> stringResource(R.string.downloads_pending)
    DownloadManager.STATUS_PAUSED -> stringResource(R.string.downloads_paused)
    DownloadManager.STATUS_RUNNING -> {
        val total = item.totalBytes.takeIf { it > 0L }
        if (total == null) stringResource(R.string.downloads_downloading)
        else stringResource(
            R.string.downloads_progress,
            (item.downloadedBytes * 100L / total).toInt().coerceIn(0, 100),
            formatBytes(total)
        )
    }
    else -> stringResource(R.string.downloads_unknown)
}

private fun formatBytes(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB")
    var size = bytes.toDouble()
    var unit = 0
    while (size >= 1024 && unit < units.lastIndex) {
        size /= 1024
        unit++
    }
    return String.format(java.util.Locale.ROOT, "%.1f %s", size, units[unit])
}
