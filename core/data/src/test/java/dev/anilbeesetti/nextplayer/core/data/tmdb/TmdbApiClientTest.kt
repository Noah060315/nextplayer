package dev.anilbeesetti.nextplayer.core.data.tmdb

import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TmdbApiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: HttpTmdbApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = HttpTmdbApiClient().apply {
            baseUrl = server.url("/3").toString().trimEnd('/')
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun searchesMovieWithV3ApiKeyAndParsesBestMatch() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "results": [
                        {
                          "id": 299534,
                          "title": "Avengers: Endgame",
                          "overview": "After the devastating events of Infinity War.",
                          "poster_path": "/or06FN3Dka5tukK1e9sl16pB3iy.jpg",
                          "backdrop_path": "/7RyHsO4yDXtBv1zUU3mTpHeQ0d5.jpg",
                          "release_date": "2019-04-24",
                          "vote_average": 8.3,
                          "popularity": 95.0
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )

        val match = client.search(
            query = ParsedVideoQuery(
                title = "Avengers Endgame",
                year = 2019,
                mediaType = TmdbMediaType.MOVIE,
            ),
            apiKey = "test-v3-key",
        )

        assertNotNull(match)
        assertEquals(
            299534,
            match!!.tmdbId,
        )
        assertEquals(
            TmdbMediaType.MOVIE,
            match.mediaType,
        )
        assertEquals(
            "Avengers: Endgame",
            match.title,
        )
        assertEquals(
            2019,
            match.releaseYear,
        )
        assertEquals(
            "${HttpTmdbApiClient.POSTER_BASE_URL}/or06FN3Dka5tukK1e9sl16pB3iy.jpg",
            match.posterUrl,
        )
        val request = server.takeRequest()
        assertTrue(request.path!!.contains("/3/search/movie"))
        assertTrue(request.path!!.contains("api_key=test-v3-key"))
        assertTrue(request.path!!.contains("year=2019"))
    }

    @Test
    fun sendsBearerHeaderForV4ReadAccessToken() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "results": [
                        {
                          "id": 1396,
                          "name": "Breaking Bad",
                          "poster_path": "/ggFHVNu6YYI5L9pCfOacjizRGt.jpg",
                          "first_air_date": "2008-01-20",
                          "vote_average": 8.9
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )

        val bearerToken = "eyJhbGciOiJIUzI1NiJ9.example-token-payload-for-tmdb-v4"
        val match = client.search(
            query = ParsedVideoQuery(
                title = "Breaking Bad",
                seasonNumber = 1,
                episodeNumber = 1,
                mediaType = TmdbMediaType.TV,
            ),
            apiKey = bearerToken,
        )

        assertNotNull(match)
        assertEquals(
            1396,
            match!!.tmdbId,
        )
        assertEquals(
            TmdbMediaType.TV,
            match.mediaType,
        )
        val request = server.takeRequest()
        assertEquals(
            "Bearer $bearerToken",
            request.getHeader("Authorization"),
        )
        assertTrue(request.path!!.contains("/3/search/tv"))
    }

    @Test
    fun returnsNullWhenApiKeyIsBlank() = runTest {
        val match = client.search(
            query = ParsedVideoQuery(
                title = "Inception",
                year = 2010,
                mediaType = TmdbMediaType.MOVIE,
            ),
            apiKey = "   ",
        )
        assertNull(match)
    }

    @Test
    fun rejectsUnrelatedPopularResultInsteadOfReturningWrongTitle() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "results": [
                        {
                          "id": 999,
                          "title": "Completely Unrelated Blockbuster",
                          "poster_path": "/wrong.jpg",
                          "release_date": "2024-05-01",
                          "vote_average": 8.5,
                          "popularity": 500.0
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )

        val match = client.search(
            query = ParsedVideoQuery(
                title = "My Family Birthday Trip",
                mediaType = TmdbMediaType.UNKNOWN,
            ),
            apiKey = "test-v3-key",
        )

        assertNull(match)
    }
}
