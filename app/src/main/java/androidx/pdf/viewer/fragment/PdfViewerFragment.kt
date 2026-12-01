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
 * Scrolls so [page] (0-based) is at the top, then calls [onResult].
 *
 * The viewer only measures pages as you scroll near them, so a page further down may not have
 * a position yet. In that case ask the layout handler to measure up to it and retry briefly.
 */
@Suppress("RestrictedApi")
fun PdfViewerFragment.goToPage(page: Int, onResult: (Boolean) -> Unit) {
    val root = view ?: return onResult(false)
    var requestedLayout = false
    var attempts = 0

    fun tryJump() {
        val jumped = runCatching { jumpNow(page) }.getOrDefault(false)
        when {
            jumped -> onResult(true)
            attempts++ >= 60 -> onResult(false) // ~3 seconds
            else -> {
                if (!requestedLayout) {
                    requestedLayout = true
                    runCatching {
                        privateField<androidx.pdf.viewer.LayoutHandler>("layoutHandler")
                            ?.layoutPages(page + 1)
                    }
                }
                root.postDelayed({ tryJump() }, 50)
            }
        }
    }

    tryJump()
}

@Suppress("RestrictedApi")
private fun PdfViewerFragment.jumpNow(page: Int): Boolean {
    val model = liveModel ?: return false
    val zoomView = liveZoomView ?: return false
    if (page < 0 || page >= model.numPages) return false
    val viewArea = livePaginatedView?.viewArea
        ?: android.graphics.Rect(0, 0, model.width, model.size)
    // throws if the page hasn't been measured yet
    val location = model.getPageLocation(page, viewArea)
    // the 3-arg scrollTo clamps the position and reports it as stable, which makes the
    // viewer lay out and render the pages that are now on screen
    zoomView.scrollTo(zoomView.scrollX, (location.top * zoomView.zoom).toInt(), true)
    return true
}
