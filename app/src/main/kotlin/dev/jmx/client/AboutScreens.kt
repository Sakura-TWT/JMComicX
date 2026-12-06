package dev.jmx.client

import android.app.Activity
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import androidx.compose.ui.input.nestedscroll.nestedScroll
import dev.jmx.client.effect.glass.JmxGlassTopBar
import dev.jmx.client.effect.rememberBarBackdrop
import dev.jmx.client.effect.usesDarkEffectPreset

internal data class ThirdPartyLibrary(
    val name: String,
    val license: String,
    val url: String,
)

internal val thirdPartyLibraries = listOf(
    ThirdPartyLibrary("Compose Miuix", "Apache-2.0", "https://github.com/compose-miuix-ui/miuix"),
    ThirdPartyLibrary("AndroidLiquidGlass", "Apache-2.0", "https://github.com/Kyant0/AndroidLiquidGlass"),
    ThirdPartyLibrary("JMComic-Crawler-Python", "MIT", "https://github.com/hect0x7/JMComic-Crawler-Python"),
    ThirdPartyLibrary("AndroidX / Jetpack Compose", "Apache-2.0", "https://source.android.com/docs/setup/about/licenses"),
    ThirdPartyLibrary("Kotlin", "Apache-2.0", "https://github.com/JetBrains/kotlin"),
    ThirdPartyLibrary("Coil", "Apache-2.0", "https://github.com/coil-kt/coil"),
    ThirdPartyLibrary("OkHttp", "Apache-2.0", "https://github.com/square/okhttp"),
    ThirdPartyLibrary("Gson", "Apache-2.0", "https://github.com/google/gson"),
    ThirdPartyLibrary("OpenCC4J", "Apache-2.0", "https://github.com/houbb/opencc4j"),
    ThirdPartyLibrary("WebP ImageIO", "Apache-2.0", "https://github.com/usefulness/webp-imageio"),
)

@Composable
internal fun AboutScreen(
    innerPadding: PaddingValues,
    onBack: () -> Unit,
    onThirdParty: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val uriHandler = LocalUriHandler.current
    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "开发版"
    }
    DisposableEffect(activity) {
        val window = activity?.window
        @Suppress("DEPRECATION")
        val previousStatusBarColor = window?.statusBarColor
        @Suppress("DEPRECATION")
        window?.statusBarColor = AndroidColor.TRANSPARENT
        onDispose {
            if (previousStatusBarColor != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = previousStatusBarColor
            }
        }
    }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var heroHeight by remember { mutableStateOf(170.dp) }
    val scrollProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                val spacer = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key == ABOUT_HERO_SPACER_KEY }
                if (spacer != null && spacer.size > 0) {
                    (listState.firstVisibleItemScrollOffset.toFloat() / spacer.size)
                        .coerceIn(0f, 1f)
                } else {
                    0f
                }
            }
        }
    }
    val backdrop = rememberBarBackdrop()

    val scrollBehavior = MiuixScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            // 对齐 VNDB 关于页：玻璃顶栏随滚动显影，返回按钮为玻璃包裹。
            JmxGlassTopBar(
                scrollBehavior = scrollBehavior,
                title = "关于",
                backdrop = backdrop,
                titleAlpha = { ((scrollProgress - 0.35f) / 0.65f).coerceIn(0f, 1f) },
                backgroundAlpha = { scrollProgress },
                navigationIcon = {
                    GlassIconButton(onClick = onBack) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = "返回",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { pagePadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            MiuixAboutBackdrop(
                backdrop = backdrop,
                scrollProgress = { scrollProgress },
            )
            MiuixForegroundBlurHero(
                version = version,
                backdrop = backdrop,
                scrollProgress = { scrollProgress },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = pagePadding.calculateTopPadding() + ABOUT_LOGO_TOP_OFFSET)
                    .onSizeChanged { size ->
                        with(density) { heroHeight = size.height.toDp() }
                    },
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = pagePadding.calculateTopPadding(),
                    bottom = pagePadding.calculateBottomPadding() +
                        innerPadding.calculateBottomPadding() + 24.dp,
                ),
            ) {
                item(key = ABOUT_HERO_SPACER_KEY) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight + ABOUT_LOGO_TOP_OFFSET + ABOUT_CONTENT_BOTTOM_GAP),
                    )
                }
                item(key = "about-project") {
                    AboutOptionCard(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        backdrop = backdrop,
                    ) {
                        ArrowPreference(
                            title = "项目地址",
                            endActions = { AboutValueText("GitHub") },
                            onClick = { uriHandler.openUri(PROJECT_URL) },
                        )
                    }
                }
                item(key = "about-open-source") {
                    AboutOptionCard(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        backdrop = backdrop,
                    ) {
                        ArrowPreference(
                            title = "开源协议",
                            endActions = { AboutValueText("GPL-3.0") },
                            onClick = { uriHandler.openUri(PROJECT_LICENSE_URL) },
                        )
                        ArrowPreference(
                            title = "第三方开源库",
                            summary = "依赖、用途、协议及项目地址",
                            onClick = onThirdParty,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 关于页选项卡。底色保持透明，模糊混合用光度 / 叠加而不是不透明的 SrcOver，
 * 这样背后的流光可以穿过来，沿用 MIUIX 的主题容器色与官方 textureBlur。
 */
@Composable
private fun AboutOptionCard(
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = MiuixTheme.colorScheme.surface.usesDarkEffectPreset()
    // 混合色对齐 VNDB 关于页：暗色用光度灰，亮色用蓝色叠加 + 白色强光，
    // 让背后的流光以玻璃质感透出来而不是简单盖一层半透明底色。
    val blendColors = remember(dark) {
        if (dark) {
            listOf(BlendColorEntry(Color(0x757A7A7A), BlurBlendMode.Luminosity))
        } else {
            listOf(
                BlendColorEntry(Color(0x340034F9), BlurBlendMode.Overlay),
                BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
            )
        }
    }
    val blurEnabled = backdrop != null
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (blurEnabled) {
                    Modifier.textureBlur(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(16.dp),
                        blurRadius = if (dark) 72f else 64f,
                        noiseCoefficient = BlurDefaults.NoiseCoefficient,
                        colors = BlurDefaults.blurColors(blendColors = blendColors),
                        enabled = true,
                    )
                } else {
                    Modifier
                },
            ),
        cornerRadius = 16.dp,
        colors = GlassCardDefaults.colors(
            if (blurEnabled) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer,
            MiuixTheme.colorScheme.onSurface,
        ),
        content = content,
    )
}

@Composable
private fun AboutValueText(value: String) {
    Text(
        text = value,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}

@Composable
internal fun ThirdPartyListScreen(
    innerPadding: PaddingValues,
) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 8.dp,
            bottom = innerPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "third-party-card") {
            Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                thirdPartyLibraries.forEach { library ->
                    ArrowPreference(
                        title = library.name,
                        summary = library.license,
                        onClick = { uriHandler.openUri(library.url) },
                    )
                }
            }
        }
    }
}

private const val ABOUT_HERO_SPACER_KEY = "about-hero-spacer"
private const val PROJECT_URL = "https://github.com/Sakura-TWT/JMComicX"
private const val PROJECT_LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"
private val ABOUT_LOGO_TOP_OFFSET = 92.dp
private val ABOUT_CONTENT_BOTTOM_GAP = 126.dp
