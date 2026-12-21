package com.nuvio.tv.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.mediaserver.ServerItemRef
import com.nuvio.tv.core.player.BackgroundTrailerRequest
import com.nuvio.tv.core.player.LocalBackgroundTrailerController
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.BackgroundTrailerRequestEffect
import com.nuvio.tv.ui.components.EmptyScreenState
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay
import kotlin.random.Random
import coil3.compose.AsyncImage

private data class ClipCandidate(
    val item: MetaPreview,
    val addonBaseUrl: String
)

private val globallyPlayedClipIds = mutableSetOf<String>()

private fun clipCandidateKey(item: MetaPreview): String =
    "${item.apiType.lowercase()}:${item.id}"

private fun isYouTubeTrailerUrl(url: String): Boolean =
    url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true)

@Composable
fun ClipsScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onNavigateToDetail: (String, String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchedSeriesIds by viewModel.fullyWatchedSeriesIds.fullyWatchedSeriesIds.collectAsState()
    var candidateIndex by remember { mutableIntStateOf(0) }
    var playedClipRevision by remember { mutableIntStateOf(0) }
    val playedClipIds = remember { mutableStateOf(globallyPlayedClipIds) }
    val allCandidates = remember(uiState.catalogRows, uiState.movieWatchedStatus, watchedSeriesIds) {
        uiState.catalogRows.asSequence()
            .flatMap { row -> row.items.asSequence().map { row to it } }
            .filterNot { (_, item) ->
                val isSeries = item.apiType.equals("series", ignoreCase = true) ||
                    item.apiType.equals("tv", ignoreCase = true) ||
                    item.apiType.equals("show", ignoreCase = true)
                if (isSeries) {
                    item.id in watchedSeriesIds
                } else {
                    uiState.movieWatchedStatus[homeItemStatusKey(item.id, item.apiType)] == true
                }
            }
            .filter { (_, item) ->
                !ServerItemRef.isServerId(item.id) ||
                    item.trailerUrls.isNotEmpty() ||
                    item.trailerYtIds.isNotEmpty() ||
                    item.trailers.any { !it.url.isNullOrBlank() || !it.ytId.isNullOrBlank() }
            }
            .distinctBy { (_, item) -> "${item.apiType}:${item.id}" }
            .map { (row, item) -> ClipCandidate(item, item.sourceAddonBaseUrl ?: row.addonBaseUrl) }
            .take(100)
            .shuffled(Random(System.currentTimeMillis()))
            .toList()
    }
    val candidates = remember(allCandidates, playedClipRevision) {
        allCandidates.filterNot { candidate ->
            clipCandidateKey(candidate.item) in globallyPlayedClipIds
        }.ifEmpty { allCandidates }
    }
    val candidate = candidates.getOrNull(candidateIndex)
    fun advanceClip() {
        if (candidates.isEmpty()) return
        candidate?.item?.let { playedClipIds.value.add(clipCandidateKey(it)) }
        playedClipRevision++
        val available = candidates.indices.filter { index ->
            clipCandidateKey(candidates[index].item) !in playedClipIds.value
        }
        candidateIndex = if (available.isEmpty()) {
            playedClipIds.value.clear()
            Random.nextInt(candidates.size)
        } else {
            available.random(Random)
        }
    }
    var directVideoUrl by remember(candidate?.item?.id, candidate?.item?.apiType) { mutableStateOf<String?>(null) }
    var directAudioUrl by remember(candidate?.item?.id, candidate?.item?.apiType) { mutableStateOf<String?>(null) }
    var clipRetryRequestedForKey by remember { mutableStateOf<String?>(null) }
    val videoUrl = directVideoUrl ?: candidate?.let { viewModel.trailerPreviewUrlsState[it.item.id] }
        ?.takeIf(String::isNotBlank)
    val audioUrl = directAudioUrl ?: candidate?.let { viewModel.trailerPreviewAudioUrlsState[it.item.id] }
    val trailerFocusRequester = remember { FocusRequester() }

    LaunchedEffect(candidates.map { it.item.id to it.item.apiType }) {
        candidateIndex = 0
    }
    LaunchedEffect(allCandidates, playedClipRevision) {
        if (allCandidates.isNotEmpty() &&
            allCandidates.none { candidate -> clipCandidateKey(candidate.item) !in globallyPlayedClipIds }
        ) {
            globallyPlayedClipIds.clear()
            playedClipRevision++
        }
    }
    LaunchedEffect(candidate?.item?.id) {
        clipRetryRequestedForKey = null
        candidate?.item?.let { playedClipIds.value.add(clipCandidateKey(it)) }
    }
    LaunchedEffect(candidate?.item?.id, candidate?.item?.apiType) {
        val item = candidate?.item ?: return@LaunchedEffect
        val directUrl = item.trailerUrls.firstOrNull { it.isNotBlank() }
            ?: item.trailers.firstNotNullOfOrNull { it.url?.takeIf(String::isNotBlank) }
        val directYoutubeUrl = directUrl?.takeIf(::isYouTubeTrailerUrl)
            ?: item.trailerYtIds.firstOrNull { it.isNotBlank() }
                ?.let { "https://www.youtube.com/watch?v=$it" }
            ?: item.trailers.firstNotNullOfOrNull { trailer ->
                trailer.ytId?.takeIf(String::isNotBlank)?.let { "https://www.youtube.com/watch?v=$it" }
            }
        if (directUrl != null && !isYouTubeTrailerUrl(directUrl)) {
            directVideoUrl = directUrl
            return@LaunchedEffect
        }
        if (directYoutubeUrl != null) {
            val source = viewModel.trailerService.getTrailerPlaybackSourceFromYouTubeUrl(
                youtubeUrl = directYoutubeUrl,
                title = item.name,
                year = item.releaseInfo
            )
            if (!source?.videoUrl.isNullOrBlank()) {
                directVideoUrl = source?.videoUrl
                directAudioUrl = source?.audioUrl
                return@LaunchedEffect
            }
        }
        if (ServerItemRef.isServerId(item.id)) {
            candidateIndex += 1
            return@LaunchedEffect
        }
        if (viewModel.trailerPreviewUrlsState[item.id].isNullOrBlank()) {
            delay(1_600)
            viewModel.requestTrailerPreviewPipeline(item)
            var resolved = false
            repeat(100) {
                if (!viewModel.trailerPreviewUrlsState[item.id].isNullOrBlank()) {
                    resolved = true
                    return@LaunchedEffect
                }
                if (item.id in viewModel.trailerPreviewNegativeCache) {
                    candidateIndex += 1
                    return@LaunchedEffect
                }

                delay(250)
            }
            if (!resolved) candidateIndex += 1
        }
    }
    LaunchedEffect(candidate?.item?.id, videoUrl) {
        if (candidate != null && videoUrl != null) {
            runCatching { trailerFocusRequester.requestFocus() }
        }
    }

    val controller = LocalBackgroundTrailerController.current
    val request = remember(candidateIndex, candidates.size, candidate?.item?.id, videoUrl, audioUrl) {
        videoUrl?.let { url ->
            BackgroundTrailerRequest(
                videoUrl = url,
                audioUrl = audioUrl,
                muted = true,
                onEnded = ::advanceClip,
                onError = {
                    val retryKey = "${candidate?.item?.let(::clipCandidateKey).orEmpty()}|$url"
                    if (clipRetryRequestedForKey != retryKey) {
                        clipRetryRequestedForKey = retryKey
                        advanceClip()
                    }
                }
            )
        }
    }
    if (controller != null) {
        BackgroundTrailerRequestEffect(
            controller = controller,
            owner = "clips-trailers",
            request = request
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NuvioTheme.colors.Background.copy(alpha = 0.3f))
            .padding(NuvioTheme.spacing.xxxl),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = stringResource(R.string.clips_title),
            style = MaterialTheme.typography.headlineMedium,
            color = NuvioTheme.colors.TextPrimary,
            modifier = Modifier.align(Alignment.TopStart)
        )
        candidate?.item?.backdropUrl?.takeIf(String::isNotBlank)?.let { backdrop ->
            AsyncImage(
                model = backdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        when {
            candidate != null -> {
                Column(
                    modifier = Modifier,
                    verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
                ) {
                    Text(
                        text = candidate.item.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = NuvioTheme.colors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    candidate.item.releaseInfo?.takeIf(String::isNotBlank)?.let { releaseInfo ->
                        Text(
                            text = releaseInfo,
                            style = MaterialTheme.typography.bodyLarge,
                            color = NuvioTheme.colors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(NuvioTheme.spacing.xs))
                    if (videoUrl == null) {
                        LoadingIndicator()
                    } else {
                        Button(
                            onClick = {
                                HeroBackdropState.update(candidate.item.backdropUrl)
                                onNavigateToDetail(
                                    candidate.item.id,
                                    candidate.item.apiType,
                                    candidate.addonBaseUrl
                                )
                            },
                            modifier = Modifier.focusRequester(trailerFocusRequester)
                        ) {
                            Text(stringResource(R.string.clips_open_title))
                        }
                    }
                    Button(
                        onClick = ::advanceClip
                    ) {
                        Text(stringResource(R.string.clips_next_trailer))
                    }
                }
            }

            uiState.isLoading -> LoadingIndicator()

            candidates.isEmpty() -> EmptyScreenState(
                title = stringResource(R.string.clips_no_unwatched_title),
                subtitle = stringResource(R.string.clips_no_unwatched_subtitle)
            )

            else -> EmptyScreenState(
                title = stringResource(R.string.clips_no_trailers_title),
                subtitle = stringResource(R.string.clips_no_trailers_subtitle)
            )
        }
    }
}
