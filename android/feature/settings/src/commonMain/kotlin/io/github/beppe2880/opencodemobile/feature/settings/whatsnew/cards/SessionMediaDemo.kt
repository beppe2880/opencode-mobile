package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_action_copy
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_action_save
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_action_share
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_action_show_in_chat
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_action_view
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_count
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_documents
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_images
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_links
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_origin_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_reply
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_screen
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_session
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The kinds the demo chat has, as the gallery's chips and sections name them. */
private enum class MediaKind(val label: StringResource) {
    Images(Res.string.tips_media_images),
    Documents(Res.string.tips_media_documents),
    Links(Res.string.tips_media_links),
}

/** The gallery's filter: every kind, or one. */
private sealed interface MediaShown {
    data object All : MediaShown

    data class Only(val kind: MediaKind) : MediaShown
}

/** Pictures of the demo chat: a sign-in page, a browser error, a terminal. */
private val mediaPictures = listOf(
    Brush.verticalGradient(listOf(Color(0xFF8EC5FC), Color(0xFFE0C3FC))),
    Brush.linearGradient(listOf(Color(0xFFF6D365), Color(0xFFFDA085))),
    Brush.verticalGradient(listOf(Color(0xFF30475E), Color(0xFF121B26))),
)

/** The picture whose actions open: the one the prompt sent. */
private const val MEDIA_JUMP_PICTURE = 1

/** A document or link row of the gallery: [title], then [detail] as the gallery writes it. */
private class MediaLineItem(val title: String, val detail: String, val icon: ImageVector)

private val mediaDocuments = listOf(
    MediaLineItem("oauth-flow.pdf", "PDF · 182 KB · 2 hr ago", Icons.Outlined.PictureAsPdf),
    MediaLineItem("redirect-notes.md", "MD · 4 KB · 1 hr ago", Icons.Outlined.Description),
)

private val mediaLinks = listOf(
    MediaLineItem("OAuth 2.0 PKCE", "oauth.net/2/pkce/", Icons.Outlined.Link),
)

private fun MediaKind.count(): Int = when (this) {
    MediaKind.Images -> mediaPictures.size
    MediaKind.Documents -> mediaDocuments.size
    MediaKind.Links -> mediaLinks.size
}

private val mediaTotal = MediaKind.entries.sumOf { it.count() }

/** Below this height (the tiles of the Tips page) the gallery and its sheet tighten. */
private val MEDIA_COMPACT_HEIGHT = 230.dp

/** From this height the actions sheet also shows the picture and where it came from. */
private val MEDIA_SHEET_HEADER_HEIGHT = 280.dp

/** Bounds the chips of the scrolling filter row, so their weighted labels get room to draw. */
private val MEDIA_CHIP_MAX_WIDTH = 160.dp

private enum class MediaStage { Gallery, Actions, Chat }

/**
 * The media of a chat: the chips filter images, documents and links; holding a picture opens its
 * actions, and Show in chat closes the gallery on the message that sent it, marked for a moment.
 */
@Composable
internal fun SessionMediaDemo(active: Boolean) {
    var shown by remember { mutableStateOf<MediaShown>(MediaShown.Only(MediaKind.Images)) }
    var stage by remember { mutableStateOf(MediaStage.Actions) }
    val mark = remember { Animatable(0f) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        shown = MediaShown.Only(MediaKind.Images)
        stage = MediaStage.Actions
        mark.snapTo(0f)
        finger.hide()
    }) {
        shown = MediaShown.All
        stage = MediaStage.Gallery
        mark.snapTo(0f)
        delay(1400)
        finger.show(targets.center("chip_Documents") + Offset(0f, 120f))
        finger.moveTo(targets.center("chip_Documents"))
        finger.tap()
        shown = MediaShown.Only(MediaKind.Documents)
        delay(1300)
        finger.moveTo(targets.center("chip_Links"))
        finger.tap()
        shown = MediaShown.Only(MediaKind.Links)
        delay(1300)
        finger.moveTo(targets.center("chip_Images"))
        finger.tap()
        shown = MediaShown.Only(MediaKind.Images)
        delay(900)
        // A tap would open the picture full screen; holding it opens its actions.
        finger.moveTo(targets.center("picture_$MEDIA_JUMP_PICTURE"))
        finger.longPress()
        stage = MediaStage.Actions
        delay(1100)
        finger.moveTo(targets.center("show_in_chat"))
        finger.tap()
        stage = MediaStage.Chat
        delay(350)
        finger.hide()
        mark.animateTo(1f, tween(180))
        delay(1200)
        mark.animateTo(0f, tween(700))
        delay(1400)
    }
    val c = OcTheme.colors
    // Nothing in a demo is touched: the chips draw at their own height, without 48 dp touch targets.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < MEDIA_COMPACT_HEIGHT
            val sheetHeader = maxHeight >= MEDIA_SHEET_HEADER_HEIGHT
            Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgBase).clipToBounds()) {
                AnimatedContent(
                    stage == MediaStage.Chat,
                    transitionSpec = {
                        if (targetState) {
                            (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                ) { chat ->
                    if (chat) MediaOriginChat(mark.value) else MediaGallery(shown, compact, targets)
                }
                AnimatedVisibility(
                    stage == MediaStage.Actions,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Box(Modifier.fillMaxSize().background(c.scrim.copy(alpha = 0.4f)))
                }
                AnimatedVisibility(
                    stage == MediaStage.Actions,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    MediaActionsSheet(compact, sheetHeader, targets)
                }
                finger.Draw()
            }
        }
    }
}

/** The gallery's bar: close, title and the number of items. */
@Composable
private fun MediaBar(compact: Boolean) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = if (compact) OcSpacing.xs else OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.tips_media_screen), style = MaterialTheme.typography.titleSmall, color = c.textBase, maxLines = 1)
            Text(
                pluralStringResource(Res.plurals.tips_media_count, mediaTotal, mediaTotal),
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MediaGallery(shown: MediaShown, compact: Boolean, targets: DemoTargets) {
    Column(Modifier.fillMaxSize()) {
        MediaBar(compact)
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState(), enabled = false)
                .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            OcChip(
                stringResource(Res.string.tips_media_all),
                onClick = {},
                selected = shown == MediaShown.All,
                secondaryText = mediaTotal.toString(),
                modifier = Modifier.widthIn(max = MEDIA_CHIP_MAX_WIDTH),
            )
            MediaKind.entries.forEach { kind ->
                OcChip(
                    stringResource(kind.label),
                    onClick = {},
                    selected = shown == MediaShown.Only(kind),
                    secondaryText = kind.count().toString(),
                    modifier = Modifier.widthIn(max = MEDIA_CHIP_MAX_WIDTH).then(targets.target("chip_${kind.name}")),
                )
            }
        }
        OcDivider()
        AnimatedContent(
            shown,
            Modifier.weight(1f).fillMaxWidth().clipToBounds(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { filter ->
            Column(
                Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs),
            ) {
                when (filter) {
                    MediaShown.All -> {
                        MediaSectionTitle(MediaKind.Images)
                        MediaPictureRow(compact, targets = null)
                        MediaSectionTitle(MediaKind.Documents)
                        MediaLine(mediaDocuments.first(), compact)
                        MediaSectionTitle(MediaKind.Links)
                        MediaLine(mediaLinks.first(), compact)
                    }
                    MediaShown.Only(MediaKind.Images) -> MediaPictureRow(compact, targets)
                    MediaShown.Only(MediaKind.Documents) -> mediaDocuments.forEach { MediaLine(it, compact) }
                    MediaShown.Only(MediaKind.Links) -> mediaLinks.forEach { MediaLine(it, compact) }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun MediaSectionTitle(kind: MediaKind) {
    Text(
        stringResource(kind.label),
        style = MaterialTheme.typography.titleSmall,
        color = OcTheme.colors.textBase,
        modifier = Modifier.padding(top = OcSpacing.xs),
    )
}

/** Square pictures, as the gallery's grid shows them; a little flatter in the tiles. */
@Composable
private fun MediaPictureRow(compact: Boolean, targets: DemoTargets?) {
    val c = OcTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = OcSpacing.xxs), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        mediaPictures.forEachIndexed { index, picture ->
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(if (compact) 1.6f else 1f)
                    .clip(RoundedCornerShape(OcRadius.md))
                    .background(picture)
                    .border(1.dp, c.borderMuted, RoundedCornerShape(OcRadius.md))
                    .then(targets?.target("picture_$index") ?: Modifier),
            )
        }
    }
}

/** A document or link: icon, name, details and the ⋮ button of its actions. */
@Composable
private fun MediaLine(item: MediaLineItem, compact: Boolean) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (compact) 40.dp else 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        val box = if (compact) 32.dp else 40.dp
        Box(Modifier.size(box).clip(RoundedCornerShape(OcRadius.md)).background(c.layer02), contentAlignment = Alignment.Center) {
            Icon(item.icon, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(if (compact) 18.dp else 20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.detail, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
    }
}

/** The actions of a picture, as its sheet lists them; [header] adds the picture and its origin on top. */
@Composable
private fun MediaActionsSheet(compact: Boolean, header: Boolean, targets: DemoTargets) {
    val c = OcTheme.colors
    val rowHeight: Dp = if (compact) 30.dp else 36.dp
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = OcRadius.sheet, topEnd = OcRadius.sheet))
            .background(c.bgBase)
            .padding(bottom = OcSpacing.xs),
    ) {
        Box(
            Modifier
                .padding(vertical = if (compact) 6.dp else OcSpacing.sm)
                .align(Alignment.CenterHorizontally)
                .size(width = 32.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(c.borderBase),
        )
        if (header) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(OcRadius.md)).background(mediaPictures[MEDIA_JUMP_PICTURE]))
                Column(Modifier.weight(1f)) {
                    Text("screenshot.png", style = MaterialTheme.typography.titleSmall, color = c.textBase, maxLines = 1)
                    Text(
                        stringResource(Res.string.tips_media_origin_prompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            OcDivider()
        }
        MediaActionRow(Icons.Outlined.ZoomIn, Res.string.tips_media_action_view, rowHeight)
        MediaActionRow(Icons.Outlined.Share, Res.string.tips_media_action_share, rowHeight)
        MediaActionRow(Icons.Outlined.Download, Res.string.tips_media_action_save, rowHeight)
        MediaActionRow(Icons.Outlined.ContentCopy, Res.string.tips_media_action_copy, rowHeight)
        MediaActionRow(Icons.Outlined.Forum, Res.string.tips_media_action_show_in_chat, rowHeight, targets.target("show_in_chat"))
    }
}

@Composable
private fun MediaActionRow(icon: ImageVector, label: StringResource, height: Dp, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().height(height).padding(horizontal = OcSpacing.md).then(modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.lg),
    ) {
        Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The chat at the message that sent the picture, framed as the chat marks the row a jump lands on. */
@Composable
private fun MediaOriginChat(mark: Float) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize()) {
        DemoTopBar(stringResource(Res.string.tips_media_session))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (mark <= 0f) return@drawBehind
                        val inset = 6.dp.toPx()
                        val radius = CornerRadius(OcRadius.lg.toPx() + inset)
                        val topLeft = Offset(-inset, -inset)
                        val area = Size(size.width + inset * 2, size.height + inset * 2)
                        drawRoundRect(c.textAccent.copy(alpha = 0.10f * mark), topLeft, area, radius)
                        drawRoundRect(c.borderFocus.copy(alpha = mark), topLeft, area, radius, style = Stroke(1.5.dp.toPx()))
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 240.dp)
                        .clip(RoundedCornerShape(OcRadius.lg))
                        .background(c.userBubbleBg)
                        .padding(OcSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    Box(
                        Modifier
                            .width(120.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(OcRadius.md))
                            .background(mediaPictures[MEDIA_JUMP_PICTURE]),
                    )
                    Text(stringResource(Res.string.tips_media_prompt), style = MaterialTheme.typography.bodyMedium, color = c.userBubbleText)
                }
            }
            Text(
                stringResource(Res.string.tips_media_reply),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textBase,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
