/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot

import android.content.Context
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
import androidx.annotation.StringRes

/** LightningOS: Day / Night / Sepia, applied as a colour filter over the rendered pages. */
enum class ReadingMode(@StringRes val label: Int) {
    DAY(R.string.reading_mode_day),
    NIGHT(R.string.reading_mode_night),
    SEPIA(R.string.reading_mode_sepia);

    private fun colorFilter(): ColorMatrixColorFilter? = when (this) {
        DAY -> null

        // Invert and dim slightly: white paper becomes near-black, text becomes light grey
        NIGHT -> ColorMatrixColorFilter(
            floatArrayOf(
                -0.9f, 0f, 0f, 0f, 240f,
                0f, -0.9f, 0f, 0f, 240f,
                0f, 0f, -0.9f, 0f, 240f,
                0f, 0f, 0f, 1f, 0f,
            )
        )

        // Map brightness onto a warm paper tone (black -> dark brown, white -> cream)
        SEPIA -> ColorMatrixColorFilter(
            floatArrayOf(
                0.299f * 0.7216f, 0.587f * 0.7216f, 0.114f * 0.7216f, 0f, 60f,
                0.299f * 0.7294f, 0.587f * 0.7294f, 0.114f * 0.7294f, 0f, 50f,
                0.299f * 0.6902f, 0.587f * 0.6902f, 0.114f * 0.6902f, 0f, 40f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    }

    fun applyTo(view: View) {
        val filter = colorFilter()
        if (filter == null) {
            view.setLayerType(View.LAYER_TYPE_NONE, null)
        } else {
            view.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = filter })
        }
    }

    companion object {
        private const val PREFS = "camelot"
        private const val KEY = "reading_mode"

        fun load(context: Context): ReadingMode = runCatching {
            valueOf(
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY, DAY.name) ?: DAY.name
            )
        }.getOrDefault(DAY)

        fun save(context: Context, mode: ReadingMode) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, mode.name).apply()
        }
    }
}
