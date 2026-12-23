package com.owo.connect

// Line icons drawn in code (no emoji, no image files).
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

class Icon(c: Context, private val kind: String, private val color: Int, private val sizeDp: Int = 28) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onMeasure(w: Int, h: Int) { val s = context.dpi(sizeDp); setMeasuredDimension(s, s) }
    override fun onDraw(cv: Canvas) {
        val k = width / 24f; cv.save(); cv.scale(k, k)
        p.color = color; p.strokeWidth = 2.1f; path.reset()
        when (kind) {
            "up" -> { path.moveTo(12f, 19f); path.lineTo(12f, 5f); path.moveTo(5f, 12f); path.lineTo(12f, 5f); path.lineTo(19f, 12f) }
            "down" -> { path.moveTo(12f, 5f); path.lineTo(12f, 19f); path.moveTo(5f, 12f); path.lineTo(12f, 19f); path.lineTo(19f, 12f) }
            "back" -> { path.moveTo(15f, 6f); path.lineTo(9f, 12f); path.lineTo(15f, 18f) }
            "next" -> { path.moveTo(9f, 6f); path.lineTo(15f, 12f); path.lineTo(9f, 18f) }
            "camera" -> { path.addRoundRect(3f, 6f, 21f, 20f, 3f, 3f, Path.Direction.CW); path.addCircle(12f, 13f, 3.5f, Path.Direction.CW); path.moveTo(8f, 6f); path.lineTo(9.5f, 4f); path.lineTo(14.5f, 4f); path.lineTo(16f, 6f) }
            "qr" -> { for ((x, y) in listOf(3f to 3f, 14f to 3f, 3f to 14f)) path.addRect(x, y, x + 7f, y + 7f, Path.Direction.CW); path.moveTo(14f, 14f); path.lineTo(14f, 21f); path.moveTo(17.5f, 14f); path.lineTo(21f, 14f); path.moveTo(17.5f, 17.5f); path.lineTo(21f, 21f) }
            "info" -> { path.addCircle(12f, 12f, 9f, Path.Direction.CW); path.moveTo(12f, 11f); path.lineTo(12f, 16.5f); path.moveTo(12f, 7.6f); path.lineTo(12f, 7.7f) }
            "plane" -> { path.moveTo(3f, 11f); path.lineTo(21f, 4f); path.lineTo(14f, 21f); path.lineTo(11f, 13f); path.close(); path.moveTo(11f, 13f); path.lineTo(21f, 4f) }
            "refresh" -> { path.addArc(5f, 5f, 19f, 19f, -60f, 300f); path.moveTo(15.5f, 3.5f); path.lineTo(16f, 6.9f); path.lineTo(12.6f, 7.6f) }
            "save" -> { path.addRoundRect(4f, 4f, 20f, 20f, 3f, 3f, Path.Direction.CW); path.moveTo(12f, 8f); path.lineTo(12f, 15f); path.moveTo(9f, 12f); path.lineTo(12f, 15f); path.lineTo(15f, 12f) }
            "compass" -> { path.addCircle(12f, 12f, 9f, Path.Direction.CW); path.moveTo(15.5f, 8.5f); path.lineTo(13.2f, 13.2f); path.lineTo(8.5f, 15.5f); path.lineTo(10.8f, 10.8f); path.close() }
            "share" -> { path.addCircle(18f, 5.5f, 2.6f, Path.Direction.CW); path.addCircle(6f, 12f, 2.6f, Path.Direction.CW); path.addCircle(18f, 18.5f, 2.6f, Path.Direction.CW); path.moveTo(8.3f, 10.8f); path.lineTo(15.7f, 6.7f); path.moveTo(8.3f, 13.2f); path.lineTo(15.7f, 17.3f) }
            "send" -> { path.moveTo(4f, 12f); path.lineTo(20f, 4.5f); path.lineTo(14.5f, 20f); path.lineTo(11.5f, 13f); path.close(); path.moveTo(11.5f, 13f); path.lineTo(20f, 4.5f) }
            "open" -> { path.moveTo(13f, 5f); path.lineTo(19f, 5f); path.lineTo(19f, 11f); path.moveTo(19f, 5f); path.lineTo(11f, 13f); path.moveTo(17f, 14f); path.lineTo(17f, 19f); path.lineTo(5f, 19f); path.lineTo(5f, 7f); path.lineTo(10f, 7f) }
            "bell" -> { path.moveTo(6f, 16.5f); path.lineTo(6f, 11f); path.cubicTo(6f, 7.5f, 8.5f, 5f, 12f, 5f); path.cubicTo(15.5f, 5f, 18f, 7.5f, 18f, 11f); path.lineTo(18f, 16.5f); path.lineTo(19.5f, 18f); path.lineTo(4.5f, 18f); path.close(); path.moveTo(10f, 20.5f); path.lineTo(14f, 20.5f) }
            "edge" -> { path.addRoundRect(6f, 3f, 18f, 21f, 2.5f, 2.5f, Path.Direction.CW); path.moveTo(15.5f, 9f); path.lineTo(15.5f, 15f) }
            "close" -> { path.moveTo(6f, 6f); path.lineTo(18f, 18f); path.moveTo(18f, 6f); path.lineTo(6f, 18f) }
            "grid" -> { for ((x, y) in listOf(4f to 4f, 13.5f to 4f, 4f to 13.5f, 13.5f to 13.5f)) path.addRoundRect(x, y, x + 6.5f, y + 6.5f, 2f, 2f, Path.Direction.CW) }
            "inbox" -> { path.moveTo(4f, 13f); path.lineTo(6.5f, 5f); path.lineTo(17.5f, 5f); path.lineTo(20f, 13f); path.lineTo(20f, 19f); path.lineTo(4f, 19f); path.close(); path.moveTo(4f, 13f); path.lineTo(9f, 13f); path.lineTo(10f, 15.5f); path.lineTo(14f, 15.5f); path.lineTo(15f, 13f); path.lineTo(20f, 13f) }
            "lock" -> { path.addRoundRect(5f, 10.5f, 19f, 20.5f, 2.5f, 2.5f, Path.Direction.CW); path.moveTo(8f, 10.5f); path.lineTo(8f, 7.5f); path.cubicTo(8f, 5f, 9.8f, 3.5f, 12f, 3.5f); path.cubicTo(14.2f, 3.5f, 16f, 5f, 16f, 7.5f); path.lineTo(16f, 10.5f); path.moveTo(12f, 14.2f); path.lineTo(12f, 16.6f) }
            "pin" -> { path.moveTo(9f, 4f); path.lineTo(15f, 4f); path.moveTo(10f, 4f); path.lineTo(10f, 10f); path.lineTo(7f, 14f); path.lineTo(17f, 14f); path.lineTo(14f, 10f); path.lineTo(14f, 4f); path.moveTo(12f, 14f); path.lineTo(12f, 20.5f) }
            "mute" -> { path.moveTo(6f, 16.5f); path.lineTo(6f, 11f); path.cubicTo(6f, 7.5f, 8.5f, 5f, 12f, 5f); path.cubicTo(15.5f, 5f, 18f, 7.5f, 18f, 11f); path.lineTo(18f, 16.5f); path.lineTo(19.5f, 18f); path.lineTo(4.5f, 18f); path.close(); path.moveTo(4f, 4f); path.lineTo(20f, 20f) }
            "search" -> { path.addCircle(10.5f, 10.5f, 6f, Path.Direction.CW); path.moveTo(15f, 15f); path.lineTo(20f, 20f) }
            "archive" -> { path.addRoundRect(3.5f, 4.5f, 20.5f, 9f, 1.5f, 1.5f, Path.Direction.CW); path.moveTo(5f, 9f); path.lineTo(5f, 19.5f); path.lineTo(19f, 19.5f); path.lineTo(19f, 9f); path.moveTo(10f, 13f); path.lineTo(14f, 13f) }
            "more" -> { for (y in listOf(6f, 12f, 18f)) path.addCircle(12f, y, 0.9f, Path.Direction.CW) }
            "image" -> { path.addRoundRect(4f, 5f, 20f, 19f, 2.5f, 2.5f, Path.Direction.CW); path.addCircle(9f, 10f, 1.6f, Path.Direction.CW); path.moveTo(4.5f, 17f); path.lineTo(10f, 12.5f); path.lineTo(13.5f, 15.5f); path.lineTo(16f, 13.5f); path.lineTo(19.5f, 16.5f) }
            "check" -> { path.moveTo(5f, 12.5f); path.lineTo(10f, 17.5f); path.lineTo(19f, 7f) }
        }
        cv.drawPath(path, p); cv.restore()
    }
}
