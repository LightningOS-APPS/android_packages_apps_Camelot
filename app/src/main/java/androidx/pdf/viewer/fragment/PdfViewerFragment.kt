/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package androidx.pdf.viewer.fragment

import androidx.pdf.data.DisplayData

@Suppress("RestrictedApi")
private val PdfViewerFragment.fileData: DisplayData?
    get() = PdfViewerFragment::class.java.getDeclaredField("fileData").apply {
        isAccessible = true
    }.get(this) as? DisplayData

@Suppress("RestrictedApi")
val PdfViewerFragment.pdfName: String?
    get() = fileData?.name

// LightningOS: page count and jump-to-page, using the viewer's own pagination model

@Suppress("RestrictedApi")
private fun <T> PdfViewerFragment.privateField(name: String): T? = runCatching {
    @Suppress("UNCHECKED_CAST")
    PdfViewerFragment::class.java.getDeclaredField(name).apply {
        isAccessible = true
    }.get(this) as? T
}.getOrNull()

/** Finds the first view of type [T] that is attached and showing, depth-first. */
private fun <T : android.view.View> android.view.View.findShowing(type: Class<T>): T? {
    if (type.isInstance(this) && isAttachedToWindow && isShown) return type.cast(this)
    if (this is android.view.ViewGroup) {
        for (i in 0 until childCount) {
            getChildAt(i).findShowing(type)?.let { return it }
        }
    }
    return null
}

/**
 * The live views and model. When the fragment loads another document while it's already open,
 * its private fields can point at old views and models, so prefer what is actually on screen.
 */
@Suppress("RestrictedApi")
private val PdfViewerFragment.livePaginatedView: androidx.pdf.viewer.PaginatedView?
    get() = view?.findShowing(androidx.pdf.viewer.PaginatedView::class.java)
        ?: privateField("paginatedView")

@Suppress("RestrictedApi")
private val PdfViewerFragment.liveZoomView: androidx.pdf.widget.ZoomView?
    get() = view?.findShowing(androidx.pdf.widget.ZoomView::class.java)
        ?: privateField("zoomView")

@Suppress("RestrictedApi")
private val PdfViewerFragment.liveModel: androidx.pdf.viewer.PaginationModel?
    get() = livePaginatedView?.model?.takeIf { it.isInitialized }
        ?: privateField<androidx.pdf.viewer.PaginationModel>("paginationModel")
            ?.takeIf { it.isInitialized }

@Suppress("RestrictedApi")
val PdfViewerFragment.pageCount: Int
    get() = runCatching { liveModel?.numPages }.getOrNull() ?: 0

/**
 * Scrolls so [page] (0-based) is at the top. Returns false if the document isn't ready yet.
 */
@Suppress("RestrictedApi")
fun PdfViewerFragment.goToPage(page: Int): Boolean = runCatching {
    val model = liveModel ?: return@runCatching false
    val zoomView = liveZoomView ?: return@runCatching false
    if (page < 0 || page >= model.numPages) return@runCatching false
    val viewArea = livePaginatedView?.viewArea
        ?: android.graphics.Rect(0, 0, model.width, model.size)
    val location = model.getPageLocation(page, viewArea)
    // the 3-arg scrollTo clamps the position and reports it as stable, which makes the
    // viewer lay out and render the pages that are now on screen
    zoomView.scrollTo(zoomView.scrollX, (location.top * zoomView.zoom).toInt(), true)
    true
}.getOrDefault(false)
