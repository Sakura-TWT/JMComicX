// 本文件基于 MIUIX 的 GlassScrollableTabRow 实现改写而来（vendored，非调用库 API），保留原始版权声明：
//
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
//
// 源文件：miuix-glass/src/commonMain/kotlin/top/yukonga/miuix/kmp/glass/GlassTabRow.kt (v0.9.5-rc02)
//
// 与上游的差异：
// 1. 选中项自动居中：上游用 rememberScrollState() 私有滚动状态，分页器滑到后面的分类时
//    标签行不会跟着滚动（首页分类多，用户得自己把标签扒拉出来）。这里在选中下标变化时
//    把选中标签动画滚动到视口中央，首次落位直接 snap。策略沿用 vendored JmxTabRow 的
//    "首次 snap、之后 animate"。
// 2. badgedTabs：在标签胶囊右上角画一个 error 色红点（书架分组的更新提示），
//    位置与大小对齐 vendored JmxTabRow 的角标。
// 3. 去掉了 LocalGlassHeaderContext 集成（miuix internal API，仅在 GlassTopAppBar
//    内部嵌套时才需要；本应用的玻璃标签行直接吃页面 backdrop）。
package dev.jmx.client.effect.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassTabColors
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.ShaderBrushCache
import top.yukonga.miuix.kmp.material.drawGlassEdge
import top.yukonga.miuix.kmp.material.drawGlassRim
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * HyperOS 4 玻璃滚动标签行：每个标签一粒玻璃胶囊，选中态为主题色填充。
 *
 * @param tabs 标签文本，需互不相同（内部以文本做 key）。
 * @param selectedIndex 当前选中下标。
 * @param onSelect 点按回调。
 * @param backdrop 页面采样背景层；为 null（设备不支持 RuntimeShader）时退化为静态填充。
 * @param badgedTabs 需要在右上角画红点的标签下标集合。
 */
@Composable
fun JmxGlassScrollableTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    style: GlassStyle = GlassDefaults.Style,
    alpha: Float = 1f,
    surfaceAlpha: Float = 1f,
    stroke: EdgeStroke? = GlassTabRowDefaults.stroke(),
    shadow: GlassShadow? = GlassShadows.Float,
    material: GlassMaterial? = GlassTabRowDefaults.material(),
    height: Dp = GlassTabRowDefaults.Height,
    tabGap: Dp = GlassTabRowDefaults.TabGap,
    minTabWidth: Dp = GlassTabRowDefaults.MinTabWidth,
    badgedTabs: Set<Int> = emptySet(),
    colors: GlassTabColors = GlassTabRowDefaults.primaryColors(),
) {
    if (tabs.isEmpty()) return
    val index = selectedIndex.coerceIn(0, tabs.lastIndex)
    val shape = GlassTabRowDefaults.shape(height)
    val resolvedBackdrop = backdrop?.takeIf { isRuntimeShaderSupported() }
    val targetRamp = if (resolvedBackdrop != null) surfaceAlpha.coerceIn(0f, 1f) else 0f
    val rampState = animateFloatAsState(
        targetValue = targetRamp,
        animationSpec = GlassTabMaterialTransitionSpec,
        label = "jmxGlassTabRamp",
    )
    val showGlass by remember(resolvedBackdrop) {
        computedStateOf { resolvedBackdrop != null && rampState.value > 0.001f }
    }
    val badgeColor = MiuixTheme.colorScheme.error

    val scrollState = rememberScrollState()
    var rowCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tabCoordinates = remember { mutableStateMapOf<Int, LayoutCoordinates>() }
    var didInitialSnap by remember { mutableStateOf(false) }

    // 选中项居中：onGloballyPositioned 回报的是随滚动平移后的视口坐标，
    // 加上 scrollState.value 还原出内容坐标，再以视口中心为目标换算滚动量。
    LaunchedEffect(index) {
        val pair = snapshotFlow {
            val row = rowCoordinates?.takeIf { it.isAttached }
            val tab = tabCoordinates[index]?.takeIf { it.isAttached }
            if (row != null && tab != null) row to tab else null
        }.filterNotNull().first()
        val (row, tab) = pair
        val contentX = row.localPositionOf(tab).x + scrollState.value
        val target = (contentX + tab.size.width / 2f - row.size.width / 2f)
            .fastRoundToInt()
            .coerceIn(0, scrollState.maxValue)
        if (didInitialSnap) {
            scrollState.animateScrollTo(target)
        } else {
            scrollState.scrollTo(target)
            didInitialSnap = true
        }
    }

    // Reserve vertical bleed inside horizontalScroll so its clipToBounds never cuts tab shadows.
    Box(
        modifier = modifier.layout { measurable, constraints ->
            val padPx = ScrollableGlassTabShadowPadding.roundToPx()
            val looseConstraints = constraints.copy(
                minHeight = 0,
                maxHeight = if (constraints.maxHeight == Constraints.Infinity) {
                    Constraints.Infinity
                } else {
                    constraints.maxHeight + padPx * 2
                },
            )
            val placeable = measurable.measure(looseConstraints)
            val layoutHeight = (placeable.height - padPx * 2).coerceAtLeast(0)
            layout(placeable.width, layoutHeight) {
                placeable.placeRelative(0, -padPx)
            }
        },
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .onGloballyPositioned { rowCoordinates = it }
                .padding(vertical = ScrollableGlassTabShadowPadding)
                .padding(contentPadding)
                .height(height)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(tabGap),
        ) {
            tabs.forEachIndexed { position, label ->
                // 上游以 label 做 key：书架分组名由用户自定义，重名会直接
                // "Key was used multiple times" 崩溃。这里按位置 key。
                key(position) {
                    val selected = position == index
                    val interactionSource = remember { MutableInteractionSource() }
                    val edgeBrushCache = remember { ShaderBrushCache() }
                    val target = animateColorAsState(
                        targetValue = if (selected) colors.selectedContainerColor else colors.containerColor,
                        animationSpec = GlassMotion.navContent(),
                        label = "jmxGlassTabContainer",
                    )
                    val contentColorState = animateColorAsState(
                        targetValue = if (selected) colors.selectedContentColor else colors.contentColor,
                        animationSpec = GlassMotion.navContent(),
                        label = "jmxGlassTabContent",
                    )
                    val contentColorProducer = remember { ColorProducer { contentColorState.value } }
                    val rim = animateFloatAsState(
                        targetValue = if (selected) 0f else colors.restingStrokeAlpha,
                        animationSpec = GlassMotion.navContentFloat(),
                        label = "jmxGlassTabRim",
                    )
                    fun containerColor(): Color {
                        val settled = target.value
                        return if (selected) {
                            settled
                        } else {
                            lerp(
                                colors.restingContainerColor,
                                settled,
                                if (resolvedBackdrop != null) rampState.value else 0f,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(min = minTabWidth)
                            .onGloballyPositioned { tabCoordinates[position] = it }
                            .glassShadow(shape, shadow, alpha * if (resolvedBackdrop != null) rampState.value else 1f)
                            .clip(shape)
                            .drawBehind {
                                if (!selected) {
                                    drawRect(colors.restingContainerColor)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (resolvedBackdrop != null) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .graphicsLayer { this.alpha = if (showGlass) rampState.value else 0f }
                                    .glass(
                                        backdrop = resolvedBackdrop,
                                        shape = shape,
                                        style = style,
                                        alpha = alpha,
                                        material = material,
                                        stroke = stroke,
                                        enabled = showGlass,
                                        shading = false,
                                    ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(min = minTabWidth)
                                .drawBehind {
                                    val settled = target.value
                                    val currentRamp = if (resolvedBackdrop != null) rampState.value else 0f
                                    if (selected) {
                                        drawRect(settled)
                                    } else if (settled.alpha > 0f) {
                                        val fillAlpha = if (settled != colors.containerColor) 1f else currentRamp
                                        if (fillAlpha > 0f) {
                                            drawRect(settled.copy(alpha = settled.alpha * fillAlpha))
                                        }
                                    }
                                }
                                .drawWithContent {
                                    drawContent()
                                    val currentRamp = if (resolvedBackdrop != null) rampState.value else 0f
                                    val restingRim = alpha * (1f - currentRamp) * rim.value
                                    if (restingRim > 0.001f) {
                                        if (stroke != null) {
                                            drawGlassEdge(shape, stroke, style, containerColor(), restingRim, brushCache = edgeBrushCache)
                                        } else {
                                            drawGlassRim(shape, style, containerColor(), restingRim)
                                        }
                                    }
                                    if (position in badgedTabs) {
                                        val radius = GlassTabBadgeRadius.toPx()
                                        val inset = GlassTabBadgeInset.toPx()
                                        drawCircle(
                                            color = badgeColor,
                                            radius = radius,
                                            center = androidx.compose.ui.geometry.Offset(
                                                x = size.width - radius - inset,
                                                y = radius + inset,
                                            ),
                                        )
                                    }
                                }
                                .selectable(
                                    selected = selected,
                                    onClick = { onSelect(position) },
                                    role = Role.Tab,
                                    interactionSource = interactionSource,
                                    indication = remember { MiuixIndication() },
                                )
                                .padding(
                                    horizontal = GlassTabRowDefaults.TabPaddingHorizontal,
                                    vertical = GlassTabRowDefaults.TabPaddingVertical,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!selected) {
                                Text(
                                    text = label,
                                    style = MiuixTheme.textStyles.subtitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = EmptyDrawWithContent,
                                )
                            }
                            Text(
                                text = label,
                                color = contentColorProducer,
                                style = if (selected) {
                                    MiuixTheme.textStyles.subtitle
                                } else {
                                    MiuixTheme.textStyles.body2
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val EmptyDrawWithContent = Modifier.drawWithContent {}

private val ScrollableGlassTabShadowPadding = 20.dp

private val GlassTabMaterialTransitionSpec = tween<Float>(450, easing = LinearEasing)

private val GlassTabBadgeRadius = 3.dp
private val GlassTabBadgeInset = 6.dp
