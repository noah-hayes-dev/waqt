package dev.noah.waqt

import android.content.Context
import android.graphics.Canvas
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.ceil

/**
 * One chapter, laid out once and turned a page at a time.
 *
 * The whole chapter is a single StaticLayout; a page is a window onto it, moved
 * by the page height. That keeps the line breaks stable while turning, so the
 * text never reflows between pages.
 */
class PageView(context: Context) : View(context) {

    private val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
    private var layout: StaticLayout? = null
    private var source: CharSequence = ""
    private var pageHeight = 1
    private var pages = 1

    var page = 0
        private set

    var onPage: ((page: Int, pages: Int, offset: Int) -> Unit)? = null
    var onEdge: ((forward: Boolean) -> Unit)? = null

    private val tap = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (e.x < width / 3f) back() else forward()
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (e1 == null) return false
            val dx = e2.x - e1.x
            if (abs(dx) > dp(40) && abs(dx) > abs(e2.y - e1.y)) {
                if (dx < 0) forward() else back()
                return true
            }
            return false
        }
    })

    fun setText(text: CharSequence, sizeSp: Float, color: Int, face: Typeface, startOffset: Int) {
        source = text
        paint.textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, sizeSp, resources.displayMetrics)
        paint.color = color
        paint.typeface = face
        lay(startOffset)
    }

    fun offset(): Int {
        val l = layout ?: return 0
        val line = l.getLineForVertical((page * pageHeight).coerceAtLeast(0))
        return l.getLineStart(line)
    }

    private fun lay(startOffset: Int) {
        val w = width - paddingLeft - paddingRight
        val h = height - paddingTop - paddingBottom
        if (w <= 0 || h <= 0 || source.isEmpty()) {
            layout = null
            pages = 1
            page = 0
            invalidate()
            return
        }
        val built = StaticLayout.Builder.obtain(source, 0, source.length, paint, w)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.32f)
            .setIncludePad(false)
            .build()
        layout = built
        pageHeight = h
        pages = maxOf(1, ceil(built.height.toDouble() / pageHeight).toInt())
        page = if (startOffset > 0) {
            val line = built.getLineForOffset(startOffset.coerceIn(0, source.length))
            (built.getLineTop(line) / pageHeight).coerceIn(0, pages - 1)
        } else 0
        report()
        invalidate()
    }

    private fun report() {
        onPage?.invoke(page, pages, offset())
    }

    private fun forward() {
        if (page + 1 < pages) {
            page++
            report()
            invalidate()
        } else {
            onEdge?.invoke(true)
        }
    }

    private fun back() {
        if (page > 0) {
            page--
            report()
            invalidate()
        } else {
            onEdge?.invoke(false)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        lay(offset())
    }

    override fun onDraw(canvas: Canvas) {
        val l = layout ?: return
        canvas.save()
        canvas.clipRect(paddingLeft, paddingTop, width - paddingRight, paddingTop + pageHeight)
        canvas.translate(paddingLeft.toFloat(), (paddingTop - page * pageHeight).toFloat())
        l.draw(canvas)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        tap.onTouchEvent(event)
        return true
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
