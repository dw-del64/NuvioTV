package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.core.tracking.TrackingMediaReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class UserRatingsDataStore @Inject constructor(
    private val factory: ProfileDataStoreFactory,
    private val profileManager: ProfileManager
) {
    private val ratingsKey = stringSetPreferencesKey("user_ratings")

    fun observeAll(): Flow<Map<String, Int>> =
        profileManager.activeProfileId.flatMapLatest { profileId ->
            factory.get(profileId, FEATURE).data
                .map { preferences -> decode(preferences[ratingsKey].orEmpty()) }
                .distinctUntilChanged()
        }

    fun observe(media: TrackingMediaReference): Flow<Int?> =
        observeAll().map { ratings -> ratings[userRatingStorageKey(media)] }.distinctUntilChanged()

    suspend fun rate(media: TrackingMediaReference, rating: Int?) {
        require(rating == null || rating in MIN_RATING..MAX_RATING)
        val key = userRatingStorageKey(media)
        val profileId = profileManager.activeProfileId.value
        factory.get(profileId, FEATURE).edit { preferences ->
            val ratings = decode(preferences[ratingsKey].orEmpty()).toMutableMap()
            if (rating == null) {
                ratings.remove(key)
            } else {
                ratings[key] = rating
            }
            preferences[ratingsKey] = ratings.map { (key, value) -> "$key=$value" }.toSet()
        }
    }

    private fun decode(values: Set<String>): Map<String, Int> = values.associate { encoded ->
        val separator = encoded.lastIndexOf('=')
        require(separator > 0) { "Invalid saved user rating" }
        val rating = encoded.substring(separator + 1).toIntOrNull()
            ?: throw IllegalArgumentException("Invalid saved user rating")
        require(rating in MIN_RATING..MAX_RATING) { "Saved user rating is out of range" }
        encoded.substring(0, separator) to rating
    }

    private companion object {
        const val FEATURE = "user_ratings"
        const val MIN_RATING = 1
        const val MAX_RATING = 10
    }
}

internal fun userRatingStorageKey(media: TrackingMediaReference): String = buildString {
    append(media.stableKey)
    media.episode?.let { episode ->
        append(":episode:")
        append(episode.season ?: 0)
        append(':')
        append(episode.number)
    }
}
