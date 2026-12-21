package com.opensolr.keys

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ClipboardPanel(
    context: Context,
    private val history: ClipboardHistory,
    private val onPaste: (String) -> Unit,
    private val onBack: () -> Unit
) : LinearLayout(context) {

    private val bg = Color.rgb(28, 28, 30)
    private val cardColor = Color.rgb(64, 64, 67)
    private val silver = Color.rgb(190, 190, 198)

    private val list = LinearLayout(context).apply {
        orientation = VERTICAL
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(bg)

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }

        val back = button("‹ Back") {
            onBack()
        }

        header.addView(back)

        val title = TextView(context).apply {
            text = "Clipboard"
            textSize = 19f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        header.addView(
            title,
            LayoutParams(0, dp(46), 1f)
        )

        val clear = button("Clear") {
            history.clearRecent()
            refresh()
        }

        header.addView(clear)
        addView(header)

        val scroll = ScrollView(context).apply {
            isFillViewport = true
            addView(list)
        }

        addView(
            scroll,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        refresh()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun shape(): GradientDrawable =
        GradientDrawable().apply {
            setColor(cardColor)
            cornerRadius = dp(14).toFloat()
        }

    // Gentle liquid bounce for clipboard buttons.
    private fun liquidButtonBounce(view: View) {
        view.animate().cancel()

        view.scaleX = 0.92f
        view.scaleY = 0.92f

        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(340L)
            .setInterpolator(
                android.view.animation.OvershootInterpolator(2f)
            )
            .start()
    }

    private fun button(
        label: String,
        action: () -> Unit
    ): Button = Button(context).apply {
        text = label
        textSize = 11f
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = shape()
        minWidth = 0
        minimumWidth = 0
        setPadding(dp(8), 0, dp(8), 0)
        setOnClickListener {
            liquidButtonBounce(this)
            action()
        }
    }

    private fun heading(textValue: String) {
        val title = TextView(context).apply {
            text = textValue
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(silver)
            setPadding(dp(12), dp(14), dp(8), dp(8))
        }

        list.addView(title)
    }

    private fun card(
        entry: ClipboardHistory.Entry
    ): View {
        val box = LinearLayout(context).apply {
            orientation = VERTICAL
            background = GradientDrawable().apply {
                setColor(cardColor)
                cornerRadius = dp(14).toFloat()
                setStroke(
                    dp(1).coerceAtLeast(1),
                    Color.rgb(88, 88, 94)
                )
            }
            setPadding(dp(10), dp(10), dp(10), dp(8))
        }

        val preview = TextView(context).apply {
            text = entry.text
            textSize = 13f
            setTextColor(Color.WHITE)
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            setOnClickListener {
                onPaste(entry.text)
            }
        }

        box.addView(
            preview,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val actions = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.END
        }

        actions.addView(
            button(if (entry.pinned) "Unpin" else "Pin") {
                if (entry.pinned) {
                    history.unpin(entry.text)
                } else {
                    history.pin(entry.text)
                }
                refresh()
            },
            LayoutParams(0, dp(32), 1f)
        )

        actions.addView(
            button("Delete") {
                history.delete(entry.text)
                refresh()
            },
            LayoutParams(0, dp(32), 1f)
        )

        actions.alpha = 0.88f
        box.addView(actions)

        return box
    }

    private fun section(
        title: String,
        entries: List<ClipboardHistory.Entry>
    ) {
        if (entries.isEmpty()) return

        heading(title)

        entries.chunked(2).forEach { pair ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                setPadding(dp(5), dp(3), dp(5), dp(3))
            }

            pair.forEach { entry ->
                val params = LayoutParams(0, dp(108), 1f).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                }

                row.addView(card(entry), params)
            }

            if (pair.size == 1) {
                row.addView(
                    View(context),
                    LayoutParams(0, dp(108), 1f)
                )
            }

            list.addView(row)
        }
    }

    fun refresh() {
        list.removeAllViews()

        val entries = history.list()

        section("PINNED", entries.filter { it.pinned })
        section("RECENT", entries.filter { !it.pinned })

        if (entries.isEmpty()) {
            val empty = TextView(context).apply {
                text = "Your clipboard is empty"
                textSize = 15f
                setTextColor(silver)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(36), dp(12), dp(12))
            }

            list.addView(empty)
        }
    }
}
