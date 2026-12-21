package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SearchSettingsViewModel @Inject constructor() : ViewModel()

@Composable
internal fun SearchSettingsContent(
    initialFocusRequester: FocusRequester?,
    onSelectCategory: (SettingsCategory) -> Unit,
    viewModel: SearchSettingsViewModel = hiltViewModel()
) {
    var query by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val options = listOf(
        SettingsCategory.APPEARANCE to "Appearance",
        SettingsCategory.APPEARANCE to "Theme",
        SettingsCategory.LAYOUT to "Layout",
        SettingsCategory.LAYOUT to "Hide Watched",
        SettingsCategory.LAYOUT to "Hide Unreleased",
        SettingsCategory.LAYOUT to "Poster Size",
        SettingsCategory.CONTENT_DISCOVERY to "Content Discovery",
        SettingsCategory.CONTENT_DISCOVERY to "Discover",
        SettingsCategory.PLAYBACK to "Playback",
        SettingsCategory.PLAYBACK to "Subtitles",
        SettingsCategory.PLAYBACK to "Parental Guide",
        SettingsCategory.PLAYBACK to "Audio",
        SettingsCategory.PLAYBACK to "Buffer",
        SettingsCategory.MENU_FEATURES to "Pages",
        SettingsCategory.MENU_FEATURES to "Page Order",
        SettingsCategory.MENU_FEATURES to "Start Page",
        SettingsCategory.INTEGRATION to "Integrations",
        SettingsCategory.INTEGRATION to "Debrid",
        SettingsCategory.INTEGRATION to "VPN",
        SettingsCategory.TRACKING to "Tracking",
        SettingsCategory.TRACKING to "Simkl",
        SettingsCategory.TRACKING to "Trakt",
        SettingsCategory.TRACKING to "MDBList",
        SettingsCategory.TRACKING to "Ratings",
        SettingsCategory.VPN to "VPN",
        SettingsCategory.ADVANCED to "Advanced",
        SettingsCategory.ADVANCED to "Network",
        SettingsCategory.ADVANCED to "Profiles",
        SettingsCategory.ADVANCED to "Debug",
        SettingsCategory.ABOUT to "About"
    ).distinctBy { it.second.lowercase() }
        .filter { (_, name) -> query.isBlank() || name.contains(query.trim(), ignoreCase = true) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
    ) {
        SettingsDetailHeader(
            title = stringResource(R.string.settings_search),
            subtitle = stringResource(R.string.settings_search_subtitle)
        )
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            item(key = "settings_search_field") {
                SettingsGroupCard(title = "Search") {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(initialFocusRequester ?: searchFocusRequester),
                        textStyle = androidx.compose.ui.text.TextStyle(color = NuvioTheme.colors.TextPrimary),
                        cursorBrush = SolidColor(NuvioTheme.colors.Primary),
                        singleLine = true,
                        decorationBox = { innerTextField ->
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                if (query.isBlank()) {
                                    androidx.tv.material3.Text(
                                        "Search settings...",
                                        color = NuvioTheme.colors.TextTertiary
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            }
            item(key = "settings_search_results") {
                SettingsGroupCard(title = "Results") {
                    if (options.isEmpty()) {
                        SettingsNote(text = "No matching settings")
                    } else {
                        options.forEach { (category, name) ->
                        SettingsActionRow(
                            title = name,
                            subtitle = null,
                            onClick = { onSelectCategory(category) }
                        )
                        }
                    }
                }
            }
        }
    }
}
