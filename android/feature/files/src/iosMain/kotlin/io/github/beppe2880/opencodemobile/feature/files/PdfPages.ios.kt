@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.cinterop.readValue
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFRelease
import platform.CoreGraphics.CGPDFDocumentCreateWithURL
import platform.CoreGraphics.CGPDFDocumentGetNumberOfPages
import platform.CoreGraphics.CGPDFDocumentIsUnlocked
import platform.CoreGraphics.CGPDFDocumentRelease
import platform.CoreGraphics.CGRectZero
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.PDFKit.PDFDocument
import platform.PDFKit.PDFView
import platform.PDFKit.PDFViewPageChangedNotification
import platform.PDFKit.kPDFDisplaySinglePageContinuous
import platform.UIKit.UIColor

private const val MAX_ZOOM = 5.0

/** PDFKit draws, scrolls and zooms the pages, and keeps only those near the screen in memory. */
@Composable
internal actual fun PdfPages(
    path: String,
    bottomPadding: Dp,
    onPosition: (PdfPosition) -> Unit,
    onProblem: (PdfProblem) -> Unit,
    modifier: Modifier,
) {
    val currentOnPosition by rememberUpdatedState(onPosition)
    val currentOnProblem by rememberUpdatedState(onProblem)
    val document by produceState<PDFDocument?>(null, path) {
        val problem = withContext(Dispatchers.IO) { problemOf(path) }
        if (problem != null) currentOnProblem(problem) else value = PDFDocument(uRL = NSURL.fileURLWithPath(path))
    }
    val opened = document
    if (opened == null) {
        Box(modifier, contentAlignment = Alignment.Center) { OcSpinner(size = 20.dp) }
        return
    }
    val view = remember(opened) { PdfKitView().apply { this.document = opened } }
    DisposableEffect(view) {
        val report = {
            view.currentPage?.let { currentOnPosition(PdfPosition(opened.indexForPage(it).toInt() + 1, opened.pageCount.toInt())) }
            Unit
        }
        report()
        val observer = NSNotificationCenter.defaultCenter.addObserverForName(PDFViewPageChangedNotification, view, NSOperationQueue.mainQueue) { report() }
        onDispose { NSNotificationCenter.defaultCenter.removeObserver(observer) }
    }
    val background = OcTheme.colors.bgDeep
    UIKitView(
        factory = { view },
        modifier = modifier,
        update = { it.backgroundColor = background.toUIColor() },
        properties = UIKitInteropProperties(
            // Touches go straight to PDFKit, which pinches and scrolls itself.
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
        ),
    )
}

/** Asked to Core Graphics first: PDFKit's initializer fails on a file it cannot read, which Kotlin cannot see as null. */
private fun problemOf(path: String): PdfProblem? {
    val url = CFBridgingRetain(NSURL.fileURLWithPath(path)) ?: return PdfProblem.Damaged
    val document = CGPDFDocumentCreateWithURL(url.reinterpret())
    CFRelease(url)
    if (document == null) return PdfProblem.Damaged
    return try {
        when {
            !CGPDFDocumentIsUnlocked(document) -> PdfProblem.Protected
            CGPDFDocumentGetNumberOfPages(document) == 0uL -> PdfProblem.Damaged
            else -> null
        }
    } finally {
        CGPDFDocumentRelease(document)
    }
}

private class PdfKitView : PDFView(frame = CGRectZero.readValue()) {
    private var fittedWidth = 0.0

    init {
        displayMode = kPDFDisplaySinglePageContinuous
        autoScales = true
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        val width = bounds.useContents { size.width }
        if (width <= 0.0 || width == fittedWidth) return
        fittedWidth = width
        // A page never gets smaller than the screen; the limits follow a rotation or a resized window.
        val fit = scaleFactorForSizeToFit
        if (fit <= 0.0) return
        minScaleFactor = fit
        maxScaleFactor = fit * MAX_ZOOM
        if (autoScales || scaleFactor < fit) scaleFactor = fit
        autoScales = true
    }
}

private fun Color.toUIColor() = UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
