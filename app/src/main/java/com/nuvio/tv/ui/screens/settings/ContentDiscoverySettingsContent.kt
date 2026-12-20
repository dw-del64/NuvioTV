@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.nuvio.tv.R

@Composable
internal fun ContentDiscoverySettingsContent(
    onNavigateToAddons: () -> Unit,
    onNavigateToCatalogOrder: () -> Unit,
    onNavigateToCollections: () -> Unit,
    showCatalogOrder: Boolean,
    showCollections: Boolean,
    initialFocusRequester: FocusRequester?
) {
    var returnFocusRow by rememberSaveable { mutableStateOf(ADDONS_ROW) }
    val hubScrollState = rememberScrollState()
    fun rowModifier(row: String): Modifier =
        if (initialFocusRequester != null && returnFocusRow == row) {
            Modifier.focusRequester(initialFocusRequester)
        } else {
            Modifier
        }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(hubScrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsDetailHeader(
                title = stringResource(R.string.settings_content_discovery),
                subtitle = stringResource(R.string.settings_content_discovery_subtitle)
            )
            SettingsGroupCard(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.settings_content_discovery_section_sources)
            ) {
                SettingsActionRow(
                    title = stringResource(R.string.addon_title),
                    subtitle = stringResource(R.string.settings_content_discovery_addons_list_subtitle),
                    onClick = {
                        returnFocusRow = ADDONS_ROW
                        onNavigateToAddons()
                    },
                    leadingIcon = Icons.Default.Extension,
                    modifier = rowModifier(ADDONS_ROW)
                )
            }
            if (showCatalogOrder || showCollections) {
                SettingsGroupCard(
                    modifier = Modifier.fillMaxWidth(),
                    title = stringResource(R.string.settings_content_discovery_section_home)
                ) {
                    if (showCatalogOrder) {
                        SettingsActionRow(
                            title = stringResource(R.string.addon_reorder_title),
                            subtitle = stringResource(R.string.addon_reorder_subtitle),
                            onClick = {
                                returnFocusRow = CATALOG_ORDER_ROW
                                onNavigateToCatalogOrder()
                            },
                            leadingIcon = Icons.Default.Reorder,
                            modifier = rowModifier(CATALOG_ORDER_ROW)
                        )
                    }
                    if (showCollections) {
                        SettingsActionRow(
                            title = stringResource(R.string.collections_card_title),
                            subtitle = stringResource(R.string.collections_card_subtitle),
                            onClick = {
                                returnFocusRow = COLLECTIONS_ROW
                                onNavigateToCollections()
                            },
                            leadingIcon = Icons.Default.FolderOpen,
                            modifier = rowModifier(COLLECTIONS_ROW)
                        )
                    }
                }
            }
        }
        SettingsVerticalScrollIndicators(state = hubScrollState)
    }
}

private const val ADDONS_ROW = "addons"
private const val CATALOG_ORDER_ROW = "catalog_order"
private const val COLLECTIONS_ROW = "collections"
