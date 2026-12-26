package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.data.tmdb.TmdbMetadataRepository
import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoTitleMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetHomeTitlesUseCaseTest {

    @Test
    fun groupsTvEpisodesIntoSingleTitleAndKeepsMoviesSeparate() = runTest {
        val ep2 = Video.sample.copy(
            id = 1,
            uriString = "content://video/1",
            path = "/storage/emulated/0/Shows/Breaking.Bad.S01E02.mkv",
            parentPath = "/storage/emulated/0/Shows",
            nameWithExtension = "Breaking.Bad.S01E02.mkv",
        )
        val ep1 = Video.sample.copy(
            id = 2,
            uriString = "content://video/2",
            path = "/storage/emulated/0/Shows/Breaking.Bad.S01E01.mkv",
            parentPath = "/storage/emulated/0/Shows",
            nameWithExtension = "Breaking.Bad.S01E01.mkv",
        )
        val movie = Video.sample.copy(
            id = 3,
            uriString = "content://video/3",
            path = "/storage/emulated/0/Movies/Inception.2010.1080p.mkv",
            parentPath = "/storage/emulated/0/Movies",
            nameWithExtension = "Inception.2010.1080p.mkv",
        )

        val mediaRepo = FakeMediaRepository().apply {
            videos.addAll(
                listOf(
                    ep2,
                    ep1,
                    movie,
                ),
            )
        }
        val prefsRepo = FakePreferencesRepository()
        val metadataFlow = MutableStateFlow(
            mapOf(
                ep1.uriString to VideoTitleMetadata(
                    uriString = ep1.uriString,
                    parsedTitle = "Breaking Bad",
                    seasonNumber = 1,
                    episodeNumber = 1,
                    mediaType = TmdbMediaType.TV,
                    tmdbId = 1396,
                    title = "Breaking Bad",
                    posterUrl = "https://image.tmdb.org/t/p/w342/bb.jpg",
                    releaseYear = 2008,
                ),
                ep2.uriString to VideoTitleMetadata(
                    uriString = ep2.uriString,
                    parsedTitle = "Breaking Bad",
                    seasonNumber = 1,
                    episodeNumber = 2,
                    mediaType = TmdbMediaType.TV,
                    tmdbId = 1396,
                    title = "Breaking Bad",
                    posterUrl = "https://image.tmdb.org/t/p/w342/bb.jpg",
                    releaseYear = 2008,
                ),
                movie.uriString to VideoTitleMetadata(
                    uriString = movie.uriString,
                    parsedTitle = "Inception",
                    mediaType = TmdbMediaType.MOVIE,
                    tmdbId = 27205,
                    title = "Inception",
                    posterUrl = "https://image.tmdb.org/t/p/w342/inc.jpg",
                    releaseYear = 2010,
                ),
            ),
        )
        val fakeTmdbRepo = object : TmdbMetadataRepository {
            override fun observeAllMetadata(): Flow<Map<String, VideoTitleMetadata>> = metadataFlow
            override fun effectiveApiKey(configuredKey: String): String = "demo-key"
            override suspend fun syncVideos(videos: List<Video>, forceRefresh: Boolean) = Unit
            override suspend fun clearCache() = Unit
        }

        val useCase = GetHomeTitlesUseCase(
            mediaRepository = mediaRepo,
            tmdbMetadataRepository = fakeTmdbRepo,
            preferencesRepository = prefsRepo,
            defaultDispatcher = Dispatchers.Unconfined,
        )

        val content = useCase().first()
        assertEquals(
            2,
            content.titleGroups.size,
        )

        val show = content.titleGroups.first { it.title == "Breaking Bad" }
        assertTrue(show.isSeries)
        assertEquals(
            listOf(
                1,
                2,
            ),
            show.episodes.map { it.episodeNumber },
        )

        val film = content.titleGroups.first { it.title == "Inception" }
        assertEquals(
            1,
            film.episodes.size,
        )
        assertEquals(
            2010,
            film.releaseYear,
        )
    }

    @Test
    fun reportsPartialWatchProgressAcrossSeriesEpisodes() = runTest {
        val ep1 = Video.sample.copy(
            id = 1,
            uriString = "content://video/1",
            path = "/storage/emulated/0/Shows/Dark.S01E01.mkv",
            parentPath = "/storage/emulated/0/Shows",
            nameWithExtension = "Dark.S01E01.mkv",
            duration = 3_600_000L,
            playbackPosition = 1_800_000L,
        )
        val ep2 = Video.sample.copy(
            id = 2,
            uriString = "content://video/2",
            path = "/storage/emulated/0/Shows/Dark.S01E02.mkv",
            parentPath = "/storage/emulated/0/Shows",
            nameWithExtension = "Dark.S01E02.mkv",
            duration = 3_600_000L,
            playbackPosition = 0L,
        )

        val mediaRepo = FakeMediaRepository().apply {
            videos.addAll(
                listOf(
                    ep1,
                    ep2,
                ),
            )
        }
        val prefsRepo = FakePreferencesRepository()
        val metadataFlow = MutableStateFlow(
            mapOf(
                ep1.uriString to VideoTitleMetadata(
                    uriString = ep1.uriString,
                    parsedTitle = "Dark",
                    seasonNumber = 1,
                    episodeNumber = 1,
                    mediaType = TmdbMediaType.TV,
                    tmdbId = 70523,
                    title = "Dark",
                ),
                ep2.uriString to VideoTitleMetadata(
                    uriString = ep2.uriString,
                    parsedTitle = "Dark",
                    seasonNumber = 1,
                    episodeNumber = 2,
                    mediaType = TmdbMediaType.TV,
                    tmdbId = 70523,
                    title = "Dark",
                ),
            ),
        )
        val fakeTmdbRepo = object : TmdbMetadataRepository {
            override fun observeAllMetadata(): Flow<Map<String, VideoTitleMetadata>> = metadataFlow
            override fun effectiveApiKey(configuredKey: String): String = "demo-key"
            override suspend fun syncVideos(videos: List<Video>, forceRefresh: Boolean) = Unit
            override suspend fun clearCache() = Unit
        }

        val useCase = GetHomeTitlesUseCase(
            mediaRepository = mediaRepo,
            tmdbMetadataRepository = fakeTmdbRepo,
            preferencesRepository = prefsRepo,
            defaultDispatcher = Dispatchers.Unconfined,
        )

        val content = useCase().first()
        val show = content.titleGroups.single()
        assertEquals(
            0.25f,
            requireNotNull(show.playedPercentage),
            0.001f,
        )
    }
}
