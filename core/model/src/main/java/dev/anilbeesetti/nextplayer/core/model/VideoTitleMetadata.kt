package dev.anilbeesetti.nextplayer.core.model

import java.util.Date

enum class TmdbMediaType {
    MOVIE,
    TV,
    UNKNOWN,
}

data class VideoTitleMetadata(
    val uriString: String,
    val parsedTitle: String,
    val parsedYear: Int? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val mediaType: TmdbMediaType = TmdbMediaType.UNKNOWN,
    val tmdbId: Int? = null,
    val title: String,
    val overview: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseYear: Int? = null,
    val rating: Double? = null,
    val episodeTitle: String? = null,
    val sourceModified: Long = 0L,
    val lastSyncedAt: Long = 0L,
    val syncedWithTmdbKey: Boolean = false,
) {
    val isTmdbMatched: Boolean
        get() = tmdbId != null
}

data class TitleEpisode(
    val video: Video,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
) {
    val episodeCode: String?
        get() = when {
            seasonNumber != null && episodeNumber != null ->
                "S%02dE%02d".format(
                    seasonNumber,
                    episodeNumber,
                )

            episodeNumber != null ->
                "E%02d".format(episodeNumber)

            else -> null
        }
}

data class MediaTitleGroup(
    val id: String,
    val title: String,
    val mediaType: TmdbMediaType,
    val tmdbId: Int? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val overview: String? = null,
    val releaseYear: Int? = null,
    val rating: Double? = null,
    val isTmdbMatched: Boolean = false,
    val episodes: List<TitleEpisode>,
) {
    val primaryVideo: Video
        get() = episodes.first().video

    val videos: List<Video>
        get() = episodes.map { it.video }

    val totalDuration: Long
        get() = episodes.sumOf { it.video.duration }

    val totalSize: Long
        get() = episodes.sumOf { it.video.size }

    val latestModified: Long
        get() = episodes.maxOfOrNull { it.video.dateModified } ?: 0L

    val lastPlayedAt: Date?
        get() = episodes.mapNotNull { it.video.lastPlayedAt }.maxOrNull()

    val isSeries: Boolean
        get() = mediaType == TmdbMediaType.TV || episodes.size > 1

    val playedPercentage: Float?
        get() = if (episodes.size == 1) {
            episodes.first().video.playedPercentage
        } else {
            val totalProgress = episodes.sumOf {
                (it.video.playedPercentage ?: 0f).coerceIn(
                    0f,
                    1f,
                ).toDouble()
            }
            if (totalProgress > 0.0) {
                (totalProgress / episodes.size.toDouble()).toFloat().coerceIn(
                    0f,
                    1f,
                )
            } else {
                null
            }
        }
}
