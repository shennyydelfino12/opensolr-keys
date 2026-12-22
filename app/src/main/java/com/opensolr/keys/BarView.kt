package com.opensolr.keys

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

/** Canvas-based suggestion bar with independent label and dismiss touch zones. */
class BarView(ctx: Context, private val keyColor: Int, private val pressColor: Int, private val ink: Int, private val glass: Glass) : View(ctx) {
    enum class Kind { WORD, EMOJI, FIX, CLIP, SEARCH, CLOSE, ADD, ADDED, PAGE }
    class Item(val kind: Kind, val label: String, val tap: () -> Unit, val close: (() -> Unit)? = null)
    var run: (() -> Unit) -> Unit = { it() }
    var tapSound: () -> Unit = {}
    var forward: (MotionEvent) -> Unit = {}
    var quiet = false
        set(v) { if (field != v) { field = v; invalidate() } }
    private val d = resources.displayMetrics.density
    private val chipH = 26 * d
    private val pad = 12 * d
    private val gap = 6 * d
    private val radius = 7 * d
    private val dismissWidth = 32f * d
    private val labelPadding = 10f * d
    private fun paint(sp: Float, bold: Boolean = false, color: Int = ink) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)
        typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
        this.color = color
    }
    private val wordPaint = paint(17f, true, Color.WHITE).apply { textAlign = Paint.Align.CENTER }
    private val emojiPaint = paint(22f).apply { textAlign = Paint.Align.CENTER }
    private val closePaint = paint(20f).apply { textAlign = Paint.Align.CENTER }
    private val clipPaint = paint(15f)
    private val fixPaint = paint(17f, true, Color.WHITE)
    private val markPaint = paint(19f, true, Color.parseColor("#007AFF"))
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.parseColor("#66666B"); strokeWidth = 0.8f * d }
    private val rect = RectF()
    private val band = RectF()
    private data class Laid(val item: Item, val x: Float, val w: Float, val text: String, val closeAt: Float = -1f)
    private var laid: List<Laid> = emptyList()
    private var items: List<Item> = emptyList()
    private var contentW = 0f
    private val scroller = OverScroller(ctx)
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val minFling = ViewConfiguration.get(ctx).scaledMinimumFlingVelocity
    private var velocity: VelocityTracker? = null
    private var liquidProgress = 1f
    private var liquidExpanded = false
    private var liquidInitialized = false
    private var liquidAnimator: android.animation.ValueAnimator? = null

    fun show(list: List<Item>, home: Boolean) {
        val expanded = list.firstOrNull()?.label == "‹"
        if (liquidInitialized && expanded != liquidExpanded) {
            liquidAnimator?.cancel()
            if (expanded) {
                liquidProgress = 0f
                liquidAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 360L
                    interpolator = android.view.animation.PathInterpolator(0.2f, 0f, 0.15f, 1f)
                    addUpdateListener { liquidProgress = it.animatedValue as Float; invalidate() }
                    start()
                }
            } else liquidProgress = 1f
        }
        liquidExpanded = expanded
        liquidInitialized = true
        val words = list.filter { it.kind == Kind.FIX || it.kind == Kind.ADD || it.kind == Kind.ADDED || it.kind == Kind.WORD }
        val emojis = list.filter { it.kind == Kind.EMOJI }
        items = if (words.isNotEmpty()) list.filter { it.kind == Kind.PAGE }.take(1) + words.take(2) + emojis.take(3) else list
        place()
        if (home) { scroller.forceFinished(true); scrollTo(0, 0) }
        else scrollTo(min(scrollX, maxScroll()), 0)
        invalidate()
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { place() }
    private fun textPaint(kind: Kind): TextPaint = when (kind) {
        Kind.WORD -> wordPaint
        Kind.EMOJI -> emojiPaint
        Kind.FIX -> fixPaint
        Kind.CLIP -> clipPaint
        else -> wordPaint
    }
    private fun clipped(label: String, p: TextPaint, space: Float): String =
        TextUtils.ellipsize(label, p, space.coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
    private fun slot(item: Item, x: Float, w: Float, closeAt: Float = -1f): Laid {
        val prefix = if (item.kind == Kind.ADD || item.kind == Kind.ADDED) 34f * d else 0f
        val reserved = if (closeAt >= 0f) (x + w - closeAt) else 0f
        val margin = if (item.kind == Kind.EMOJI) 4f * d else 20f * d
        return Laid(item, x, w, clipped(item.label, textPaint(item.kind), w - margin - prefix - reserved), closeAt)
    }
    private fun place() {
        val w = width.toFloat()
        if (w <= 0f) return
        val out = ArrayList<Laid>(items.size)
        val toggle = items.firstOrNull()?.takeIf { it.kind == Kind.PAGE && it.label == "☰" }
        val words = items.filter { it.kind == Kind.WORD || it.kind == Kind.FIX || it.kind == Kind.ADD || it.kind == Kind.ADDED }
        val emojis = items.filter { it.kind == Kind.EMOJI }
        if (toggle != null && words.isNotEmpty()) {
            val toggleWidth = 36f * d
            out.add(slot(toggle, 0f, toggleWidth))
            val available = (w - toggleWidth).coerceAtLeast(0f)
            val wordShare = if (emojis.isNotEmpty()) 0.62f else 1f
            val wordWidth = available * wordShare / words.size
            val emojiWidth = if (emojis.isEmpty()) 0f else available * (1f - wordShare) / emojis.size
            var x = toggleWidth
            for (item in words) {
                // Keep a full dismiss zone; on narrow slots, shorten the label instead of hiding dismiss.
                val closeAt = if (item.kind == Kind.FIX && item.close != null) x + wordWidth - dismissWidth else -1f
                out.add(slot(item, x, wordWidth, closeAt)); x += wordWidth
            }
            for (item in emojis) { out.add(slot(item, x, emojiWidth)); x += emojiWidth }
            laid = out; contentW = w; return
        }
        if (items.isNotEmpty() && items.all { it.kind == Kind.WORD }) {
            val section = w / items.size
            for ((i, item) in items.withIndex()) out.add(slot(item, i * section, section))
            laid = out; contentW = w; return
        }
        var x = pad
        var clipItem: Item? = null
        for (item in items) {
            if (item.kind == Kind.CLIP) { clipItem = item; continue }
            val p = textPaint(item.kind)
            val cw = when (item.kind) {
                Kind.SEARCH -> max(20 * d + p.measureText(item.label), w * 0.65f)
                Kind.FIX -> 52 * d + p.measureText(item.label)
                Kind.ADD, Kind.ADDED -> 42 * d + p.measureText(item.label)
                else -> 20 * d + p.measureText(item.label)
            }.coerceAtMost(max(w - 2 * pad, 48 * d))
            val closeAt = if (item.kind == Kind.FIX && item.close != null) x + cw - dismissWidth else -1f
            out.add(slot(item, x, cw, closeAt))
            x += cw + gap
        }
        clipItem?.let {
            val cw = (54 * d + clipPaint.measureText(it.label)).coerceAtMost(max(w - 2 * pad, 70 * d))
            val at = max(x, w - pad - cw)
            out.add(slot(it, at, cw, at + cw - 34 * d))
            x = at + cw + gap
        }
        laid = out
        contentW = max(w, x - gap + pad)
    }
    private fun maxScroll() = max(0, (contentW - width).toInt())
    private fun scrolls() = contentW > width + 1
    private fun drawText(c: Canvas, text: String, x: Float, y: Float, p: Paint) {
        c.drawText(text, x, y - (p.ascent() + p.descent()) / 2f, p)
    }
    override fun onDraw(c: Canvas) {
        val inset = 2f * d
        band.set(scrollX + inset, inset, scrollX + width - inset, height.toFloat())
        glass.roundTop(c, band, (height - 2 * inset) / 2, false)
        if (quiet) return
        c.save()
        c.clipRect(band)
        val top = (band.top + band.bottom - chipH) / 2
        for ((index, l) in laid.withIndex()) {
            val saved = c.save()
            try {
                c.clipRect(l.x, band.top, l.x + l.w, band.bottom)
                if (liquidExpanded && l.item.kind == Kind.PAGE && liquidProgress < 1f) {
                    val delay = index * 0.1f
                    val p = ((liquidProgress - delay) / (1f - delay)).coerceIn(0f, 1f)
                    val eased = p * p * (3f - 2f * p)
                    val center = l.x + l.w / 2f
                    c.translate((18f * d - center) * (1f - eased), 0f)
                    c.scale(0.55f + 0.45f * eased, 0.55f + 0.45f * eased, center, top)
                }
                val pressed = l === held
                when (l.item.kind) {
                    Kind.WORD -> {
                        drawText(c, l.text, l.x + l.w / 2, band.centerY(), wordPaint)
                        if (index < laid.lastIndex) c.drawLine(l.x + l.w, top + chipH * 0.18f, l.x + l.w, top + chipH * 0.82f, line)
                    }
                    Kind.EMOJI -> drawText(c, l.text, l.x + l.w / 2, band.centerY(), emojiPaint)
                    Kind.FIX, Kind.ADD, Kind.ADDED, Kind.CLIP -> {
                        rect.set(l.x, top, l.x + l.w, top + chipH)
                        fill.color = if (pressed) pressColor else keyColor
                        c.drawRoundRect(rect, radius, radius, fill)
                        if (l.item.kind == Kind.FIX) {
                            line.color = Color.parseColor("#B30000")
                            c.drawRoundRect(rect, radius, radius, line)
                            line.color = Color.parseColor("#66666B")
                        }
                        val prefix = if (l.item.kind == Kind.ADD) "+" else if (l.item.kind == Kind.ADDED) "✓" else null
                        if (prefix != null) drawText(c, prefix, l.x + 9 * d, band.centerY(), markPaint)
                        val p = textPaint(l.item.kind).apply { textAlign = Paint.Align.LEFT }
                        // Correction label is confined to the area before the dismiss zone.
                        if (l.item.kind == Kind.FIX && l.closeAt >= 0f) {
                            c.save()
                            c.clipRect(l.x, top, l.closeAt - 2f * d, top + chipH)
                            drawText(c, l.text, l.x + labelPadding, band.centerY(), p)
                            c.restore()
                            line.color = Color.parseColor("#66666B")
                            c.drawLine(l.closeAt, top + 5f * d, l.closeAt, top + chipH - 5f * d, line)
                        } else drawText(c, l.text, l.x + (if (prefix == null) 10 else 34) * d, band.centerY(), p)
                        if (l.closeAt >= 0f) drawText(c, "×", (l.closeAt + l.x + l.w) / 2f, band.centerY(), closePaint)
                    }
                    else -> {
                        rect.set(l.x, top, l.x + l.w, top + chipH)
                        fill.color = if (pressed) pressColor else keyColor
                        c.drawRoundRect(rect, radius, radius, fill)
                        val p = textPaint(l.item.kind).apply { textAlign = Paint.Align.LEFT }
                        drawText(c, l.text, l.x + 10 * d, band.centerY(), p)
                    }
                }
            } finally { c.restoreToCount(saved) }
        }
        c.restore()
    }
    private var held: Laid? = null
    private var heldPart = 0
    private var mode = 0
    private var downX = 0f
    private var lastX = 0f
    private fun hit(x: Float): Laid? = laid.firstOrNull { x + scrollX >= it.x && x + scrollX < it.x + it.w }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (quiet) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scroller.forceFinished(true)
                downX = e.x; lastX = e.x
                velocity?.recycle(); velocity = VelocityTracker.obtain().also { it.addMovement(e) }
                val h = hit(e.x)
                when {
                    h != null -> { held = h; heldPart = if (h.closeAt >= 0 && e.x + scrollX >= h.closeAt) 1 else 0; mode = 1; invalidate() }
                    scrolls() -> mode = 2
                    else -> { mode = 3; forward(e) }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(e)
                when (mode) {
                    1 -> if (abs(e.x - downX) > slop) { held = null; invalidate(); mode = if (scrolls()) 2 else 0 }
                    2 -> scrollTo((scrollX + lastX - e.x).toInt().coerceIn(0, maxScroll()), 0)
                    3 -> forward(e)
                }
                lastX = e.x
            }
            MotionEvent.ACTION_UP -> {
                when (mode) {
                    1 -> held?.let { h ->
                        val action = if (heldPart == 1) h.item.close else h.item.tap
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
