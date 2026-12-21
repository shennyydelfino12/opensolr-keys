package com.opensolr.keys

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** Emoji picker shown in place of the keys: category tabs, grid, ABC and delete. */
class EmojiPanel(
    ctx: Context, private val kb: KeyboardView, private val heightPx: Int,
    private val recent: () -> List<String>,
    private val onEmoji: (String) -> Unit, private val onAbc: () -> Unit, private val onDelete: () -> Unit
) : LinearLayout(ctx) {
    private val d = resources.displayMetrics.density
        private val emojiFace: Typeface = EmojiFont.load(ctx)
    private val grid = GridView(ctx)
    private val nextGrid = GridView(ctx)
    private val emojiPages = FrameLayout(ctx)
    private var emojiSwipeBusy = false
    private var skipEmojiGlide = false
    private val tabs = LinearLayout(ctx)
    private var current = if (recent().isNotEmpty()) Emoji.RECENT else Emoji.CATEGORIES[1].first

    init {
        orientation = VERTICAL
        setBackgroundColor(kb.colorBg)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)

        val scroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
        tabs.orientation = HORIZONTAL
        tabs.setPadding((6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), 0)
        for ((cat, glyph) in Emoji.CATEGORIES) {
            val t = TextView(ctx).apply {
                text = glyph; textSize = 20f; gravity = Gravity.CENTER
                setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
                setOnClickListener { show(cat) }
            }
            tabs.addView(t, LayoutParams(0, LayoutParams.WRAP_CONTENT).apply { weight = 1f })
        }
        scroll.addView(tabs, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))


        grid.numColumns = 7
        grid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        grid.setPadding((6 * d).toInt(), 0, (6 * d).toInt(), 0)
        grid.isVerticalScrollBarEnabled = false

        // Detect horizontal swipes without replacing emoji taps.
        var swipeStartX = 0f
        var swipeStartY = 0f

        var dragStarted = false
        var neighbor: String? = null

        fun resetPages() {
            grid.translationX = 0f
            nextGrid.translationX = 0f
            nextGrid.visibility = View.GONE
            dragStarted = false
            neighbor = null
            emojiSwipeBusy = false
        }

        grid.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (emojiSwipeBusy) {
                        true
                    } else {
                        swipeStartX = event.x
                        swipeStartY = event.y
                        dragStarted = false
                        neighbor = null
                        false
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    if (emojiSwipeBusy) {
                        true
                    } else {
                        val dx = event.x - swipeStartX
                        val dy = event.y - swipeStartY

                        if (!dragStarted &&
                            kotlin.math.abs(dx) > 12f * d &&
                            kotlin.math.abs(dx) >
                                kotlin.math.abs(dy) * 1.5f) {

                            val categories =
                                mutableListOf(Emoji.RECENT)

                            for ((cat, _) in Emoji.CATEGORIES) {
                                if (cat !in categories) {
                                    categories.add(cat)
                                }
                            }

                            val index = categories.indexOf(current)
                            val next = index + if (dx < 0) 1 else -1

                            if (next in categories.indices) {
                                neighbor = categories[next]
                                fillNextPage(categories[next])
                                nextGrid.visibility = View.VISIBLE
                                dragStarted = true
                            }
                        }

                        if (dragStarted) {
                            val width = emojiPages.width.toFloat()
                            if (width > 0f) {
                                val move = dx.coerceIn(-width, width)
                                val side = if (
                                    move < 0f
                                ) 1f else -1f

                                grid.translationX = move
                                nextGrid.translationX =
                                    move + side * width
                            }
                            true
                        } else {
                            false
                        }
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (!dragStarted) {
                        false
                    } else {
                        val dx = event.x - swipeStartX
                        val width = emojiPages.width.toFloat()
                        val complete =
                            width > 0f &&
                            kotlin.math.abs(dx) > width * 0.10f &&
                            neighbor != null

                        emojiSwipeBusy = true

                        val target = if (complete) {
                            if (dx < 0) -width else width
                        } else {
                            0f
                        }

                        val nextTarget = if (complete) {
                            0f
                        } else {
                            if (dx < 0) width else -width
                        }

                        grid.animate().translationX(target)
                            .setDuration(200L).start()

                        nextGrid.animate()
                            .translationX(nextTarget)
                            .setDuration(200L)
                            .withEndAction {
                                val selected = if (complete) {
                                    neighbor
                                } else null

                                resetPages()

                                if (selected != null) {
                                    skipEmojiGlide = true
                                    show(selected)
                                    skipEmojiGlide = false
                                }
                            }
                            .start()
                        true
                    }
                }

                MotionEvent.ACTION_CANCEL -> {
                    grid.animate().cancel()
                    nextGrid.animate().cancel()
                    resetPages()
                    false
                }

                else -> false
            }
        }

        grid.setOnItemClickListener { _, _, pos, _ ->
            onEmoji(grid.adapter.getItem(pos) as String)
        }

        nextGrid.numColumns = 7
        nextGrid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        nextGrid.setPadding((6 * d).toInt(), 0, (6 * d).toInt(), 0)
        nextGrid.isVerticalScrollBarEnabled = false
        nextGrid.setBackgroundColor(kb.colorBg)
        nextGrid.visibility = View.GONE

        emojiPages.clipChildren = true
        emojiPages.addView(
            grid,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        emojiPages.addView(
            nextGrid,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        addView(
            emojiPages,
            LayoutParams(LayoutParams.MATCH_PARENT, 0).apply {
                weight = 1f
            }
        )

        val bottom = LinearLayout(ctx).apply { orientation = HORIZONTAL }
        bottom.setPadding((3 * d).toInt(), (8 * d).toInt(), (3 * d).toInt(), (5 * d).toInt())
        val abc = keyView(context.getString(R.string.s_abc)).apply { setOnClickListener { onAbc() } }
        val del = keyView("⌫")
        var repeating = false
        val repeat = object : Runnable { override fun run() { onDelete(); repeating = true; del.postDelayed(this, 50) } }
        del.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { repeating = false; onDelete(); v.postDelayed(repeat, 350) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.removeCallbacks(repeat)
            }
            true
        }
        bottom.addView(abc, LayoutParams(0, (48 * d).roundToInt()).apply { weight = 1f; marginEnd = (6 * d).toInt() })
        bottom.addView(View(ctx), LayoutParams(0, 1).apply { weight = 3f })
        bottom.addView(del, LayoutParams(0, (48 * d).roundToInt()).apply { weight = 1f; marginStart = (6 * d).toInt() })
        // RC-style emoji categories below the grid.
        addView(
            scroll,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            )
        )
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        show(current)
    }


    // Luvette horizontal emoji category navigation.
    private fun swipeEmojiCategory(direction: Int) {
        val categories = mutableListOf(Emoji.RECENT)

        for ((category, _) in Emoji.CATEGORIES) {
            if (category !in categories) {
                categories.add(category)
            }
        }

        val index = categories.indexOf(current)
        if (index < 0) return

        val next = (index + direction)
            .coerceIn(0, categories.lastIndex)

        if (next != index) {
            show(categories[next])
        }
    }

    // Get emojis for either page.
    private fun emojiItems(cat: String): List<String> {
        return if (cat == Emoji.RECENT) {
            recent()
        } else {
            Emoji.byCategory[cat] ?: emptyList()
        }
    }

    private fun fillNextPage(cat: String) {
        val items = emojiItems(cat)

        nextGrid.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = p.toLong()

            override fun getView(
                p: Int,
                cv: View?,
                parent: ViewGroup
            ): View {
                val t = (cv as? TextView) ?: TextView(context).apply {
                    textSize = 26f
                    gravity = Gravity.CENTER
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (46 * d).roundToInt()
                    )
                }

                t.text = items[p]
                t.typeface = emojiFace
                return t
            }
        }
    }

    private fun keyView(label: String) = TextView(context).apply {
        text = label; textSize = 16f; gravity = Gravity.CENTER; setTextColor(kb.colorText)
        typeface = Typeface.SANS_SERIF
        background = GradientDrawable().apply { cornerRadius = 9 * d; setColor(kb.colorSpecial) }
    }

    /** The Recent tab is rebuilt when the panel opens, never under the finger. */
    fun refreshRecent() { if (current == Emoji.RECENT) show(current) }

    fun show(cat: String) {
        // Luvette emoji glide transition.
        if (!skipEmojiGlide && grid.adapter != null && cat != current) {
            val categories = mutableListOf(Emoji.RECENT)

            for ((category, _) in Emoji.CATEGORIES) {
                if (category !in categories) {
                    categories.add(category)
                }
            }

            val oldIndex = categories.indexOf(current)
            val newIndex = categories.indexOf(cat)

            val direction = if (
                oldIndex >= 0 &&
                newIndex >= 0 &&
                newIndex < oldIndex
            ) -1f else 1f

            grid.animate().cancel()

            grid.translationX = direction * 24f * d
            grid.alpha = 0.55f

            grid.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(240L)
                .setInterpolator(
                    android.view.animation.PathInterpolator(
                        0.2f, 0f, 0.2f, 1f
                    )
                )
                .start()
        }

        current = cat
        for ((i, v) in (0 until tabs.childCount).map { it to tabs.getChildAt(it) }) {
            val sel = Emoji.CATEGORIES[i].first == cat
            v.background = if (sel) GradientDrawable().apply { cornerRadius = 5 * d; setColor(kb.colorKey) } else null
        }
        val items = if (cat == Emoji.RECENT) recent() else Emoji.byCategory[cat] ?: emptyList()
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, cv: View?, parent: ViewGroup): View {
                val t = (cv as? TextView) ?: TextView(context).apply {
                    textSize = 26f; gravity = Gravity.CENTER
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (46 * d).roundToInt())
                }
                t.text = items[p]
                                t.typeface = emojiFace
                return t
            }
        }
    }
}
