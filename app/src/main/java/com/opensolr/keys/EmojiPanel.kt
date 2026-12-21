package com.opensolr.keys

import android.content.Context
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
    private val emojiColumns = LinearLayout(ctx)
    private val tabs = LinearLayout(ctx)

    private var current =
        if (recent().isNotEmpty()) Emoji.RECENT
        else Emoji.CATEGORIES[1].first

    private val categoryStarts =
        linkedMapOf<String, Int>()

    private var highlightedCategory = ""

    private val rows = 4

    init {
        orientation = VERTICAL
        setBackgroundColor(kb.colorBg)

        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            heightPx
        )

        emojiColumns.orientation = HORIZONTAL

        emojiScroll.isHorizontalScrollBarEnabled = false
        emojiScroll.isFillViewport = true
        emojiScroll.isSmoothScrollingEnabled = true
        emojiScroll.overScrollMode = View.OVER_SCROLL_NEVER

        emojiScroll.addView(
            emojiColumns,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        addView(
            emojiScroll,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val categoryScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
        }

        tabs.orientation = HORIZONTAL
        tabs.setPadding(
            (6 * d).toInt(),
            (6 * d).toInt(),
            (6 * d).toInt(),
            0
        )

        for ((cat, glyph) in Emoji.CATEGORIES) {
            val tab = TextView(ctx).apply {
                text = glyph
                textSize = 18f
                gravity = Gravity.CENTER

                setPadding(
                    (10 * d).toInt(),
                    (4 * d).toInt(),
                    (10 * d).toInt(),
                    (4 * d).toInt()
                )

                setOnClickListener {
                    show(cat)
                }
            }

            tabs.addView(tab)
        }

        categoryScroll.addView(tabs)

        addView(
            categoryScroll,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            )
        )

        val bottom = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
        }

        bottom.setPadding(
            (3 * d).toInt(),
            (8 * d).toInt(),
            (3 * d).toInt(),
            (5 * d).toInt()
        )

        val abc = keyView(
            context.getString(R.string.s_abc)
        ).apply {
            setOnClickListener { onAbc() }
        }

        val del = keyView("⌫")

        val repeat = object : Runnable {
            override fun run() {
                onDelete()
                del.postDelayed(this, 50)
            }
        }

        del.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    onDelete()
                    v.postDelayed(repeat, 350)
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(repeat)
                }
            }
            true
        }

        bottom.addView(
            abc,
            LayoutParams(
                0,
                (48 * d).roundToInt(),
                1f
            )
        )

        bottom.addView(
            View(ctx),
            LayoutParams(0, 1, 3f)
        )

        bottom.addView(
            del,
            LayoutParams(
                0,
                (48 * d).roundToInt(),
                1f
            )
        )

        addView(
            bottom,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            )
        )

        emojiScroll.viewTreeObserver.addOnScrollChangedListener {
            updateCategoryHighlight()
        }

        applyLiquidMotion()
        show(current)
    }

    private fun keyView(label: String) =
        TextView(context).apply {
            text = label
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(kb.colorText)
            typeface = Typeface.SANS_SERIF

            background = GradientDrawable().apply {
                cornerRadius = 14 * d
                setColor(kb.colorSpecial)
            }
        }

    private fun emojiItems(cat: String): List<String> =
        if (cat == Emoji.RECENT) {
            recent()
        } else {
            Emoji.byCategory[cat] ?: emptyList()
        }

    fun refreshRecent() {
        if (current == Emoji.RECENT) {
            buildEmojiStrip()
            show(current)
        }
    }


    // Luvette liquid emoji motion.
    private fun applyLiquidMotion() {
        emojiScroll.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    emojiColumns.animate().cancel()
                    emojiColumns.scaleX = 1f
                    emojiColumns.scaleY = 1f
                    false
                }

                MotionEvent.ACTION_MOVE -> {
                    emojiColumns.scaleX = 1.012f
                    emojiColumns.scaleY = 0.988f
                    false
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    emojiColumns.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(420L)
                        .setInterpolator(
                            android.view.animation.OvershootInterpolator(2.5f)
                        )
                        .start()
                    false
                }

                else -> false
            }
        }
    }

    private fun updateCategoryHighlight() {
        if (categoryStarts.isEmpty()) return

        val position =
            emojiScroll.scrollX + emojiScroll.width / 3

        val selected = categoryStarts.entries
            .lastOrNull { it.value <= position }
            ?.key ?: categoryStarts.keys.first()

        if (selected == highlightedCategory) return

        highlightedCategory = selected
        current = selected

        for (i in 0 until tabs.childCount) {
            val cat = Emoji.CATEGORIES[i].first
            val tab = tabs.getChildAt(i)
            val active = cat == selected

            tab.animate().cancel()

            tab.background = if (active) {
                GradientDrawable().apply {
                    cornerRadius = 14 * d
                    setColor(kb.colorKey)
                }
            } else {
                null
            }

            if (active) {
                tab.scaleX = 0.82f
                tab.scaleY = 0.82f

                tab.animate()
                    .scaleX(1.08f)
                    .scaleY(1.08f)
                    .setDuration(180L)
                    .withEndAction {
                        tab.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(130L)
                            .start()
                    }
                    .start()
            } else {
                tab.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120L)
                    .start()
            }
        }
    }

    fun show(cat: String) {
        // Build the complete emoji strip only when needed.
        if (categoryStarts.isEmpty() || cat == Emoji.RECENT) {
            buildEmojiStrip()
        }

        val target = categoryStarts[cat] ?: 0

        emojiScroll.post {
            emojiScroll.smoothScrollTo(target, 0)
            updateCategoryHighlight()
        }
    }

    private fun buildEmojiStrip() {
        emojiColumns.removeAllViews()
        categoryStarts.clear()

        val categories = mutableListOf<String>()

        if (recent().isNotEmpty()) {
            categories.add(Emoji.RECENT)
        }

        for ((cat, _) in Emoji.CATEGORIES) {
            if (cat !in categories) {
                categories.add(cat)
            }
        }

        val columnWidth =
            (resources.displayMetrics.widthPixels / 7f)
                .roundToInt()

        var columnCount = 0

        for (cat in categories) {
            val items = emojiItems(cat)
            if (items.isEmpty()) continue

            categoryStarts[cat] = columnCount * columnWidth

            for (group in items.chunked(rows)) {
                val column = LinearLayout(context).apply {
                    orientation = VERTICAL
                }

                for (emoji in group) {
                    val cell = TextView(context).apply {
                        text = emoji
                        textSize = 32f
                        typeface = emojiFace
                        gravity = Gravity.CENTER

                        setOnClickListener {
                            onEmoji(emoji)
                        }
                    }

                    column.addView(
                        cell,
                        LinearLayout.LayoutParams(
                            columnWidth,
                            0,
                            1f
                        )
                    )
                }

                repeat(rows - group.size) {
                    column.addView(
                        View(context),
                        LinearLayout.LayoutParams(
                            columnWidth,
                            0,
                            1f
                        )
                    )
                }

                emojiColumns.addView(
                    column,
                    LinearLayout.LayoutParams(
                        columnWidth,
                        LinearLayout.LayoutParams.MATCH_PARENT
                    )
                )

                columnCount++
            }
        }

        highlightedCategory = ""
        updateCategoryHighlight()
    }

}
