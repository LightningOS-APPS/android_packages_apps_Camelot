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

/**
 * The live pagination model. The fragment's own field can go stale because
 * PaginatedView.resetModels() swaps in a new model, so prefer the view's.
 */
@Suppress("RestrictedApi")
private val PdfViewerFragment.liveModel: androidx.pdf.viewer.PaginationModel?
    get() = privateField<androidx.pdf.viewer.PaginatedView>("paginatedView")?.model
        ?.takeIf { it.isInitialized }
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
    val zoomView = privateField<androidx.pdf.widget.ZoomView>("zoomView")
        ?: return@runCatching false
    if (page < 0 || page >= model.numPages) return@runCatching false
    val viewArea = privateField<androidx.pdf.viewer.PaginatedView>("paginatedView")?.viewArea
        ?: android.graphics.Rect(0, 0, model.width, model.size)
    val location = model.getPageLocation(page, viewArea)
    // the 3-arg scrollTo clamps the position and reports it as stable, which makes the
    // viewer lay out and render the pages that are now on screen
    zoomView.scrollTo(zoomView.scrollX, (location.top * zoomView.zoom).toInt(), true)
    true
}.getOrDefault(false)
