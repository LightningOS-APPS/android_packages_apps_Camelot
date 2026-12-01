/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.MaterialToolbar

/** LightningOS: "What's new" screen. */
class ChangelogActivity : AppCompatActivity(R.layout.activity_changelog) {

    private data class Release(
        val version: String,
        @StringRes val title: Int,
        @ArrayRes val items: Int,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FrostedGlass.applyIfOn(this) // LightningOS

        val toolbar = findViewById<MaterialToolbar>(R.id.changelogToolbar)
        toolbar.setNavigationOnClickListener { finish() }

        val list = findViewById<LinearLayout>(R.id.changelogList)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.changelogRoot)) { v, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = insets.top, left = insets.left, right = insets.right)
            list.updatePadding(bottom = insets.bottom + dp(24))
            windowInsets
        }

        RELEASES.forEach { list.addView(releaseCard(it)) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun releaseCard(release: Release): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card)
            setPadding(dp(20), dp(18), dp(20), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }

        card.addView(TextView(this).apply {
            text = getString(R.string.changelog_version, release.version)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge)
            setTextColor(themeColor(com.google.android.material.R.attr.colorPrimary))
        })
        card.addView(TextView(this).apply {
            setText(release.title)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
            setPadding(0, dp(2), 0, dp(8))
        })
        resources.getStringArray(release.items).forEach { item ->
            card.addView(TextView(this).apply {
                text = "•  $item"
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant))
                setPadding(0, dp(4), 0, dp(4))
            })
        }
        return card
    }

    private fun themeColor(attr: Int): Int {
        val typedArray = obtainStyledAttributes(intArrayOf(attr))
        return try {
            typedArray.getColor(0, 0)
        } finally {
            typedArray.recycle()
        }
    }

    companion object {
        /** Newest first. */
        private val RELEASES = listOf(
            Release("1.0", R.string.changelog_1_0_title, R.array.changelog_1_0),
        )

        private const val PREFS = "camelot"
        private const val KEY_SEEN = "changelog_seen_version"

        /** Opens the changelog once after each update (not on a fresh install). */
        fun showIfUpdated(context: Context) {
            val current = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
            }.getOrDefault(0L)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val seen = prefs.getLong(KEY_SEEN, -1L)
            prefs.edit().putLong(KEY_SEEN, current).apply()
            if (seen != -1L && seen < current) {
                context.startActivity(Intent(context, ChangelogActivity::class.java))
            }
        }
    }
}
