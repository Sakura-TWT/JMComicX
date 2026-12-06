// 本文件基于 MIUIX 的 GlassSearchOverlay 实现改写而来（vendored，非调用库 API），保留原始版权声明：
//
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
//
// 源文件：miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassSearchOverlay.kt (v0.9.5-rc02)
//
// 与上游的差异：
// 1. queryState 由调用方持有并作为参数传入：上游在内部 rememberTextFieldState() 并在每次展开时
//    清空，调用方无法预填查询（详情页点标签/作者跳转搜索需要带着关键词进来）。
// 2. 展开时不再自动 clearText()：清空/预填的时机完全交给调用方。
// 3. 键盘动作改为 ImeAction.Search（视觉上是搜索键），动作本身仍只是收起键盘——
//    本应用的搜索是输入即搜（防抖），不需要显式提交。
// 4. 去掉了 rememberGlassSearchBarAlpha / glassSearchBarTransition 两个公开 helper
//    （库中仍可直接用，本应用未使用）。
package dev.jmx.client.effect.glass

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.offset
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Close
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

// Map one second of spring motion onto the 400ms search transition.
private val SearchModeEasing: Easing = run {
    val omega = 2.0 * PI / 0.75f
    val stiffness = (omega * omega).toFloat()
    val damping = (0.98f * 2.0 * omega).toFloat()
    val decay = -damping / 2f
    val frequency = sqrt(-(damping.toDouble() * damping - stiffness.toDouble() * 4)).toFloat() / 2f
    val sineCoefficient = decay / frequency
    Easing { fraction ->
        (
            1.0 + exp((decay * fraction).toDouble()) *
                (-cos((frequency * fraction).toDouble()) + sineCoefficient * sin((frequency * fraction).toDouble()))
            ).toFloat()
    }
}

/** Default values for [JmxGlassSearchOverlay]. */
private val SearchOverlayProgressiveGradient = ProgressiveBlur.Top.copy(curve = 0.5f)

/** Default values for [JmxGlassSearchOverlay]. */
object JmxGlassSearchOverlayDefaults {
    val BarHeight = 44.dp
    val HorizontalPadding = GlassTopAppBarDefaults.HorizontalPadding
    val VerticalPadding = 4.dp
    val ProgressiveBlurOverhang = 24.dp

    @Composable
    fun material(): GlassMaterial = GlassNavigationRailDefaults.material()

    @Composable
    @ReadOnlyComposable
    fun stroke(): EdgeStroke = GlassNavigationRailDefaults.stroke()

    fun shadow(): GlassShadow = GlassShadows.Float
}

/**
 * A full-screen glass search overlay with a progressive blur header band and
 * glassmorphic search bar + cancel button.
 */
@Composable
@NonRestartableComposable
fun JmxGlassSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    queryState: TextFieldState,
    modifier: Modifier = Modifier,
    horizontalInsetsModifier: Modifier = Modifier,
    label: String = "Search",
    scrollOffset: () -> Float = { 0f },
    topInsets: WindowInsets = WindowInsets.statusBars,
    searchTopPadding: () -> Dp = { 0.dp },
    blurEnabled: Boolean = true,
    style: GlassStyle = GlassDefaults.Style,
    material: GlassMaterial = JmxGlassSearchOverlayDefaults.material(),
    stroke: EdgeStroke? = JmxGlassSearchOverlayDefaults.stroke(),
    shadow: GlassShadow? = JmxGlassSearchOverlayDefaults.shadow(),
    searchIcon: ImageVector = MiuixIcons.Basic.Search,
    closeIcon: ImageVector = MiuixIcons.Basic.Close,
    content: @Composable ColumnScope.(String) -> Unit = {},
) = JmxGlassSearchOverlay(
    expanded = expanded,
    onDismissRequest = onDismissRequest,
    scrollMaterialThreshold = Dp.Unspecified,
    queryState = queryState,
    modifier = modifier,
    horizontalInsetsModifier = horizontalInsetsModifier,
    label = label,
    scrollOffset = scrollOffset,
    topInsets = topInsets,
    searchTopPadding = searchTopPadding,
    blurEnabled = blurEnabled,
    style = style,
    material = material,
    stroke = stroke,
    shadow = shadow,
    searchIcon = searchIcon,
    closeIcon = closeIcon,
    content = content,
)

/**
 * A full-screen search overlay that transitions the input and cancel button from a solid fill to glass
 * as results scroll under it.
 *
 * @param scrollMaterialThreshold The result-list scroll distance before the input and cancel button gain glass.
 *   [Dp.Unspecified] keeps both glass at all scroll positions.
 * @param scrollOffset The result-list scroll offset in pixels, or zero when there are no results.
 */
@Composable
fun JmxGlassSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    scrollMaterialThreshold: Dp,
    queryState: TextFieldState,
    modifier: Modifier = Modifier,
    horizontalInsetsModifier: Modifier = Modifier,
    label: String = "Search",
    scrollOffset: () -> Float = { 0f },
    topInsets: WindowInsets = WindowInsets.statusBars,
    searchTopPadding: () -> Dp = { 0.dp },
    blurEnabled: Boolean = true,
    style: GlassStyle = GlassDefaults.Style,
    material: GlassMaterial = JmxGlassSearchOverlayDefaults.material(),
    stroke: EdgeStroke? = JmxGlassSearchOverlayDefaults.stroke(),
    shadow: GlassShadow? = JmxGlassSearchOverlayDefaults.shadow(),
    searchIcon: ImageVector = MiuixIcons.Basic.Search,
    closeIcon: ImageVector = MiuixIcons.Basic.Close,
    content: @Composable ColumnScope.(String) -> Unit = {},
) {
    val transition = updateTransition(expanded, label = "glassSearch")
    val progress = transition.animateFloat(
        transitionSpec = { tween(400, easing = SearchModeEasing) },
        label = "glassSearchGeometry",
    ) { if (it) 1f else 0f }
    val cancelAlpha = transition.animateFloat(
        transitionSpec = { tween(150, delayMillis = if (targetState) 100 else 0, easing = LinearEasing) },
        label = "glassSearchCancelMaterial",
    ) { if (it) 1f else 0f }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val direction = LocalLayoutDirection.current
    val active by remember(expanded, progress) {
        computedStateOf { expanded || progress.value > 1f / 255f }
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            focusRequester.requestFocus()
            keyboard?.show()
        } else if (active) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    if (!active) return
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = expanded,
        onBackCompleted = onDismissRequest,
    )
    val colors = MiuixTheme.colorScheme
    val mutedColor = if (MiuixTheme.isDynamicColor) colors.onSurfaceVariantSummary else colors.disabledOnSurface
    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent {
                if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) {
                    onDismissRequest()
                    true
                } else {
                    false
                }
            },
    ) {
        // Block input through the faded bar and its padding until exit completes.
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind { drawRect(colors.surface.copy(alpha = progress.value.coerceIn(0f, 1f))) }
                .clickable(interactionSource = null, indication = null) { keyboard?.hide() },
        )
        val blurActive = blurEnabled && isRuntimeShaderSupported()
        val contentBackdrop = if (blurActive) rememberLayerBackdrop() else null
        val currentScrollOffset by rememberUpdatedState(scrollOffset)
        val pillMaterialProgress = if (contentBackdrop != null && scrollMaterialThreshold.isSpecified) {
            val thresholdPx = with(LocalDensity.current) { scrollMaterialThreshold.toPx() }
            val hasOverlap by remember(thresholdPx) { computedStateOf { currentScrollOffset() > thresholdPx } }
            animateFloatAsState(
                targetValue = if (expanded && hasOverlap) 1f else 0f,
                animationSpec = tween(450, easing = LinearEasing),
                label = "glassSearchPillMaterial",
            )
        } else {
            null
        }
        val baseBandHeight = JmxGlassSearchOverlayDefaults.BarHeight +
            JmxGlassSearchOverlayDefaults.VerticalPadding * 2 + JmxGlassSearchOverlayDefaults.ProgressiveBlurOverhang
        val bandLayoutModifier = remember(topInsets, searchTopPadding, baseBandHeight) {
            Modifier.layout { measurable, constraints ->
                val bandHeightPx = (topInsets.getTop(this) + (searchTopPadding() + baseBandHeight).roundToPx())
                    .coerceIn(0, constraints.maxHeight)
                val placeable = measurable.measure(constraints.copy(minHeight = bandHeightPx, maxHeight = bandHeightPx))
                layout(placeable.width, bandHeightPx) { placeable.placeRelative(0, 0) }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                    .background(colors.surface),
            ) {
                SearchOverlayContent(queryState, content)
            }
            if (contentBackdrop != null) {
                val blendColors = remember(colors.surface) {
                    listOf(BlendColorEntry(colors.surface.copy(alpha = 0.3f)))
                }
                val blurColors = BlurDefaults.blurColors(blendColors = blendColors)
                val rampDistancePx = with(LocalDensity.current) { GlassTopAppBarDefaults.ProgressiveBlurRampDistance.toPx() }
                val bandActive by remember(rampDistancePx) {
                    computedStateOf { (currentScrollOffset() / rampDistancePx).coerceIn(0f, 1f) > 0.001f }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(bandLayoutModifier)
                        .graphicsLayer {
                            alpha = (scrollOffset() / GlassTopAppBarDefaults.ProgressiveBlurRampDistance.toPx()).coerceIn(0f, 1f)
                        }
                        .progressiveTextureBlur(
                            backdrop = contentBackdrop,
                            shape = RectangleShape,
                            gradient = SearchOverlayProgressiveGradient,
                            blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                            colors = blurColors,
                            enabled = bandActive,
                        ),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(bandLayoutModifier)
                        .graphicsLayer {
                            alpha = (scrollOffset() / GlassTopAppBarDefaults.ProgressiveBlurRampDistance.toPx()).coerceIn(0f, 1f)
                        }
                        .drawWithCache {
                            val insetFraction = (topInsets.getTop(this).toFloat() / size.height.coerceAtLeast(1f)).coerceIn(0f, 0.8f)
                            val fadeBrush = Brush.verticalGradient(
                                0f to colors.surface,
                                insetFraction to colors.surface,
                                0.82f to colors.surface.copy(alpha = 0.85f),
                                1f to Color.Transparent,
                            )
                            onDrawBehind { drawRect(fadeBrush) }
                        },
                )
            }
            val pillShape = remember { GlassShape(JmxGlassSearchOverlayDefaults.BarHeight / 2) }
            val glassPillModifier = if (contentBackdrop != null) {
                Modifier
                    .glassShadow(pillShape, shadow, 1f)
                    .glass(
                        backdrop = contentBackdrop,
                        shape = pillShape,
                        style = style,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    )
            } else {
                Modifier.background(colors.surfaceContainerHigh, CircleShape)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(horizontalInsetsModifier)
                    .windowInsetsPadding(topInsets)
                    .layout { measurable, constraints ->
                        val top = searchTopPadding().roundToPx().coerceIn(0, constraints.maxHeight)
                        val placeable = measurable.measure(constraints.offset(vertical = -top))
                        layout(placeable.width, placeable.height + top) {
                            placeable.placeRelative(0, top)
                        }
                    }
                    .padding(
                        horizontal = JmxGlassSearchOverlayDefaults.HorizontalPadding,
                        vertical = JmxGlassSearchOverlayDefaults.VerticalPadding,
                    )
                    .graphicsLayer { translationY = -topInsets.getTop(this) * (1f - progress.value) },
            ) {
                BasicTextField(
                    state = queryState,
                    enabled = expanded,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MiuixTheme.textStyles.body1.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { keyboard?.hide() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val endSpace = (54.dp.toPx() * progress.value).toInt()
                            val width = (constraints.maxWidth - endSpace).coerceAtLeast(0)
                            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .height(JmxGlassSearchOverlayDefaults.BarHeight)
                        .focusRequester(focusRequester),
                    decorator = { field ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (pillMaterialProgress == null) glassPillModifier else Modifier),
                        ) {
                            if (pillMaterialProgress != null && contentBackdrop != null) {
                                ScrollSearchPillBackground(
                                    backdrop = contentBackdrop,
                                    shape = pillShape,
                                    fill = colors.surfaceContainerHigh,
                                    style = style,
                                    material = material,
                                    stroke = stroke,
                                    shadow = shadow,
                                    progress = { pillMaterialProgress.value },
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    searchIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = mutedColor,
                                )
                                Box(Modifier.weight(1f)) {
                                    if (queryState.text.isEmpty()) Text(label, color = mutedColor, style = MiuixTheme.textStyles.body1)
                                    field()
                                }
                                if (queryState.text.isNotEmpty()) {
                                    SearchClearButton(
                                        onClick = {
                                            queryState.clearText()
                                            focusRequester.requestFocus()
                                        },
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    },
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .graphicsLayer {
                            val fraction = progress.value
                            translationX = 66.dp.toPx() * (1f - fraction) * if (direction == LayoutDirection.Ltr) 1f else -1f
                            scaleX = fraction
                            scaleY = fraction
                            alpha = cancelAlpha.value
                            val blur = 50f * (1f - cancelAlpha.value)
                            renderEffect = if (blurActive && blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                        },
                ) {
                    if (pillMaterialProgress != null && contentBackdrop != null) {
                        ScrollSearchPillBackground(
                            backdrop = contentBackdrop,
                            shape = pillShape,
                            fill = colors.surfaceContainerHigh,
                            style = style,
                            material = material,
                            stroke = stroke,
                            shadow = shadow,
                            progress = { pillMaterialProgress.value },
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    IconButton(
                        onClick = onDismissRequest,
                        enabled = expanded,
                        modifier = Modifier
                            .size(JmxGlassSearchOverlayDefaults.BarHeight)
                            .then(if (pillMaterialProgress == null) glassPillModifier else Modifier),
                    ) {
                        Icon(
                            closeIcon,
                            contentDescription = "关闭搜索",
                            modifier = Modifier.size(28.dp),
                            tint = colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollSearchPillBackground(
    backdrop: Backdrop,
    shape: GlassShape,
    fill: Color,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    shadow: GlassShadow?,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val currentProgress by rememberUpdatedState(progress)
    val showGlass by remember { computedStateOf { currentProgress() > 0.001f } }
    // 上游调用的是 internal 的 lambda 版 glassShadow；vendored 只能用公开的值版，
    // 代价是 450ms 材质过渡期间这个小胶囊逐帧重组（可忽略）。
    Box(
        modifier = modifier
            .glassShadow(shape, shadow, currentProgress())
            .background(fill, shape),
    ) {
        if (showGlass) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = currentProgress() }
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        style = style,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    ),
            )
        }
    }
}

@Composable
private fun ColumnScope.SearchOverlayContent(
    queryState: TextFieldState,
    content: @Composable ColumnScope.(query: String) -> Unit,
) {
    content(queryState.text.toString())
}
