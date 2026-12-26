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
 * filename, and parent folder structure while filtering out release tags, site watermarks,
 * encoder junk, and personal camera recordings.
 */
object VideoMetadataParser {

    private val EPISODE_PATTERNS = listOf(
        // S01E02, s1.e02, S01 E02, S01-E02
        Regex("""(?i)\bS(\d{1,2})[\s._-]*E(\d{1,3})\b"""),
        // 1x02, 01x12
        Regex("""(?i)\b(\d{1,2})x(\d{1,3})\b"""),
        // Season 1 Episode 2
        Regex("""(?i)\bSeason[\s._-]*(\d{1,2})[\s._-]*Episode[\s._-]*(\d{1,3})\b"""),
    )

    private val EPISODE_ONLY_PATTERN = Regex(
        """(?i)(?:^|[\s._-])(?:Ep(?:isode)?[\s._-]*(\d{1,3})|E(\d{2,3}))\b""",
    )
    private val SEASON_FOLDER_PATTERN = Regex("""(?i)^(?:Season|S)[\s._-]*(\d{1,2})$""")
    private val YEAR_PATTERN = Regex("""(?:^|[\s.(\[_-])((?:19|20)\d{2})(?:$|[\s.)\]_-])""")
    private val BRACKETED_TAGS = Regex("""\[[^\]]*\]|\{[^}]*\}""")
    private val LEADING_SITE_PREFIX = Regex(
        """(?i)^(?:www\.[a-z0-9.-]+\.[a-z]{2,}|@[a-z0-9_.-]+|[a-z0-9-]+\.(?:com|net|org|in|mx|me|to|cc|tv|xyz|info|club|live|site|pro|vip|ws))\s*[-–—_:|\s]+""",
    )
    private val INLINE_URL_OR_HANDLE = Regex(
        """(?i)(?:https?://\S+|www\.[a-z0-9.-]+\.[a-z]{2,}|@[a-z0-9_.-]+)""",
    )
    private val RELEASE_CUTOFF_PATTERN = Regex(
        """(?i)\b(?:2160p|1080p|720p|480p|360p|240p|4k|8k|uhd|fhd|hd|hdr|hdr10|hdr10plus|""" +
            """dv|dolby[\s._-]*vision|bluray|blu[\s._-]*ray|bdrip|brrip|web[\s._-]*dl|""" +
            """webrip|web[\s._-]*hd|hdrip|dvdrip|dvdscr|hdtv|hdcam|camrip|hdtc|hdts|""" +
            """predvd|telesync|remux|proper|repack|extended|unrated|theatrical|imax|""" +
            """uncut|directors[\s._-]*cut|x264|x265|h[\s._-]*264|h[\s._-]*265|hevc|av1|""" +
            """xvid|divx|10bit|8bit|aac|ac3|eac3|ddp\d*(?:\.\d)?|dd\d(?:\.\d)?|5\.1|7\.1|""" +
            """6ch|2ch|dts|atmos|truehd|flac|mp3|dual[\s._-]*audio|multi[\s._-]*audio|""" +
            """esub|esubs|msub|msubs|hcsub|subbed|dubbed|nf|amzn|dsnp|atvp|hmax|""" +
            """yify|yts|rarbg|psa|pahe|galaxyrg|tgx|evo|sparks|fgt|ntb|playweb|""" +
            """complete|season[\s._-]*\d+|hindi|tamil|telugu|malayalam|kannada|english|""" +
            """bengali|marathi|punjabi|korean|japanese|spanish|french|german|italian|""" +
            """org[\s._-]*audio)\b.*""",
    )
    private val EMBEDDED_SPAM_PATTERN = Regex(
        """(?i)(?:https?://|www\.|\.(?:com|net|org|mx|in|me|to|xyz|cc|tv)\b|""" +
            """@[a-z0-9_]+|telegram|yts|yify|rarbg|tamilmv|movierulz|katmovie|vegamovies|""" +
            """filmyzilla|mp4moviez|encoded\s+by|ripped\s+by|muxed\s+by|downloaded\s+from|""" +
            """lavf\d|ffmpeg|handbrake|mkvmerge|title\s*\d+|track\s*\d+|chapter\s*\d+|""" +
            """video\s*\d*$|sample$)""",
    )
    private val PERSONAL_CLIP_PATTERN = Regex(
        """(?i)^(?:VID|IMG|PXL|MOV|MVI|DSC|DCIM|DJI|GOPR|GX\d|GP\d|FB_VID|WA_VID|""" +
            """Screen[_\s-]*Recording|Screenrecord|SVID|InShot|CapCut|VN\d|KineMaster|""" +
            """WhatsApp[\s._-]*Video|Snapchat|TikTok|Instagram|Recording|Camera|""" +
            """V_\d{8}|\d{8}[_-]\d{6})[\s._-]?\d*.*""",
    )
    private val GENERIC_FILENAME_PATTERN = Regex(
        """(?i)^(?:video|movie|film|clip|episode|ep|part|disc|cd|sample|output|export|""" +
            """download|trimmed|edited|new[\s._-]*video|untitled|""" +
            """S\d{1,2}E\d{1,3}|E\d{1,3}|\d{1,4})$""",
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
        "telegram",
        "telegram video",
        "whatsapp",
        "whatsapp video",
        "screenrecords",
        "screen recordings",
        "screenshots",
        "documents",
        "adm",
        "1dm",
        "torrents",
        "torrent",
    )

    fun parse(
        fileNameWithExtension: String,
        filePath: String,
        embedded: EmbeddedFileMetadata = EmbeddedFileMetadata(),
    ): ParsedVideoQuery {
        val rawStem = fileNameWithExtension.substringBeforeLast('.').trim()
        val usableEmbeddedTitle = embedded.title
            ?.trim()
            ?.takeIf {
                !EMBEDDED_SPAM_PATTERN.containsMatchIn(it) &&
                    !PERSONAL_CLIP_PATTERN.matches(it)
            }
        val usableEmbeddedAlbum = embedded.album
            ?.trim()
            ?.takeIf { !EMBEDDED_SPAM_PATTERN.containsMatchIn(it) }

        val isPersonalClip = PERSONAL_CLIP_PATTERN.matches(rawStem) &&
            usableEmbeddedTitle.isNullOrBlank()

        val parentFile = filePath.takeIf { it.isNotBlank() }?.let { File(it).parentFile }
        val parentName = parentFile?.name?.trim().orEmpty()
        val grandParentName = parentFile?.parentFile?.name?.trim().orEmpty()

        // Detect season / episode from filename and folder names.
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
                episode = (epOnly.groupValues[1].ifBlank { epOnly.groupValues[2] }).toIntOrNull()
                episodeMatchStart = epOnly.range.first
            }
        }

        val folderSeason = SEASON_FOLDER_PATTERN.find(
            parentName,
        )?.groupValues?.get(1)?.toIntOrNull()
        if (season == null && folderSeason != null) {
            season = folderSeason
        }

        val embeddedAlbumClean = usableEmbeddedAlbum?.let(::cleanRawTitle)?.takeIf {
            it.isMeaningful()
        }
        val embeddedTitleClean = usableEmbeddedTitle?.let(::cleanRawTitle)?.takeIf {
            it.isMeaningful()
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
        val resolvedYear = yearFromFilename ?: yearFromFolder ?: embedded.year

        val isTv = season != null || episode != null
        val filenameIsUsable = filenameClean.isMeaningful() &&
            !GENERIC_FILENAME_PATTERN.matches(filenameClean)

        // Prefer cleaned filename when it is specific and structured (most accurate for downloads),
        // falling back to clean embedded metadata when filename is generic or sparse.
        val chosenTitle = when {
            isTv && filenameIsUsable -> filenameClean

            isTv && embeddedAlbumClean != null -> embeddedAlbumClean

            isTv && folderClean != null -> folderClean

            !isTv && filenameIsUsable && yearFromFilename != null -> filenameClean

            !isTv && embeddedTitleClean != null -> embeddedTitleClean

            filenameIsUsable -> filenameClean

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
            resolvedYear != null || embeddedTitleClean != null -> TmdbMediaType.MOVIE
            else -> TmdbMediaType.UNKNOWN
        }

        val shouldQuery = !isPersonalClip &&
            chosenTitle.length >= 2 &&
            chosenTitle.count { it.isLetter() } >= 2 &&
            !GENERIC_FILENAME_PATTERN.matches(chosenTitle)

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
        .filter { it in 1920..2035 }
        .lastOrNull()

    private fun cleanRawTitle(raw: String): String {
        var cleaned = raw
            .replace(
                BRACKETED_TAGS,
                " ",
            )
            .replace(
                LEADING_SITE_PREFIX,
                "",
            )
            .replace(
                INLINE_URL_OR_HANDLE,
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
                Regex("""^[\s\-–—:|]+"""),
                "",
            )
            .replace(
                Regex("""[\s\-–—:|]+$"""),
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
        length >= 2 && count { it.isLetter() } >= 2 && !GENERIC_FILENAME_PATTERN.matches(this)
}
