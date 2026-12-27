package dev.anilbeesetti.nextplayer.core.ui.theme

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import java.util.WeakHashMap
import kotlin.math.ceil
import kotlin.math.roundToInt

internal enum class OneUiBlurSourceSlot {
    BACKDROP,
    CHROME,
}

internal class WindowBlurSources(
    var backdropLayer: GraphicsLayer? = null,
    var backdropPositionInRoot: Offset = Offset.Zero,
    var chromeLayer: GraphicsLayer? = null,
    var chromePositionInRoot: Offset = Offset.Zero,
)

/**
 * Per-window registry holding recorded [GraphicsLayer] sources and surface invalidation listeners
 * for the One UI GPU blur renderer.
 *
 * Sources are keyed by [View.getRootView] so separate windows (for example full-screen dialogs
 * vs. the main activity) never overwrite each other's layers or render another window's RenderNode.
 */
@Stable
class OneUiBlurState {
    private val sourcesByRoot = WeakHashMap<View, WindowBlurSources>()
    private val backdropListeners = LinkedHashSet<() -> Unit>()
    private val chromeListeners = LinkedHashSet<() -> Unit>()

    internal fun getSources(rootView: View?): WindowBlurSources? = rootView?.let {
        sourcesByRoot[it]
    }

    internal fun registerSource(rootView: View, slot: OneUiBlurSourceSlot, layer: GraphicsLayer) {
        val sources = sourcesByRoot.getOrPut(rootView) { WindowBlurSources() }
        when (slot) {
            OneUiBlurSourceSlot.BACKDROP -> {
                sources.backdropLayer = layer
                notifyBackdropChanged()
            }

            OneUiBlurSourceSlot.CHROME -> {
                sources.chromeLayer = layer
                notifyChromeContentChanged()
            }
        }
    }

    internal fun updateSourcePosition(
        rootView: View,
        slot: OneUiBlurSourceSlot,
        layer: GraphicsLayer,
        positionInRoot: Offset,
    ) {
        val sources = sourcesByRoot[rootView] ?: return
        when (slot) {
            OneUiBlurSourceSlot.BACKDROP -> {
                if (sources.backdropLayer === layer &&
                    sources.backdropPositionInRoot != positionInRoot
                ) {
                    sources.backdropPositionInRoot = positionInRoot
                    notifyBackdropChanged()
                }
            }

            OneUiBlurSourceSlot.CHROME -> {
                if (sources.chromeLayer === layer &&
                    sources.chromePositionInRoot != positionInRoot
                ) {
                    sources.chromePositionInRoot = positionInRoot
                    notifyChromeContentChanged()
                }
            }
        }
    }

    internal fun unregisterSource(
        rootView: View,
        slot: OneUiBlurSourceSlot,
        layer: GraphicsLayer,
    ) {
        val sources = sourcesByRoot[rootView] ?: return
        when (slot) {
            OneUiBlurSourceSlot.BACKDROP -> {
                if (sources.backdropLayer === layer) {
                    sources.backdropLayer = null
                    sources.backdropPositionInRoot = Offset.Zero
                }
            }

            OneUiBlurSourceSlot.CHROME -> {
                if (sources.chromeLayer === layer) {
                    sources.chromeLayer = null
                    sources.chromePositionInRoot = Offset.Zero
                }
            }
        }
        if (sources.backdropLayer == null && sources.chromeLayer == null) {
            sourcesByRoot.remove(rootView)
        }
    }

    internal fun addListener(useChrome: Boolean, listener: () -> Unit) {
        backdropListeners.add(listener)
        if (useChrome) {
            chromeListeners.add(listener)
        }
    }

    internal fun removeListener(listener: () -> Unit) {
        backdropListeners.remove(listener)
        chromeListeners.remove(listener)
    }

    internal fun notifySourceUpdated(slot: OneUiBlurSourceSlot) {
        when (slot) {
            OneUiBlurSourceSlot.BACKDROP -> notifyBackdropChanged()
            OneUiBlurSourceSlot.CHROME -> notifyChromeContentChanged()
        }
    }

    fun notifyBackdropChanged() {
        if (backdropListeners.isEmpty()) return
        for (listener in backdropListeners.toList()) {
            listener()
        }
    }

    fun notifyChromeContentChanged() {
        if (chromeListeners.isEmpty()) return
        for (listener in chromeListeners.toList()) {
            listener()
        }
    }

    val chromeNestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available != Offset.Zero) {
                notifyChromeContentChanged()
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (consumed != Offset.Zero) {
                notifyChromeContentChanged()
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberOneUiBlurState(): OneUiBlurState = remember { OneUiBlurState() }

internal fun Modifier.oneUiBlurSource(state: OneUiBlurState, slot: OneUiBlurSourceSlot): Modifier =
    this then OneUiBlurSourceElement(
        state = state,
        slot = slot,
    )

internal fun Modifier.oneUiBlurSurface(
    state: OneUiBlurState,
    style: OneUiBlurStyle,
    useChrome: Boolean,
    extraTintOverlay: Color? = null,
): Modifier = this then OneUiBlurSurfaceElement(
    state = state,
    style = style,
    useChrome = useChrome,
    extraTintOverlay = extraTintOverlay,
)

private data class OneUiBlurSourceElement(
    val state: OneUiBlurState,
    val slot: OneUiBlurSourceSlot,
) : ModifierNodeElement<OneUiBlurSourceNode>() {
    override fun create(): OneUiBlurSourceNode = OneUiBlurSourceNode(
        state = state,
        slot = slot,
    )

    override fun update(node: OneUiBlurSourceNode) {
        node.updateSource(
            newState = state,
            newSlot = slot,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "oneUiBlurSource"
        properties["slot"] = slot
    }
}

private class OneUiBlurSourceNode(
    private var state: OneUiBlurState,
    private var slot: OneUiBlurSourceSlot,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private var layer: GraphicsLayer? = null
    private var rootView: View? = null
    private var hasRecorded: Boolean = false

    override fun onAttach() {
        val graphicsContext = currentValueOf(LocalGraphicsContext)
        val view = currentValueOf(LocalView).rootView
        val created = graphicsContext.createGraphicsLayer()
        layer = created
        rootView = view
        hasRecorded = false
        state.registerSource(
            rootView = view,
            slot = slot,
            layer = created,
        )
    }

    fun updateSource(newState: OneUiBlurState, newSlot: OneUiBlurSourceSlot) {
        if (newState === state && newSlot == slot) return
        val currentLayer = layer
        val currentRoot = rootView
        if (currentLayer != null && currentRoot != null) {
            state.unregisterSource(
                rootView = currentRoot,
                slot = slot,
                layer = currentLayer,
            )
        }
        state = newState
        slot = newSlot
        hasRecorded = false
        if (currentLayer != null && currentRoot != null) {
            state.registerSource(
                rootView = currentRoot,
                slot = slot,
                layer = currentLayer,
            )
        }
        invalidateDraw()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        val currentLayer = layer ?: return
        val currentRoot = rootView ?: return
        state.updateSourcePosition(
            rootView = currentRoot,
            slot = slot,
            layer = currentLayer,
            positionInRoot = coordinates.positionInRoot(),
        )
    }

    override fun ContentDrawScope.draw() {
        val currentLayer = layer
        if (currentLayer == null ||
            currentLayer.isReleased ||
            !drawContext.canvas.nativeCanvas.isHardwareAccelerated ||
            size.width < 1f ||
            size.height < 1f
        ) {
            drawContent()
            return
        }
        val intSize = IntSize(
            width = size.width.roundToInt().coerceAtLeast(1),
            height = size.height.roundToInt().coerceAtLeast(1),
        )
        try {
            currentLayer.record(
                size = intSize,
            ) {
                this@draw.drawContent()
            }
            drawLayer(currentLayer)
            if (!hasRecorded) {
                hasRecorded = true
                val notifySlot = slot
                val notifyState = state
                rootView?.post { notifyState.notifySourceUpdated(notifySlot) }
            }
        } catch (_: Throwable) {
            drawContent()
        }
    }

    override fun onDetach() {
        val currentLayer = layer
        val currentRoot = rootView
        if (currentLayer != null && currentRoot != null) {
            state.unregisterSource(
                rootView = currentRoot,
                slot = slot,
                layer = currentLayer,
            )
        }
        if (currentLayer != null) {
            runCatching {
                currentValueOf(LocalGraphicsContext).releaseGraphicsLayer(currentLayer)
            }
        }
        layer = null
        rootView = null
        hasRecorded = false
    }
}

private data class OneUiBlurSurfaceElement(
    val state: OneUiBlurState,
    val style: OneUiBlurStyle,
    val useChrome: Boolean,
    val extraTintOverlay: Color?,
) : ModifierNodeElement<OneUiBlurSurfaceNode>() {
    override fun create(): OneUiBlurSurfaceNode = OneUiBlurSurfaceNode(
        state = state,
        style = style,
        useChrome = useChrome,
        extraTintOverlay = extraTintOverlay,
    )

    override fun update(node: OneUiBlurSurfaceNode) {
        node.updateSurface(
            newState = state,
            newStyle = style,
            newUseChrome = useChrome,
            newExtraTintOverlay = extraTintOverlay,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "oneUiBlurSurface"
        properties["useChrome"] = useChrome
        properties["blurRadiusDp"] = style.blurRadiusDp
    }
}

private class OneUiBlurSurfaceNode(
    private var state: OneUiBlurState,
    private var style: OneUiBlurStyle,
    private var useChrome: Boolean,
    private var extraTintOverlay: Color?,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private var blurLayer: GraphicsLayer? = null
    private var rootView: View? = null
    private var surfacePositionInRoot: Offset = Offset.Zero
    private val invalidationListener: () -> Unit = {
        if (isAttached) {
            invalidateDraw()
        }
    }

    override fun onAttach() {
        blurLayer = currentValueOf(LocalGraphicsContext).createGraphicsLayer()
        rootView = currentValueOf(LocalView).rootView
        state.addListener(
            useChrome = useChrome,
            listener = invalidationListener,
        )
    }

    fun updateSurface(
        newState: OneUiBlurState,
        newStyle: OneUiBlurStyle,
        newUseChrome: Boolean,
        newExtraTintOverlay: Color?,
    ) {
        if (newState !== state || newUseChrome != useChrome) {
            state.removeListener(invalidationListener)
            state = newState
            useChrome = newUseChrome
            if (isAttached) {
                state.addListener(
                    useChrome = useChrome,
                    listener = invalidationListener,
                )
            }
        }
        style = newStyle
        extraTintOverlay = newExtraTintOverlay
        invalidateDraw()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        val newPos = coordinates.positionInRoot()
        if (newPos != surfacePositionInRoot) {
            surfacePositionInRoot = newPos
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        val currentLayer = blurLayer
        val sources = state.getSources(rootView)
        val backdropLayer = sources?.backdropLayer
        val canUseGpu = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            drawContext.canvas.nativeCanvas.isHardwareAccelerated &&
            size.width >= 1f &&
            size.height >= 1f &&
            currentLayer != null &&
            !currentLayer.isReleased &&
            sources != null &&
            backdropLayer != null &&
            !backdropLayer.isReleased

        if (canUseGpu && currentLayer != null && sources != null && backdropLayer != null) {
            val radiusPx = style.blurRadiusDp.toPx().coerceIn(
                0f,
                140f,
            )
            val scale = if (radiusPx >= 4f) {
                style.downsampleScale.coerceIn(
                    0.25f,
                    1f,
                )
            } else {
                1f
            }
            val scaledRadius = radiusPx * scale
            val padPx = if (radiusPx >= 1f) {
                ceil(radiusPx * 1.5f).toInt().coerceIn(
                    0,
                    96,
                )
            } else {
                0
            }
            val layerW = ceil((size.width + 2f * padPx) * scale).toInt().coerceAtLeast(1)
            val layerH = ceil((size.height + 2f * padPx) * scale).toInt().coerceAtLeast(1)
            val builtEffect = OneUiRenderEffectFactory.getOrCreate(
                scaledRadiusPx = scaledRadius,
                curve = style.colorCurve,
                tintColor = style.tintColor,
            )

            if (builtEffect != null) {
                val drawn = try {
                    val safetyBase = if (style.darkTheme) {
                        OneUiDarkBackdropBase
                    } else {
                        OneUiLightBackdropBase
                    }
                    val chromeLayer = if (useChrome) sources.chromeLayer else null
                    val backdropDx =
                        padPx - (surfacePositionInRoot.x - sources.backdropPositionInRoot.x)
                    val backdropDy =
                        padPx - (surfacePositionInRoot.y - sources.backdropPositionInRoot.y)
                    val chromeDx =
                        padPx - (surfacePositionInRoot.x - sources.chromePositionInRoot.x)
                    val chromeDy =
                        padPx - (surfacePositionInRoot.y - sources.chromePositionInRoot.y)

                    currentLayer.record(
                        size = IntSize(
                            layerW,
                            layerH,
                        ),
                    ) {
                        drawRect(
                            color = safetyBase,
                            size = Size(
                                layerW.toFloat(),
                                layerH.toFloat(),
                            ),
                        )
                        withTransform({
                            scale(
                                scaleX = scale,
                                scaleY = scale,
                                pivot = Offset.Zero,
                            )
                            translate(
                                left = backdropDx,
                                top = backdropDy,
                            )
                        }) {
                            drawLayer(backdropLayer)
                        }
                        if (chromeLayer != null && !chromeLayer.isReleased) {
                            withTransform({
                                scale(
                                    scaleX = scale,
                                    scaleY = scale,
                                    pivot = Offset.Zero,
                                )
                                translate(
                                    left = chromeDx,
                                    top = chromeDy,
                                )
                            }) {
                                drawLayer(chromeLayer)
                            }
                        }
                    }

                    currentLayer.renderEffect = builtEffect.renderEffect
                    withTransform({
                        translate(
                            left = -padPx.toFloat(),
                            top = -padPx.toFloat(),
                        )
                        scale(
                            scaleX = 1f / scale,
                            scaleY = 1f / scale,
                            pivot = Offset.Zero,
                        )
                    }) {
                        drawLayer(currentLayer)
                    }
                    if (!builtEffect.tintBakedInShader) {
                        drawRect(color = style.tintColor)
                    }
                    extraTintOverlay?.let { drawRect(color = it) }
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                style.sheenTopColor,
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = (size.height * 0.42f).coerceAtLeast(1f),
                        ),
                    )
                    true
                } catch (_: Throwable) {
                    false
                }
                if (drawn) {
                    drawContent()
                    return
                }
            }
        }

        drawRect(color = extraTintOverlay ?: style.fallbackTintColor)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    style.sheenTopColor,
                    Color.Transparent,
                ),
                startY = 0f,
                endY = (size.height * 0.38f).coerceAtLeast(1f),
            ),
        )
        drawContent()
    }

    override fun onDetach() {
        state.removeListener(invalidationListener)
        val currentLayer = blurLayer
        if (currentLayer != null) {
            runCatching {
                currentValueOf(LocalGraphicsContext).releaseGraphicsLayer(currentLayer)
            }
        }
        blurLayer = null
        rootView = null
    }
}

private data class OneUiBuiltEffect(
    val renderEffect: ComposeRenderEffect,
    val tintBakedInShader: Boolean,
)

private data class OneUiEffectKey(
    val radiusQuarterPx: Int,
    val saturationMill: Int,
    val biasMill: Int,
    val minYInt: Int,
    val maxYInt: Int,
    val tintArgb: Int,
    val useAgsl: Boolean,
)

private object OneUiRenderEffectFactory {
    private const val MAX_CACHE_ENTRIES = 24

    private const val ONE_UI_COLOR_CURVE_AGSL = """
        uniform shader content;
        uniform float uSaturation;
        uniform float uCurveBias;
        uniform float uMinY;
        uniform float uMaxY;
        uniform float4 uTintColor;

        half4 main(float2 fragCoord) {
            half4 src = content.eval(fragCoord);
            half alpha = max(src.a, 0.001h);
            half3 rgb = clamp(src.rgb / alpha, 0.0h, 1.0h);

            half luma = dot(rgb, half3(0.2126h, 0.7152h, 0.0722h));
            rgb = clamp(mix(half3(luma), rgb, half(uSaturation)), 0.0h, 1.0h);

            half3 curved = clamp(rgb + half(uCurveBias) * rgb * (1.0h - rgb) * 4.0h, 0.0h, 1.0h);
            rgb = mix(half3(half(uMinY)), half3(half(uMaxY)), curved);

            half3 tinted = mix(rgb, half3(uTintColor.rgb), half(uTintColor.a));
            return half4(tinted, 1.0h);
        }
    """

    private val cache = object : LinkedHashMap<OneUiEffectKey, OneUiBuiltEffect>(
        MAX_CACHE_ENTRIES,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<OneUiEffectKey, OneUiBuiltEffect>,
        ): Boolean = size > MAX_CACHE_ENTRIES
    }

    fun getOrCreate(
        scaledRadiusPx: Float,
        curve: OneUiColorCurve,
        tintColor: Color,
    ): OneUiBuiltEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val key = OneUiEffectKey(
            radiusQuarterPx = (scaledRadiusPx * 4f).roundToInt(),
            saturationMill = (curve.saturation * 1000f).roundToInt(),
            biasMill = (curve.curveBias * 1000f).roundToInt(),
            minYInt = curve.minY.roundToInt(),
            maxYInt = curve.maxY.roundToInt(),
            tintArgb = tintColor.toArgb(),
            useAgsl = useAgsl,
        )
        cache[key]?.let { return it }

        val built = if (useAgsl) {
            buildAgslEffect(
                scaledRadiusPx = key.radiusQuarterPx / 4f,
                curve = curve,
                tintColor = tintColor,
            ) ?: buildColorMatrixEffect(
                scaledRadiusPx = key.radiusQuarterPx / 4f,
                curve = curve,
            )
        } else {
            buildColorMatrixEffect(
                scaledRadiusPx = key.radiusQuarterPx / 4f,
                curve = curve,
            )
        }

        if (built != null) {
            cache[key] = built
        }
        return built
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun buildAgslEffect(
        scaledRadiusPx: Float,
        curve: OneUiColorCurve,
        tintColor: Color,
    ): OneUiBuiltEffect? = runCatching {
        val shader = RuntimeShader(ONE_UI_COLOR_CURVE_AGSL).apply {
            setFloatUniform(
                "uSaturation",
                curve.saturation,
            )
            setFloatUniform(
                "uCurveBias",
                curve.curveBias,
            )
            setFloatUniform(
                "uMinY",
                curve.minY / 255f,
            )
            setFloatUniform(
                "uMaxY",
                curve.maxY / 255f,
            )
            setFloatUniform(
                "uTintColor",
                tintColor.red,
                tintColor.green,
                tintColor.blue,
                tintColor.alpha,
            )
        }
        val colorEffect = RenderEffect.createRuntimeShaderEffect(
            shader,
            "content",
        )
        val combined = if (scaledRadiusPx >= 0.5f) {
            val blurEffect = RenderEffect.createBlurEffect(
                scaledRadiusPx,
                scaledRadiusPx,
                Shader.TileMode.CLAMP,
            )
            RenderEffect.createChainEffect(
                colorEffect,
                blurEffect,
            )
        } else {
            colorEffect
        }
        OneUiBuiltEffect(
            renderEffect = combined.asComposeRenderEffect(),
            tintBakedInShader = true,
        )
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.S)
    private fun buildColorMatrixEffect(
        scaledRadiusPx: Float,
        curve: OneUiColorCurve,
    ): OneUiBuiltEffect? = runCatching {
        val matrix = ColorMatrix().apply {
            setSaturation(curve.saturation)
        }
        val scale = (curve.maxY - curve.minY) / 255f
        val offset = curve.minY
        val rangeMatrix = ColorMatrix(
            floatArrayOf(
                scale,
                0f,
                0f,
                0f,
                offset,
                0f,
                scale,
                0f,
                0f,
                offset,
                0f,
                0f,
                scale,
                0f,
                offset,
                0f,
                0f,
                0f,
                1f,
                0f,
            ),
        )
        matrix.postConcat(rangeMatrix)
        val colorEffect = RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(matrix),
        )
        val combined = if (scaledRadiusPx >= 0.5f) {
            val blurEffect = RenderEffect.createBlurEffect(
                scaledRadiusPx,
                scaledRadiusPx,
                Shader.TileMode.CLAMP,
            )
            RenderEffect.createChainEffect(
                colorEffect,
                blurEffect,
            )
        } else {
            colorEffect
        }
        OneUiBuiltEffect(
            renderEffect = combined.asComposeRenderEffect(),
            tintBakedInShader = false,
        )
    }.getOrNull()
}
