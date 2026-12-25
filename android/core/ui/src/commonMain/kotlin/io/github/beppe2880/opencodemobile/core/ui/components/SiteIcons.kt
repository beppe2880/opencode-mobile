package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import io.github.beppe2880.opencodemobile.core.domain.LinkInfoRepository
import io.github.beppe2880.opencodemobile.core.domain.PublicSites
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Finds the icons and titles of links; null where nothing may be downloaded (previews, the demo). */
val LocalLinkInfo = staticCompositionLocalOf<LinkInfoRepository?> { null }

/** The icons drawn since the app started, by domain and size: each is read and decoded once. */
private object SiteIcons {
    data class Key(val domain: String, val side: Int)

    private val images = MutableStateFlow(emptyMap<Key, ProjectIconImage>())

    fun known(key: Key): ProjectIconImage? = images.value[key]

    suspend fun load(key: Key, url: String, info: LinkInfoRepository?): ProjectIconImage? {
        known(key)?.let { return it }
        val bundled = if (key.domain in BUNDLED) runCatching { Res.readBytes("files/site_icons/${key.domain}.png") }.getOrNull() else null
        val bytes = bundled ?: info?.siteIcon(url) ?: return null
        val image = withContext(Dispatchers.Default) { decodeIcon(bytes, key.side) } ?: return null
        images.update { (if (it.size >= MAX_ENTRIES) it - it.keys.first() else it) + (key to image) }
        return image
    }

    private const val MAX_ENTRIES = 256
}

/**
 * The icon of the site [url] belongs to, [size] wide; a globe until it is there or when there is
 * none. With [load] off only an icon already in memory shows. Decorative: the site is named beside it.
 */
@Composable
fun OcSiteIcon(url: String, size: Dp, modifier: Modifier = Modifier, load: Boolean = true) {
    val c = OcTheme.colors
    val info = LocalLinkInfo.current
    val side = with(LocalDensity.current) { size.roundToPx() }
    val key = remember(url, side) { PublicSites.domainToSend(url)?.let { SiteIcons.Key(it, side) } }
    var image by remember(key) { mutableStateOf(key?.let(SiteIcons::known)) }
    if (load && image == null && key != null) LaunchedEffect(key, info) { image = SiteIcons.load(key, url, info) }
    val shown = image
    // Already known when first drawn: no fade. One that arrives later takes the globe's place softly.
    val alpha by animateFloatAsState(if (shown == null) 0f else 1f, OcTheme.motion.fadeSpec, label = "siteIcon")
    Box(modifier, contentAlignment = Alignment.Center) {
        if (alpha < 1f) Icon(Icons.Outlined.Language, null, tint = c.iconMuted, modifier = Modifier.fillMaxSize().alpha(1f - alpha))
        if (shown != null) {
            val backing = when {
                !shown.transparent -> Color.Transparent
                c.isDark && shown.brightness < DARK_MARK -> c.bgInverse
                !c.isDark && shown.brightness > LIGHT_MARK -> c.iconBase
                else -> Color.Transparent
            }
            Image(
                bitmap = shown.bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(alpha).clip(RoundedCornerShape(percent = 22)).background(backing),
            )
        }
    }
}

private const val DARK_MARK = 0.12f
private const val LIGHT_MARK = 0.75f

/** Sites whose icon comes with the app, in `files/site_icons`. */
private val BUNDLED = setOf(
    "amazon.com",
    "anthropic.com",
    "apple.com",
    "arxiv.org",
    "bbc.co.uk",
    "bun.sh",
    "cloudflare.com",
    "crates.io",
    "deno.com",
    "dev.to",
    "docker.com",
    "figma.com",
    "flutter.dev",
    "github.com",
    "gitlab.com",
    "go.dev",
    "google.com",
    "gradle.org",
    "huggingface.co",
    "jetbrains.com",
    "kotlinlang.org",
    "kubernetes.io",
    "linear.app",
    "maven.org",
    "medium.com",
    "microsoft.com",
    "mozilla.org",
    "nextjs.org",
    "nixos.org",
    "nodejs.org",
    "notion.so",
    "npmjs.com",
    "nytimes.com",
    "openai.com",
    "opencode.ai",
    "postgresql.org",
    "pypi.org",
    "python.org",
    "react.dev",
    "reddit.com",
    "rust-lang.org",
    "stackexchange.com",
    "stackoverflow.com",
    "svelte.dev",
    "tailwindcss.com",
    "typescriptlang.org",
    "vercel.com",
    "vuejs.org",
    "w3.org",
    "wikipedia.org",
    "x.com",
    "ycombinator.com",
    "youtube.com",
)
