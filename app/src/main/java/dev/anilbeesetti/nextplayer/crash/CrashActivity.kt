package dev.anilbeesetti.nextplayer.crash

import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.anilbeesetti.nextplayer.BuildConfig
import dev.anilbeesetti.nextplayer.MainActivity
import dev.anilbeesetti.nextplayer.MainActivityUiState
import dev.anilbeesetti.nextplayer.MainViewModel
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.FrostedWallpaperBackdrop
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalFrostedGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedGlassSurface
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedPageContainer
import dev.anilbeesetti.nextplayer.core.ui.theme.frostedScaffoldContainerColor
import dev.anilbeesetti.nextplayer.core.ui.theme.rememberWallpaperFrostedGlass
import dev.anilbeesetti.nextplayer.shouldUseDarkTheme
import dev.anilbeesetti.nextplayer.shouldUseDynamicTheming
import dev.anilbeesetti.nextplayer.shouldUseFrostedGlass
import dev.anilbeesetti.nextplayer.shouldUseHighContrastDarkTheme
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.function.Consumer
import kotlin.getValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.viewmodel.ext.android.viewModel

class CrashActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val exceptionString = intent.getStringExtra("exception") ?: ""
        var logcat by mutableStateOf(value = "")

        lifecycleScope.launch { logcat = collectLogcat() }

        installSplashScreen().setKeepOnScreenCondition {
            viewModel.state.value is MainActivityUiState.Loading
        }

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val shouldUseDarkTheme = shouldUseDarkTheme(state = state)
            val useFrostedGlass = shouldUseFrostedGlass(state = state)
            val glassPrefs = (state as? MainActivityUiState.Success)?.preferences
            val glassTransparency = glassPrefs?.frostedGlassTransparency
                ?: ApplicationPreferences.DEFAULT_FROSTED_GLASS_TRANSPARENCY
            val glassBlurIntensity = glassPrefs?.frostedGlassBlurIntensity
                ?: ApplicationPreferences.DEFAULT_FROSTED_GLASS_BLUR_INTENSITY
            val glassLook = glassPrefs?.frostedGlassLook
                ?: ApplicationPreferences.DEFAULT_FROSTED_GLASS_LOOK
            val density = LocalDensity.current

            var isWindowBlurEnabled by remember {
                mutableStateOf(
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false),
                )
            }

            DisposableEffect(useFrostedGlass) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && useFrostedGlass) {
                    val listener = Consumer<Boolean> { enabled ->
                        isWindowBlurEnabled = enabled
                    }
                    val decorView = window.decorView
                    var registered = false
                    fun register() {
                        if (!registered) {
                            registered = runCatching {
                                windowManager.addCrossWindowBlurEnabledListener(listener)
                                isWindowBlurEnabled = runCatching {
                                    windowManager.isCrossWindowBlurEnabled
                                }.getOrDefault(false)
                                true
                            }.getOrDefault(false)
                        }
                    }
                    fun unregister() {
                        if (registered) {
                            runCatching {
                                windowManager.removeCrossWindowBlurEnabledListener(listener)
                            }
                            registered = false
                        }
                    }
                    val attachListener = object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) = register()
                        override fun onViewDetachedFromWindow(v: View) = unregister()
                    }
                    if (decorView.isAttachedToWindow) {
                        register()
                    }
                    decorView.addOnAttachStateChangeListener(attachListener)
                    onDispose {
                        decorView.removeOnAttachStateChangeListener(attachListener)
                        unregister()
                    }
                } else {
                    isWindowBlurEnabled = false
                    onDispose {}
                }
            }

            LaunchedEffect(
                useFrostedGlass,
                isWindowBlurEnabled,
                glassBlurIntensity,
                shouldUseDarkTheme,
                density,
            ) {
                if (useFrostedGlass) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val targetDp = (
                            glassBlurIntensity.coerceIn(
                                0f,
                                1f,
                            ) * 56f
                            ).dp
                        val radiusPx = with(density) { targetDp.roundToPx() }.coerceIn(
                            0,
                            150,
                        )
                        val activeRadius = if (isWindowBlurEnabled) radiusPx else 0
                        if (activeRadius > 0) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        }
                        val bgAlpha = if (activeRadius > 0) 14 else 1
                        val bgColor = if (shouldUseDarkTheme) {
                            Color.argb(
                                bgAlpha,
                                0x0F,
                                0x14,
                                0x1A,
                            )
                        } else {
                            Color.argb(
                                bgAlpha,
                                0xF4,
                                0xF7,
                                0xFC,
                            )
                        }
                        window.setBackgroundDrawable(ColorDrawable(bgColor))
                        runCatching {
                            window.setBackgroundBlurRadius(activeRadius)
                            window.attributes = window.attributes.apply {
                                blurBehindRadius = activeRadius
                            }
                        }
                    } else {
                        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    }
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        runCatching {
                            window.setBackgroundBlurRadius(0)
                            window.attributes = window.attributes.apply {
                                blurBehindRadius = 0
                            }
                        }
                    }
                    val opaqueColor = if (shouldUseDarkTheme) {
                        0xFF141318.toInt()
                    } else {
                        0xFFF5F5F7.toInt()
                    }
                    window.setBackgroundDrawable(ColorDrawable(opaqueColor))
                }
            }

            LaunchedEffect(key1 = shouldUseDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                        detectDarkMode = { shouldUseDarkTheme },
                    ),
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                        detectDarkMode = { shouldUseDarkTheme },
                    ),
                )
            }

            NextPlayerTheme(
                darkTheme = shouldUseDarkTheme,
                highContrastDarkTheme = shouldUseHighContrastDarkTheme(state = state),
                dynamicColor = shouldUseDynamicTheming(state = state),
            ) {
                val frostedGlass = rememberWallpaperFrostedGlass(
                    enabled = useFrostedGlass,
                    darkTheme = shouldUseDarkTheme,
                    isWindowBlurActive = useFrostedGlass && isWindowBlurEnabled,
                    transparency = glassTransparency,
                    blurIntensity = glassBlurIntensity,
                    glassLook = glassLook,
                )
                CompositionLocalProvider(LocalFrostedGlass provides frostedGlass) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = if (frostedGlass.isEnabled) {
                            ComposeColor.Transparent
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            FrostedWallpaperBackdrop()
                            val clipboard = LocalClipboard.current
                            CrashScreen(
                                input = CrashState(
                                    exceptionString = exceptionString,
                                    logcat = logcat,
                                ),
                                output = CrashOutput(
                                    shareLogs = {
                                        lifecycleScope.launch {
                                            shareLogs(
                                                deviceInfo = collectDeviceInfo(),
                                                exceptionString = exceptionString,
                                                logcat = logcat,
                                            )
                                        }
                                    },
                                    copyLogs = {
                                        copyCrashReportToClipboard(
                                            clipboard = clipboard.nativeClipboard,
                                            report = concatLogs(
                                                deviceInfo = collectDeviceInfo(),
                                                crashLogs = exceptionString,
                                                logcat = logcat,
                                            ),
                                        )
                                    },
                                    restart = {
                                        finish()
                                        startActivity(
                                            Intent(
                                                this@CrashActivity,
                                                MainActivity::class.java,
                                            ),
                                        )
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun shareLogs(deviceInfo: String, exceptionString: String, logcat: String) =
        withContext(Dispatchers.IO) {
            val file = File(
                cacheDir,
                "next_player_logs.txt",
            ).also {
                if (it.exists()) it.delete()
                it.createNewFile()
            }
            val logs = concatLogs(
                deviceInfo = deviceInfo,
                crashLogs = exceptionString,
                logcat = logcat,
            )
            file.writeText(text = logs)
            val uri = FileProvider.getUriForFile(
                this@CrashActivity,
                "$packageName.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                clipData = ClipData.newRawUri(
                    null,
                    uri,
                )
                putExtra(
                    Intent.EXTRA_STREAM,
                    uri,
                )
            }
            startActivity(
                Intent.createChooser(
                    intent,
                    getString(R.string.crash_screen_share),
                ),
            )
        }

    private fun concatLogs(deviceInfo: String, crashLogs: String? = null, logcat: String): String =
        StringBuilder().apply {
            appendLine(value = deviceInfo)
            appendLine()
            if (!crashLogs.isNullOrBlank()) {
                appendLine("-".repeat(n = 50))
                appendLine(value = "Exception:")
                appendLine(value = crashLogs)
                appendLine()
            }
            appendLine("-".repeat(n = 50))
            appendLine(value = "Logcat:")
            appendLine(value = logcat)
        }.toString()

    private suspend fun collectLogcat(): String = withContext(Dispatchers.IO) {
        val process = Runtime.getRuntime()
        val reader = BufferedReader(InputStreamReader(process.exec("logcat -d").inputStream))
        val logcat = StringBuilder()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            reader.lines().forEach(logcat::appendLine)
        } else {
            reader.readLines().forEach(action = logcat::appendLine)
        }
        logcat.toString()
    }

    private fun collectDeviceInfo(): String = """
        App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
        Android version: ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})
        Device brand: ${Build.BRAND}
        Device manufacturer: ${Build.MANUFACTURER}
        Device model: ${Build.MODEL} (${Build.DEVICE})
    """.trimIndent()
}

private data class CrashState(val exceptionString: String, val logcat: String)
private data class CrashOutput(
    val shareLogs: () -> Unit,
    val copyLogs: () -> Unit,
    val restart: () -> Unit,
)
private sealed interface CrashAction {
    data object ShareLogs : CrashAction
    data object CopyLogs : CrashAction
    data object Restart : CrashAction
}

@Composable
private fun CrashScreen(input: CrashState, output: CrashOutput) {
    CrashScreenContent(state = input) { action ->
        when (action) {
            is CrashAction.ShareLogs -> output.shareLogs()
            is CrashAction.CopyLogs -> output.copyLogs()
            is CrashAction.Restart -> output.restart()
        }
    }
}

@Composable
private fun CrashScreenContent(state: CrashState, onAction: (CrashAction) -> Unit) {
    val glass = LocalFrostedGlass.current
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = frostedScaffoldContainerColor(MaterialTheme.colorScheme.background),
        bottomBar = {
            val borderColor = MaterialTheme.colorScheme.outline
            val bottomBarModifier = if (glass.isEnabled) {
                Modifier.frostedGlassSurface(
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                    ),
                    palette = glass,
                    chrome = true,
                )
            } else {
                Modifier
                    .drawBehind {
                        drawLine(
                            color = borderColor,
                            start = Offset.Zero,
                            end = Offset(
                                size.width,
                                y = 0f,
                            ),
                            strokeWidth = Dp.Hairline.value,
                        )
                    }
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            }
            Column(
                modifier = bottomBarModifier
                    .padding(8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = { onAction(CrashAction.ShareLogs) },
                        modifier = Modifier.weight(weight = 1f),
                    ) { Text(text = stringResource(R.string.crash_screen_share)) }
                    FilledIconButton(onClick = { onAction(CrashAction.CopyLogs) }) {
                        Icon(
                            imageVector = NextIcons.Copy,
                            contentDescription = null,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onAction(CrashAction.Restart) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(text = stringResource(R.string.crash_screen_restart)) }
            }
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues.copy(bottom = 0.dp))
                .frostedPageContainer(fallbackColor = ComposeColor.Transparent),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state = rememberScrollState())
                    .padding(bottom = paddingValues.calculateBottomPadding())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = NextIcons.BugReport,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.crash_screen_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = stringResource(
                        R.string.crash_screen_subtitle,
                        stringResource(R.string.app_name),
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.crash_screen_logs_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                LogsSelectionContainer(logs = state.exceptionString)
                Text(
                    text = stringResource(R.string.crash_screen_logcat),
                    style = MaterialTheme.typography.headlineSmall,
                )
                LogsSelectionContainer(logs = state.logcat)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LogsSelectionContainer(logs: String, modifier: Modifier = Modifier) {
    val glass = LocalFrostedGlass.current
    val shape = RoundedCornerShape(12.dp)
    SelectionContainer(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glass.isEnabled) {
                    Modifier.frostedGlassSurface(
                        shape = shape,
                        palette = glass,
                    )
                } else {
                    Modifier
                        .clip(shape = shape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                },
            )
            .padding(2.dp)
            .horizontalScroll(state = rememberScrollState()),
    ) {
        Text(
            text = logs,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(4.dp),
        )
    }
}

@PreviewLightDark
@Composable
private fun CrashLogsScreenPreview() {
    NextPlayerTheme {
        CrashScreenContent(
            state = CrashState(
                exceptionString = "Exception message",
                logcat = "Logcat message",
            ),
            onAction = {},
        )
    }
}
