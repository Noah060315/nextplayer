package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.LocalTopLevelFabSetter
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabState
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MediaPickerScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rootResumeFabUsesAutomaticPlaylistInEveryViewMode() {
        assertResumeFabUsesAutomaticPlaylist(folderName = null)
    }

    @Test
    fun folderResumeFabUsesAutomaticPlaylistInEveryViewMode() {
        assertResumeFabUsesAutomaticPlaylist(folderName = "Movies")
    }

    private fun assertResumeFabUsesAutomaticPlaylist(folderName: String?) {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val actions = mutableListOf<MediaPickerAction>()
        val video = Video.sample.copy(uriString = "content://media/external/video/media/2")
        var viewMode by mutableStateOf(MediaViewMode.FOLDERS)
        var rootFab: TopLevelFabState? = null
        val setFab: (String, TopLevelFabState?) -> Unit = { _, fab -> rootFab = fab }
        composeRule.setContent {
            CompositionLocalProvider(value = LocalTopLevelFabSetter provides setFab) {
                NextPlayerTheme {
                    MediaPickerScreenContent(
                        state = MediaPickerUiState(
                            folderName = folderName,
                            recentlyPlayedVideo = video,
                            preferences = ApplicationPreferences(mediaViewMode = viewMode),
                            mediaDataState = DataState.Success(
                                value = MediaHolder(
                                    videos = if (folderName == null &&
                                        viewMode != MediaViewMode.VIDEOS
                                    ) {
                                        emptyList()
                                    } else {
                                        listOf(
                                            Video.sample.copy(
                                                uriString =
                                                    "content://media/external/video/media/1",
                                            ),
                                            video,
                                        )
                                    },
                                    folders = listOf(
                                        element = Folder(
                                            name = "Movies",
                                            path = "/Movies",
                                            dateModified = 0,
                                        ),
                                    ),
                                ),
                            ),
                        ),
                        onAction = actions::add,
                    )
                }
            }
        }

        for (mode in MediaViewMode.entries) {
            composeRule.runOnIdle {
                viewMode = mode
                actions.clear()
            }
            if (folderName == null) {
                composeRule.runOnIdle { checkNotNull(value = rootFab).onClick() }
            } else {
                composeRule.onNodeWithContentDescription(label = "Play").performClick()
            }
            // A single-video launch lets the player build the sorted queue; an explicit
            // one-item PlaySelectedItems queue disables that behavior.
            composeRule.runOnIdle {
                assertEquals(
                    "Resume in $mode",
                    listOf(MediaPickerAction.OnPlayVideo(video.uriString.toUri())),
                    actions,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television")
    fun tvFolderFabUpReturnsToTheVideoInsteadOfSettings() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        shadowOf(application.packageManager).setSystemFeature(
            PackageManager.FEATURE_LEANBACK,
            true,
        )
        val video = Video.sample.copy(
            nameWithExtension = "Clip.mp4",
            uriString = "content://video/1",
        )
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = "Movies",
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                videos = listOf(element = video),
                                folders = emptyList(),
                            ),
                        ),
                    ),
                )
            }
        }

        composeRule.onNodeWithText(text = "Clip").requestFocus()
        composeRule.onNodeWithContentDescription(label = "Play").requestFocus()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithText(text = "Clip").assertIsFocused()
    }

    @Test
    fun loadingWithoutStoragePermissionShowsPermissionMessage() {
        val permissionMessage = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(R.string.permission_not_granted)

        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(folderName = null),
                )
            }
        }

        composeRule.onNodeWithText(text = permissionMessage).assertIsDisplayed()
    }

    @Test
    fun grantingStoragePermissionFromSettingsStartsMediaCollection() {
        val actions = mutableListOf<MediaPickerAction>()
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(folderName = null),
                    onAction = actions::add,
                )
            }
        }
        composeRule.waitForIdle()

        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        assertTrue(MediaPickerAction.OnPermissionAccepted in actions)
    }

    @Test
    fun choosingPlaylistDispatchesActionAndExitsSelectionMode() {
        val actions = mutableListOf<MediaPickerAction>()
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        var showPlaylistDialog by mutableStateOf(value = false)
        val video = Video.sample.copy(
            nameWithExtension = "Video.mp4",
            uriString = "content://video/1",
        )
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = null,
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                folders = emptyList(),
                                videos = listOf(element = video),
                            ),
                        ),
                        playlists = listOf(
                            element = PlaylistSummary(
                                id = 7,
                                name = "Movies",
                                type = PlaylistType.LOCAL,
                                itemCount = 2,
                                lastRefreshedAt = null,
                            ),
                        ),
                        addToPlaylistState = AddToPlaylistState(
                            isVisible = showPlaylistDialog,
                            hasVideos = true,
                        ),
                    ),
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText(text = "Video").performTouchInput { longClick() }
        composeRule.onNodeWithText(text = "1 / 1 Selected").assertIsDisplayed()
        composeRule.runOnIdle { showPlaylistDialog = true }

        composeRule.onNodeWithText(text = "Choose a playlist").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Create new playlist").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Movies").performClick()

        assertTrue(MediaPickerAction.AddSelectionToPlaylist(playlistId = 7) in actions)
        composeRule.runOnIdle { showPlaylistDialog = false }
        composeRule.onNodeWithText(text = "1 / 1 Selected").assertDoesNotExist()
    }

    @Test
    fun titlesHomeViewDisplaysMatchedTitlesAndPlaysMovieOnTap() {
        val actions = mutableListOf<MediaPickerAction>()
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)

        val movieVideo = Video.sample.copy(
            id = 10,
            uriString = "content://media/external/video/media/10",
            nameWithExtension = "Inception.2010.1080p.mkv",
        )
        val ep1 = Video.sample.copy(
            id = 11,
            uriString = "content://media/external/video/media/11",
            nameWithExtension = "Breaking.Bad.S01E01.mkv",
        )
        val ep2 = Video.sample.copy(
            id = 12,
            uriString = "content://media/external/video/media/12",
            nameWithExtension = "Breaking.Bad.S01E02.mkv",
        )

        val movieGroup = dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup(
            id = "tmdb:movie:27205",
            title = "Inception",
            mediaType = dev.anilbeesetti.nextplayer.core.model.TmdbMediaType.MOVIE,
            tmdbId = 27205,
            releaseYear = 2010,
            rating = 8.4,
            isTmdbMatched = true,
            episodes = listOf(
                dev.anilbeesetti.nextplayer.core.model.TitleEpisode(video = movieVideo),
            ),
        )
        val seriesGroup = dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup(
            id = "tmdb:tv:1396",
            title = "Breaking Bad",
            mediaType = dev.anilbeesetti.nextplayer.core.model.TmdbMediaType.TV,
            tmdbId = 1396,
            releaseYear = 2008,
            rating = 8.9,
            isTmdbMatched = true,
            episodes = listOf(
                dev.anilbeesetti.nextplayer.core.model.TitleEpisode(
                    video = ep1,
                    seasonNumber = 1,
                    episodeNumber = 1,
                    episodeTitle = "Pilot",
                ),
                dev.anilbeesetti.nextplayer.core.model.TitleEpisode(
                    video = ep2,
                    seasonNumber = 1,
                    episodeNumber = 2,
                    episodeTitle = "Cat's in the Bag",
                ),
            ),
        )

        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = null,
                        preferences = ApplicationPreferences(mediaViewMode = MediaViewMode.TITLES),
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                folders = emptyList(),
                                videos = listOf(
                                    movieVideo,
                                    ep1,
                                    ep2,
                                ),
                            ),
                        ),
                        titleGroups = listOf(
                            movieGroup,
                            seriesGroup,
                        ),
                        hasConfiguredTmdbKey = true,
                    ),
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText(text = "Inception").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Breaking Bad").assertIsDisplayed()

        composeRule.onNodeWithText(text = "Inception").performClick()
        assertTrue(MediaPickerAction.OnPlayVideo(movieVideo.uriString.toUri()) in actions)

        composeRule.onNodeWithText(text = "Breaking Bad").performClick()
        composeRule.onNodeWithText(text = "E01").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Pilot").assertIsDisplayed()
        composeRule.onNodeWithText(text = "E02").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Cat's in the Bag").assertIsDisplayed()
    }

    @Test
    fun multiSeasonSeriesSeparatesSeasonsWithFilterChipsAndLongPressEpisodeActions() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val actions = mutableListOf<MediaPickerAction>()
        val s1Ep = Video.sample.copy(
            id = 10,
            uriString = "content://video/foundation_s1e7",
            nameWithExtension = "Foundation (2021) - S01E07 - Mysteries and Martyrs.mkv",
            playbackPosition = 0L,
        )
        val s2Ep = Video.sample.copy(
            id = 11,
            uriString = "content://video/foundation_s2e1",
            nameWithExtension = "Foundation (2021) - S02E01 - In Seldon's Shadow.mkv",
            playbackPosition = 0L,
        )
        val seriesGroup = dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup(
            id = "tmdb:tv:93740",
            title = "Foundation",
            mediaType = dev.anilbeesetti.nextplayer.core.model.TmdbMediaType.TV,
            tmdbId = 93740,
            releaseYear = 2021,
            rating = 7.7,
            isTmdbMatched = true,
            episodes = listOf(
                dev.anilbeesetti.nextplayer.core.model.TitleEpisode(
                    video = s1Ep,
                    seasonNumber = 1,
                    episodeNumber = 7,
                ),
                dev.anilbeesetti.nextplayer.core.model.TitleEpisode(
                    video = s2Ep,
                    seasonNumber = 2,
                    episodeNumber = 1,
                ),
            ),
        )

        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = null,
                        preferences = ApplicationPreferences(mediaViewMode = MediaViewMode.TITLES),
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                folders = emptyList(),
                                videos = listOf(
                                    s1Ep,
                                    s2Ep,
                                ),
                            ),
                        ),
                        titleGroups = listOf(seriesGroup),
                        hasConfiguredTmdbKey = true,
                    ),
                    onAction = actions::add,
                )
            }
        }

        // Open series sheet and verify Season 1 chip + section header and Season 2 chip render.
        composeRule.onNodeWithText(text = "Foundation").performClick()
        composeRule.onAllNodesWithText(text = "Season 1").assertCountEquals(2)
        composeRule.onNodeWithText(text = "Season 2").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Mysteries and Martyrs").assertIsDisplayed()

        // Switch to Season 2 and verify Season 2 header + episode appear.
        composeRule.onNodeWithText(text = "Season 2").performClick()
        composeRule.onAllNodesWithText(text = "Season 2").assertCountEquals(2)
        composeRule.onNodeWithText(text = "In Seldon's Shadow").assertIsDisplayed()

        // Long-press an episode row -> shows Mark as watched & Delete buttons.
        composeRule.onNodeWithText(text = "In Seldon's Shadow").performTouchInput { longClick() }
        val markWatchedLabel = application.getString(R.string.mark_as_watched)
        val deleteLabel = application.getString(R.string.delete)
        composeRule.onNodeWithText(text = markWatchedLabel).assertIsDisplayed()
        composeRule.onNodeWithText(text = deleteLabel).assertIsDisplayed()
        composeRule.onNodeWithText(text = markWatchedLabel).performClick()

        assertTrue(
            MediaPickerAction.SetVideosWatched(
                uris = listOf(s2Ep.uriString),
                watched = true,
            ) in actions,
        )
    }

    @Test
    fun longPressOnMovieCardShowsWatchedAndDeleteAndDispatchesDelete() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val actions = mutableListOf<MediaPickerAction>()
        val movieVideo = Video.sample.copy(
            id = 20,
            uriString = "content://video/movie_20",
            nameWithExtension = "Dune.2021.mkv",
            playbackPosition = 0L,
        )
        val movieGroup = dev.anilbeesetti.nextplayer.core.model.MediaTitleGroup(
            id = "tmdb:movie:438631:${movieVideo.uriString}",
            title = "Dune",
            mediaType = dev.anilbeesetti.nextplayer.core.model.TmdbMediaType.MOVIE,
            tmdbId = 438631,
            releaseYear = 2021,
            rating = 8.0,
            isTmdbMatched = true,
            episodes = listOf(
                dev.anilbeesetti.nextplayer.core.model.TitleEpisode(video = movieVideo),
            ),
        )

        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = null,
                        preferences = ApplicationPreferences(mediaViewMode = MediaViewMode.TITLES),
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                folders = emptyList(),
                                videos = listOf(movieVideo),
                            ),
                        ),
                        titleGroups = listOf(movieGroup),
                        hasConfiguredTmdbKey = true,
                    ),
                    onAction = actions::add,
                )
            }
        }

        val markWatchedLabel = application.getString(R.string.mark_as_watched)
        val deleteLabel = application.getString(R.string.delete)
        composeRule.onNodeWithText(text = "Dune").performTouchInput { longClick() }
        composeRule.onNodeWithText(text = markWatchedLabel).assertIsDisplayed()
        composeRule.onNodeWithText(text = deleteLabel).performClick()

        val confirmRes = if (
            dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService.supportsTrash()
        ) {
            R.string.move_to_trash
        } else {
            R.string.delete
        }
        val confirmLabel = application.getString(confirmRes)
        composeRule.onNodeWithText(text = confirmLabel).performClick()

        assertTrue(
            actions.any {
                it is MediaPickerAction.DeleteVideos &&
                    it.uris == listOf(movieVideo.uriString.toUri())
            },
        )
    }
}
