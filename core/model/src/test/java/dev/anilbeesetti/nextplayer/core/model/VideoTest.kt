package dev.anilbeesetti.nextplayer.core.model

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTest {

    private val now = 1_700_000_000_000L
    private val oneDayMillis = 24 * 60 * 60 * 1000L

    @Test
    fun finishedVideoHasFullPlayedPercentage() {
        val video = Video.sample.copy(
            duration = 1_000L,
            playbackPosition = -1L,
        )

        assertEquals(
            1f,
            video.playedPercentage,
        )
    }

    @Test
    fun unwatchedVideoAddedRecentlyIsNew() {
        val video = Video.sample.copy(
            dateAdded = (now - 3 * oneDayMillis) / 1000L,
            lastPlayedAt = null,
        )

        assertTrue(video.isNew(nowMillis = now))
    }

    @Test
    fun unwatchedVideoAddedOverAWeekAgoIsNotNew() {
        val video = Video.sample.copy(
            dateAdded = (now - 8 * oneDayMillis) / 1000L,
            lastPlayedAt = null,
        )

        assertFalse(video.isNew(nowMillis = now))
    }

    @Test
    fun watchedVideoIsNeverNewEvenIfRecentlyAdded() {
        val video = Video.sample.copy(
            dateAdded = now / 1000L,
            lastPlayedAt = Date(now),
        )

        assertFalse(video.isNew(nowMillis = now))
    }

    @Test
    fun recentlyModifiedOldVideoIsNotNew() {
        val video = Video.sample.copy(
            dateModified = now / 1000L,
            dateAdded = (now - 8 * oneDayMillis) / 1000L,
        )

        assertFalse(video.isNew(nowMillis = now))
    }

    @Test
    fun zeroThresholdDisablesNewBadge() {
        val video = Video.sample.copy(dateAdded = now / 1000L)

        assertFalse(
            video.isNew(
                nowMillis = now,
                thresholdDays = 0,
            ),
        )
    }

    @Test
    fun watchedPositionMarksVideoAsWatchedAndZeroMarksUnwatched() {
        val watched = Video.sample.copy(
            duration = 1_000L,
            playbackPosition = Video.WATCHED_POSITION,
        )
        val unwatched = Video.sample.copy(
            duration = 1_000L,
            playbackPosition = 0L,
        )

        assertEquals(
            1f,
            watched.playedPercentage,
        )
        assertTrue(watched.isWatched)
        assertFalse(unwatched.isWatched)
    }

    @Test
    fun mediaTitleGroupSeparatesSeasonsInOrderWithNullLast() {
        val s2e1 = TitleEpisode(
            video = Video.sample.copy(
                id = 1,
                uriString = "content://video/s2e1",
                nameWithExtension = "Foundation (2021) - S02E01 - In Seldon's Shadow.mkv",
            ),
            seasonNumber = 2,
            episodeNumber = 1,
        )
        val unknownEp = TitleEpisode(
            video = Video.sample.copy(
                id = 2,
                uriString = "content://video/special",
                nameWithExtension = "Foundation Bonus.mkv",
            ),
            seasonNumber = null,
            episodeNumber = null,
        )
        val s1e7 = TitleEpisode(
            video = Video.sample.copy(
                id = 3,
                uriString = "content://video/s1e7",
                nameWithExtension = "Foundation (2021) - S01E07 - Mysteries and Martyrs.mkv",
            ),
            seasonNumber = 1,
            episodeNumber = 7,
        )
        val group = MediaTitleGroup(
            id = "tmdb:tv:93740",
            title = "Foundation",
            mediaType = TmdbMediaType.TV,
            episodes = listOf(
                s2e1,
                unknownEp,
                s1e7,
            ),
        )

        assertEquals(
            listOf(
                1,
                2,
                null,
            ),
            group.seasons.map { it.seasonNumber },
        )
        assertEquals(
            2,
            group.distinctSeasonCount,
        )
        assertEquals(
            "Mysteries and Martyrs",
            s1e7.cleanDisplayTitle("Foundation"),
        )
        assertEquals(
            "In Seldon's Shadow",
            s2e1.cleanDisplayTitle("Foundation"),
        )
    }
}
