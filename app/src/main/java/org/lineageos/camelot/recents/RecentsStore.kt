/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot.recents

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class RecentPdf(
    val uri: String,
    val name: String,
    val openedAt: Long,
    val pages: Int,
    val pinned: Boolean,
)

/** LightningOS: recently opened and pinned PDFs, kept in SharedPreferences as JSON. */
object RecentsStore {
    private const val PREFS = "camelot_recents"
    private const val KEY = "recents"
    private const val MAX = 60

    @Synchronized
    fun all(context: Context): List<RecentPdf> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                RecentPdf(
                    uri = o.getString("uri"),
                    name = o.optString("name"),
                    openedAt = o.optLong("openedAt"),
                    pages = o.optInt("pages"),
                    pinned = o.optBoolean("pinned"),
                )
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    private fun save(context: Context, list: List<RecentPdf>) {
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject()
                    .put("uri", it.uri)
                    .put("name", it.name)
                    .put("openedAt", it.openedAt)
                    .put("pages", it.pages)
                    .put("pinned", it.pinned)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, array.toString()).apply()
    }

    /** Moves the PDF to the front, keeping its pin and page count. */
    @Synchronized
    fun add(context: Context, uri: Uri, name: String) {
        val list = all(context).toMutableList()
        val old = list.firstOrNull { it.uri == uri.toString() }
        list.removeAll { it.uri == uri.toString() }
        list.add(
            0, RecentPdf(
                uri = uri.toString(),
                name = name,
                openedAt = System.currentTimeMillis(),
                pages = old?.pages ?: 0,
                pinned = old?.pinned ?: false,
            )
        )
        // never drop pinned ones when trimming
        val pinned = list.filter { it.pinned }
        val rest = list.filterNot { it.pinned }.take((MAX - pinned.size).coerceAtLeast(0))
        save(context, list.filter { it in pinned || it in rest })
    }

    @Synchronized
    fun setPinned(context: Context, uri: String, pinned: Boolean) {
        save(context, all(context).map { if (it.uri == uri) it.copy(pinned = pinned) else it })
    }

    @Synchronized
    fun setPages(context: Context, uri: String, pages: Int) {
        val list = all(context)
        if (list.any { it.uri == uri && it.pages != pages }) {
            save(context, list.map { if (it.uri == uri) it.copy(pages = pages) else it })
        }
    }

    @Synchronized
    fun remove(context: Context, uri: String) {
        save(context, all(context).filterNot { it.uri == uri })
    }
}
