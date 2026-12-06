package dev.jmx.client.effect.glass

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

/*
 * 全 app 统一的 OS4 玻璃顶栏封装。对齐 VNDB 的用法：官方 GlassTopAppBar + progressiveBlur，
 * 导航/操作按钮由调用方用 GlassIconButton 组合，按钮材质自动继承顶栏头部上下文。
 * backdrop 为 null（RuntimeShader 不可用或未提供采样层）时官方实现退化为渐变/纯色兜底。
 * 大号标题展开能力在各屏都用不到，统一关掉保持 SmallTopAppBar 的语义。
 */
@Composable
fun JmxGlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    backdrop: Backdrop? = null,
    scrollBehavior: ScrollBehavior? = null,
    titleAlpha: () -> Float = { 1f },
    backgroundAlpha: () -> Float = { 1f },
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    GlassTopAppBar(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        expandable = false,
        progressiveBlur = backdrop != null,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        titleAlpha = titleAlpha,
        backgroundAlpha = backgroundAlpha,
        navigationIcon = navigationIcon,
        actions = actions,
        bottomContent = bottomContent,
    )
}
