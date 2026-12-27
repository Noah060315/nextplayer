package dev.anilbeesetti.nextplayer.core.ui.theme

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import java.lang.reflect.Constructor
import java.lang.reflect.Method

/**
 * Optional standard-reflection bridge for Samsung One UI window blur (`SemBlurInfo`) on dialog
 * windows, with safe fallback to AOSP cross-window blur or translucent UI.
 */
object SamsungOneUiWindowBlur {
    private const val BLUR_MODE_WINDOW = 0
    private const val SEM_BLUR_INFO_CLASS = "android.view.SemBlurInfo"
    private const val SEM_BLUR_INFO_BUILDER_CLASS = "android.view.SemBlurInfo\$Builder"
    private const val SETTING_REDUCE_TRANSPARENCY = "accessibility_reduce_transparency"

    private val probeLock = Any()

    @Volatile
    private var cachedProbe: ProbeResult? = null

    internal fun isSamsungIdentity(manufacturer: String?, brand: String?): Boolean =
        "samsung".equals(
            manufacturer,
            ignoreCase = true,
        ) ||
            "samsung".equals(
                brand,
                ignoreCase = true,
            )

    internal fun sanitizeCornerRadius(px: Float): Float = if (px.isFinite() && px > 0f) px else 0f

    internal fun shouldSuppressBlur(context: Context?): Boolean {
        if (context == null) return false
        val powerSave = runCatching {
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        }.getOrDefault(false)
        if (powerSave) return true
        return runCatching {
            val resolver = context.contentResolver ?: return@runCatching false
            Settings.Global.getInt(
                resolver,
                SETTING_REDUCE_TRANSPARENCY,
                0,
            ) == 1 ||
                Settings.System.getInt(
                    resolver,
                    SETTING_REDUCE_TRANSPARENCY,
                    0,
                ) == 1
        }.getOrDefault(false)
    }

    fun applyDialogWindowBlur(
        context: Context,
        window: Window,
        radiusPx: Int,
        cornerRadiusPx: Float,
    ): Boolean {
        if (radiusPx <= 0 || shouldSuppressBlur(context)) {
            clearDialogWindowBlur(window)
            return false
        }
        val clampedRadius = radiusPx.coerceIn(
            OneUiBlurSpec.WINDOW_BLUR_MIN_RADIUS_PX,
            OneUiBlurSpec.WINDOW_BLUR_MAX_RADIUS_PX,
        )
        val safeCorner = sanitizeCornerRadius(cornerRadiusPx)
        if (applySamsungBlur(
                window.decorView,
                clampedRadius,
                safeCorner,
            )
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val crossWindowEnabled = runCatching {
                window.windowManager?.isCrossWindowBlurEnabled == true
            }.getOrDefault(false)
            if (crossWindowEnabled) {
                return runCatching {
                    window.setBackgroundBlurRadius(clampedRadius)
                    true
                }.getOrDefault(false)
            }
        }
        return false
    }

    fun clearDialogWindowBlur(window: Window) {
        val probe = cachedProbe
        if (probe != null && probe.supported && probe.semSetBlurInfo != null) {
            runCatching {
                probe.semSetBlurInfo.invoke(
                    window.decorView,
                    null,
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                window.setBackgroundBlurRadius(0)
            }
        }
    }

    private fun applySamsungBlur(decorView: View, radiusPx: Int, cornerRadiusPx: Float): Boolean {
        val probe = probeOnce()
        if (!probe.supported) return false
        val builderCtor = probe.builderCtor ?: return false
        val setRadius = probe.setRadius ?: return false
        val build = probe.build ?: return false
        val semSetBlurInfo = probe.semSetBlurInfo ?: return false
        return runCatching {
            val builder = builderCtor.newInstance(BLUR_MODE_WINDOW)
            setRadius.invoke(
                builder,
                radiusPx,
            )
            probe.setBackgroundColor?.invoke(
                builder,
                Color.TRANSPARENT,
            )
            if (probe.setCornerRadius4 != null) {
                probe.setCornerRadius4.invoke(
                    builder,
                    cornerRadiusPx,
                    cornerRadiusPx,
                    cornerRadiusPx,
                    cornerRadiusPx,
                )
            } else if (probe.setCornerRadius1 != null) {
                probe.setCornerRadius1.invoke(
                    builder,
                    cornerRadiusPx,
                )
            }
            val blurInfo = build.invoke(builder) ?: return@runCatching false
            semSetBlurInfo.invoke(
                decorView,
                blurInfo,
            )
            true
        }.getOrDefault(false)
    }

    private fun probeOnce(): ProbeResult {
        cachedProbe?.let { return it }
        synchronized(probeLock) {
            cachedProbe?.let { return it }
            val result = performProbe()
            cachedProbe = result
            return result
        }
    }

    private fun performProbe(): ProbeResult {
        if (!isSamsungIdentity(
                Build.MANUFACTURER,
                Build.BRAND,
            )
        ) {
            return ProbeResult.Unsupported
        }
        return runCatching {
            val blurInfoClass = Class.forName(SEM_BLUR_INFO_CLASS)
            val builderClass = Class.forName(SEM_BLUR_INFO_BUILDER_CLASS)
            val builderCtor = findConstructor(
                builderClass,
                Int::class.javaPrimitiveType!!,
            )
                ?: return@runCatching ProbeResult.Unsupported
            val setRadius = findMethodWithHiddenFallback(
                builderClass,
                "setRadius",
                Int::class.javaPrimitiveType!!,
            ) ?: return@runCatching ProbeResult.Unsupported
            val build = findMethodWithHiddenFallback(
                builderClass,
                "build",
            )
                ?: return@runCatching ProbeResult.Unsupported
            val semSetBlurInfo = findMethodWithHiddenFallback(
                View::class.java,
                "semSetBlurInfo",
                blurInfoClass,
            ) ?: return@runCatching ProbeResult.Unsupported

            val setBackgroundColor = findMethodWithHiddenFallback(
                builderClass,
                "setBackgroundColor",
                Int::class.javaPrimitiveType!!,
            )
            val setCornerRadius4 = findMethodWithHiddenFallback(
                builderClass,
                "setBackgroundCornerRadius",
                Float::class.javaPrimitiveType!!,
                Float::class.javaPrimitiveType!!,
                Float::class.javaPrimitiveType!!,
                Float::class.javaPrimitiveType!!,
            )
            val setCornerRadius1 = if (setCornerRadius4 == null) {
                findMethodWithHiddenFallback(
                    builderClass,
                    "setBackgroundCornerRadius",
                    Float::class.javaPrimitiveType!!,
                )
            } else {
                null
            }

            ProbeResult(
                supported = true,
                builderCtor = builderCtor,
                setRadius = setRadius,
                setBackgroundColor = setBackgroundColor,
                setCornerRadius4 = setCornerRadius4,
                setCornerRadius1 = setCornerRadius1,
                build = build,
                semSetBlurInfo = semSetBlurInfo,
            )
        }.getOrDefault(ProbeResult.Unsupported)
    }

    private fun findConstructor(type: Class<*>, vararg parameterTypes: Class<*>): Constructor<*>? =
        runCatching {
            type.getConstructor(*parameterTypes).apply { isAccessible = true }
        }.getOrNull() ?: runCatching {
            type.getDeclaredConstructor(*parameterTypes).apply { isAccessible = true }
        }.getOrNull()

    private fun findMethodWithHiddenFallback(
        type: Class<*>,
        baseName: String,
        vararg parameterTypes: Class<*>,
    ): Method? = findMethod(
        type,
        baseName,
        *parameterTypes,
    )
        ?: findMethod(
            type,
            "hidden_$baseName",
            *parameterTypes,
        )

    private fun findMethod(
        type: Class<*>,
        name: String,
        vararg parameterTypes: Class<*>,
    ): Method? {
        runCatching {
            return type.getMethod(
                name,
                *parameterTypes,
            ).apply { isAccessible = true }
        }
        var current: Class<*>? = type
        while (current != null) {
            runCatching {
                return current.getDeclaredMethod(
                    name,
                    *parameterTypes,
                ).apply {
                    isAccessible = true
                }
            }
            current = current.superclass
        }
        return null
    }

    private data class ProbeResult(
        val supported: Boolean,
        val builderCtor: Constructor<*>? = null,
        val setRadius: Method? = null,
        val setBackgroundColor: Method? = null,
        val setCornerRadius4: Method? = null,
        val setCornerRadius1: Method? = null,
        val build: Method? = null,
        val semSetBlurInfo: Method? = null,
    ) {
        companion object {
            val Unsupported = ProbeResult(supported = false)
        }
    }
}

/**
 * Applies optional One UI native window blur to a [DialogWindowProvider] window when called inside
 * a `Dialog` or `AlertDialog` content slot.
 */
@Composable
fun ApplyOneUiDialogWindowBlur(palette: FrostedGlassPalette, cornerRadiusDp: Dp = 28.dp) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { cornerRadiusDp.toPx() }
    val dialogWindow = generateSequence(view.parent) { it.parent }
        .filterIsInstance<DialogWindowProvider>()
        .firstOrNull()
        ?.window

    DisposableEffect(
        dialogWindow,
        palette.isEnabled,
        palette.blurIntensity,
        cornerRadiusPx,
    ) {
        val window = dialogWindow
        if (window != null && palette.isEnabled) {
            val radiusPx = OneUiBlurSpec.resolveWindowBlurRadiusPx(palette.blurIntensity)
            SamsungOneUiWindowBlur.applyDialogWindowBlur(
                context = context,
                window = window,
                radiusPx = radiusPx,
                cornerRadiusPx = cornerRadiusPx,
            )
        }
        onDispose {
            if (window != null) {
                SamsungOneUiWindowBlur.clearDialogWindowBlur(window)
            }
        }
    }
}
