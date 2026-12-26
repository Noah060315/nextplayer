package dev.anilbeesetti.nextplayer.core.data.tmdb

import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import java.io.File

data class ParsedVideoQuery(
    val title: String,
    val year: Int? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val mediaType: TmdbMediaType = TmdbMediaType.UNKNOWN,
    val shouldQueryTmdb: Boolean = true,
)

/**
 * Extracts a clean movie or TV show search query from embedded container metadata,
 * filename, and parent folder structure.
 */
object VideoMetadataParser {

    private val EPISODE_PATTERNS = listOf(
        // S01E02, s1.e02, S01 E02
        Regex("""(?i)\bS(\d{1,2})[\s._-]*E(\d{1,3})\b"""),
        // 1x02, 01x12
        Regex("""(?i)\b(\d{1,2})x(\d{1,3})\b"""),
        // Season 1 Episode 2
        Regex("""(?i)\bSeason[\s._-]*(\d{1,2})[\s._-]*Episode[\s._-]*(\d{1,3})\b"""),
    )

    private val EPISODE_ONLY_PATTERN = Regex("""(?i)\b(?:E|Ep|Episode)[\s._-]*(\d{1,3})\b""")
    private val SEASON_FOLDER_PATTERN = Regex("""(?i)^(?:Season|S)[\s._-]*(\d{1,2})$""")
    private val YEAR_PATTERN = Regex("""(?:^|[\s.(\[_-])((?:19|20)\d{2})(?:$|[\s.)\]_-])""")
    private val BRACKETED_TAGS = Regex("""\[[^\]]*\]|\{[^}]*\}""")
    private val RELEASE_CUTOFF_PATTERN = Regex(
        """(?i)\b(?:2160p|1080p|720p|480p|360p|4k|8k|uhd|fhd|hd|hdr|hdr10|hdr10plus|dv|""" +
            """dolby[\s._-]*vision|bluray|blu[\s._-]*ray|bdrip|brrip|web[\s._-]*dl|webrip|""" +
            """hdrip|dvdrip|hdtv|cam|ts|remux|proper|repack|extended|unrated|""" +
            """directors[\s._-]*cut|x264|x265|h[\s._-]*264|h[\s._-]*265|hevc|av1|xvid|divx|""" +
            """10bit|8bit|aac|ac3|eac3|dts|atmos|truehd|flac|mp3|dual[\s._-]*audio|multi|""" +
            """subbed|dubbed|yify|yts|rarbg)\b.*""",
    )
    private val PERSONAL_CLIP_PATTERN = Regex(
        """(?i)^(?:VID|IMG|PXL|MOV|MVI|DSC|DCIM|Screen[_\s-]*Recording|Screenrecord|""" +
            """WhatsApp[\s._-]*Video|Snapchat|TikTok|Instagram|Recording|Camera)[\s._-]?\d+.*""",
    )
    private val GENERIC_FILENAME_PATTERN = Regex(
        """(?i)^(?:video|movie|film|clip|episode|ep|part|disc|cd|sample|output|export|""" +
            """S\d{1,2}E\d{1,3}|E\d{1,3}|\d{1,3})$""",
    )
    private val GENERIC_FOLDERS = setOf(
        "0",
        "emulated",
        "storage",
        "movies",
        "movie",
        "videos",
        "video",
        "downloads",
        "download",
        "tv",
        "tv shows",
        "shows",
        "series",
        "anime",
        "media",
        "dcim",
        "camera",
        "films",
        "cinema",
        "internal storage",
        "sdcard",
    )

    fun parse(
        fileNameWithExtension: String,
        filePath: String,
        embedded: EmbeddedFileMetadata = EmbeddedFileMetadata(),
    ): ParsedVideoQuery {
        val rawStem = fileNameWithExtension.substringBeforeLast('.').trim()
        val isPersonalClip = PERSONAL_CLIP_PATTERN.matches(rawStem) &&
            embedded.title.isNullOrBlank()

        val parentFile = filePath.takeIf { it.isNotBlank() }?.let { File(it).parentFile }
        val parentName = parentFile?.name?.trim().orEmpty()
        val grandParentName = parentFile?.parentFile?.name?.trim().orEmpty()

        // Detect season / episode from embedded title, filename, and folder names.
        var season: Int? = null
        var episode: Int? = null
        var episodeMatchStart = -1

        for (pattern in EPISODE_PATTERNS) {
            val match = pattern.find(rawStem)
            if (match != null) {
                season = match.groupValues[1].toIntOrNull()
                episode = match.groupValues[2].toIntOrNull()
                episodeMatchStart = match.range.first
                break
            }
        }

        if (episode == null) {
            val epOnly = EPISODE_ONLY_PATTERN.find(rawStem)
            if (epOnly != null) {
                episode = epOnly.groupValues[1].toIntOrNull()
                episodeMatchStart = epOnly.range.first
            }
        }

        val folderSeason = SEASON_FOLDER_PATTERN.find(
            parentName,
        )?.groupValues?.get(1)?.toIntOrNull()
        if (season == null && folderSeason != null) {
            season = folderSeason
        }

        // Determine candidate title source:
        // 1) Meaningful embedded album (for TV series) or embedded title (for movies)
        // 2) Prefix before SxxExx in filename
        // 3) Cleaned filename (or parent/grandparent folder if filename is generic)
        val embeddedAlbumClean = embedded.album?.let(::cleanRawTitle)?.takeIf { it.isMeaningful() }
        val embeddedTitleClean = embedded.title?.let(::cleanRawTitle)?.takeIf {
            it.isMeaningful() && !PERSONAL_CLIP_PATTERN.matches(it)
        }

        val filenameTitleSource = if (episodeMatchStart > 0) {
            rawStem.substring(
                0,
                episodeMatchStart,
            )
        } else {
            rawStem
        }
        val filenameClean = cleanRawTitle(filenameTitleSource)

        val folderCandidate = when {
            folderSeason != null -> grandParentName
            else -> parentName
        }.takeIf { it.isNotBlank() && it.lowercase() !in GENERIC_FOLDERS }
        val folderClean = folderCandidate?.let(::cleanRawTitle)?.takeIf { it.isMeaningful() }

        val yearFromFilename = extractYear(rawStem)
        val yearFromFolder = folderCandidate?.let(::extractYear)
        val resolvedYear = embedded.year ?: yearFromFilename ?: yearFromFolder

        val isTv = season != null || episode != null
        val chosenTitle = when {
            isTv && embeddedAlbumClean != null -> embeddedAlbumClean

            isTv && filenameClean.isMeaningful() && !GENERIC_FILENAME_PATTERN.matches(
                filenameClean,
            ) ->
                filenameClean

            isTv && folderClean != null -> folderClean

            !isTv && embeddedTitleClean != null -> embeddedTitleClean

            filenameClean.isMeaningful() && !GENERIC_FILENAME_PATTERN.matches(filenameClean) ->
                filenameClean

            folderClean != null -> folderClean

            else -> rawStem.replace(
                '_',
                ' ',
            ).replace(
                '.',
                ' ',
            ).trim().ifBlank {
                fileNameWithExtension
            }
        }

        val mediaType = when {
            isPersonalClip -> TmdbMediaType.UNKNOWN
            isTv -> TmdbMediaType.TV
            resolvedYear != null || !embedded.title.isNullOrBlank() -> TmdbMediaType.MOVIE
            else -> TmdbMediaType.UNKNOWN
        }

        val shouldQuery = !isPersonalClip &&
            chosenTitle.length >= 2 &&
            chosenTitle.any { it.isLetter() }

        return ParsedVideoQuery(
            title = chosenTitle,
            year = resolvedYear,
            seasonNumber = season,
            episodeNumber = episode,
            mediaType = mediaType,
            shouldQueryTmdb = shouldQuery,
        )
    }

    private fun extractYear(text: String): Int? = YEAR_PATTERN.findAll(text)
        .mapNotNull { it.groupValues[1].toIntOrNull() }
        .filter { it in 1900..2099 }
        .lastOrNull()

    private fun cleanRawTitle(raw: String): String {
        var cleaned = raw
            .replace(
                BRACKETED_TAGS,
                " ",
            )
            .replace(
                RELEASE_CUTOFF_PATTERN,
                " ",
            )

        // Remove year and everything after it if it sits in parentheses or trailing release text.
        val yearMatch = YEAR_PATTERN.find(cleaned)
        if (yearMatch != null && yearMatch.range.first > 1) {
            cleaned = cleaned.substring(
                0,
                yearMatch.range.first,
            )
        }

        cleaned = cleaned
            .replace(
                '.',
                ' ',
            )
            .replace(
                '_',
                ' ',
            )
            .replace(
                Regex("""\s*-\s*$"""),
                "",
            )
            .replace(
                Regex("""[()]+"""),
                " ",
            )
            .replace(
                Regex("""\s+"""),
                " ",
            )
            .trim()

        return cleaned
    }

    private fun String.isMeaningful(): Boolean =
        length >= 2 && any { it.isLetter() } && !GENERIC_FILENAME_PATTERN.matches(this)
}
