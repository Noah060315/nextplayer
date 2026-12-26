package dev.anilbeesetti.nextplayer.core.data.tmdb

import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoMetadataParserTest {

    @Test
    fun parsesMovieFilenameWithYearAndReleaseTags() {
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = "Avengers.Endgame.2019.2160p.BluRay.x265.HEVC.mkv",
            filePath = "/storage/emulated/0/Movies/" +
                "Avengers.Endgame.2019.2160p.BluRay.x265.HEVC.mkv",
        )

        assertEquals(
            "Avengers Endgame",
            parsed.title,
        )
        assertEquals(
            2019,
            parsed.year,
        )
        assertEquals(
            TmdbMediaType.MOVIE,
            parsed.mediaType,
        )
        assertNull(parsed.seasonNumber)
        assertNull(parsed.episodeNumber)
        assertTrue(parsed.shouldQueryTmdb)
    }

    @Test
    fun parsesTvEpisodeWithSeasonAndEpisodeCodes() {
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = "Breaking.Bad.S02E09.4.Days.Out.1080p.WEB-DL.mkv",
            filePath = "/storage/emulated/0/Shows/Breaking Bad/" +
                "Breaking.Bad.S02E09.4.Days.Out.1080p.WEB-DL.mkv",
        )

        assertEquals(
            "Breaking Bad",
            parsed.title,
        )
        assertEquals(
            2,
            parsed.seasonNumber,
        )
        assertEquals(
            9,
            parsed.episodeNumber,
        )
        assertEquals(
            TmdbMediaType.TV,
            parsed.mediaType,
        )
        assertTrue(parsed.shouldQueryTmdb)
    }

    @Test
    fun fallsBackToParentAndGrandparentFoldersForGenericEpisodeNames() {
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = "E03.mkv",
            filePath = "/storage/emulated/0/TV/Severance/Season 1/E03.mkv",
        )

        assertEquals(
            "Severance",
            parsed.title,
        )
        assertEquals(
            1,
            parsed.seasonNumber,
        )
        assertEquals(
            3,
            parsed.episodeNumber,
        )
        assertEquals(
            TmdbMediaType.TV,
            parsed.mediaType,
        )
        assertTrue(parsed.shouldQueryTmdb)
    }

    @Test
    fun prefersEmbeddedContainerTitleAndYearMetadata() {
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = "movie_rip_01.mp4",
            filePath = "/storage/emulated/0/Download/movie_rip_01.mp4",
            embedded = EmbeddedFileMetadata(
                title = "Interstellar",
                year = 2014,
            ),
        )

        assertEquals(
            "Interstellar",
            parsed.title,
        )
        assertEquals(
            2014,
            parsed.year,
        )
        assertEquals(
            TmdbMediaType.MOVIE,
            parsed.mediaType,
        )
        assertTrue(parsed.shouldQueryTmdb)
    }

    @Test
    fun skipsTmdbLookupForPersonalCameraRecordings() {
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = "VID_20260412_183045.mp4",
            filePath = "/storage/emulated/0/DCIM/Camera/VID_20260412_183045.mp4",
        )

        assertEquals(
            TmdbMediaType.UNKNOWN,
            parsed.mediaType,
        )
        assertFalse(parsed.shouldQueryTmdb)
    }

    @Test
    fun stripsSitePrefixAndLanguageTagsAndIgnoresSpamEmbeddedMetadata() {
        val fileName = "www.1TamilMV.com - Leo (2023) Tamil TRUE WEB-DL 1080p ESub.mkv"
        val parsed = VideoMetadataParser.parse(
            fileNameWithExtension = fileName,
            filePath = "/storage/emulated/0/Download/$fileName",
            embedded = EmbeddedFileMetadata(
                title = "Downloaded from www.1TamilMV.com - Encoded by YTS",
            ),
        )

        assertEquals(
            "Leo",
            parsed.title,
        )
        assertEquals(
            2023,
            parsed.year,
        )
        assertEquals(
            TmdbMediaType.MOVIE,
            parsed.mediaType,
        )
        assertTrue(parsed.shouldQueryTmdb)
    }
}
