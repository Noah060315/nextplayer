package dev.anilbeesetti.nextplayer.core.data.tmdb

import dev.anilbeesetti.nextplayer.core.model.TmdbMediaType
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

data class TmdbSearchMatch(
    val tmdbId: Int,
    val mediaType: TmdbMediaType,
    val title: String,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseYear: Int?,
    val rating: Double?,
)

interface TmdbApiClient {
    suspend fun search(query: ParsedVideoQuery, apiKey: String): TmdbSearchMatch?
}

@Single(binds = [TmdbApiClient::class])
class HttpTmdbApiClient : TmdbApiClient {

    private var baseUrl: String = DEFAULT_BASE_URL

    internal constructor(baseUrl: String) : this() {
        this.baseUrl = baseUrl.trimEnd('/')
    }

    constructor()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun search(query: ParsedVideoQuery, apiKey: String): TmdbSearchMatch? =
        withContext(Dispatchers.IO) {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isEmpty() || !query.shouldQueryTmdb) return@withContext null

            val endpoint = when (query.mediaType) {
                TmdbMediaType.TV -> "search/tv"
                TmdbMediaType.MOVIE -> "search/movie"
                TmdbMediaType.UNKNOWN -> "search/multi"
            }

            val primaryMatch = executeSearch(
                endpoint = endpoint,
                query = query.title,
                year = query.year,
                expectedType = query.mediaType,
                apiKey = trimmedKey,
            )

            if (primaryMatch != null) return@withContext primaryMatch

            // If movie/tv search with a year missed, retry without year or via multi-search.
            if (query.year != null) {
                val withoutYear = executeSearch(
                    endpoint = endpoint,
                    query = query.title,
                    year = null,
                    expectedType = query.mediaType,
                    apiKey = trimmedKey,
                )
                if (withoutYear != null) return@withContext withoutYear
            }

            if (endpoint != "search/multi") {
                return@withContext executeSearch(
                    endpoint = "search/multi",
                    query = query.title,
                    year = null,
                    expectedType = TmdbMediaType.UNKNOWN,
                    apiKey = trimmedKey,
                )
            }

            null
        }

    private fun executeSearch(
        endpoint: String,
        query: String,
        year: Int?,
        expectedType: TmdbMediaType,
        apiKey: String,
    ): TmdbSearchMatch? {
        val encodedQuery = URLEncoder.encode(
            query,
            Charsets.UTF_8.name(),
        )
        val isBearerToken = apiKey.length > 40 || apiKey.startsWith("eyJ")
        val urlBuilder = StringBuilder("$baseUrl/$endpoint?query=$encodedQuery&include_adult=false")
        if (!isBearerToken) {
            urlBuilder.append("&api_key=").append(
                URLEncoder.encode(
                    apiKey,
                    Charsets.UTF_8.name(),
                ),
            )
        }
        if (year != null) {
            when (endpoint) {
                "search/movie" -> urlBuilder.append("&year=").append(year)
                "search/tv" -> urlBuilder.append("&first_air_date_year=").append(year)
            }
        }

        val connection = (URL(urlBuilder.toString()).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty(
                "Accept",
                "application/json",
            )
            if (isBearerToken) {
                setRequestProperty(
                    "Authorization",
                    "Bearer $apiKey",
                )
            }
        }

        return try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val response = json.decodeFromString<TmdbSearchResponse>(body)
            val best = response.results
                .asSequence()
                .filter { it.mediaType != "person" }
                .filter { !(it.title ?: it.name).isNullOrBlank() }
                .maxByOrNull { result ->
                    var score = (result.popularity ?: 0.0).coerceAtMost(100.0)
                    val candidateTitle = (result.title ?: result.name).orEmpty()
                    if (candidateTitle.equals(
                            query,
                            ignoreCase = true,
                        )
                    ) {
                        score += 200.0
                    }
                    if (!result.posterPath.isNullOrBlank()) score += 40.0
                    val candidateYear = (result.releaseDate ?: result.firstAirDate)
                        ?.take(4)
                        ?.toIntOrNull()
                    if (year != null && candidateYear == year) score += 120.0
                    score
                } ?: return null

            val resolvedType = when (best.mediaType?.lowercase()) {
                "tv" -> TmdbMediaType.TV

                "movie" -> TmdbMediaType.MOVIE

                else -> when (expectedType) {
                    TmdbMediaType.TV -> TmdbMediaType.TV

                    TmdbMediaType.MOVIE -> TmdbMediaType.MOVIE

                    TmdbMediaType.UNKNOWN -> if (!best.name.isNullOrBlank() &&
                        best.title.isNullOrBlank()
                    ) {
                        TmdbMediaType.TV
                    } else {
                        TmdbMediaType.MOVIE
                    }
                }
            }

            val resolvedTitle = (best.title ?: best.name)?.trim() ?: return null
            val resolvedYear = (best.releaseDate ?: best.firstAirDate)?.take(4)?.toIntOrNull()

            TmdbSearchMatch(
                tmdbId = best.id,
                mediaType = resolvedType,
                title = resolvedTitle,
                overview = best.overview?.trim()?.takeIf { it.isNotBlank() },
                posterUrl = best.posterPath?.takeIf {
                    it.isNotBlank()
                }?.let { "$POSTER_BASE_URL$it" },
                backdropUrl = best.backdropPath?.takeIf {
                    it.isNotBlank()
                }?.let { "$BACKDROP_BASE_URL$it" },
                releaseYear = resolvedYear,
                rating = best.voteAverage?.takeIf { it > 0.0 },
            )
        } catch (_: Throwable) {
            null
        } finally {
            connection.disconnect()
        }
    }

    @Serializable
    private data class TmdbSearchResponse(val results: List<TmdbSearchResult> = emptyList())

    @Serializable
    private data class TmdbSearchResult(
        val id: Int,
        @SerialName("media_type")
        val mediaType: String? = null,
        val title: String? = null,
        val name: String? = null,
        val overview: String? = null,
        @SerialName("poster_path")
        val posterPath: String? = null,
        @SerialName("backdrop_path")
        val backdropPath: String? = null,
        @SerialName("release_date")
        val releaseDate: String? = null,
        @SerialName("first_air_date")
        val firstAirDate: String? = null,
        @SerialName("vote_average")
        val voteAverage: Double? = null,
        val popularity: Double? = null,
    )

    companion object {
        const val DEFAULT_BASE_URL = "https://api.themoviedb.org/3"

        // Compact poster size (w342) keeps network & memory footprint light on mobile and TV.
        const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w342"
        const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w780"
        private const val CONNECT_TIMEOUT_MS = 6_000
        private const val READ_TIMEOUT_MS = 6_000
    }
}
