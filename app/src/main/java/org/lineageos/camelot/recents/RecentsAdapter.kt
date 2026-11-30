/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.camelot.recents

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.lineageos.camelot.R

/** LightningOS: grid of recent / pinned PDFs with first-page thumbnails. */
class RecentsAdapter(
    private val scope: LifecycleCoroutineScope,
    private val onClick: (RecentPdf) -> Unit,
    private val onLongClick: (RecentPdf, View) -> Unit,
) : RecyclerView.Adapter<RecentsAdapter.Holder>() {

    var items: List<RecentPdf> = emptyList()
        private set

    @android.annotation.SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<RecentPdf>) {
        items = list
        notifyDataSetChanged()
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val thumbnail: ImageView = view.findViewById(R.id.thumbnail)
        val pinnedBadge: ImageView = view.findViewById(R.id.pinnedBadge)
        val name: TextView = view.findViewById(R.id.name)
        val details: TextView = view.findViewById(R.id.details)
        var job: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_recent, parent, false)
    )

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context

        holder.name.text = item.name
        holder.pinnedBadge.visibility = if (item.pinned) View.VISIBLE else View.GONE
        bindDetails(holder, item, item.pages)

        holder.itemView.setOnClickListener { onClick(item) }
        holder.itemView.setOnLongClickListener {
            onLongClick(item, it)
            true
        }

        holder.job?.cancel()
        holder.thumbnail.setImageDrawable(null)
        holder.itemView.alpha = 1f
        holder.thumbnail.tag = item.uri
        holder.job = scope.launch {
            val bitmap = Thumbnails.get(context, item.uri)
            if (holder.thumbnail.tag != item.uri) return@launch
            if (bitmap != null) {
                holder.thumbnail.setImageBitmap(bitmap)
                if (item.pages == 0) {
                    RecentsStore.all(context).firstOrNull { it.uri == item.uri }?.let {
                        bindDetails(holder, item, it.pages)
                    }
                }
            } else {
                // file moved, deleted or permission gone
                holder.thumbnail.setImageResource(R.drawable.ic_pdf)
                holder.thumbnail.scaleType = ImageView.ScaleType.CENTER
                holder.itemView.alpha = 0.5f
                return@launch
            }
            holder.thumbnail.scaleType = ImageView.ScaleType.CENTER_CROP
        }
    }

    private fun bindDetails(holder: Holder, item: RecentPdf, pages: Int) {
        val context = holder.itemView.context
        val time = DateUtils.getRelativeTimeSpanString(
            item.openedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
        )
        holder.details.text = if (pages > 0) {
            "${context.resources.getQuantityString(R.plurals.page_count, pages, pages)} · $time"
        } else {
            time
        }
    }

    override fun onViewRecycled(holder: Holder) {
        holder.job?.cancel()
        holder.thumbnail.tag = null
        super.onViewRecycled(holder)
    }
}
