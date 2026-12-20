package com.nuvio.tv.data.local

import com.nuvio.tv.core.tracking.buildTrackingMediaReference
import com.nuvio.tv.core.tracking.TrackingExternalIds
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class UserRatingStorageKeyTest {
    @Test
    fun `detail and Library rating identities resolve to the same movie key`() {
        val detail = buildTrackingMediaReference(
            contentType = "movie",
            parentMetaId = "tt0137523",
            title = "Fight Club",
            releaseInfo = "1999"
        )
        val library = detail.copy(ids = detail.ids.mergeMissing(
            TrackingExternalIds(imdb = "tt0137523", tmdb = 550)
        ))

        assertEquals(userRatingStorageKey(detail), userRatingStorageKey(library))
    }

    @Test
    fun `episode ratings do not replace the series rating or another episode`() {
        val series = buildTrackingMediaReference(
            contentType = "series",
            parentMetaId = "tt4574334",
            title = "Stranger Things"
        )
        val firstEpisode = buildTrackingMediaReference(
            contentType = "series",
            parentMetaId = "tt4574334",
            videoId = "tt4574334:1:1",
            title = "Stranger Things",
            seasonNumber = 1,
            episodeNumber = 1
        )
        val secondEpisode = buildTrackingMediaReference(
            contentType = "series",
            parentMetaId = "tt4574334",
            videoId = "tt4574334:1:2",
            title = "Stranger Things",
            seasonNumber = 1,
            episodeNumber = 2
        )

        assertEquals(series.stableKey, userRatingStorageKey(series))
        assertNotEquals(userRatingStorageKey(series), userRatingStorageKey(firstEpisode))
        assertNotEquals(userRatingStorageKey(firstEpisode), userRatingStorageKey(secondEpisode))
    }
}
