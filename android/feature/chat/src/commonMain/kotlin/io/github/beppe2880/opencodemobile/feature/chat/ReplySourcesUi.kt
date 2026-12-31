package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.github.beppe2880.opencodemobile.core.domain.GitHubPage
import io.github.beppe2880.opencodemobile.core.domain.GitHubPageRef
import io.github.beppe2880.opencodemobile.core.domain.ReplySource
import io.github.beppe2880.opencodemobile.core.domain.ReplySources
import io.github.beppe2880.opencodemobile.core.ui.components.LocalLinkInfo
import io.github.beppe2880.opencodemobile.core.ui.components.OcDropdownMenu
import io.github.beppe2880.opencodemobile.core.ui.components.OcMenuItem
import io.github.beppe2880.opencodemobile.core.ui.components.OcSiteIcon
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextShare
import io.github.beppe2880.opencodemobile.core.ui.theme.OcChatText
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_source_closed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_source_done
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_source_draft
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_source_merged
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_source_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_hidden_everywhere
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_hidden_github
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_hidden_here
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_hide
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_hide_everywhere
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_hide_github
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_share
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sources_undo
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private val TileWidth = 152.dp
private val LoneTileWidth = 280.dp
private val TilePadding = OcSpacing.sm
private val SiteGap = OcSpacing.xs
private val SectionTop = OcSpacing.xs

/**
 * The sources of a reply, or for a moment after "Hide all" what else can be done about them. Takes
 * no room once hidden.
 */
@Composable
internal fun ReplySourcesSection(item: ChatItem.Footer, state: ChatState, onEvent: (ChatEvent) -> Unit, onCopy: (String) -> Unit) {
    val offer = state.sourcesOffer?.takeIf { it.row == item.key }
    val accessibility = LocalAccessibilityManager.current
    val offerMs = state.sourcesOfferMs.let { ms ->
        if (ms == 0L) ms else accessibility?.calculateRecommendedTimeoutMillis(ms, containsText = true, containsControls = true) ?: ms
    }
    val stage = when {
        offer != null -> Stage.Offer(offer.hidden)
        state.lists(item.sources) -> Stage.List
        else -> Stage.None
    }
    val motion = OcTheme.motion
    AnimatedContent(
        targetState = stage,
        // Not clipped: the tiles scroll past the margins of the reply.
        transitionSpec = { (motion.fadeIn togetherWith motion.fadeOut).using(SizeTransform(clip = false) { _, _ -> motion.sizeSpec }) },
        label = "sources",
    ) { shown ->
        when (shown) {
            Stage.None -> Spacer(Modifier.fillMaxWidth())
            Stage.List -> Column(Modifier.padding(top = SectionTop).fillMaxWidth().testTag("chat_sources")) {
                SourcesHeader(item.sources.size, onHide = { onEvent(ChatEvent.HideSources(item.key, offerMs)) })
                SourceTiles(item.sources, onCopy)
            }
            is Stage.Offer -> SourcesOfferBar(
                hidden = shown.hidden,
                onHideEverywhere = { onEvent(ChatEvent.HideSourcesEverywhere(offerMs)) },
                onHideGitHubOnly = if (item.sources.all { it.onGitHub }) ({ onEvent(ChatEvent.HideGitHubOnlySources(offerMs)) }) else null,
                onUndo = { onEvent(ChatEvent.UndoHideSources) },
            )
        }
    }
}

private sealed interface Stage {
    data object None : Stage
    data object List : Stage
    data class Offer(val hidden: HiddenSources) : Stage
}

/** The height of the list, known before it is there: see [SourcesRoom]. */
@Composable
private fun sourcesHeight(): Dp = SectionTop + headerHeight() + tileHeight()

@Composable
private fun headerHeight(): Dp = maxOf(32.dp, lineHeight(MaterialTheme.typography.labelMedium) + OcSpacing.sm)

@Composable
private fun tileHeight(): Dp =
    TilePadding * 2 + lineHeight(MaterialTheme.typography.labelSmall) + SiteGap + lineHeight(MaterialTheme.typography.bodySmall) * 2

@Composable
private fun lineHeight(style: TextStyle): Dp = with(LocalDensity.current) { style.lineHeight.toDp() }

/** What stands at the end of the transcript, as far as the sources of the reply are concerned. */
internal enum class ReplyEnd {
    /** A text with sources is being written. */
    Writing,

    /** That text is complete and nothing follows it yet: its footer comes next, or more work. */
    Written,

    /** The turn is over. */
    Closed,

    /** Anything else: tools, thinking, a prompt, a text without sources. */
    Other,
}

internal fun ChatState.replyEnd(): ReplyEnd {
    val last = items.lastOrNull { it !is ChatItem.Working }
    return when {
        !running || items.lastOrNull { it !is ChatItem.Working && it !is ChatItem.User } is ChatItem.Footer -> ReplyEnd.Closed
        last !is ChatItem.Text || !lists(ReplySources.of(last.text)) -> ReplyEnd.Other
        last.streaming -> ReplyEnd.Writing
        else -> ReplyEnd.Written
    }
}

/**
 * Room kept free under a reply with links while it is written, as tall as the list and the footer
 * that come when it ends: the text being read then stays where it is. It closes smoothly as soon
 * as the agent goes on with something else.
 */
@Stable
internal class SourcesRoom(open: Boolean) {
    private val opened = Animatable(if (open) 1f else 0f)
    private var previous: ReplyEnd? = null

    /** The room with everything open; set while composing. */
    var full by mutableStateOf(0.dp)

    /** The footer whose list had no room waiting for it, and so opens smoothly; null for the others. */
    var unfolding by mutableStateOf<String?>(null)
        private set

    /** Read it while measuring: it changes on every frame of the animation. */
    val height: Dp get() = full * opened.value

    /** Called while composing, so a footer is known to unfold before it is first drawn. */
    fun reached(end: ReplyEnd, items: List<ChatItem>) {
        val before = previous
        previous = end
        if (end != ReplyEnd.Closed) unfolding = null
        if (end == ReplyEnd.Closed && before != null && before != ReplyEnd.Closed && opened.value == 0f) {
            unfolding = items.lastOrNull { it is ChatItem.Footer }?.key
        }
    }

    suspend fun settle(end: ReplyEnd, reduced: Boolean) {
        val target = if (end == ReplyEnd.Writing) 1f else 0f
        if (end == ReplyEnd.Written) delay(FOOTER_WAIT_MS)
        if (reduced || end == ReplyEnd.Closed) opened.snapTo(target) else opened.animateTo(target, RoomSpec)
    }
}

@Composable
internal fun rememberSourcesRoom(state: ChatState): SourcesRoom {
    val end = remember(state.items, state.running, state.sourcesHere, state.sourcesByDefault, state.gitHubOnlySources) { state.replyEnd() }
    val room = remember(state.sessionId) { SourcesRoom(open = end == ReplyEnd.Writing) }
    // Measured with the text size of the transcript, where the rows it stands for are drawn.
    OcChatText(state.chatTextScale) {
        // The row of the footer, its margin and the one between two rows, less what leaves with the
        // text: the dot under it, then the row that says the agent is working.
        val whole = sourcesHeight() + FooterRow + OcSpacing.md * 2
        room.full = when (end) {
            ReplyEnd.Closed -> 0.dp
            ReplyEnd.Written -> whole - lineHeight(MaterialTheme.typography.bodySmall) - OcSpacing.xs * 2 - OcSpacing.md
            else -> whole - StreamingDot
        }
    }
    remember(room, end, state.items) { room.reached(end, state.items) }
    val reduced = OcTheme.motion.reduced
    LaunchedEffect(room, end, reduced) { room.settle(end, reduced) }
    return room
}

/** How long a complete text waits for its footer before the room closes: thinking may not show any row. */
private const val FOOTER_WAIT_MS = 1_000L
private val RoomSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)
private val FooterRow = 48.dp
private val StreamingDot = 10.dp

@Composable
private fun SourcesHeader(count: Int, onHide: () -> Unit) {
    val c = OcTheme.colors
    Row(Modifier.fillMaxWidth().height(headerHeight()), verticalAlignment = Alignment.CenterVertically) {
        Text(
            buildAnnotatedString {
                append(stringResource(Res.string.chat_sources))
                withStyle(SpanStyle(color = c.textFaint)) { append("  $count") }
            },
            style = MaterialTheme.typography.labelMedium,
            color = c.textMuted,
            maxLines = 1,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Box(
            Modifier.offset(x = OcSpacing.sm).clip(RoundedCornerShape(OcRadius.md)).clickable(role = Role.Button, onClick = onHide)
                .fillMaxHeight().padding(horizontal = OcSpacing.sm).testTag("chat_sources_hide"),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(Res.string.chat_sources_hide), style = MaterialTheme.typography.labelMedium, color = c.textFaint, maxLines = 1)
        }
    }
}

/** One line of tiles that scrolls sideways, up to the edges of the screen. Only those on screen ask for their icon. */
@Composable
private fun SourceTiles(sources: List<ReplySource>, onCopy: (String) -> Unit) {
    // Tiles grow with the text, so a title keeps about as many words.
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
    val height = tileHeight()
    LazyRow(
        modifier = Modifier.fillMaxWidth().pastMargins(OcSpacing.gutter).height(height).testTag("chat_sources_row"),
        contentPadding = PaddingValues(horizontal = OcSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        items(sources, key = { it.url }) { source ->
            val width = if (sources.size == 1) Modifier.widthIn(min = TileWidth, max = LoneTileWidth) else Modifier.width(TileWidth * scale)
            SourceTile(source, onCopy, width.height(height))
        }
    }
}

/** Draws [margin] wider on both sides than the room it takes. */
private fun Modifier.pastMargins(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}

@Composable
private fun SourceTile(source: ReplySource, onCopy: (String) -> Unit, modifier: Modifier) {
    val c = OcTheme.colors
    val page = gitHubPageOf(source)
    val shape = RoundedCornerShape(OcRadius.lg)
    SourceTarget(source, onCopy, modifier.clip(shape).background(c.layer01).border(1.dp, c.borderMuted, shape)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = TilePadding), verticalArrangement = Arrangement.spacedBy(SiteGap)) {
            Row(
                Modifier.height(lineHeight(MaterialTheme.typography.labelSmall)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OcSiteIcon(source.url, 14.dp, Modifier.size(14.dp))
                SourceDetail(source, page)
            }
            Text(
                page?.title ?: source.title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = c.textBase,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The site; for a page GitHub knows, its state in color and what it is. */
@Composable
private fun SourceDetail(source: ReplySource, page: GitHubPage?) {
    val state = page?.state?.let { stateLabel(it) to stateColor(it) }
    Text(
        buildAnnotatedString {
            if (state != null) {
                withStyle(SpanStyle(color = state.second)) { append(state.first) }
                append(" · ")
            }
            append(if (page == null) source.site else ReplySources.titleOf(source.url).substringAfter('/'))
        },
        style = MaterialTheme.typography.labelSmall,
        color = OcTheme.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun stateLabel(state: GitHubPage.State): String = stringResource(
    when (state) {
        GitHubPage.State.Open -> Res.string.chat_source_open
        GitHubPage.State.Draft -> Res.string.chat_source_draft
        GitHubPage.State.Merged -> Res.string.chat_source_merged
        GitHubPage.State.Closed -> Res.string.chat_source_closed
        GitHubPage.State.Done -> Res.string.chat_source_done
    },
)

@Composable
private fun stateColor(state: GitHubPage.State): Color = when (state) {
    GitHubPage.State.Open -> OcTheme.colors.success.fg
    GitHubPage.State.Draft -> OcTheme.colors.textMuted
    GitHubPage.State.Merged, GitHubPage.State.Done -> OcTheme.colors.agents.writer
    GitHubPage.State.Closed -> OcTheme.colors.danger.fg
}

/** What GitHub says about an issue, a pull request or a commit; null until it is known. */
@Composable
private fun gitHubPageOf(source: ReplySource): GitHubPage? {
    val info = LocalLinkInfo.current
    val ref = remember(source.url) {
        if (source.site != "github.com") return@remember null
        val link = GitHubLinks.classify(source.url) ?: return@remember null
        when (link.kind) {
            GitHubLink.Kind.Issue, GitHubLink.Kind.PullRequest -> GitHubPageRef(link.owner, link.repo, GitHubPageRef.Kind.Issue, link.ref)
            GitHubLink.Kind.Commit -> GitHubPageRef(link.owner, link.repo, GitHubPageRef.Kind.Commit, link.ref)
            else -> null
        }
    }
    var page by remember(ref) { mutableStateOf<GitHubPage?>(null) }
    if (ref != null && info != null) LaunchedEffect(ref, info) { page = info.gitHubPage(ref) }
    return page
}

/** Opens [source] on a tap; a long press offers to copy or share its address. */
@Composable
private fun SourceTarget(source: ReplySource, onCopy: (String) -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val share = rememberTextShare()
    var menu by remember { mutableStateOf(false) }
    Box(
        modifier.combinedClickable(
            role = Role.Button,
            onClickLabel = stringResource(Res.string.chat_sources_open),
            onLongClickLabel = stringResource(Res.string.chat_sources_actions),
            onLongClick = { menu = true },
            // A device without a browser leaves the list as it is.
            onClick = { runCatching { uriHandler.openUri(source.url) } },
        ).testTag("chat_source"),
    ) {
        content()
        OcDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            OcMenuItem(
                text = { Text(stringResource(Res.string.chat_sources_copy)) },
                onClick = { menu = false; onCopy(source.url) },
                modifier = Modifier.testTag("chat_source_copy"),
            )
            OcMenuItem(
                text = { Text(stringResource(Res.string.chat_sources_share)) },
                onClick = { menu = false; share(source.url) },
                modifier = Modifier.testTag("chat_source_share"),
            )
        }
    }
}

@Composable
private fun SourcesOfferBar(
    hidden: HiddenSources,
    onHideEverywhere: () -> Unit,
    /** Null unless the reply only has GitHub links. */
    onHideGitHubOnly: (() -> Unit)?,
    onUndo: () -> Unit,
) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    Column(
        Modifier.padding(top = SectionTop).fillMaxWidth().clip(shape).background(c.layer01).border(1.dp, c.borderMuted, shape)
            .testTag("chat_sources_offer"),
    ) {
        Text(
            stringResource(
                when (hidden) {
                    HiddenSources.ThisChat -> Res.string.chat_sources_hidden_here
                    HiddenSources.GitHubOnly -> Res.string.chat_sources_hidden_github
                    HiddenSources.Everywhere -> Res.string.chat_sources_hidden_everywhere
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
            modifier = Modifier.padding(start = OcSpacing.md, end = OcSpacing.md, top = OcSpacing.md).semantics { liveRegion = LiveRegionMode.Polite },
        )
        FlowRow {
            if (hidden == HiddenSources.ThisChat) {
                if (onHideGitHubOnly != null) {
                    OfferButton(stringResource(Res.string.chat_sources_hide_github), c.textBase, "chat_sources_hide_github", onHideGitHubOnly)
                }
                OfferButton(stringResource(Res.string.chat_sources_hide_everywhere), c.textBase, "chat_sources_hide_everywhere", onHideEverywhere)
            }
            OfferButton(stringResource(Res.string.chat_sources_undo), c.textAccent, "chat_sources_undo", onUndo)
        }
    }
}

@Composable
private fun OfferButton(text: String, color: Color, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(OcRadius.md)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp).padding(horizontal = OcSpacing.md).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
