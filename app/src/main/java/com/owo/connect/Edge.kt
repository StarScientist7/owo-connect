package com.owo.connect

// The swipe bar: a slim handle on the edge of the screen, on top of every app.
//  · swipe up / down on it   -> jump to the previous / next app in your CONNECT order
//  · tap it or pull it in    -> your apps fan out with their unread counts; tap one to jump there
//  · hold and drag           -> move the handle up or down
// Needs "Display over other apps". Lives inside the notification listener, which Android keeps running.
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

object Edge {
    private val main = Handler(Looper.getMainLooper())
    private var ctx: Context? = null
    private var wm: WindowManager? = null
    private var handle: Handle? = null
    private var hlp: WindowManager.LayoutParams? = null
    private var dock: View? = null
    private var chip: View? = null

    private fun prefs(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    fun wanted(c: Context) = prefs(c).getBoolean("edge", true)
    fun allowed(c: Context) = Settings.canDrawOverlays(c)
    fun setWanted(c: Context, on: Boolean) { prefs(c).edit().putBoolean("edge", on).apply(); main.post { if (on) ctx?.let { show(it) } else hide() } }

    fun attach(c: Context) { ctx = c; main.post { show(c) } }
    fun detach() { main.post { hide(); ctx = null } }
    /** after the person grants "Display over other apps" (or changes order), try again */
    fun poke() { main.post { ctx?.let { hide(); show(it) } } }
    fun refresh() { main.post { handle?.invalidate() } }

    private fun type() = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    private fun show(c: Context) {
        if (handle != null || !wanted(c) || !allowed(c)) return
        val w = c.getSystemService(WindowManager::class.java); wm = w
        val h = Handle(c)
        val lp = WindowManager.LayoutParams(c.dpi(22), c.dpi(96), type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.END or Gravity.TOP
            y = prefs(c).getInt("edgeY", (c.resources.displayMetrics.heightPixels * 0.38f).toInt())
        }
        try { w.addView(h, lp); handle = h; hlp = lp } catch (_: Exception) { handle = null }
    }
    private fun hide() {
        closeDock()
        handle?.let { try { wm?.removeView(it) } catch (_: Exception) {} }
        handle = null
    }

    // ------------------------------------------------------------------ switching
    private fun apps(c: Context) = Socials.followed(c)
    private fun jump(c: Context, by: Int) {
        val l = apps(c); if (l.isEmpty()) return
        val i = l.indexOfFirst { it.pkg == Inbox.lastApp }
        val next = l[if (i < 0) (if (by > 0) 0 else l.size - 1) else (i + by + l.size) % l.size]
        if (Socials.launch(c, next.pkg)) { flash(c, next); Love.switched(c) }
    }
    /** a small glass chip near the handle: "→ Instagram" */
    private fun flash(c: Context, s: Social) {
        val w = wm ?: return
        chip?.let { try { w.removeView(it) } catch (_: Exception) {} }
        val v = LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(c.dpi(10), c.dpi(8), c.dpi(14), c.dpi(8))
            background = c.round(0xEE161C2C.toInt(), 99f)
            addView(ImageView(c).apply { setImageDrawable(Socials.icon(c, s.pkg)) }, LinearLayout.LayoutParams(c.dpi(22), c.dpi(22)))
            addView(TextView(c).apply { text = s.name; textSize = 14f; setTextColor(0xFFEEF1F8.toInt()); typeface = HEAD; setPadding(c.dpi(8), 0, 0, 0) })
        }
        val lp = WindowManager.LayoutParams(-2, -2, type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.END or Gravity.TOP; x = c.dpi(30); y = (hlp?.y ?: 0) + c.dpi(30); windowAnimations = android.R.style.Animation_Toast
        }
        try { w.addView(v, lp); chip = v } catch (_: Exception) {}
        main.postDelayed({ if (chip === v) { try { w.removeView(v) } catch (_: Exception) {}; chip = null } }, 1100)
    }

    // ------------------------------------------------------------------ the dock
    private fun openDock(c: Context) {
        val w = wm ?: return
        if (dock != null) { closeDock(); return }
        val l = apps(c)
        val root = FrameLayout(c).apply { setBackgroundColor(0x33000000); setOnClickListener { closeDock() } }
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(c.dpi(10), c.dpi(12), c.dpi(10), c.dpi(12)); background = c.round(0xEE161C2C.toInt(), 28f, 0x1FFFFFFF, 1f)
            elevation = c.dp(12f)
        }
        if (l.isEmpty()) col.addView(TextView(c).apply { text = "No apps yet"; setTextColor(0xFFEEF1F8.toInt()); textSize = 13f })
        for (s in l) {
            val n = Inbox.unread(c, s.pkg)
            val cell = FrameLayout(c).apply {
                setPadding(c.dpi(4), c.dpi(4), c.dpi(4), c.dpi(4)); isClickable = true; contentDescription = s.name
                setOnClickListener { closeDock(); if (Socials.launch(c, s.pkg)) { flash(c, s); Love.switched(c) } }
            }
            cell.addView(ImageView(c).apply { setImageDrawable(Socials.icon(c, s.pkg)) }, FrameLayout.LayoutParams(c.dpi(44), c.dpi(44)))
            if (n > 0) cell.addView(TextView(c).apply {
                text = if (n > 99) "99+" else "$n"; textSize = 10.5f; typeface = HEAD; setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER
                minWidth = c.dpi(18); setPadding(c.dpi(5), 0, c.dpi(5), 0); background = c.round(Pal.PINK, 99f, 0xFF161C2C.toInt(), 2f)
            }, FrameLayout.LayoutParams(-2, c.dpi(18), Gravity.END or Gravity.TOP))
            col.addView(cell, LinearLayout.LayoutParams(-2, -2).apply { topMargin = if (col.childCount > 0) c.dpi(4) else 0 })
        }
        // CONNECT itself at the bottom
        col.addView(TextView(c).apply {
            text = "Inbox"; textSize = 11.5f; typeface = HEAD; setTextColor(0xFF8B7BFF.toInt()); gravity = Gravity.CENTER
            setPadding(0, c.dpi(10), 0, c.dpi(2))
            setOnClickListener { closeDock(); try { c.startActivity(android.content.Intent(c, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
        })
        val sh = c.resources.displayMetrics.heightPixels
        val top = ((hlp?.y ?: 0) + c.dpi(48) - (l.size * c.dpi(52) + c.dpi(60)) / 2).coerceIn(c.dpi(40), (sh - l.size * c.dpi(52) - c.dpi(120)).coerceAtLeast(c.dpi(40)))
        root.addView(col, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.TOP).apply { rightMargin = c.dpi(14); topMargin = top })
        val lp = WindowManager.LayoutParams(-1, -1, type(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
        try {
            w.addView(root, lp); dock = root
            col.translationX = c.dp(90f); col.alpha = 0f
            col.animate().translationX(0f).alpha(1f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        } catch (_: Exception) {}
    }
    private fun closeDock() { dock?.let { try { wm?.removeView(it) } catch (_: Exception) {} }; dock = null }

    // ------------------------------------------------------------------ the handle
    private class Handle(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val slop = ViewConfiguration.get(c).scaledTouchSlop
        private val longMs = ViewConfiguration.getLongPressTimeout().toLong()
        private var x0 = 0f; private var y0 = 0f; private var t0 = 0L; private var moving = false; private var dragging = false
        private var lpY0 = 0
        private var pull = 0f
        private val longPress = Runnable { dragging = true; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); invalidate() }

        override fun onDraw(cv: Canvas) {
            val n = Inbox.unread(context)
            val w = width.toFloat(); val h = height.toFloat()
            val bw = context.dp(if (dragging) 7f else 5f)
            val r = RectF(w - bw - context.dp(3f) - pull, h * 0.18f, w - context.dp(3f) - pull, h * 0.82f)
            p.color = if (dragging) 0xFF8B7BFF.toInt() else 0x99FFFFFF.toInt()
            p.setShadowLayer(context.dp(3f), 0f, 0f, 0x66000000)
            cv.drawRoundRect(r, bw, bw, p)
            p.clearShadowLayer()
            if (n > 0) { p.color = Pal.PINK; cv.drawCircle(r.centerX(), r.top - context.dp(5f), context.dp(3.5f), p) }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val lp = hlp ?: return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; t0 = e.eventTime; moving = false; dragging = false; lpY0 = lp.y; postDelayed(longPress, longMs) }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - x0; val dy = e.rawY - y0
                    if (!moving && (abs(dx) > slop || abs(dy) > slop)) { moving = true; if (!dragging) removeCallbacks(longPress) }
                    if (dragging) { lp.y = (lpY0 + dy).toInt().coerceIn(0, resources.displayMetrics.heightPixels - height); try { wm?.updateViewLayout(this, lp) } catch (_: Exception) {} }
                    else { pull = (-dx).coerceIn(0f, context.dp(10f)); invalidate() }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(longPress)
                    val dx = e.rawX - x0; val dy = e.rawY - y0
                    pull = 0f
                    if (dragging) { dragging = false; prefs(context).edit().putInt("edgeY", lp.y).apply(); invalidate(); return true }
                    invalidate()
                    if (e.actionMasked == MotionEvent.ACTION_CANCEL) return true
                    val far = context.dp(28f)
                    when {
                        abs(dy) > far && abs(dy) > abs(dx) -> { performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); jump(context, if (dy > 0) 1 else -1) }
                        !moving || -dx > far * 0.6f -> openDock(context)
                    }
                }
            }
            return true
        }
    }
}
