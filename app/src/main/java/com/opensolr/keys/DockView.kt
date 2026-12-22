package com.opensolr.keys

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View

/** Dark dock; preserves hide, emoji long press, settings and shape switching. */
class DockView(ctx: Context, private val onEmoji: () -> Unit, private val onSettings: () -> Unit, private val onOpensolr: () -> Unit, private val onHide: () -> Unit, private val onDown: () -> Unit, private val longPressMs: () -> Long, private val forward: (View, MotionEvent) -> Boolean, private val sideRoom: Float = 0f, private val shape: Shape? = null, private val onShape: (Shape) -> Unit = {}) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val glass = Glass(d, 0xFF252528.toInt(), 0xFF252528.toInt(), 0xFF39393D.toInt())
    private val buttonGlass = Glass(d, 0xFF333337.toInt(), 0xFF333337.toInt(), 0xFF48484D.toInt())
    private val band = RectF()
    private val cell = RectF()
    private val press = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF55555A.toInt() }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val arc = RectF()
    var bandTop = 4 * d
    var lift = 0f
    var corner = 0f
    private val docked = sideRoom == 0f
    private var held = 0
    private var heldUntil = 0L
    private var handed = false
    private var longDone = false
    private val release = Runnable { held = 0; invalidate() }
    private val longPress = Runnable { if (held == EMOJI) { longDone = true; showCog() } }
    private val cogView = CogView(ctx)
    private val cogWindow = android.widget.PopupWindow(ctx).apply { isClippingEnabled = false; isTouchable = false; isFocusable = false; inputMethodMode = android.widget.PopupWindow.INPUT_METHOD_NOT_NEEDED; animationStyle = 0; setBackgroundDrawable(null); contentView = cogView }
    private val cogBox = RectF()
    private val logoBox = RectF()
    private val tube = RectF()
    private val loc = IntArray(2)
    private var fingerX = 0f
    private var fingerY = 0f
    private fun layoutBand() { band.set(0f, bandTop, width.toFloat(), height - lift) }
    private fun cellOf(which: Int, out: RectF) {
        val w = BUTTON * d
        val t: Float; val b: Float; val m: Float
        if (docked) {
            val room = band.height() - 4 * d
            val h = minOf((HEIGHT - 4) * d, room)
            b = band.bottom - 3 * d - (room - h) / 2
            t = b - h
            val r = minOf(CELL_RADIUS * d, h / 2)
            val dy = corner - (height - b) - r
            val reach = corner - r - 2 * d
            val dx = if (dy <= 0 || reach <= 0) reach else if (dy >= reach) 0f else kotlin.math.sqrt(reach * reach - dy * dy)
            m = maxOf(4 * d, corner - r - dx)
        } else { t = band.top + 2 * d; b = t + (HEIGHT - 4) * d; m = (4 + sideRoom) * d }
        when (which) {
            EMOJI -> out.set(m, t, m + w, b)
            HIDE -> out.set(band.right - m - w, t, band.right - m, b)
            else -> (band.right - m - w - 14 * d - (Shape.entries.size - (which - SHAPES)) * 46 * d).let { out.set(it, t, it + 46 * d, b) }
        }
    }
    private fun radiusOf(r: RectF) = minOf(CELL_RADIUS * d, r.height() / 2)
    private fun iconOf(r: RectF) = minOf(22 * d, r.height() * 0.8f)
    private val buttons = intArrayOf(EMOJI, HIDE)
    private val shapes = if (shape == null) IntArray(0) else IntArray(Shape.entries.size) { SHAPES + it }
    private val group = RectF()
    override fun onDraw(c: Canvas) {
        layoutBand()
        glass.round(c, band, 0f, false)
        for (which in buttons) {
            cellOf(which, cell)
            val on = held == which
            if (on) c.drawRoundRect(cell, radiusOf(cell), radiusOf(cell), press) else buttonGlass.round(c, cell, radiusOf(cell), false)
            val ink = Color.WHITE
            if (which == EMOJI) smiley(c, cell.centerX(), cell.centerY(), ink, iconOf(cell)) else chevron(c, cell.centerX(), cell.centerY(), ink, iconOf(cell))
        }
        if (shape != null) {
            cellOf(shapes.first(), cell); group.set(cell)
            cellOf(shapes.last(), cell); group.union(cell)
            buttonGlass.round(c, group, radiusOf(cell), false)
            for ((i, which) in shapes.withIndex()) {
                cellOf(which, cell)
                if (held == which || Shape.entries[i] == shape) c.drawRoundRect(cell, radiusOf(cell), radiusOf(cell), press)
                shapeIcon(c, Shape.entries[i], cell.centerX(), cell.centerY(), Color.WHITE, iconOf(cell))
            }
        }
    }
    private fun smiley(c: Canvas, cx: Float, cy: Float, ink: Int, size: Float) {
        val r = size * 0.45f
        stroke.color = ink; stroke.strokeWidth = 1.7f * d
        c.drawCircle(cx, cy, r, stroke)
        arc.set(cx - r * 0.6f, cy - r * 0.45f, cx + r * 0.6f, cy + r * 0.6f)
        c.drawArc(arc, 20f, 140f, false, stroke)
        dot.color = ink
        c.drawCircle(cx - r * 0.38f, cy - r * 0.25f, r * 0.13f, dot)
        c.drawCircle(cx + r * 0.38f, cy - r * 0.25f, r * 0.13f, dot)
    }
    private fun chevron(c: Canvas, cx: Float, cy: Float, ink: Int, size: Float) {
        val k = size * 0.32f
        stroke.color = ink; stroke.strokeWidth = 2 * d
        path.reset(); path.moveTo(cx - k, cy - k * 0.4f); path.lineTo(cx, cy + k * 0.5f); path.lineTo(cx + k, cy - k * 0.4f)
        c.drawPath(path, stroke)
    }
    private fun shapeIcon(c: Canvas, which: Shape, cx: Float, cy: Float, ink: Int, size: Float) {
        stroke.color = ink; stroke.strokeWidth = 1.6f * d; dot.color = ink
        val w = size * 0.52f; val h = size * 0.4f
        arc.set(cx - w, cy - h, cx + w, cy + h); c.drawRoundRect(arc, 2.5f * d, 2.5f * d, stroke)
        val gap = 2.2f * d; val keys = h * 0.8f
        fun block(l: Float, r: Float, bottom: Float) { arc.set(l, bottom - keys, r, bottom); c.drawRoundRect(arc, d, d, dot) }
        when (which) {
            Shape.NORMAL -> block(cx - w + gap, cx + w - gap, cy + h - gap)
            Shape.SPLIT -> { block(cx - w + gap, cx - w * 0.26f, cy + h - gap); block(cx + w * 0.26f, cx + w - gap, cy + h - gap) }
            Shape.FLOATING -> block(cx - w * 0.42f, cx + w * 0.42f, cy + keys / 2)
        }
    }
    private fun showCog() {
        layoutBand(); cellOf(EMOJI, cell)
        val p = 4 * d; val bottom = band.top - 64 * d
        cogBox.set(cell.left, bottom - 48 * d, cell.right, bottom)
        logoBox.set(cell.left, cogBox.top - 54 * d, cell.right, cogBox.top - 6 * d)
        tube.set((cell.left - p).coerceAtLeast(0f), logoBox.top - p, cell.right + p, minOf(cell.bottom + p, height.toFloat()))
        cogView.lit = pick(fingerX, fingerY)
        getLocationInWindow(loc)
        cogWindow.width = tube.width().toInt(); cogWindow.height = tube.height().toInt()
        cogWindow.showAtLocation(this, android.view.Gravity.NO_GRAVITY, (loc[0] + tube.left).toInt(), (loc[1] + tube.top).toInt())
        onDown()
    }
    private fun pick(x: Float, y: Float): Int {
        if (x < cogBox.left - 10 * d || x >= cogBox.right + 10 * d) return 0
        val split = (logoBox.bottom + cogBox.top) / 2
        return when { y >= split && y < cogBox.bottom + 6 * d -> COG; y < split && y >= logoBox.top - 16 * d -> LOGO; else -> 0 }
    }
    private fun hideCog() { if (cogWindow.isShowing) cogWindow.dismiss() }
    override fun onDetachedFromWindow() { hideCog(); super.onDetachedFromWindow() }
    private inner class CogView(ctx: Context) : View(ctx) {
        var lit = 0
            set(v) { if (v != field) { field = v; invalidate() } }
        private val box = RectF()
        private val btn = RectF()
        private val cog = ctx.getDrawable(R.drawable.ic_cog)!!.mutate()
        private val logo = ctx.getDrawable(R.drawable.opensolr_logo)!!
        override fun onDraw(c: Canvas) {
            box.set(0f, 0f, width.toFloat(), height.toFloat()); glass.round(c, box, 14 * d, false)
            val s = (24 * d).toInt()
            btn.set(logoBox.left - tube.left, logoBox.top - tube.top, logoBox.right - tube.left, logoBox.bottom - tube.top)
            buttonGlass.round(c, btn, 10 * d, false)
            var cx = btn.centerX().toInt(); var cy = btn.centerY().toInt()
            logo.setBounds(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2); logo.draw(c)
            btn.set(cogBox.left - tube.left, cogBox.top - tube.top, cogBox.right - tube.left, cogBox.bottom - tube.top)
            buttonGlass.round(c, btn, 10 * d, false)
            cx = btn.centerX().toInt(); cy = btn.centerY().toInt()
            cog.setTint(Color.WHITE); cog.setBounds(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2); cog.draw(c)
            btn.set(cell.left - tube.left, cell.top - tube.top, cell.right - tube.left, cell.bottom - tube.top)
            c.drawRoundRect(btn, radiusOf(cell), radiusOf(cell), press)
            smiley(c, btn.centerX(), btn.centerY(), Color.WHITE, iconOf(cell))
        }
    }
    private fun at(x: Float, y: Float): Int {
        layoutBand(); if (y < band.top - 4 * d) return 0
        for (which in buttons) { cellOf(which, cell); if (x >= cell.left - 6 * d && x < cell.right + 6 * d) return which }
        for (which in shapes) { cellOf(which, cell); if (x >= cell.left && x < cell.right) return which }
        return 0
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        fingerX = e.x; fingerY = e.y
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            val which = at(e.x, e.y); handed = which == 0
            if (!handed) {
                removeCallbacks(release); removeCallbacks(longPress)
                held = which; longDone = false; heldUntil = SystemClock.uptimeMillis() + 260L
                onDown(); invalidate()
                if (which == EMOJI) postDelayed(longPress, longPressMs())
            }
        }
        if (handed) return forward(this, e)
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (cogWindow.isShowing) cogView.lit = pick(e.x, e.y)
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                val which = held; val raised = if (cogWindow.isShowing) pick(e.x, e.y) else 0
                hideCog(); postDelayed(release, (heldUntil - SystemClock.uptimeMillis()).coerceAtLeast(0))
                when {
                    raised == COG -> onSettings()
                    raised == LOGO -> onOpensolr()
                    !longDone && which != 0 && at(e.x, e.y) == which -> when (which) { EMOJI -> onEmoji(); HIDE -> onHide(); else -> onShape(Shape.entries[which - SHAPES]) }
                }
            }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(longPress); hideCog(); held = 0; invalidate() }
        }
        return true
    }
    companion object {
        const val HEIGHT = 36f
        const val LOW_MIN = 36f
        private const val EMOJI = 1
        private const val HIDE = 2
        private const val SHAPES = 3
        private const val BUTTON = 56f
        private const val CELL_RADIUS = 10f
        private const val COG = 1
        private const val LOGO = 2
    }
}
