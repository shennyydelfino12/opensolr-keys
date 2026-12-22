package com.opensolr.keys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** A single drawn strip replaces thousands of emoji TextViews while retaining continuous scrolling. */
class EmojiPanel(
    ctx: Context,
    private val kb: KeyboardView,
    private val heightPx: Int,
    private val recent: () -> List<String>,
    private val onEmoji: (String) -> Unit,
    private val onAbc: () -> Unit,
    private val onDelete: () -> Unit
) : LinearLayout(ctx) {
    private val d = resources.displayMetrics.density
    private val emojiFace = EmojiFont.load(ctx)
    private val emojiScroll = HorizontalScrollView(ctx)
    private val tabs = LinearLayout(ctx)
    private val categoryStarts = linkedMapOf<String, Int>()
    private val columns = ArrayList<List<String>>()
    private val columnWidth = (resources.displayMetrics.widthPixels / 7f).roundToInt().coerceAtLeast(1)
    private var current = if (recent().isNotEmpty()) Emoji.RECENT else Emoji.CATEGORIES.first().first
    private var highlightedCategory = ""
    private var lastRecent: List<String> = emptyList()
    private val rows = 4

    private val strip = object : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = emojiFace
            textSize = 32f * resources.displayMetrics.scaledDensity
            textAlign = Paint.Align.CENTER
        }
        private var downX = 0f
        private var downY = 0f
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(columns.size * columnWidth, MeasureSpec.getSize(heightMeasureSpec))
        }
        override fun onDraw(canvas: Canvas) {
            val rowHeight = height / rows.toFloat()
            val clip = canvas.clipBounds
            val first = (clip.left / columnWidth).coerceAtLeast(0)
            val last = (clip.right / columnWidth + 1).coerceAtMost(columns.lastIndex)
            if (first > last) return
            val baselineOffset = -(paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2f
            for (col in first..last) {
                for ((row, emoji) in columns[col].withIndex()) {
                    canvas.drawText(emoji, (col + 0.5f) * columnWidth,
                        (row + 0.5f) * rowHeight + baselineOffset, paint)
                }
            }
        }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x; downY = event.y
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
                    if (kotlin.math.abs(event.x - downX) <= slop &&
                        kotlin.math.abs(event.y - downY) <= slop && height > 0) {
                        val col = (event.x / columnWidth).toInt()
                        val row = (event.y / (height / rows.toFloat())).toInt()
                        columns.getOrNull(col)?.getOrNull(row)?.let(onEmoji)
                        performClick()
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> return true
            }
            return true
        }
        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(kb.colorBg)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
        emojiScroll.isHorizontalScrollBarEnabled = false
        emojiScroll.isFillViewport = true
        emojiScroll.isSmoothScrollingEnabled = true
        emojiScroll.overScrollMode = View.OVER_SCROLL_NEVER
        emojiScroll.addView(strip, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.MATCH_PARENT))
        addView(emojiScroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        val categoryScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
        tabs.orientation = HORIZONTAL
        tabs.setPadding((6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), 0)
        for ((cat, glyph) in Emoji.CATEGORIES) {
            tabs.addView(TextView(ctx).apply {
                text = glyph
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
                setOnClickListener { show(cat) }
            })
        }
        categoryScroll.addView(tabs)
        addView(categoryScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val bottom = LinearLayout(ctx).apply { orientation = HORIZONTAL }
        bottom.setPadding((3 * d).toInt(), (8 * d).toInt(), (3 * d).toInt(), (5 * d).toInt())
        val abc = keyView(context.getString(R.string.s_abc)).apply { setOnClickListener { onAbc() } }
        val del = keyView("⌫")
        val repeatDelete = object : Runnable {
            override fun run() { onDelete(); del.postDelayed(this, 50) }
        }
        del.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { onDelete(); v.postDelayed(repeatDelete, 350) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.removeCallbacks(repeatDelete)
            }
            true
        }
        bottom.addView(abc, LayoutParams(0, (48 * d).roundToInt(), 1f))
        bottom.addView(View(ctx), LayoutParams(0, 1, 3f))
        bottom.addView(del, LayoutParams(0, (48 * d).roundToInt(), 1f))
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        emojiScroll.viewTreeObserver.addOnScrollChangedListener { updateCategoryHighlight() }
        buildEmojiStrip()
        show(current)
    }

    private fun keyView(label: String) = TextView(context).apply {
        text = label
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(kb.colorText)
        typeface = Typeface.SANS_SERIF
        background = GradientDrawable().apply { cornerRadius = 14 * d; setColor(kb.colorSpecial) }
    }

    fun refreshRecent() {
        val now = recent()
        if (now != lastRecent) {
            val selected = current
            buildEmojiStrip()
            show(selected)
        }
    }

    private fun buildEmojiStrip() {
        val now = recent()
        lastRecent = now.toList()
        columns.clear()
        categoryStarts.clear()
        val categories = mutableListOf<String>()
        if (now.isNotEmpty()) categories.add(Emoji.RECENT)
        for ((cat, _) in Emoji.CATEGORIES) if (cat !in categories) categories.add(cat)
        for (cat in categories) {
            val items = if (cat == Emoji.RECENT) now else Emoji.byCategory[cat] ?: emptyList()
            if (items.isEmpty()) continue
            categoryStarts[cat] = columns.size * columnWidth
            columns.addAll(items.chunked(rows))
        }
        strip.requestLayout()
        strip.invalidate()
        highlightedCategory = ""
        updateCategoryHighlight()
    }

    fun show(cat: String) {
        val target = categoryStarts[cat] ?: 0
        emojiScroll.post {
            emojiScroll.smoothScrollTo(target, 0)
            updateCategoryHighlight()
        }
    }

    private fun updateCategoryHighlight() {
        if (categoryStarts.isEmpty()) return
        val position = emojiScroll.scrollX + emojiScroll.width / 3
        val selected = categoryStarts.entries.lastOrNull { it.value <= position }?.key
            ?: categoryStarts.keys.first()
        if (selected == highlightedCategory) return
        highlightedCategory = selected
        current = selected
        for (i in 0 until tabs.childCount) {
            val cat = Emoji.CATEGORIES[i].first
            val tab = tabs.getChildAt(i)
            val active = cat == selected
            tab.animate().cancel()
            tab.background = if (active) GradientDrawable().apply {
                cornerRadius = 14 * d
                setColor(kb.colorKey)
            } else null
            if (active) {
                tab.scaleX = 0.82f
                tab.scaleY = 0.82f
                tab.animate().scaleX(1.08f).scaleY(1.08f).setDuration(180L)
                    .withEndAction {
                        tab.animate().scaleX(1f).scaleY(1f).setDuration(130L).start()
                    }.start()
            } else {
                tab.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
            }
        }
    }
}
