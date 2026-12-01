/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.InputType
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.View.MeasureSpec
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresExtension
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.util.Consumer
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.pdf.viewer.fragment.goToPage
import androidx.pdf.viewer.fragment.pageCount
import org.lineageos.camelot.fragments.CamelotPdfViewerFragment
import org.lineageos.camelot.print.CamelotPdfDocumentAdapter
import org.lineageos.camelot.viewmodels.PdfViewModel
import kotlin.reflect.cast

@RequiresExtension(extension = Build.VERSION_CODES.S, version = 13)
class PdfViewerActivity : AppCompatActivity(R.layout.activity_main) {
    // View models
    private val pdfViewModel by viewModels<PdfViewModel>()

    // Views
    private val toolbar by lazy { findViewById<MaterialToolbar>(R.id.toolbar) }
    private val appBarLayout by lazy { findViewById<AppBarLayout>(R.id.appBarLayout) }
    private val topBar by lazy { findViewById<View>(R.id.topBar) }
    private val bottomToolbar by lazy { findViewById<View>(R.id.bottomToolbar) }

    // Insets
    private val windowInsetsController by lazy {
        WindowInsetsControllerCompat(window, window.decorView)
    }

    // Fragment
    private val pdfViewerFragment by lazy {
        CamelotPdfViewerFragment::class.cast(
            supportFragmentManager.findFragmentById(
                R.id.fragmentContainerView
            )
        )
    }

    // Document URI
    private var pdfUri: Uri?
        get() = pdfViewerFragment.documentUri
        set(value) {
            pdfViewerFragment.documentUri = value
        }

    // Intents
    private val intentListener = Consumer<Intent> { intent ->
        intent.data?.let {
            // LightningOS: keep access so the file can be reopened from Recents
            runCatching {
                contentResolver.takePersistableUriPermission(
                    it, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            pdfUri = it
        }
    }

    // Launcher
    private val documentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument(MIME_TYPE_PDF)
    ) { uri ->
        lifecycleScope.launch {
            val result = pdfViewModel.copyPdf(pdfUri, uri)

            showSnackbar(
                when (result) {
                    true -> R.string.download_successful
                    false -> R.string.download_error
                }
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // LightningOS: glass bars over the page; no backdrop so documents stay readable
        FrostedGlass.applyIfOn(this, backdrop = false)

        topBar.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        pdfViewModel.setToolbarHeight(topBar.measuredHeight)

        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
        }

        // LightningOS: floating bottom toolbar
        findViewById<View>(R.id.buttonShare).setOnClickListener { share() }
        findViewById<View>(R.id.buttonDownload).setOnClickListener { download() }
        findViewById<View>(R.id.buttonGoToPage).setOnClickListener { showGoToPageDialog() }
        findViewById<View>(R.id.buttonPrint).setOnClickListener { print() }
        findViewById<View>(R.id.buttonReadingMode).setOnClickListener { showReadingModeMenu(it) }
        listOf(
            R.id.buttonShare to R.string.share,
            R.id.buttonDownload to R.string.download,
            R.id.buttonGoToPage to R.string.go_to_page,
            R.id.buttonPrint to R.string.print,
            R.id.buttonReadingMode to R.string.reading_mode,
        ).forEach { (id, label) ->
            findViewById<View>(id).apply {
                contentDescription = getString(label)
                tooltipText = getString(label)
            }
        }
        pdfViewerFragment.readingMode = ReadingMode.load(this)

        // keep the floating toolbar above the navigation bar
        val bottomMargin = (bottomToolbar.layoutParams as android.view.ViewGroup.MarginLayoutParams)
            .bottomMargin
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bottomToolbar) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            (v.layoutParams as android.view.ViewGroup.MarginLayoutParams).bottomMargin =
                bottomMargin + bars.bottom
            v.requestLayout()
            insets
        }

        CrashReporter.showIfAny(this)

        addOnNewIntentListener(intentListener)
        intentListener.accept(intent)

        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                loadData()
            }
        }
    }

    override fun onDestroy() {
        removeOnNewIntentListener(intentListener)

        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.pdf_viewer_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {
        android.R.id.home -> {
            onBackPressedDispatcher.onBackPressed()
            true
        }

        R.id.action_find_in_page -> {
            pdfViewerFragment.isTextSearchActive = true
            true
        }

        R.id.action_open_with -> {
            startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_VIEW).apply {
                        flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                        setDataAndType(pdfUri, MIME_TYPE_PDF)
                    },
                    getString(R.string.open_with)
                )
            )
            true
        }

        else -> super.onOptionsItemSelected(item)
    }

    private fun share() {
        val uri = pdfUri ?: return
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    putExtra(Intent.EXTRA_STREAM, uri)
                    type = MIME_TYPE_PDF
                },
                getString(R.string.share)
            )
        )
    }

    private fun download() {
        pdfUri ?: return
        documentLauncher.launch(
            pdfViewModel.pdfName.value ?: getString(R.string.pdf_document)
        )
    }

    private fun print() {
        pdfUri?.let {
            val printManager = getSystemService(PrintManager::class.java)
            val printDocumentAdapter = CamelotPdfDocumentAdapter(
                contentResolver,
                it,
                pdfViewModel.pdfName.value ?: getString(R.string.pdf_document)
            )
            printManager.print(
                printDocumentAdapter.name,
                printDocumentAdapter,
                PrintAttributes.Builder().build()
            )
        }
    }

    // LightningOS: jump straight to a page number
    private fun showGoToPageDialog() {
        val pages = pdfViewerFragment.pageCount
        if (pages <= 0) {
            Toast.makeText(this, R.string.document_loading, Toast.LENGTH_SHORT).show()
            return
        }

        val padding = (24 * resources.displayMetrics.density).toInt()
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = getString(R.string.go_to_page_hint, pages)
            isSingleLine = true
        }
        val container = FrameLayout(this).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(input)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.go_to_page)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.go, null)
            .create()

        fun submit() {
            val page = input.text.toString().toIntOrNull()
            if (page == null || page < 1 || page > pages) {
                input.error = getString(R.string.go_to_page_invalid, pages)
                return
            }
            dialog.dismiss()
            pdfViewerFragment.goToPage(page - 1) { ok ->
                if (!ok) {
                    Toast.makeText(this, R.string.document_loading, Toast.LENGTH_SHORT).show()
                }
            }
        }

        input.setOnEditorActionListener { _, _, _ ->
            submit()
            true
        }
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener { submit() }
            input.requestFocus()
        }
        dialog.window?.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
        dialog.show()
    }

    // LightningOS: Day / Night / Sepia
    private fun showReadingModeMenu(anchor: View) {
        val current = ReadingMode.load(this)
        PopupMenu(this, anchor).apply {
            ReadingMode.entries.forEachIndexed { index, mode ->
                menu.add(0, index, index, mode.label).apply {
                    isCheckable = true
                    isChecked = mode == current
                }
            }
            menu.setGroupCheckable(0, true, true)
            setOnMenuItemClickListener { item ->
                val mode = ReadingMode.entries[item.itemId]
                ReadingMode.save(this@PdfViewerActivity, mode)
                pdfViewerFragment.readingMode = mode
                true
            }
        }.show()
    }

    private fun setBarsVisible(visible: Boolean) {
        listOf(appBarLayout to -1f, bottomToolbar to 1f).forEach { (view, direction) ->
            view.animate().cancel()
            if (visible) {
                view.visibility = View.VISIBLE
                view.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(200)
                    .start()
            } else {
                view.animate()
                    .translationY(direction * view.height)
                    .alpha(0f)
                    .setDuration(200)
                    .withEndAction { view.visibility = View.INVISIBLE }
                    .start()
            }
        }
    }

    private suspend fun loadData() {
        coroutineScope {
            launch {
                pdfViewModel.pdfName.collectLatest {
                    it?.also { pdfName ->
                        title = pdfName
                    } ?: setTitle(R.string.app_name)
                }
            }

            launch {
                pdfViewModel.immersiveMode.collectLatest {
                    val systemBars = WindowInsetsCompat.Type.systemBars()
                    when (it) {
                        true -> windowInsetsController.hide(systemBars)
                        false -> windowInsetsController.show(systemBars)
                    }

                    setBarsVisible(!it)
                }
            }
        }
    }

    private fun showSnackbar(@StringRes messageStringResId: Int) {
        Snackbar.make(
            this,
            pdfViewerFragment.requireView(),
            getString(messageStringResId),
            Snackbar.LENGTH_LONG
        )
            .setAnchorView(bottomToolbar)
            .setAction(android.R.string.ok) {}
            .show()
    }

    companion object {
        private const val MIME_TYPE_PDF = "application/pdf"
    }
}
