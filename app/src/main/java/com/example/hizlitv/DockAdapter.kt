package com.example.hizlitv

import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.ExecutorService
import kotlin.math.abs

class DockAdapter(
    private val pm: PackageManager,
    private val executor: ExecutorService,
    private val onItemClick: (DockItem) -> Unit,
    private val onItemMenu: (DockItem.AppShortcut) -> Unit,
    private val onItemFocused: (View, DockItem) -> Unit
) : RecyclerView.Adapter<DockAdapter.DockViewHolder>() {

    companion object {
        private val SQUIRCLE_TINTS = intArrayOf(
            Color.parseColor("#1E293B"),
            Color.parseColor("#27272A"),
            Color.parseColor("#172554"),
            Color.parseColor("#1E1B4B"),
            Color.parseColor("#134E4A"),
            Color.parseColor("#3B0764")
        )
    }

    private val items = mutableListOf<DockItem>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val iconCache = LruCache<String, Drawable>(90)

    private val squircleOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val r = view.resources.displayMetrics.density * 13f
            outline.setRoundRect(0, 0, view.width, view.height, r)
        }
    }

    fun submitList(newItems: List<DockItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun clearCache() {
        iconCache.evictAll()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DockViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dock_app, parent, false)
        return DockViewHolder(view)
    }

    override fun onBindViewHolder(holder: DockViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class DockViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val iconFrame: FrameLayout = view.findViewById(R.id.dockIconFrame)
        private val ivIcon: ImageView = view.findViewById(R.id.ivDockIcon)
        private val tvPin: TextView = view.findViewById(R.id.tvDockPin)

        private var boundItem: DockItem? = null
        private var boundId: String? = null

        init {
            ivIcon.outlineProvider = squircleOutline
            ivIcon.clipToOutline = true

            itemView.setOnFocusChangeListener { v, hasFocus ->
                val scale = if (hasFocus) 1.13f else 1.0f
                v.animate().scaleX(scale).scaleY(scale).setDuration(95).start()
                v.z = if (hasFocus) 10f else 0f
                iconFrame.isSelected = hasFocus
                if (hasFocus) {
                    boundItem?.let { onItemFocused(v, it) }
                }
            }

            itemView.setOnClickListener {
                boundItem?.let { onItemClick(it) }
            }

            itemView.setOnLongClickListener {
                val appItem = boundItem as? DockItem.AppShortcut
                if (appItem != null) {
                    onItemMenu(appItem)
                    true
                } else {
                    false
                }
            }

            itemView.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_MENU) {
                    val appItem = boundItem as? DockItem.AppShortcut
                    if (appItem != null) {
                        onItemMenu(appItem)
                        return@setOnKeyListener true
                    }
                }
                false
            }
        }

        fun bind(item: DockItem) {
            boundItem = item
            boundId = item.id

            val focused = itemView.hasFocus()
            itemView.scaleX = if (focused) 1.13f else 1.0f
            itemView.scaleY = if (focused) 1.13f else 1.0f
            iconFrame.isSelected = focused

            val density = itemView.resources.displayMetrics.density
            when (item) {
                is DockItem.LiveTvShortcut -> {
                    tvPin.visibility = View.GONE
                    val pad = (12 * density).toInt()
                    ivIcon.setPadding(pad, pad, pad, pad)
                    ivIcon.scaleType = ImageView.ScaleType.FIT_CENTER
                    ivIcon.background = makeSquircleBg(Color.parseColor("#333B48"), density)
                    ivIcon.setImageResource(R.drawable.ic_tv_input)
                }

                is DockItem.SettingsShortcut -> {
                    tvPin.visibility = View.GONE
                    val pad = (12 * density).toInt()
                    ivIcon.setPadding(pad, pad, pad, pad)
                    ivIcon.scaleType = ImageView.ScaleType.FIT_CENTER
                    ivIcon.background = makeSquircleBg(Color.parseColor("#3B4252"), density)
                    ivIcon.setImageResource(R.drawable.ic_settings)
                }

                is DockItem.AppShortcut -> {
                    tvPin.visibility = if (item.isPinned) View.VISIBLE else View.GONE
                    val bgColor = SQUIRCLE_TINTS[abs(item.app.packageName.hashCode()) % SQUIRCLE_TINTS.size]
                    ivIcon.background = makeSquircleBg(bgColor, density)

                    val cached = iconCache.get(item.id)
                    if (cached != null) {
                        applyAppIcon(cached, density)
                    } else {
                        ivIcon.setImageDrawable(null)
                        val pkgId = item.id
                        executor.execute {
                            val icon = try {
                                item.app.resolveInfo.loadIcon(pm)
                            } catch (_: Exception) {
                                null
                            }
                            if (icon != null) {
                                iconCache.put(pkgId, icon)
                                mainHandler.post {
                                    if (boundId == pkgId) {
                                        applyAppIcon(icon, density)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        private fun applyAppIcon(drawable: Drawable, density: Float) {
            val w = drawable.intrinsicWidth
            val h = drawable.intrinsicHeight
            // If it's a wide banner, centerCrop; if square/adaptive icon, fitCenter with subtle padding
            if (w > 0 && h > 0 && w.toFloat() / h.toFloat() > 1.35f) {
                ivIcon.setPadding(0, 0, 0, 0)
                ivIcon.scaleType = ImageView.ScaleType.CENTER_CROP
            } else {
                val pad = (3 * density).toInt()
                ivIcon.setPadding(pad, pad, pad, pad)
                ivIcon.scaleType = ImageView.ScaleType.FIT_CENTER
            }
            ivIcon.setImageDrawable(drawable)
        }

        private fun makeSquircleBg(color: Int, density: Float): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 13f * density
                setColor(color)
            }
        }
    }
}
