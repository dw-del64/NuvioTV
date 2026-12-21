package com.nuvio.tv.ui.screens.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.data.local.UserRatingsDataStore
import com.nuvio.tv.core.tracking.TrackingExternalIds
import com.nuvio.tv.core.tracking.TrackingMediaReference
import com.nuvio.tv.core.tracking.buildTrackingMediaReference
import com.nuvio.tv.core.tracking.TrackingRatings
import com.nuvio.tv.core.tracking.TrackingMediaKind
import com.nuvio.tv.core.tracking.TrackingHistoryItem
import com.nuvio.tv.core.tracking.TrackingHistoryWriterRegistry
import com.nuvio.tv.core.tracking.TrackingProviderRegistry
import com.nuvio.tv.domain.model.LibraryEntryInput
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.repository.LibraryRepository
import com.nuvio.tv.domain.repository.WatchProgressRepository
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Video
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

data class UserRatingState(val rating: Int? = null) {
    val isAvailable: Boolean
        get() = true
}

data class RatingResult(val saved: Boolean, val removed: Boolean, val syncFailed: Boolean = false)

@HiltViewModel
class RatingViewModel @Inject constructor(
    private val ratings: UserRatingsDataStore,
    private val trackingRatings: TrackingRatings,
    private val watchProgressRepository: WatchProgressRepository,
    private val libraryRepository: LibraryRepository,
    private val historyWriters: TrackingHistoryWriterRegistry,
    private val profileManager: com.nuvio.tv.core.profile.ProfileManager,
    private val trackingProviders: TrackingProviderRegistry
) : ViewModel() {
    private val _results = MutableSharedFlow<RatingResult>(extraBufferCapacity = 1)
    val results: SharedFlow<RatingResult> = _results.asSharedFlow()
    private val pendingHistorySyncProviders =
        mutableMapOf<String, MutableSet<com.nuvio.tv.core.tracking.TrackingProviderId>>()

    fun observe(media: TrackingMediaReference): Flow<UserRatingState> =
        ratings.observe(media).let { flow -> flow.map(::UserRatingState) }

    fun rate(
        media: TrackingMediaReference,
        rating: Int?
    ) {
        viewModelScope.launch {
            var saved = false
            var syncFailed = false
            try {
                val previousRating = runCatching { ratings.observe(media).first() }.getOrNull()
                saved = runCatching { ratings.rate(media, rating); true }.getOrDefault(false)
                if (!saved) {
                    _results.emit(RatingResult(saved = false, removed = rating == null, syncFailed = false))
                    return@launch
                }
                val ratingSource = trackingRatings.source.value
                if (ratingSource != null && trackingProviders.isAuthenticated(ratingSource)) {
                    val ratingSynced = runCatching {
                        trackingRatings.rate(media, rating)
                    }.getOrDefault(false)
                    if (!ratingSynced) syncFailed = true
                }
                if (rating != null) {
                    val contentId = media.catalog?.contentId
                        ?: media.ids.imdb
                        ?: media.ids.tmdb?.toString()
                        ?: media.ids.simkl?.toString()
                        ?: media.stableKey
                    val alreadyWatched = runCatching {
                        watchProgressRepository.getProgress(contentId).first()
                            ?.progressPercent?.let { it >= 100f } == true
                    }.getOrDefault(false)
                    val shouldSyncHistory = previousRating == null && !alreadyWatched
                    val mediaKey = media.stableKey
                    val shouldRetryHistory = pendingHistorySyncProviders[mediaKey]?.isNotEmpty() == true
                    val shouldWriteHistory = shouldSyncHistory || shouldRetryHistory
                    if (shouldWriteHistory) {
                        val pendingProviders = pendingHistorySyncProviders.getOrPut(mediaKey) {
                            historyWriters.writers()
                                .map { it.providerId }
                                .filterTo(mutableSetOf()) { trackingProviders.isAuthenticated(it) }
                        }
                        if (pendingProviders.isEmpty()) pendingHistorySyncProviders.remove(mediaKey)
                    }
                    val itemType = when (media.kind) {
                        TrackingMediaKind.MOVIE -> "movie"
                        TrackingMediaKind.SHOW, TrackingMediaKind.ANIME -> "series"
                    }
                    val now = System.currentTimeMillis()
                    if (media.kind == TrackingMediaKind.MOVIE && shouldSyncHistory) {
                        watchProgressRepository.markAsCompleted(
                            WatchProgress(
                                contentId = contentId,
                                contentType = "movie",
                                name = media.title ?: contentId,
                                poster = media.posterUrl,
                                backdrop = null,
                                logo = null,
                                videoId = contentId,
                                season = null,
                                episode = null,
                                episodeTitle = null,
                                position = 1,
                                duration = 1,
                                lastWatched = now,
                                progressPercent = 100f
                                ),
                                broadcastTrackingHistory = false
                        )
                    }
                    val input = LibraryEntryInput(
                        itemId = contentId,
                        itemType = itemType,
                        title = media.title ?: contentId,
                        year = media.year,
                        imdbId = media.ids.imdb,
                        tmdbId = media.ids.tmdb?.toInt(),
                        simklId = media.ids.simkl,
                        poster = media.posterUrl,
                        posterShape = PosterShape.POSTER,
                        releaseInfo = media.year?.toString()
                    )
                    val snapshot = libraryRepository.getMembershipSnapshot(input)
                    if (snapshot.listMembership.values.none { it }) {
                        libraryRepository.toggleDefault(input)
                    }
                    if (media.kind == TrackingMediaKind.MOVIE) {
                        if (shouldWriteHistory) {
                            val activeProfileId = profileManager.activeProfileId.value
                            val pendingProviders = pendingHistorySyncProviders.getOrPut(mediaKey) {
                                historyWriters.writers()
                                    .map { it.providerId }
                                    .filterTo(mutableSetOf()) { trackingProviders.isAuthenticated(it) }
                            }
                            for (writer in historyWriters.writers()) {
                                if (writer.providerId !in pendingProviders) continue
                                if (!trackingProviders.isAuthenticated(writer.providerId)) continue
                                val result = runCatching {
                                    writer.addToHistory(
                                        activeProfileId,
                                        listOf(TrackingHistoryItem(media = media, watchedAtEpochMs = now))
                                    )
                                }.getOrDefault(com.nuvio.tv.core.tracking.TrackingMutationResult(attemptedCount = 1, notFoundCount = 1))
                                if (result.isComplete) {
                                    pendingProviders.remove(writer.providerId)
                                } else {
                                    syncFailed = true
                                }
                            }
                            if (pendingProviders.isEmpty()) pendingHistorySyncProviders.remove(mediaKey)
                        }
                    }
                }
            } catch (_: Throwable) {
                syncFailed = true
            }
            _results.emit(RatingResult(saved = saved, removed = rating == null, syncFailed = syncFailed))
        }
    }
}

@Composable
internal fun rememberRatingState(
    media: TrackingMediaReference,
    viewModel: RatingViewModel = hiltViewModel()
): State<UserRatingState> {
    val flow = remember(media) { viewModel.observe(media) }
    return flow.collectAsStateWithLifecycle(UserRatingState())
}

internal fun Meta.ratingReference(episode: Video? = null): TrackingMediaReference {
    val reference = buildTrackingMediaReference(
        contentType = apiType,
        parentMetaId = id,
        videoId = episode?.id,
        title = name,
        releaseInfo = releaseInfo,
        posterUrl = poster,
        seasonNumber = episode?.season,
        episodeNumber = episode?.episode,
        episodeTitle = episode?.title
    )
    return reference.copy(ids = reference.ids.mergeMissing(TrackingExternalIds(imdb = imdbId)))
}
