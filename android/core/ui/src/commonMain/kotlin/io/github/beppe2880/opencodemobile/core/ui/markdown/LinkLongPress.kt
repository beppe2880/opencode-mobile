package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import com.mikepenz.markdown.utils.resolveImageAlt
import com.mikepenz.markdown.utils.resolveImageLink
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/**
 * A long press on a link copies it. Compose gives a link a tap and nothing else: a long press
 * neither selects its text nor reaches the link. The tap still comes when the finger lifts, so
 * [watchLongPress] notes that the press was long, and the [UriHandler] of
 * [rememberLinkUriHandler] turns that tap into a copy instead of opening the link.
 */
internal class LinkLongPress {
    var held: Boolean = false
}

/** Notes in [press] a press held in place past the long-press timeout, without consuming anything. */
internal fun Modifier.watchLongPress(press: LinkLongPress): Modifier = pointerInput(press) {
    awaitEachGesture {
        // The Initial pass sees the press before the link's tap handler, which consumes it.
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        press.held = false
        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (released != null) return@awaitEachGesture
        press.held = true
        // The link's tap comes in the Main pass of the release: forget the press after it, so a
        // link opened later without a touch (a keyboard, TalkBack) is not copied.
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
        } while (event.changes.any { it.pressed })
        press.held = false
    }
}

/** Opens links like the screen's own handler, except after a long press, which hands them to [onLongPress]. */
@Composable
internal fun rememberLinkUriHandler(press: LinkLongPress, onLongPress: (String) -> Unit): UriHandler {
    val outer = LocalUriHandler.current
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(onLongPress)
    return remember(outer, press, haptics) {
        object : UriHandler {
            override fun openUri(uri: String) {
                if (press.held) {
                    press.held = false
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    current(uri)
                } else {
                    outer.openUri(uri)
                }
            }
        }
    }
}

/**
 * The links a long press can copy in [parsed], as address and name, in reading order and each
 * address once. They come from the parsed tree, like the links on screen: addresses in code blocks
 * are not links, and an address is copied exactly as it is written.
 */
internal fun copyableLinks(parsed: ParsedMarkdown): List<Pair<String, String>> {
    val root = (parsed.state as? State.Success)?.node ?: return emptyList()
    val found = LinkedHashMap<String, String>()
    fun add(url: String, label: String?) {
        if (url.isEmpty()) return
        val name = label?.filterNot { it in LABEL_MARKS }?.trim().orEmpty().ifEmpty { url }
        if (url !in found || found[url] == url) found[url] = name
    }
    fun visit(node: ASTNode) {
        when (node.type) {
            MarkdownElementTypes.INLINE_LINK -> {
                val url = node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)?.getUnescapedTextInNode(parsed.text) ?: return
                val text = node.findChildOfType(MarkdownElementTypes.LINK_TEXT)
                val image = text?.findChildOfType(MarkdownElementTypes.IMAGE)
                add(url, if (image != null) image.resolveImageAlt(parsed.text) else text?.getUnescapedTextInNode(parsed.text)?.removeSurrounding("[", "]"))
            }
            MarkdownElementTypes.IMAGE -> {
                val url = node.resolveImageLink(parsed.text, null) ?: return
                if (imageHostOf(url) != null) add(url, imageLabelOf(node.resolveImageAlt(parsed.text), url))
            }
            MarkdownTokenTypes.EMAIL_AUTOLINK -> node.getUnescapedTextInNode(parsed.text).let { add("mailto:$it", it) }
            MarkdownElementTypes.AUTOLINK -> add(node.getUnescapedTextInNode(parsed.text).removeSurrounding("<", ">"), null)
            GFMTokenTypes.GFM_AUTOLINK -> add(node.getUnescapedTextInNode(parsed.text), null)
            MarkdownElementTypes.LINK_DEFINITION -> Unit
            else -> node.children.forEach(::visit)
        }
    }
    visit(root)
    return found.toList()
}

private const val LABEL_MARKS = "*`"
