package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.data.tmdb.TmdbMetadataRepository
import dev.anilbeesetti.nextplayer.core.data.tmdb.VideoMetadataParser
import dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.TitleEpisode
import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoTitleMetadata
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

@Factory
class GetHomeTitlesUseCase(
    private val mediaRepository: MediaRepository,
    private val tmdbMetadataRepository: TmdbMetadataRepository,
    private val preferencesRepository: PreferencesRepository,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) {

    operator fun invoke(): Flow<HomeTitlesContent> = combine(
        mediaRepository.observePickerVideos(folderPath = null),
        tmdbMetadataRepository.observeAllMetadata(),
        preferencesRepository.applicationPreferences,
    ) { videos, metadataByUri, settings ->
        val included = videos.filter { it.parentPath !in settings.excludeFolders }
        val sort = Sort(
            by = settings.sortBy,
            order = settings.sortOrder,
        )
        val videoComparator = sort.videoComparator()
        val recentlyPlayedVideo = included.asSequence()
            .filter { it.lastPlayedAt != null }
            .minWithOrNull(compareByDescending<Video> { it.lastPlayedAt }.then(videoComparator))

        val titleGroups = buildTitleGroups(
            videos = included,
            metadataByUri = metadataByUri,
            sort = sort,
        )

        HomeTitlesContent(
            titleGroups = titleGroups,
            recentlyPlayedVideo = recentlyPlayedVideo,
            videos = included.sortedWith(videoComparator),
            hasConfiguredTmdbKey = tmdbMetadataRepository
                .effectiveApiKey(settings.tmdbApiKey)
                .isNotEmpty(),
        )
    }.flowOn(context = defaultDispatcher)

    internal fun buildTitleGroups(
        videos: List<Video>,
        metadataByUri: Map<String, VideoTitleMetadata>,
        sort: Sort,
    ): List<MediaTitleGroup> {
        val grouped = LinkedHashMap<String, MutableList<Pair<Video, VideoTitleMetadata>>>()

        videos.forEach { video ->
            val metadata = metadataByUri[video.uriString] ?: fallbackMetadata(video)
            val groupKey = when {
                metadata.tmdbId != null && metadata.mediaType == TmdbMediaType.TV ->
                    "tmdb:tv:${metadata.tmdbId}"

                metadata.mediaType == TmdbMediaType.TV ->
                    "local:tv:${metadata.title.lowercase()}"

                metadata.tmdbId != null && metadata.mediaType == TmdbMediaType.MOVIE ->
                    "tmdb:movie:${metadata.tmdbId}:${video.uriString}"

                else ->
                    "video:${video.uriString}"
            }
            grouped.getOrPut(groupKey) { mutableListOf() }.add(video to metadata)
        }

        val groups = grouped.map { (groupKey, entries) ->
            val primaryMeta = entries
                .map { it.second }
                .firstOrNull { it.isTmdbMatched && !it.posterUrl.isNullOrBlank() }
                ?: entries.first().second

            val episodes = entries
                .map { (video, meta) ->
                    TitleEpisode(
                        video = video,
                        seasonNumber = meta.seasonNumber,
                        episodeNumber = meta.episodeNumber,
                        episodeTitle = meta.episodeTitle,
                    )
                }
                .sortedWith(
                    compareBy<TitleEpisode>(
                        { it.seasonNumber ?: Int.MAX_VALUE },
                        { it.episodeNumber ?: Int.MAX_VALUE },
                        { it.video.displayName.lowercase() },
                    ),
                )

            MediaTitleGroup(
                id = groupKey,
                title = primaryMeta.title,
                mediaType = primaryMeta.mediaType,
                tmdbId = primaryMeta.tmdbId,
                posterUrl = primaryMeta.posterUrl,
                backdropUrl = primaryMeta.backdropUrl,
                overview = primaryMeta.overview,
                releaseYear = primaryMeta.releaseYear,
                rating = primaryMeta.rating,
                isTmdbMatched = primaryMeta.isTmdbMatched,
                episodes = episodes,
            )
        }

        val comparator = titleGroupComparator(sort)
        return groups.sortedWith(comparator)
    }

    private fun fallbackMetadata(video: Video): VideoTitleMetadata {
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = video.nameWithExtension,
            filePath = video.path,
        )
        return VideoTitleMetadata(
            uriString = video.uriString,
            parsedTitle = parsed.title,
            parsedYear = parsed.year,
            seasonNumber = parsed.seasonNumber,
            episodeNumber = parsed.episodeNumber,
            mediaType = parsed.mediaType,
            title = parsed.title,
            releaseYear = parsed.year,
            sourceModified = video.dateModified,
        )
    }

    private fun titleGroupComparator(sort: Sort): Comparator<MediaTitleGroup> {
        val base: Comparator<MediaTitleGroup> = when (sort.by) {
            Sort.By.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            Sort.By.LENGTH -> compareBy { it.totalDuration }
            Sort.By.PATH -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.primaryVideo.path }
            Sort.By.SIZE -> compareBy { it.totalSize }
            Sort.By.DATE -> compareBy { it.latestModified }
        }
        return when (sort.order) {
            Sort.Order.ASCENDING -> base.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }

            Sort.Order.DESCENDING -> base.reversed().thenBy(String.CASE_INSENSITIVE_ORDER) {
                it.title
            }
        }
    }
}

data class HomeTitlesContent(
    val titleGroups: List<MediaTitleGroup>,
    val recentlyPlayedVideo: Video?,
    val videos: List<Video>,
    val hasConfiguredTmdbKey: Boolean,
)
