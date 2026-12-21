package com.nuvio.tv.ui.screens.cast

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.core.poster.withCustomPosterUrls
import com.nuvio.tv.core.tmdb.TmdbMetadataService
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.data.local.TmdbSettingsDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private fun castReleaseYearSortKey(releaseInfo: String?): Int =
    releaseInfo?.substringAfter("(", missingDelimiterValue = "")
        ?.substringBefore(")", missingDelimiterValue = "")
        ?.take(4)
        ?.toIntOrNull()
        ?: releaseInfo?.take(4)?.toIntOrNull()
        ?: 0

@HiltViewModel
class CastDetailViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tmdbMetadataService: TmdbMetadataService,
    private val tmdbSettingsDataStore: TmdbSettingsDataStore,
    private val watchProgressRepository: com.nuvio.tv.domain.repository.WatchProgressRepository,
    private val watchedSeriesStateHolder: com.nuvio.tv.data.local.WatchedSeriesStateHolder,
    private val layoutPreferenceDataStore: com.nuvio.tv.data.local.LayoutPreferenceDataStore,
    val posterOptions: com.nuvio.tv.ui.components.posteroptions.PosterOptionsController,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val personId: Int = savedStateHandle.get<String>("personId")?.toIntOrNull() ?: 0
    val personName: String = (savedStateHandle.get<String>("personName") ?: "").let { raw ->
        runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }
    private val preferCrew: Boolean = savedStateHandle.get<Boolean>("preferCrew") ?: false

    private val _uiState = MutableStateFlow<CastDetailUiState>(CastDetailUiState.Loading)
    val uiState: StateFlow<CastDetailUiState> = _uiState.asStateFlow()

    private val _watchedMovieIds = MutableStateFlow<Set<String>>(emptySet())
    val watchedMovieIds: StateFlow<Set<String>> = _watchedMovieIds.asStateFlow()
    val watchedSeriesIds: StateFlow<Set<String>> = watchedSeriesStateHolder.fullyWatchedSeriesIds

    private val _posterCardCornerRadiusDp = MutableStateFlow(12)
    val posterCardCornerRadiusDp: StateFlow<Int> = _posterCardCornerRadiusDp.asStateFlow()
    private val _hideWatchedContent = MutableStateFlow(false)
    val hideWatchedContent: StateFlow<Boolean> = _hideWatchedContent.asStateFlow()

    init {
        posterOptions.bind(viewModelScope)
        loadPersonDetail()
        observeWatchedStatus()
        viewModelScope.launch {
            layoutPreferenceDataStore.posterCardCornerRadiusDp
                .collect { _posterCardCornerRadiusDp.value = it }
        }
        viewModelScope.launch {
            layoutPreferenceDataStore.hideWatchedContent
                .distinctUntilChanged()
                .collect { _hideWatchedContent.value = it }
        }
    }

    private fun observeWatchedStatus() {
        viewModelScope.launch {
            watchProgressRepository.observeWatchedMovieIds()
                .collect { ids -> _watchedMovieIds.value = ids }
        }
    }

    private suspend fun fetchPersonMoreLikeThis(detail: PersonDetail): List<MetaPreview> {
        val language = tmdbSettingsDataStore.settings.first().language
        val candidates = buildList {
            detail.movieCredits.sortedByDescending { castReleaseYearSortKey(it.releaseInfo) }
                .take(2).forEach { add(it to ContentType.MOVIE) }
            detail.tvCredits.sortedByDescending { castReleaseYearSortKey(it.releaseInfo) }
                .take(2).forEach { add(it to ContentType.TV) }
        }
        val recommendationIds = mutableSetOf<String>()
        val recommendations = mutableListOf<MetaPreview>()
        val personCreditIds = (detail.movieCredits + detail.tvCredits).map { it.id }.toSet()
        for ((credit, mediaType) in candidates) {
            val tmdbId = credit.id.substringAfter("tmdb:", missingDelimiterValue = "")
                .substringBefore(":")
                .trim()
                .takeIf(String::isNotBlank)
                ?: continue
            val items = runCatching {
                tmdbMetadataService.fetchMoreLikeThis(tmdbId, mediaType, language)
            }.getOrDefault(emptyList())
            for (item in items) {
                if (item.id in personCreditIds || item.id in recommendationIds) continue
                recommendationIds += item.id
                recommendations += item
                if (recommendations.size >= 30) return recommendations
            }
        }
        return recommendations
    }

    fun retry() {
        _uiState.value = CastDetailUiState.Loading
        loadPersonDetail()
    }

    private fun loadPersonDetail() {
        viewModelScope.launch {
            try {
                val detail = tmdbMetadataService.fetchPersonDetail(
                    personId = personId,
                    preferCrewCredits = preferCrew,
                    language = tmdbSettingsDataStore.settings.first().language
                )
                if (detail != null) {
                    val pattern = layoutPreferenceDataStore.customPosterUrlPattern.first()
                    val enabledScreens = layoutPreferenceDataStore.customPosterEnabledScreens.first()
                    val effectivePattern = com.nuvio.tv.core.poster.patternForScreen(pattern, com.nuvio.tv.core.poster.CustomPosterScreen.DETAILS, enabledScreens)
                    val overlaidDetail = if (effectivePattern.isNotBlank()) {
                        detail.copy(
                            movieCredits = detail.movieCredits.withCustomPosterUrls(effectivePattern),
                            tvCredits = detail.tvCredits.withCustomPosterUrls(effectivePattern)
                        )
                    } else detail
                    _uiState.value = CastDetailUiState.Success(overlaidDetail)
                    viewModelScope.launch {
                        val moreLikeThis = fetchPersonMoreLikeThis(overlaidDetail)
                        val current = _uiState.value as? CastDetailUiState.Success
                        if (current?.personDetail?.tmdbId == overlaidDetail.tmdbId) {
                            _uiState.value = current.copy(moreLikeThis = moreLikeThis)
                        }
                    }
                } else {
                    _uiState.value = CastDetailUiState.Error(
                        context.getString(R.string.cast_error_load_details_for, personName)
                    )
                }
            } catch (e: Exception) {
                _uiState.value = CastDetailUiState.Error(
                    e.message ?: context.getString(R.string.error_unknown)
                )
            }
        }
    }
}
