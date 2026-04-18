package com.shido.audioconverter.ui.components

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import androidx.core.view.ViewCompat
import kotlin.math.max
import kotlin.math.min

class ProfessionalWaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var samples: List<Float> = emptyList()
    private var zoomLevel = 1f
    private var scrollOffset = 0f
    private var playheadPosition = 0f // 0.0 to 1.0
    private var totalDurationMs: Long = 0
    
    private var startProgress = 0.1f
    private var endProgress = 0.9f
    
    var onSelectionChanged: ((Float, Float) -> Unit)? = null

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
    }

    private val playheadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 4f
    }

    private val rulerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }

    private val selectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x882979FF.toInt() // Semi-transparent blue
    }
    
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2979FF.toInt()
        style = Paint.Style.FILL
    }

    private val barSpacing = 4f
    private val barWidth = 8f
    
    private var gradient: LinearGradient? = null
    
    private var activeHandle: Int = 0 // 0: none, 1: start, 2: end
    
    private val scroller = OverScroller(context)
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            val x = e.x + scrollOffset
            val totalContentWidth = samples.size * (barWidth + barSpacing) * zoomLevel
            val startX = startProgress * totalContentWidth
            val endX = endProgress * totalContentWidth
            
            val touchSlop = 50f * zoomLevel.coerceAtMost(2f)
            
            activeHandle = when {
                Math.abs(x - startX) < touchSlop -> 1
                Math.abs(x - endX) < touchSlop -> 2
                else -> 0
            }
            
            if (activeHandle != 0) return true
            scroller.forceFinished(true)
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (activeHandle != 0) {
                val totalContentWidth = samples.size * (barWidth + barSpacing) * zoomLevel
                val deltaProgress = distanceX / totalContentWidth
                
                if (activeHandle == 1) {
                    startProgress = (startProgress - deltaProgress).coerceIn(0f, endProgress - 0.01f)
                } else {
                    endProgress = (endProgress - deltaProgress).coerceIn(startProgress + 0.01f, 1f)
                }
                onSelectionChanged?.invoke(startProgress, endProgress)
                invalidate()
                return true
            }
            
            scrollOffset += distanceX
            clampScroll()
            ViewCompat.postInvalidateOnAnimation(this@ProfessionalWaveformView)
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (activeHandle != 0) return false
            scroller.fling(scrollOffset.toInt(), 0, -velocityX.toInt(), 0, 0, maxScroll().toInt(), 0, 0)
            ViewCompat.postInvalidateOnAnimation(this@ProfessionalWaveformView)
            return true
        }
    })

    private val scaleGestureDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val oldZoom = zoomLevel
            zoomLevel *= detector.scaleFactor
            zoomLevel = zoomLevel.coerceIn(1f, 10f)
            
            val focusX = detector.focusX
            val contentFocusX = scrollOffset + focusX
            
            // Smoother zoom centering
            if (oldZoom != zoomLevel) {
                scrollOffset = (contentFocusX * (zoomLevel / oldZoom)) - focusX
                clampScroll()
                invalidate()
            }
            return true
        }
    })

    fun setSamples(newSamples: List<Float>) {
        if (samples != newSamples) {
            samples = newSamples
            updateGradient()
            invalidate()
        }
    }

    fun setDuration(durationMs: Long) {
        totalDurationMs = durationMs
        invalidate()
    }

    fun setSelection(start: Float, end: Float) {
        if (startProgress != start || endProgress != end) {
            startProgress = start
            endProgress = end
            invalidate()
        }
    }

    fun setZoomLevel(zoom: Float) {
        val oldZoom = zoomLevel
        zoomLevel = zoom.coerceIn(1f, 10f)
        if (Math.abs(oldZoom - zoomLevel) > 0.01f) {
            scrollOffset = (scrollOffset * (zoomLevel / oldZoom))
            clampScroll()
            invalidate()
        }
    }

    fun setPlayheadPosition(position: Float) {
        if (Math.abs(playheadPosition - position) > 0.001f) {
            playheadPosition = position.coerceIn(0f, 1f)
            invalidate()
        }
    }

    private fun maxScroll(): Float {
        val totalWidth = samples.size * (barWidth + barSpacing) * zoomLevel
        return max(0f, totalWidth - width)
    }

    private fun clampScroll() {
        scrollOffset = scrollOffset.coerceIn(0f, maxScroll())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateGradient()
    }

    private fun updateGradient() {
        if (width <= 0 || samples.isEmpty()) return
        val colors = intArrayOf(
            0xFFFF00FF.toInt(), // Magenta
            0xFF4F7CFF.toInt(), // Blue
            0xFFFF4040.toInt(), // Red
            0xFF6A5A4F.toInt()  // Dark Brown
        )
        val contentWidth = samples.size * (barWidth + barSpacing)
        gradient = LinearGradient(
            0f, 0f, contentWidth, 0f,
            colors, null, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (samples.isEmpty()) return

        if (scroller.computeScrollOffset()) {
            scrollOffset = scroller.currX.toFloat()
            clampScroll()
            if (!scroller.isFinished) {
                ViewCompat.postInvalidateOnAnimation(this)
            }
        }

        val rulerHeight = 60f
        val contentHeight = height - rulerHeight
        val centerY = contentHeight / 2f
        
        val effectiveBarWidth = barWidth * zoomLevel
        val effectiveSpacing = barSpacing * zoomLevel
        val step = effectiveBarWidth + effectiveSpacing
        val totalContentWidth = samples.size * step

        canvas.save()
        canvas.translate(-scrollOffset, 0f)

        // Draw Selection Overlay
        val startX = startProgress * totalContentWidth
        val endX = endProgress * totalContentWidth
        canvas.drawRect(startX, 0f, endX, contentHeight, selectionPaint)

        // Set gradient with zoom adjustment
        if (gradient != null) {
            val matrix = Matrix()
            matrix.postScale(zoomLevel, 1f)
            gradient!!.setLocalMatrix(matrix)
            barPaint.shader = gradient
        }

        val startVisibleIndex = (scrollOffset / step).toInt().coerceAtLeast(0)
        val endVisibleIndex = ((scrollOffset + width) / step).toInt().coerceAtMost(samples.size - 1)

        for (index in startVisibleIndex..endVisibleIndex) {
            val amplitude = samples[index]
            val x = index * step
            val barHeight = (amplitude * contentHeight * 0.8f).coerceAtLeast(4f)
            val top = centerY - barHeight / 2f
            val bottom = centerY + barHeight / 2f
            canvas.drawRoundRect(x, top, x + effectiveBarWidth, bottom, effectiveBarWidth / 2f, effectiveBarWidth / 2f, barPaint)
        }

        // Selection Handles
        val handleRadius = 24f // Slightly larger for easier touch
        canvas.drawCircle(startX, contentHeight, handleRadius, handlePaint)
        canvas.drawCircle(endX, contentHeight, handleRadius, handlePaint)
        canvas.drawLine(startX, 0f, startX, contentHeight, handlePaint)
        canvas.drawLine(endX, 0f, endX, contentHeight, handlePaint)

        // Time Ruler
        if (totalDurationMs > 0) {
            val pixelsPerSecond = totalContentWidth / (totalDurationMs / 1000f)
            val secondInterval = when {
                zoomLevel > 5f -> 1
                zoomLevel > 2f -> 2
                else -> 5
            }
            
            for (sec in 0..(totalDurationMs / 1000).toInt() step secondInterval) {
                val x = sec * pixelsPerSecond
                if (x < scrollOffset - 100 || x > scrollOffset + width + 100) continue
                
                val minutes = sec / 60
                val seconds = sec % 60
                val timeStr = String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds)
                canvas.drawText(timeStr, x, height - 10f, rulerPaint)
                canvas.drawLine(x, contentHeight, x, contentHeight + 15f, rulerPaint)
            }
        }

        // Playhead
        val playheadX = playheadPosition * totalContentWidth
        canvas.drawLine(playheadX, 0f, playheadX, contentHeight, playheadPaint)
        
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            parent.requestDisallowInterceptTouchEvent(true)
            scroller.forceFinished(true)
        }

        var handled = scaleGestureDetector.onTouchEvent(event)
        handled = gestureDetector.onTouchEvent(event) || handled
        return handled || super.onTouchEvent(event)
    }
}
