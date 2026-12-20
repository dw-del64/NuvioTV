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
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.Video
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException

data class UserRatingState(val rating: Int? = null) {
    val isAvailable: Boolean
        get() = true
}

data class RatingResult(val saved: Boolean, val removed: Boolean)

@HiltViewModel
class RatingViewModel @Inject constructor(
    private val ratings: UserRatingsDataStore
) : ViewModel() {
    private val _results = MutableSharedFlow<RatingResult>(extraBufferCapacity = 1)
    val results: SharedFlow<RatingResult> = _results.asSharedFlow()

    fun observe(media: TrackingMediaReference): Flow<UserRatingState> =
        ratings.observe(media).let { flow -> flow.map(::UserRatingState) }

    fun rate(
        media: TrackingMediaReference,
        rating: Int?
    ) {
        viewModelScope.launch {
            val saved = try {
                ratings.rate(media, rating)
                true
            } catch (_: IOException) {
                false
            }
            _results.emit(RatingResult(saved = saved, removed = rating == null))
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
        seasonNumber = episode?.season,
        episodeNumber = episode?.episode,
        episodeTitle = episode?.title
    )
    return reference.copy(ids = reference.ids.mergeMissing(TrackingExternalIds(imdb = imdbId)))
}
