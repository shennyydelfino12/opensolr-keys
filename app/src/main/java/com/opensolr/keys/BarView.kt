package com.opensolr.keys

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.OverScroller
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Lightweight, flat suggestion strip. Touch actions retain the full, untruncated labels. */
class BarView(ctx: Context, private val keyColor: Int, private val pressColor: Int, private val ink: Int, private val glass: Glass) : View(ctx) {
    enum class Kind { WORD, EMOJI, FIX, CLIP, SEARCH, CLOSE, ADD, ADDED, PAGE }
    class Item(val kind: Kind, val label: String, val tap: () -> Unit, val close: (() -> Unit)? = null)
    var run: (() -> Unit) -> Unit = { it() }
    var tapSound: () -> Unit = {}
    var forward: (MotionEvent) -> Unit = {}
    var quiet = false
        set(v) { if (field != v) { field = v; invalidate() } }
    private val d = resources.displayMetrics.density
    private val chipH = 26f * d
    private val pad = 10f * d
    private val gap = 6f * d
    private val radius = 8f * d
    private val closeWidth = 32f * d
    private fun paint(sp: Float, bold: Boolean = false, color: Int = ink) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        this.color = color
    }
    private val wordPaint = paint(16f, true, Color.WHITE).apply { textAlign = Paint.Align.CENTER }
    private val emojiPaint = paint(21f).apply { textAlign = Paint.Align.CENTER }
    private val fixPaint = paint(16f, true, Color.WHITE)
    private val clipPaint = paint(14f)
    private val toolPaint = paint(16f)
    private val closePaint = paint(19f).apply { textAlign = Paint.Align.CENTER }
    private val markPaint = paint(17f, true, Color.parseColor("#007AFF"))
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#55555A"); strokeWidth = 0.7f * d }
    private val rect = RectF()
    private val band = RectF()
    private data class Slot(val item: Item, val x: Float, val width: Float, val text: String, val closeAt: Float = -1f)
    private var slots: List<Slot> = emptyList()
    private var items: List<Item> = emptyList()
    private var contentWidth = 0f
    private val scroller = OverScroller(ctx)
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val minFling = ViewConfiguration.get(ctx).scaledMinimumFlingVelocity
    private var velocity: VelocityTracker? = null
    private var held: Slot? = null
    private var heldClose = false
    private var mode = 0
    private var downX = 0f
    private var lastX = 0f
    private var expanded = false
    private var initialized = false
    private var progress = 1f
    private var animator: ValueAnimator? = null
    private var transitionId = 0
    private var closing = false
    private var pending: List<Item>? = null
    private var pendingHome = false

    private fun applyItems(list: List<Item>, home: Boolean) {
        val words = list.filter { it.kind in setOf(Kind.WORD, Kind.FIX, Kind.ADD, Kind.ADDED) }
        val emojis = list.filter { it.kind == Kind.EMOJI }
        items = if (words.isNotEmpty()) {
            list.filter { it.kind == Kind.PAGE }.take(1) + words.take(if (emojis.isEmpty()) 3 else 2) + emojis.take(3) + list.filter { it.kind == Kind.CLIP }.take(1)
        } else list
        place()
        if (home) { scroller.forceFinished(true); scrollTo(0, 0) }
        else scrollTo(min(scrollX, maxScroll()), 0)
        invalidate()
    }

    private fun animateTo(target: Float, onFinished: () -> Unit = {}) {
        animator?.cancel()
        val id = ++transitionId
        val start = progress
        if (abs(start - target) < 0.001f) { progress = target; onFinished(); invalidate(); return }
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = (280f * abs(target - start)).toLong().coerceAtLeast(80L)
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { if (id == transitionId) { progress = it.animatedValue as Float; invalidate() } }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && id == transitionId) { progress = target; onFinished(); invalidate() }
                }
            })
            start()
        }
    }

    fun show(list: List<Item>, home: Boolean) {
        val nextExpanded = list.firstOrNull()?.label == "‹"
        if (!initialized) {
            initialized = true
            expanded = nextExpanded
            progress = 1f
            applyItems(list, home)
            return
        }
        if (nextExpanded) {
            if (closing) {
                closing = false
                pending = null
                expanded = true
                animateTo(1f)
                return
            }
            if (!expanded) {
                expanded = true
                progress = 0f
                applyItems(list, home)
                animateTo(1f)
                return
            }
            applyItems(list, home)
            return
        }
        if (closing) { pending = list; pendingHome = home; return }
        if (expanded) {
            closing = true
            pending = list
            pendingHome = home
            held = null
            animateTo(0f) {
                closing = false
                expanded = false
                val next = pending
                pending = null
                progress = 1f
                if (next != null) applyItems(next, pendingHome)
            }
            return
        }
        applyItems(list, home)
    }
    override fun onDetachedFromWindow() { transitionId++; animator?.cancel(); animator = null; super.onDetachedFromWindow() }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { place() }
    private fun labelPaint(kind: Kind): TextPaint = when (kind) {
        Kind.WORD -> wordPaint
        Kind.EMOJI -> emojiPaint
        Kind.FIX -> fixPaint
        Kind.CLIP -> clipPaint
        else -> toolPaint
    }
    private fun slot(item: Item, x: Float, width: Float, closeAt: Float = -1f): Slot {
        val prefix = if (item.kind == Kind.ADD || item.kind == Kind.ADDED) 28f * d else 0f
        val reserved = if (closeAt >= 0f) x + width - closeAt else 0f
        val inset = if (item.kind == Kind.EMOJI) 4f * d else 18f * d
        val available = (width - inset - prefix - reserved).coerceAtLeast(0f)
        val label = TextUtils.ellipsize(item.label, labelPaint(item.kind), available, TextUtils.TruncateAt.END).toString()
        return Slot(item, x, width, label, closeAt)
    }
    private fun place() {
        val w = width.toFloat()
        if (w <= 0f) return
        val out = ArrayList<Slot>()
        val toggle = items.firstOrNull()?.takeIf { it.kind == Kind.PAGE && it.label == "☰" }
        val words = items.filter { it.kind in setOf(Kind.WORD, Kind.FIX, Kind.ADD, Kind.ADDED) }
        val emojis = items.filter { it.kind == Kind.EMOJI }
        val clipboard = items.firstOrNull { it.kind == Kind.CLIP }
        if (toggle != null && words.isNotEmpty()) {
            val toggleW = 36f * d
            out.add(slot(toggle, 0f, toggleW))
            val available = (w - toggleW).coerceAtLeast(0f)
            val wordShare = if (emojis.isNotEmpty()) 0.62f else 1f
            val wordW = available * wordShare / words.size
            val emojiW = if (emojis.isEmpty()) 0f else available * (1f - wordShare) / emojis.size
            var x = toggleW
            for (item in words) {
                val close = if (item.kind == Kind.FIX && item.close != null) x + wordW - closeWidth else -1f
                out.add(slot(item, x, wordW, close)); x += wordW
            }
            for (item in emojis) { out.add(slot(item, x, emojiW)); x += emojiW }
            if (clipboard != null) {
                out.add(slot(clipboard, x + gap, 116f * d, x + gap + 116f * d - closeWidth))
                x += gap + 116f * d
            }
            slots = out
            contentWidth = max(w, x)
            return
        }
        var x = pad
        for (item in items) {
            val p = labelPaint(item.kind)
            val natural = p.measureText(item.label)
            val cw = when (item.kind) {
                Kind.CLIP -> 116f * d
                Kind.FIX -> natural + 52f * d
                Kind.ADD, Kind.ADDED -> natural + 40f * d
                Kind.SEARCH -> max(natural + 20f * d, w * 0.60f)
                else -> natural + 20f * d
            }.coerceIn(36f * d, max(36f * d, w - 2 * pad))
            val close = if (item.close != null) x + cw - closeWidth else -1f
            out.add(slot(item, x, cw, close))
            x += cw + gap
        }
        if (items.size == 1 && items[0].kind == Kind.CLIP) {
            val only = out.first()
            slots = listOf(slot(only.item, (w - only.width) / 2f, only.width, (w - only.width) / 2f + only.width - closeWidth))
            contentWidth = w
        } else {
            slots = out
            contentWidth = max(w, x - gap + pad)
        }
    }
    private fun maxScroll() = max(0, (contentWidth - width).toInt())
    private fun drawText(c: Canvas, s: String, x: Float, y: Float, p: Paint) {
        c.drawText(s, x, y - (p.ascent() + p.descent()) / 2f, p)
    }
    override fun onDraw(c: Canvas) {
        val inset = 2f * d
        band.set(scrollX + inset, inset, scrollX + width - inset, height.toFloat())
        glass.roundTop(c, band, (height - 2 * inset) / 2, false)
        if (quiet) return
        c.save()
        c.clipRect(band)
        val top = (band.top + band.bottom - chipH) / 2f
        val liquid = expanded && progress < 1f
        val origin = slots.firstOrNull()?.let { it.x + it.width / 2f } ?: 0f
        // Draw emerging controls first, keeping the toggle on top.
        val ordered = if (liquid) slots.withIndex().sortedByDescending { it.index } else slots.withIndex().toList()
        for ((index, s) in ordered) {
            val save = c.save()
            try {
                if (liquid && s.item.kind != Kind.PAGE) {
                    val delay = ((index - 1).coerceAtLeast(0) * 0.045f).coerceAtMost(0.35f)
                    val p = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
                    val smooth = p * p * (3f - 2f * p)
                    val cx = s.x + s.width / 2f
                    c.translate((origin - cx) * (1f - smooth), 0f)
                    c.scale(0.42f + 0.58f * smooth, 0.65f + 0.35f * smooth, cx, band.centerY())
                } else c.clipRect(s.x, band.top, s.x + s.width, band.bottom)
                val pressed = held === s
                when (s.item.kind) {
                    Kind.WORD, Kind.EMOJI -> {
                        if (pressed) {
                            rect.set(s.x + 2 * d, top, s.x + s.width - 2 * d, top + chipH)
                            fill.color = pressColor
                            c.drawRoundRect(rect, radius, radius, fill)
                        }
                        drawText(c, s.text, s.x + s.width / 2f, band.centerY(), labelPaint(s.item.kind))
                        if (index < slots.lastIndex) c.drawLine(s.x + s.width, top + 5 * d, s.x + s.width, top + chipH - 5 * d, divider)
                    }
                    Kind.FIX, Kind.ADD, Kind.ADDED, Kind.CLIP -> {
                        if (s.item.kind != Kind.CLIP) {
                            rect.set(s.x + 2 * d, top, s.x + s.width - 2 * d, top + chipH)
                            fill.color = if (pressed) pressColor else keyColor
                            c.drawRoundRect(rect, radius, radius, fill)
                        }
                        val prefix = if (s.item.kind == Kind.ADD) "+" else if (s.item.kind == Kind.ADDED) "✓" else null
                        if (prefix != null) drawText(c, prefix, s.x + 8 * d, band.centerY(), markPaint)
                        val p = labelPaint(s.item.kind).apply { textAlign = Paint.Align.LEFT }
                        c.save()
                        c.clipRect(s.x, top, if (s.closeAt >= 0f) s.closeAt - 3 * d else s.x + s.width, top + chipH)
                        drawText(c, s.text, s.x + (if (prefix != null) 28 else 9) * d, band.centerY(), p)
                        c.restore()
                        if (s.closeAt >= 0f) {
                            c.drawLine(s.closeAt, top + 5 * d, s.closeAt, top + chipH - 5 * d, divider)
                            drawText(c, "×", (s.closeAt + s.x + s.width) / 2f, band.centerY(), closePaint)
                        }
                    }
                    else -> {
                        rect.set(s.x + 2 * d, top, s.x + s.width - 2 * d, top + chipH)
                        fill.color = if (pressed) pressColor else keyColor
                        c.drawRoundRect(rect, radius, radius, fill)
                        val p = labelPaint(s.item.kind).apply { textAlign = Paint.Align.LEFT }
                        drawText(c, s.text, s.x + 10 * d, band.centerY(), p)
                    }
                }
            } finally { c.restoreToCount(save) }
        }
        c.restore()
    }
    private fun hit(x: Float): Slot? = slots.firstOrNull {
        x + scrollX >= it.x && x + scrollX < it.x + it.width &&
            (!expanded || progress >= 1f || it.item.kind == Kind.PAGE)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (quiet) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scroller.forceFinished(true)
                downX = e.x; lastX = e.x
                velocity?.recycle(); velocity = VelocityTracker.obtain().also { it.addMovement(e) }
                val h = hit(e.x)
                when {
                    h != null -> { held = h; heldClose = h.closeAt >= 0 && e.x + scrollX >= h.closeAt; mode = 1; invalidate() }
                    expanded && progress < 1f -> mode = 0
                    contentWidth > width + 1 -> mode = 2
                    else -> { mode = 3; forward(e) }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(e)
                when (mode) {
                    1 -> if (abs(e.x - downX) > slop) { held = null; invalidate(); mode = if (contentWidth > width + 1) 2 else 0 }
                    2 -> scrollTo((scrollX + lastX - e.x).toInt().coerceIn(0, maxScroll()), 0)
                    3 -> forward(e)
                }
                lastX = e.x
            }
            MotionEvent.ACTION_UP -> {
                when (mode) {
                    1 -> held?.let { h ->
                        val action = if (heldClose) h.item.close else h.item.tap
                        held = null; invalidate()
                        if (action != null) { tapSound(); run(action) }
                    }
                    2 -> velocity?.let { v ->
                        v.addMovement(e); v.computeCurrentVelocity(1000)
                        if (abs(v.xVelocity) > minFling) {
                            scroller.fling(scrollX, 0, -v.xVelocity.toInt(), 0, 0, maxScroll(), 0, 0)
                            postInvalidateOnAnimation()
                        }
                    }
                    3 -> forward(e)
                }
                mode = 0
                velocity?.recycle(); velocity = null
            }
            MotionEvent.ACTION_CANCEL -> {
                if (mode == 3) forward(e)
                held = null; mode = 0; invalidate()
                velocity?.recycle(); velocity = null
            }
        }
        return true
    }
    override fun computeScroll() {
        if (scroller.computeScrollOffset()) { scrollTo(scroller.currX, 0); postInvalidateOnAnimation() }
    }
}
