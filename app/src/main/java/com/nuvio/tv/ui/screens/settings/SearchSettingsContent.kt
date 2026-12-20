package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.data.local.SearchHistoryDataStore
import com.nuvio.tv.ui.theme.NuvioTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@HiltViewModel
class SearchSettingsViewModel @Inject constructor(
    private val searchHistory: SearchHistoryDataStore
) : ViewModel() {
    val recentSearches: Flow<List<String>> = searchHistory.recentSearches

    fun clearHistory() {
        viewModelScope.launch { searchHistory.clearRecentSearches() }
    }
}

@Composable
fun SearchSettingsContent(
    initialFocusRequester: FocusRequester?,
    viewModel: SearchSettingsViewModel = hiltViewModel()
) {
    val recentSearches by viewModel.recentSearches.collectAsState(initial = emptyList())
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
            item(key = "search_history") {
                SettingsGroupCard(title = stringResource(R.string.settings_search_history)) {
                    if (recentSearches.isEmpty()) {
                        SettingsNote(text = stringResource(R.string.settings_search_history_empty))
                    } else {
                        SettingsActionRow(
                            title = stringResource(R.string.settings_search_clear_history),
                            subtitle = stringResource(
                                R.string.settings_search_history_count,
                                recentSearches.size
                            ),
                            onClick = viewModel::clearHistory,
                            modifier = if (initialFocusRequester != null) {
                                Modifier.focusRequester(initialFocusRequester)
                            } else {
                                Modifier
                            }
                        )
                    }
                }
            }
        }
    }
}
