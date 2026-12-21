package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nuvio.tv.R
import com.nuvio.tv.core.navigation.MenuFeatureSettings
import com.nuvio.tv.core.navigation.MenuFeatureState
import com.nuvio.tv.domain.model.DiscoverLocation
import com.nuvio.tv.ui.theme.NuvioTheme
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun MenuFeaturesSettingsContent(initialFocusRequester: FocusRequester? = null) {
    val context = LocalContext.current
    val state by remember(context) { MenuFeatureSettings.observe(context) }.collectAsState()
    val layoutViewModel: LayoutSettingsViewModel = hiltViewModel()
    var showingStartPage by remember { mutableStateOf(false) }
    val title = stringResource(R.string.menu_features_title)
    val pageRows = listOf(
        MenuFeatureState.HOME to stringResource(R.string.nav_home),
        MenuFeatureState.SEARCH to stringResource(R.string.nav_search),
        MenuFeatureState.LIBRARY to stringResource(R.string.nav_library),
        MenuFeatureState.DISCOVER to stringResource(R.string.nav_discover),
        MenuFeatureState.DOWNLOADS to stringResource(R.string.nav_downloads)
    )
    val selectedStart = state.openOn
    val startLabel = pageRows.firstOrNull { it.first == selectedStart }?.second ?: pageRows.first().second

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
        SettingsDetailHeader(title = title, subtitle = stringResource(R.string.menu_features_subtitle))
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            item(key = "open_on") {
                SettingsGroupCard(title = stringResource(R.string.menu_features_when_app_starts)) {
                    SettingsActionRow(
                        title = stringResource(R.string.menu_features_open_app_on),
                        subtitle = stringResource(R.string.menu_features_open_app_on_subtitle),
                        value = startLabel,
                        modifier = Modifier.then(
                            if (initialFocusRequester != null) Modifier.focusRequester(initialFocusRequester)
                            else Modifier
                        ),
                        onClick = { showingStartPage = true }
                    )
                }
            }
            item(key = "pages") {
                SettingsGroupCard(
                    title = stringResource(R.string.menu_features_pages),
                    subtitle = stringResource(R.string.menu_features_pages_subtitle)
                ) {
                    state.order.forEachIndexed { index, id ->
                        val label = pageRows.first { it.first == id }.second
                        val enabled = id in state.enabled
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsToggleRow(
                                title = label,
                                subtitle = null,
                                checked = enabled,
                                onToggle = {
                                    if (id == MenuFeatureState.DISCOVER) {
                                        val next = if (enabled) DiscoverLocation.OFF else DiscoverLocation.IN_SIDEBAR
                                        layoutViewModel.onEvent(LayoutSettingsEvent.SetDiscoverLocation(next))
                                    }
                                    MenuFeatureSettings.update(context) { current ->
                                        val newEnabled = if (enabled) current.enabled - id else current.enabled + id
                                        current.copy(
                                            enabled = newEnabled,
                                            openOn = current.openOn.takeIf { it in newEnabled }
                                                ?: newEnabled.firstOrNull()
                                                ?: MenuFeatureState.HOME
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = index > 0,
                                onClick = {
                                    MenuFeatureSettings.update(context) { current ->
                                        current.copy(order = current.order.toMutableList().apply {
                                            add(index - 1, removeAt(index))
                                        })
                                    }
                                }
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.menu_features_move_up), tint = Color.White)
                            }
                            IconButton(
                                enabled = index < state.order.lastIndex,
                                onClick = {
                                    MenuFeatureSettings.update(context) { current ->
                                        current.copy(order = current.order.toMutableList().apply {
                                            add(index + 1, removeAt(index))
                                        })
                                    }
                                }
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = stringResource(R.string.menu_features_move_down), tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showingStartPage) {
        SettingsSingleChoiceDialog(
            title = stringResource(R.string.menu_features_open_app_on),
            options = pageRows.filter { it.first in state.enabled }
                .map { SettingsPickerOption(it.first, it.second) },
            selectedValue = selectedStart,
            onOptionSelected = { page ->
                MenuFeatureSettings.update(context) { it.copy(openOn = page) }
                showingStartPage = false
            },
            onDismiss = { showingStartPage = false }
        )
    }
}
