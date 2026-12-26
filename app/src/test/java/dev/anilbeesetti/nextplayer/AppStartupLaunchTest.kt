package dev.anilbeesetti.nextplayer

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import dev.anilbeesetti.nextplayer.core.data.tmdb.FileMetadataExtractor
import dev.anilbeesetti.nextplayer.core.data.tmdb.TmdbApiClient
import dev.anilbeesetti.nextplayer.core.data.tmdb.TmdbMetadataRepository
import dev.anilbeesetti.nextplayer.core.media.sync.MediaSynchronizer
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerViewModel
import dev.anilbeesetti.nextplayer.settings.screens.appearance.AppearancePreferencesViewModel
import dev.anilbeesetti.nextplayer.settings.screens.medialibrary.MediaLibraryPreferencesViewModel
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import org.koin.viewmodel.resolveViewModel
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    application = NextPlayerApplication::class,
)
class AppStartupLaunchTest {

    @OptIn(KoinInternalApi::class)
    @Test
    fun koinGraphResolvesTmdbAndHomeViewModelsAndMainActivityLaunches() {
        val koin = GlobalContext.get()

        assertNotNull(koin.get<FileMetadataExtractor>())
        assertNotNull(koin.get<TmdbApiClient>())
        assertNotNull(koin.get<TmdbMetadataRepository>())
        assertNotNull(koin.get<MediaSynchronizer>())

        val store = ViewModelStore()
        try {
            val scope = koin.scopeRegistry.rootScope
            val mainVm = resolveViewModel(
                vmClass = MainViewModel::class,
                viewModelStore = store,
                extras = CreationExtras.Empty,
                scope = scope,
            )
            assertNotNull(mainVm)

            val pickerVm = resolveViewModel(
                vmClass = MediaPickerViewModel::class,
                viewModelStore = store,
                extras = CreationExtras.Empty,
                scope = scope,
                parameters = {
                    parametersOf(
                        MediaPickerViewModel.Input(
                            folderId = null,
                            observePickerMedia = false,
                        ),
                        MediaPickerViewModel.Output(
                            navigateUp = {},
                            playVideo = {},
                            playVideos = {},
                            openFolder = {},
                            openSettings = {},
                            openSearch = {},
                            openVault = {},
                        ),
                    )
                },
            )
            assertNotNull(pickerVm)

            val mediaLibraryVm = resolveViewModel(
                vmClass = MediaLibraryPreferencesViewModel::class,
                viewModelStore = store,
                extras = CreationExtras.Empty,
                scope = scope,
                parameters = {
                    parametersOf(
                        MediaLibraryPreferencesViewModel.Output(
                            navigateUp = {},
                            openFolders = {},
                            openThumbnails = {},
                        ),
                    )
                },
            )
            assertNotNull(mediaLibraryVm)

            val appearanceVm = resolveViewModel(
                vmClass = AppearancePreferencesViewModel::class,
                viewModelStore = store,
                extras = CreationExtras.Empty,
                scope = scope,
                parameters = {
                    parametersOf(
                        AppearancePreferencesViewModel.Output(navigateUp = {}),
                    )
                },
            )
            assertNotNull(appearanceVm)
        } finally {
            store.clear()
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }
}
