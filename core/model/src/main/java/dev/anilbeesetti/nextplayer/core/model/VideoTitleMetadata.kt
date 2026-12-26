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

    fun cleanDisplayTitle(showTitle: String): String {
        episodeTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }

        var cleaned = video.displayName
            .replace(
                Regex("""[\._]+"""),
                " ",
            )
            .replace(
                Regex("""\s+"""),
                " ",
            )
            .trim()

        val trimmedShow = showTitle.trim()
        if (trimmedShow.isNotEmpty()) {
            val showPrefix = Regex(
                """^${Regex.escape(trimmedShow)}(?:\s*\(?\d{4}\)?)?(?:\s*[-•|:]\s*|\s+)""",
                RegexOption.IGNORE_CASE,
            )
            cleaned = cleaned.replaceFirst(
                showPrefix,
                "",
            ).trim()
        }

        // Remove leading standalone release year after show stripping.
        cleaned = cleaned.replaceFirst(
            Regex("""^\(?(?:19|20)\d{2}\)?(?:\s*[-•|:]\s*|\s+)"""),
            "",
        ).trim()

        // Remove leading or inline season/episode codes so they aren't duplicated beside the badge.
        cleaned = cleaned.replace(
            Regex(
                """(?:^|[\s\-•|:]+)(?:S\d{1,2}\s*E\d{1,3}|\d{1,2}x\d{1,3}|Episode\s*\d{1,3}|Ep\.?\s*\d{1,3})(?=[\s\-•|:]|$)""",
                RegexOption.IGNORE_CASE,
            ),
            " ",
        ).trim()

        // Strip trailing release quality/codec tags only from the tail of the string.
        cleaned = cleaned.replace(
            Regex(
                """(?:\s*[-•|:\[\(]\s*|\s+)(?:(?:480|576|720|1080|1440|2160)p|4K|UHD|HDR10\+?|HDR|DV|DoVi|WEB[- ]?DL|WEBRip|BluRay|BDRip|BRRip|HDTV|x26[45]|h\.?26[45]|HEVC|AVC|AV1|AAC|DDP?\s*5\.1|AC3|EAC3|10bit|ESub|HC).*$""",
                RegexOption.IGNORE_CASE,
            ),
            "",
        ).trim()

        cleaned = cleaned
            .trimStart(
                '-',
                '–',
                '—',
                '•',
                '|',
                ':',
                '.',
                ' ',
            )
            .trimEnd(
                '-',
                '–',
                '—',
                '•',
                '|',
                ':',
                '.',
                ' ',
            )
            .replace(
                Regex("""\s+"""),
                " ",
            )

        return cleaned.ifBlank {
            episodeNumber?.let { "Episode $it" }
                ?: episodeCode
                ?: video.displayName
        }
    }
}

data class TitleSeason(val seasonNumber: Int?, val episodes: List<TitleEpisode>) {
    val videos: List<Video>
        get() = episodes.map { it.video }

    val playedPercentage: Float?
        get() = averageEpisodeProgress(episodes)

    val isWatched: Boolean
        get() = episodes.isNotEmpty() && episodes.all { it.video.isWatched }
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

    val seasons: List<TitleSeason>
        get() = episodes
            .groupBy { it.seasonNumber }
            .entries
            .sortedBy { it.key ?: Int.MAX_VALUE }
            .map { (seasonNumber, seasonEpisodes) ->
                TitleSeason(
                    seasonNumber = seasonNumber,
                    episodes = seasonEpisodes.sortedWith(
                        compareBy<TitleEpisode>(
                            { it.episodeNumber ?: Int.MAX_VALUE },
                            { it.video.displayName.lowercase() },
                        ),
                    ),
                )
            }

    val distinctSeasonCount: Int
        get() = seasons.count { it.seasonNumber != null }

    val isWatched: Boolean
        get() = episodes.isNotEmpty() && episodes.all { it.video.isWatched }

    val playedPercentage: Float?
        get() = if (episodes.size == 1) {
            episodes.first().video.playedPercentage
        } else {
            averageEpisodeProgress(episodes)
        }
}

private fun averageEpisodeProgress(episodes: List<TitleEpisode>): Float? {
    if (episodes.isEmpty()) return null
    val totalProgress = episodes.sumOf {
        (it.video.playedPercentage ?: 0f).coerceIn(
            0f,
            1f,
        ).toDouble()
    }
    return if (totalProgress > 0.0) {
        (totalProgress / episodes.size.toDouble()).toFloat().coerceIn(
            0f,
            1f,
        )
    } else {
        null
    }
}
