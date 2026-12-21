package com.nuvio.tv.ui.screens.search

import androidx.compose.runtime.Immutable
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.DiscoverLocation
import com.nuvio.tv.domain.model.MetaPreview

internal const val MIN_SEARCH_QUERY_LENGTH = 2

internal fun submittedSearchQuery(rawQuery: String): String =
    rawQuery.trim().takeIf { it.length >= MIN_SEARCH_QUERY_LENGTH }.orEmpty()

internal fun shouldShowDiscoverInSearch(
    discoverLocation: DiscoverLocation,
    query: String,
    submittedQuery: String
): Boolean =
    discoverLocation == DiscoverLocation.IN_SEARCH &&
        query.trim().length < MIN_SEARCH_QUERY_LENGTH &&
        submittedQuery.isBlank()

@Immutable
data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val isSearching: Boolean = false,
    val error: String? = null,
    val catalogRows: List<CatalogRow> = emptyList(),
    val installedAddons: List<Addon> = emptyList(),
    val discoverLocation: DiscoverLocation = DiscoverLocation.IN_SEARCH,
    val discoverInitialized: Boolean = false,
    val discoverLoading: Boolean = false,
    val discoverLoadingMore: Boolean = false,
    val discoverCatalogs: List<DiscoverCatalog> = emptyList(),
    val selectedDiscoverType: String = "movie",
    val selectedDiscoverCatalogKey: String? = null,
    val selectedDiscoverGenre: String? = null,
    val discoverResults: List<MetaPreview> = emptyList(),
    val pendingDiscoverResults: List<MetaPreview> = emptyList(),
    val discoverHasMore: Boolean = true,
    val discoverNextSkip: Int = 0,
    val discoverSourcePages: Map<String, Int> = emptyMap(),
    val discoverSourcesWithMore: Set<String> = emptySet(),
    val discoverError: String? = null,
    val posterLabelsEnabled: Boolean = true,
    val catalogAddonNameEnabled: Boolean = true,
    val catalogTypeSuffixEnabled: Boolean = true,
    val posterCardWidthDp: Int = 126,
    val posterCardHeightDp: Int = 189,
    val posterCardCornerRadiusDp: Int = 12,
    val hideWatchedContent: Boolean = false,
    val recentSearches: List<String> = emptyList(),
    val suggestions: List<String> = emptyList()
)

@Immutable
data class DiscoverCatalog(
    val key: String,
    val addonId: String,
    val addonName: String,
    val addonBaseUrl: String,
    val catalogId: String,
    val catalogName: String,
    val type: String,
    val genres: List<String>,
    val supportsSkip: Boolean,
    val skipStep: Int
)

internal fun discoverGenresForType(
    catalogs: List<DiscoverCatalog>,
    type: String
): List<String> = catalogs.asSequence()
    .filter { type.equals("all", ignoreCase = true) || it.type.equals(type, ignoreCase = true) }
    .flatMap { it.genres.asSequence() }
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinctBy { it.lowercase() }
    .sortedBy { it.lowercase() }
    .toList()

internal fun discoverCatalogsForGenre(
    catalogs: List<DiscoverCatalog>,
    type: String,
    genre: String?
): List<DiscoverCatalog> = catalogs.filter { catalog ->
    (type.equals("all", ignoreCase = true) || catalog.type.equals(type, ignoreCase = true)) &&
        (genre.isNullOrBlank() || catalog.genres.any { it.equals(genre, ignoreCase = true) })
}
