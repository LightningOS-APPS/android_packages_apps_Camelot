/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot.recents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** LightningOS: first-page thumbnails, rendered with PdfRenderer and cached on disk. */
object Thumbnails {
    private const val WIDTH = 360
    private val memory = LruCache<String, Bitmap>(40)

    private fun key(uri: String): String = MessageDigest.getInstance("SHA-1")
        .digest(uri.toByteArray())
        .joinToString("") { "%02x".format(it) }

    /** Returns the thumbnail (or null) and updates the stored page count. */
    suspend fun get(context: Context, uri: String): Bitmap? = withContext(Dispatchers.IO) {
        memory.get(uri)?.let { return@withContext it }
        val dir = File(context.cacheDir, "thumbs").apply { mkdirs() }
        val file = File(dir, key(uri) + ".png")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let {
                memory.put(uri, it)
                return@withContext it
            }
        }
        val bitmap = runCatching {
            context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    RecentsStore.setPages(context, uri, renderer.pageCount)
                    if (renderer.pageCount == 0) {
                        null
                    } else {
                        renderer.openPage(0).use { page ->
                            val height = (WIDTH.toFloat() * page.height / page.width).toInt()
                                .coerceIn(1, WIDTH * 3)
                            Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888).also {
                                it.eraseColor(Color.WHITE)
                                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                    }
                }
            }
        }.getOrNull()
        if (bitmap != null) {
            memory.put(uri, bitmap)
            runCatching {
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        bitmap
    }
}
