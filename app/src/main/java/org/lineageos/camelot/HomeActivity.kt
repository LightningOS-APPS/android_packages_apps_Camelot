/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lineageos.camelot.recents.RecentPdf
import org.lineageos.camelot.recents.RecentsAdapter
import org.lineageos.camelot.recents.RecentsStore

/** LightningOS: launcher home with an Open button and recent / pinned PDFs. */
class HomeActivity : AppCompatActivity(R.layout.activity_home) {
    private val tabs by lazy { findViewById<ChipGroup>(R.id.tabs) }
    private val recentList by lazy { findViewById<RecyclerView>(R.id.recentList) }
    private val emptyText by lazy { findViewById<TextView>(R.id.emptyText) }

    private val adapter by lazy {
        RecentsAdapter(lifecycleScope, ::open, ::showItemMenu)
    }

    private val openDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        startViewer(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val root = findViewById<View>(R.id.homeRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = insets.top)
            recentList.updatePadding(bottom = insets.bottom + (24 * resources.displayMetrics.density).toInt())
            windowInsets
        }

        findViewById<View>(R.id.buttonOpenPdf).setOnClickListener {
            openDocument.launch(arrayOf(MIME_TYPE_PDF))
        }

        recentList.layoutManager = GridLayoutManager(
            this, if (resources.configuration.screenWidthDp >= 600) 4 else 2
        )
        recentList.adapter = adapter

        tabs.setOnCheckedStateChangeListener { _, _ -> refresh() }

        // LightningOS: frosted glass switch
        findViewById<View>(R.id.buttonGlass).apply {
            contentDescription = getString(
                if (FrostedGlass.isOn(context)) R.string.frosted_glass_on
                else R.string.frosted_glass_off
            )
            tooltipText = contentDescription
            setOnClickListener {
                FrostedGlass.set(this@HomeActivity, !FrostedGlass.isOn(this@HomeActivity))
            }
        }
        FrostedGlass.applyIfOn(this)

        findViewById<View>(R.id.buttonWhatsNew).setOnClickListener {
            startActivity(Intent(this, ChangelogActivity::class.java))
        }

        CrashReporter.showIfAny(this)
        if (savedInstanceState == null) {
            ChangelogActivity.showIfUpdated(this)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private val showingPinned: Boolean
        get() = tabs.checkedChipId == R.id.tabPinned

    private fun refresh() {
        val all = RecentsStore.all(this)
        val list = if (showingPinned) all.filter { it.pinned } else all
        adapter.submit(list)
        emptyText.setText(if (showingPinned) R.string.empty_pinned else R.string.empty_recent)
        emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun open(item: RecentPdf) {
        val uri = Uri.parse(item.uri)
        lifecycleScope.launch {
            val readable = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
            }
            if (readable) {
                startViewer(uri)
            } else {
                Toast.makeText(this@HomeActivity, R.string.file_unavailable, Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }

    private fun showItemMenu(item: RecentPdf, anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, if (item.pinned) R.string.unpin else R.string.pin)
            menu.add(0, 2, 1, R.string.remove_from_list)
            setOnMenuItemClickListener {
                when (it.itemId) {
                    1 -> RecentsStore.setPinned(this@HomeActivity, item.uri, !item.pinned)
                    2 -> RecentsStore.remove(this@HomeActivity, item.uri)
                }
                refresh()
                true
            }
        }.show()
    }

    private fun startViewer(uri: Uri) {
        startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setClass(this@HomeActivity, PdfViewerActivity::class.java)
                setDataAndType(uri, MIME_TYPE_PDF)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        )
    }

    companion object {
        private const val MIME_TYPE_PDF = "application/pdf"
    }
}
