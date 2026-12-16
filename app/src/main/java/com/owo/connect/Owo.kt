package com.owo.connect

// OWO, the operator edition: CONNECT's little mascot. Same OWO as in TIK, Buzz, Planner, Volt and Sentinel
// (two round "O" eyes, a "w" mouth), here with an iris headset and a mic. Drawn in code, never makes a sound.
// Lives on a see-through layer over the header: floors = the gap beside "OWO CONNECT" (when there is room)
// and the space right of the unread line. Walks out from behind the (i).
// Acts every 8-15 s: juggle (three chat bubbles), typing (a "..." bubble, then he sends it),
// switchboard (plugs two app-coloured cables together, spark), selfie (mini phone + flash), night nap.
// From CONNECT: a message lands = he catches it ("!"), a reply sent = cheer, inbox empty = he leans back,
// 10+ unread = he sweats and juggles more.

import android.animation.ValueAnimator
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Owo(c: Context, private val portrait: Boolean = false) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rr = RectF()
    private val moving = ValueAnimator.areAnimatorsEnabled()
    private val PIf = PI.toFloat()

    // ---- the scene (stage mode) ----
    private var floorsOf: (() -> List<RectF>)? = null
    private var hideOf: (() -> RectF?)? = null
    private var avoidOf: (() -> List<RectF>)? = null
    fun scene(floors: () -> List<RectF>, hide: () -> RectF?, avoid: () -> List<RectF> = { emptyList() }) {
        floorsOf = floors; hideOf = hide; avoidOf = avoid
    }
    /** the inbox is empty: he leans back, hands behind his head */
    var calm = false
        set(v) { if (field != v) { field = v; kick() } }
    /** 10+ unread: a sweat drop now and then, and he juggles more */
    var busy = false
        set(v) { if (field != v) { field = v; kick() } }
    private val cut = false; private val guard = false

    // ---- speech ----
    private var speech = ""; private var speechT = -1f; private var speechDur = 0f
    private var speechLayout: android.text.StaticLayout? = null
    private val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var held = ""
    private fun sayHeld() { if (held.isNotEmpty()) { val h = held; held = ""; postDelayed({ say(h) }, 900) } }
    fun say(text: String) {
        if (!portrait && !onStage && text.isNotBlank()) { held = text; return }   // not out yet: say it when he walks on
        if (portrait || !onStage || text.isBlank()) return
        speech = text; speechT = 0f; speechLayout = null
        speechDur = (2.4f + text.length * 0.055f).coerceIn(2.8f, 6.5f)
        if (!moving) postDelayed({ speech = ""; speechT = -1f; invalidate() }, (speechDur * 1000).toLong())
        kick(); invalidate()
    }
    var talk: ((String) -> Unit)? = null
    private fun floors() = floorsOf?.invoke()?.filter { it.width() >= body * 3.2f }.orEmpty()

    // ---- where he is ----
    private var x = -1f; private var gy = -1f
    private var target = -1f
    private var floor = 0
    private var face = -1f
    private var onStage = !moving || portrait
    private var last = 0L
    private var clock = 0f
    private var hopT = -1f; private var hx0 = 0f; private var hy0 = 0f; private var hx1 = 0f; private var hy1 = 0f; private var hopTo = 0
    private var hopDur = 0.6f

    private var nextBlink = 2f; private var blinkT = -1f
    private var nextGlance = 3f; private var look = 0f; private var lookTo = 0f; private var lookDown = 0f
    private var nextStroll = 6f
    private var jumpT = -1f; private var waveT = -1f; private var nodT = -1f
    // ---- picked up by a finger ----
    private var pressed = false; private var dragging = false
    private var downX = 0f; private var downY = 0f
    private var dragX = 0f; private var dragG = 0f; private var swing = 0f; private var lastDragX = 0f
    private var fallT = -1f; private var fx0 = 0f; private var fg0 = 0f; private var fx1 = 0f; private var fg1 = 0f
    private var fallFloor = 0; private var fallDur = 0.4f; private var landT = -1f
    private val slop = android.view.ViewConfiguration.get(c).scaledTouchSlop

    // ---- acts ----
    private var act = ""; private var actT = 0f; private var actReady = false; private var nextAct = 9f
    private class Bit(val x: Float, val glyph: String, val color: Int, val life: Float, val rise: Float, var t: Float = 0f, val dy: Float = 0f)
    private val bits = ArrayList<Bit>(); private var bitEvery = 0f
    private var count = 0
    private var propX = 0f                                  // where a prop (pot, steps, ember) stands

    private fun d(v: Float) = context.dp(v)
    private val body get() = d(13f)
    private val k get() = if (portrait) height / context.dp(56f) else 1f
    private val wide get() = width / k
    private fun cur() = floors().getOrNull(floor) ?: floors().firstOrNull()
    private fun lo() = (cur()?.left ?: 0f) + body * 1.5f
    private fun hi() = (cur()?.right ?: wide) - body * 1.5f

    init {
        contentDescription = "OWO, CONNECT's little mascot"
        if (portrait) nextAct = 1e9f
    }

    override fun onMeasure(w: Int, h: Int) =
        if (portrait) setMeasuredDimension(resolveSize(context.dpi(56), w), resolveSize(context.dpi(56), h))
        else setMeasuredDimension(MeasureSpec.getSize(w),
            if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else 0)

    fun wave() { if (moving) { waveT = 0f; kick() } }

    /** on opening: he hops down from behind the (i) onto the first floor that fits him */
    fun enter() {
        if (!moving || portrait) { onStage = true; place(); invalidate(); sayHeld(); return }
        if (onStage) return
        val f = floors().firstOrNull() ?: run { postDelayed({ enter() }, 800); return }   // layout not ready yet
        val h = hideOf?.invoke()
        onStage = true; floor = 0; face = -1f; sayHeld()
        if (h == null) { place(); kick(); return }
        x = h.centerX(); gy = h.bottom - d(2f)
        hx0 = x; hy0 = gy; hopTo = 0
        hx1 = (f.left + f.width() * (0.5f + Random.nextFloat() * 0.3f)).coerceIn(f.left + body * 1.5f, f.right - body * 1.5f)
        hy1 = f.bottom; hopDur = 0.75f; hopT = 0f
        kick()
    }
    private fun place() {
        if (portrait) return
        val f = floors().firstOrNull() ?: return
        floor = 0; gy = f.bottom; x = (lo() + hi()) / 2; target = x
    }

    // ---------------------------------------------------------------- reactions (called by Planner)
    fun react(what: String) {
        if (!onStage || portrait || !moving) return
        when (what) {
            "msg" -> { if (act == "nap") { endAct(); bits += Bit(x, "!", Pal.PINK, 0.9f, d(12f)) }; if (act.isEmpty() || act == "catch") startAct("catch") }
            "sent" -> { endAct(); jumpT = 0f; startAct("cheer") }
            "happy" -> { endAct(); jumpT = 0f; startAct("cheer") }
        }
        kick()
    }

    // ---------------------------------------------------------------- touch
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (portrait || !onStage || !moving) return false
        val r = body
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val near = hopT < 0 && fallT < 0 && abs(e.x - x) < r * 2.2f && abs(e.y - (gy - r * 1.3f)) < r * 2.2f
                if (!near) return false
                pressed = true; downX = e.x; downY = e.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pressed) return false
                if (!dragging && kotlin.math.hypot(e.x - downX, e.y - downY) > slop) {
                    dragging = true; parent?.requestDisallowInterceptTouchEvent(true)
                    endAct(); jumpT = -1f; waveT = -1f
                    lastDragX = x
                }
                if (dragging) { holdAt(e.x, e.y); kick() }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) drop()
                else if (pressed) {
                    val wasNapping = act == "nap"
                    endAct(); jumpT = 0f; waveT = if (wasNapping) -1f else 0f
                    if (wasNapping) bits += Bit(x, "!", Pal.PINK, 0.9f, d(12f))
                    face = if (Random.nextBoolean()) -1f else 1f; kick(); performClick()
                    talk?.invoke(if (wasNapping) OwoLines.wake() else if (Random.nextInt(3) == 0) OwoLines.tap() else "")
                }
                pressed = false
            }
            MotionEvent.ACTION_CANCEL -> { if (dragging) drop(); pressed = false }
        }
        return true
    }

    private fun holdAt(fx: Float, fy: Float) {
        val r = body
        dragX = fx.coerceIn(r * 1.3f, width - r * 1.3f)
        dragG = (fy + r * 2.2f).coerceIn(r * 2.4f, height.toFloat() + r * 0.5f)
    }

    private fun drop() {
        dragging = false; pressed = false
        val fl = floors()
        if (fl.isEmpty()) { x = dragX; gy = dragG; target = x; return }
        val r = body
        fun cost(f: RectF): Float {
            val out = when { dragX < f.left -> f.left - dragX; dragX > f.right -> dragX - f.right; else -> 0f }
            val below = f.bottom - dragG
            return out + (if (below >= -r) below * 0.6f else -below * 2f)
        }
        val i = fl.indices.minBy { cost(fl[it]) }
        val f = fl[i]
        fx0 = dragX; fg0 = dragG
        fx1 = dragX.coerceIn(f.left + r * 1.5f, f.right - r * 1.5f); fg1 = f.bottom
        fallFloor = i
        fallDur = (0.18f + kotlin.math.sqrt(abs(fg1 - fg0) / d(300f))).coerceIn(0.18f, 0.6f)
        fallT = 0f; kick()
        if (Random.nextInt(3) == 0) talk?.invoke(OwoLines.drop())
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (portrait) { x = wide / 2; target = x; return }
        if (onStage && gy < 0) post { place(); invalidate() }
    }

    // ---- runs only while visible ----
    private val seen = Rect()
    private fun visible() = isAttachedToWindow && windowVisibility == VISIBLE && isShown && getGlobalVisibleRect(seen)
    private var ticking = false
    private fun kick() { if (moving && !ticking) { ticking = true; last = 0L; postInvalidateOnAnimation() } }
    private val retry = Runnable { if (visible()) kick() else recheck() }
    private fun recheck() { removeCallbacks(retry); postDelayed(retry, 600) }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) kick() }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        kick(); if (portrait) postDelayed({ wave() }, 250)
    }
    override fun onDetachedFromWindow() { removeCallbacks(retry); ticking = false; super.onDetachedFromWindow() }

    // ---------------------------------------------------------------- life
    private fun step(dt: Float) {
        clock += dt
        val napping = act == "nap" && actReady
        nextBlink -= dt
        if (nextBlink <= 0 && !napping) { blinkT = 0f; nextBlink = 2.5f + Random.nextFloat() * 2.5f; if (Random.nextInt(5) == 0) nextBlink = 0.35f }
        if (blinkT >= 0) { blinkT += dt; if (blinkT > 0.16f) blinkT = -1f }
        nextGlance -= dt
        if (busy && act.isEmpty() && Random.nextFloat() < dt * 0.25f) bits += Bit(x + body * 0.95f, "💧", 0xFF8FC7FF.toInt(), 1.0f, -d(10f), dy = -body * 1.0f)
        if (nextGlance <= 0 && act.isEmpty()) {
            lookTo = listOf(-1f, -0.5f, 0f, 0f, 0.5f, 1f).random(); lookDown = 0f
            nextGlance = 1.5f + Random.nextFloat() * 3f
        }
        look += (lookTo - look) * (dt * 6f).coerceAtMost(1f)
        bits.forEach { it.t += dt }; bits.removeAll { it.t > it.life }
        if (jumpT >= 0) { jumpT += dt; if (jumpT > 0.45f) jumpT = -1f }
        if (waveT >= 0) { waveT += dt; if (waveT > 1.1f) waveT = -1f }
        if (nodT >= 0) { nodT += dt; if (nodT > 0.5f) nodT = -1f }
        if (speechT >= 0) { speechT += dt; if (speechT > speechDur) { speechT = -1f; speech = "" } }
        if (portrait || !onStage) return

        if (landT >= 0) { landT += dt; if (landT > 0.3f) landT = -1f }
        if (dragging) {
            swing += ((lastDragX - dragX) * 0.9f - swing) * (dt * 8f).coerceAtMost(1f)
            lastDragX = dragX; lookTo = 0f
            return
        }
        if (fallT >= 0) {
            fallT += dt / fallDur
            if (fallT >= 1f) { fallT = -1f; x = fx1; gy = fg1; floor = fallFloor; target = x; landT = 0f; swing = 0f; nextStroll = 3f }
            return
        }
        if (hopT >= 0) {
            hopT += dt / hopDur
            if (hopT >= 1f) { hopT = -1f; x = hx1; gy = hy1; floor = hopTo; target = x; hopDur = 0.6f; landT = 0f }
            return
        }
        val fl = floors()
        if (fl.isEmpty()) return
        if (floor >= fl.size) { hopTo(nearest(fl)); return }
        // his floor moved under him (e.g. the name changed): if he's no longer on it, hop to the nearest one that fits
        val here = fl[floor]
        if (x < here.left + body * 0.5f || x > here.right - body * 0.5f || abs(gy - here.bottom) > body * 0.6f) {
            endAct(); hopTo(nearest(fl)); return
        }
        gy = here.bottom
        if (target > hi() + 1 && x <= hi() + 1) target = hi()      // the floor got shorter (e.g. a longer name)
        if (target < lo() - 1 && x >= lo() - 1) target = lo()
        if (x > hi() + body && act.isEmpty() && abs(target - x) < 1f) target = hi()

        if (act.isEmpty() && abs(target - x) < 1f && jumpT < 0) {
            nextAct -= dt
            if (nextAct <= 0) {
                val h = java.time.LocalTime.now().hour
                val pool = mutableListOf("juggle", "typing", "switch", "selfie")
                if (busy) { pool += "juggle"; pool += "juggle" }
                if (h >= 22 || h < 5) { pool += "nap"; pool += "nap" }
                if (!cut && !guard) { val q = queued; queued = ""; startAct(q.ifEmpty { pool.random() }) } else nextAct = 6f
            }
        }
        if (act.isNotEmpty()) runAct(dt)

        if (act.isEmpty() && abs(target - x) < 1f && !guard) {
            nextStroll -= dt
            if (nextStroll <= 0) {
                nextStroll = 6f + Random.nextFloat() * 8f
                if (fl.size > 1 && Random.nextFloat() < 0.35f) hopTo((floor + 1) % fl.size)
                else target = lo() + Random.nextFloat() * (hi() - lo()).coerceAtLeast(0f)
            }
        }
        val dx = target - x
        if (abs(dx) >= 1f) {
            face = if (dx < 0) -1f else 1f; if (act.isEmpty()) lookTo = face
            x += dx.coerceIn(-d(32f) * dt, d(32f) * dt)
        }
    }

    private fun nearest(fl: List<RectF>): Int = fl.indices.minBy { i ->
        val f = fl[i]; val dx = when { x < f.left -> f.left - x; x > f.right -> x - f.right; else -> 0f }
        dx + abs(f.bottom - gy) }

    private fun hopTo(n: Int) {
        val f = floors().getOrNull(n) ?: return
        hx0 = x; hy0 = gy; hopTo = n
        hx1 = (f.left + body * 1.5f + Random.nextFloat() * (f.width() - body * 3f).coerceAtLeast(0f))
        hy1 = f.bottom; hopT = 0f
        face = if (hx1 < x) -1f else 1f; lookTo = face
    }


    // ---------------------------------------------------------------- acts
    fun doAct(a: String) {
        if (!onStage || portrait || !moving) return
        endAct(); if (a == "hop") { if (hopT < 0) hopTo((floor + 1) % floors().size.coerceAtLeast(1)) } else startAct(a); kick()
    }

    private var queued = ""            // an act to start once he has hopped where it happens
    private fun startAct(a: String) {
        act = a; actT = 0f; bitEvery = 0.2f; actReady = true; count = 0
        if (a == "switch") face = if (x - lo() < d(30f)) 1f else if (hi() - x < d(30f)) -1f else face
    }
    private fun endAct() { act = ""; actReady = false; nextAct = (if (busy) 5f else 8f) + Random.nextFloat() * 7f; lookDown = 0f }
    private fun runAct(dt: Float) {
        actT += dt
        bitEvery -= dt
        when (act) {
            "juggle" -> { lookTo = sin(actT * 4f) * 0.5f; if (actT > (if (busy) 3.2f else 4.6f)) endAct() }
            "typing" -> { lookTo = 0f; lookDown = 0.6f
                if (actT > 3.2f && count == 0) { count = 1; jumpT = 0f }
                if (actT > 4.2f) endAct() }
            "switch" -> { lookTo = face; lookDown = 0.4f
                if (actT > 2.2f && count == 0) { count = 1; bits += Bit(x + face * body * 1.6f, "✦", Pal.MINT, 0.9f, d(14f)) }
                if (actT > 3.8f) endAct() }
            "selfie" -> { lookTo = face * 0.5f; if (actT > 1.6f && count == 0) count = 1; if (actT > 3.4f) endAct() }
            "catch" -> { lookTo = 0f; if (actT > 0.55f && count == 0) { count = 1; bits += Bit(x, "!", Pal.PINK, 0.9f, d(14f)) }; if (actT > 1.9f) endAct() }
            "nap" -> { if (bitEvery <= 0) { bitEvery = 0.9f; bits += Bit(x + body * 0.7f, listOf("z", "Z", "z").random(), Pal.ink2, 2.2f, d(30f)) }
                if (actT > 9f) endAct() }
            "cheer" -> {
                if (bitEvery <= 0 && actT < 0.8f) { bitEvery = 0.12f
                    bits += Bit(x + (Random.nextFloat() - 0.5f) * body * 3f, "✦", listOf(Pal.rust, Pal.MINT, Pal.PINK).random(), 0.9f, d(22f)) }
                if (actT > 1.4f) endAct()
            }
        }
    }

    // ---------------------------------------------------------------- drawing
    private val BODY = 0xFFFFF4E2.toInt()
    private val INK = 0xFF16181B.toInt()
    private val APPS = intArrayOf(0xFF25D366.toInt(), 0xFFE1306C.toInt(), 0xFF2AABEE.toInt())   // green, pink, blue chat bubbles

    override fun onDraw(c: Canvas) {
        if (moving && ticking) {
            if (!visible()) { ticking = false; recheck(); return }
            val now = SystemClock.uptimeMillis()
            val dt = if (last == 0L) 0f else ((now - last) / 1000f).coerceAtMost(0.05f)
            last = now; step(dt)
            postInvalidateOnAnimation()
        }
        if (!onStage) return
        if (!portrait && gy < 0) return
        c.save(); c.scale(k, k)
        val r = body
        val hopping = hopT >= 0
        val walking = !hopping && abs(target - x) >= 1f
        var cxBase = x; var ground = if (portrait) height / k - d(5f) else gy
        var lift = 0f
        val held = dragging
        if (held) { cxBase = dragX; ground = dragG }
        if (fallT >= 0) { val t = fallT * fallT; cxBase = fx0 + (fx1 - fx0) * fallT; ground = fg0 + (fg1 - fg0) * t }
        if (hopping) { val t = hopT; cxBase = hx0 + (hx1 - hx0) * t; ground = hy0 + (hy1 - hy0) * t; lift = sin(PI * t).toFloat() * d(16f) }
        val hop = if (jumpT >= 0) sin(PI * jumpT / 0.45f).toFloat() * d(12f) else 0f
        val bob = if (walking) abs(sin(clock * 9f)) * d(1.8f) else 0f
        val napping = act == "nap" && actReady
        val typing = act == "typing" && actT < 3.2f
        val breathe = when { !moving || walking -> 0f; napping -> sin(clock * 1.3f) * 0.06f; else -> sin(clock * 2.4f) * 0.035f }
        val nod = if (nodT >= 0) sin(PIf * nodT / 0.5f) * d(2f) else 0f
        val cx = cxBase
        val cy = ground - d(4f) - r - hop - bob - lift
        val airborne = held || fallT >= 0
        val lounging = calm && act.isEmpty() && !walking && !airborne && hopT < 0 && jumpT < 0 && waveT < 0

        c.save()
        if (!dragging && fallT < 0) hideOf?.invoke()?.let { h ->
            path.reset(); path.addRoundRect(RectF(h).apply { inset(-d(1.5f), -d(1.5f)) }, d(10f), d(10f), Path.Direction.CW)
            c.clipOutPath(path)
        }

        if (bits.isNotEmpty()) {
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = HEAD
            for (b in bits) {
                val f = b.t / b.life
                val zz = b.glyph == "z" || b.glyph == "Z"
                p.textSize = d(when { zz -> 11f + 5f * f; b.glyph == "💧" -> 9f; else -> 12f + 4f * f })
                p.color = alpha(b.color, (if (f < 0.15f) f / 0.15f else 1f - (f - 0.15f) / 0.85f).coerceIn(0f, 1f))
                val drift = if (zz) f * d(14f) else if (b.glyph == "💧") 0f else sin(b.t * 5f) * d(4f)
                c.drawText(b.glyph, b.x + drift, cy - r * 0.7f - f * b.rise + b.dy, p)
            }
        }

        if (!airborne) {
            p.style = Paint.Style.FILL; p.color = alpha(0xFF000000.toInt(), if (Pal.dark) 0.5f else 0.18f)
            val sw = r * (0.95f - (hop + lift) / d(40f)).coerceAtLeast(0.4f)
            rr.set(cx - sw, ground - d(2.2f), cx + sw, ground + d(1.8f)); c.drawOval(rr, p)
        }
        val tap = if (typing) (if (((actT * 6).toInt()) % 2 == 0) d(1.6f) else 0f) else 0f
        val step = if (walking) sin(clock * 9f) * d(2.5f) else 0f
        p.color = Pal.RUST                                                          // little iris sneakers
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            val fx = cx + side * r * 0.45f + (if (i == 0) step else -step)
            val up = when {
                airborne -> -d(1.5f) + (if (held) sin(clock * 8f + i * 2f) * d(1.6f) else 0f)
                hop > 0 || lift > 0 -> (hop + lift) * 0.7f
                walking && (i == 0) == (step > 0) -> abs(step) * 0.6f
                i == 1 -> tap
                else -> 0f
            }
            val fy = ground - d(3.2f) - up
            rr.set(fx - d(4.2f), fy - d(2.7f), fx + d(4.2f), fy + d(2.7f)); c.drawOval(rr, p)
        }

        c.save()
        if (held) c.rotate((swing * 0.6f).coerceIn(-28f, 28f) + sin(clock * 5f) * 3f, cx, cy - r)
        if (napping) c.rotate(-7f * face, cx, ground)
        if (lounging) c.rotate(-6f * face, cx, ground)
        if (landT >= 0) { val q = sin(PI * landT / 0.3f).toFloat() * 0.16f; c.scale(1f + q, 1f - q, cx, ground) }
        c.scale(1f - breathe * 0.6f, 1f + breathe, cx, cy + r)
        c.translate(0f, nod)

        if (act == "switch" && actReady) drawSwitch(c, cx, cy, r)                 // cables behind his hands
        p.style = Paint.Style.FILL; p.color = BODY
        rr.set(cx - r * 1.08f, cy - r, cx + r * 1.08f, cy + r); c.drawOval(rr, p)

        // face
        val fx = cx + look * r * 0.22f + face * r * 0.06f
        val ey = cy - r * 0.02f + lookDown * r * 0.08f
        val eo = r * 0.36f; val er = r * 0.23f
        val happy = act == "cheer" || (act == "switch" && count == 1) || (act == "catch" && count == 1) || lounging
        val shut = napping && !airborne
        val flash = act == "selfie" && actT in 1.6f..1.9f
        p.strokeCap = Paint.Cap.ROUND
        for (side in listOf(-1f, 1f)) {
            val ex = fx + side * eo
            p.style = Paint.Style.STROKE; p.strokeWidth = d(1.8f); p.color = INK
            when {
                airborne || (act == "catch" && count == 0) -> { c.drawCircle(ex, ey, er * 1.15f, p); p.style = Paint.Style.FILL; c.drawCircle(ex, ey, er * 0.3f, p) }
                happy || (act == "selfie" && actT > 1.0f && actT < 1.6f) -> { rr.set(ex - er, ey - er * 0.6f, ex + er, ey + er * 1.2f); c.drawArc(rr, 200f, 140f, false, p) }
                shut || flash -> c.drawLine(ex - er, ey + er * 0.2f, ex + er, ey + er * 0.2f, p)
                blinkT >= 0 -> c.drawLine(ex - er, ey, ex + er, ey, p)
                else -> { c.drawCircle(ex, ey, er, p); p.style = Paint.Style.FILL
                    c.drawCircle(ex + look * er * 0.4f, ey + er * (0.1f + 0.3f * lookDown), er * 0.45f, p) }
            }
        }
        p.style = Paint.Style.FILL; p.color = alpha(0xFFFF7A9A.toInt(), if (busy) 0.6f else 0.4f)
        for (side in listOf(-1f, 1f)) { rr.set(fx + side * r * 0.72f - d(3f), ey + r * 0.22f, fx + side * r * 0.72f + d(3f), ey + r * 0.42f); c.drawOval(rr, p) }
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.6f); p.strokeJoin = Paint.Join.ROUND; p.color = INK
        val my = cy + r * 0.42f
        val talking = speechT in 0f..(0.35f + speech.length * 0.045f).coerceAtMost(3f) && ((speechT * 8f).toInt() % 2 == 0)
        when {
            airborne || (act == "catch" && count == 0) -> c.drawCircle(fx, my + r * 0.08f, r * 0.12f, p)
            talking && !shut -> { p.style = Paint.Style.FILL; rr.set(fx - r * 0.15f, my - r * 0.02f, fx + r * 0.15f, my + r * 0.24f); c.drawOval(rr, p) }
            shut -> c.drawCircle(fx, my + r * 0.06f, r * 0.07f, p)
            else -> { val mw = r * 0.24f; val mh = r * (if (hop > d(4f) || act == "cheer") 0.24f else 0.15f)
                path.reset(); path.moveTo(fx - mw, my); path.lineTo(fx - mw / 2, my + mh); path.lineTo(fx, my)
                path.lineTo(fx + mw / 2, my + mh); path.lineTo(fx + mw, my); c.drawPath(path, p) }
        }

        drawHeadset(c, cx, cy, fx, r, napping)

        when {
            airborne -> { arm(c, cx, cy, r, -1f, 0.9f + sin(clock * 9f) * 0.3f); arm(c, cx, cy, r, 1f, 0.9f + sin(clock * 9f + 2f) * 0.3f) }
            waveT >= 0 -> arm(c, cx, cy, r, face, Math.toRadians(45.0 + 28.0 * sin(waveT * 14f)).toFloat())
            act == "cheer" -> { arm(c, cx, cy, r, -1f, 1.2f + 0.2f * sin(actT * 16f)); arm(c, cx, cy, r, 1f, 1.2f + 0.2f * sin(actT * 16f + 1f)) }
            act == "juggle" -> drawJuggle(c, cx, cy, r)
            act == "typing" -> drawTyping(c, cx, cy, r)
            act == "selfie" -> drawSelfie(c, cx, cy, r)
            act == "catch" -> drawCatch(c, cx, cy, r)
            act == "switch" && actReady -> { hand(c, cx - r * 0.9f, cy + r * 0.35f, cx - r * 0.35f + face * r * 0.6f, cy + r * 0.55f)
                hand(c, cx + r * 0.9f, cy + r * 0.35f, cx + r * 0.35f + face * r * 0.6f, cy + r * 0.55f) }
            lounging -> { arm(c, cx, cy, r, -1f, 2.3f); arm(c, cx, cy, r, 1f, 2.3f) }    // hands behind his head
        }
        c.restore()
        c.restore()
        c.restore()
        if (speechT >= 0 && speech.isNotEmpty() && !portrait) drawSpeech(c, cx, cy, r)
    }

    /** iris headset band, two ear cups, and a mic boom by his mouth (pushed up over his eyes while napping) */
    private fun drawHeadset(c: Canvas, cx: Float, cy: Float, fx: Float, r: Float, napping: Boolean) {
        val hs = if (Perk.on) 0xFFE8B23A.toInt() else Pal.RUST       // Gold Crown: the VIP operator's gold headset
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(2.2f); p.color = hs
        rr.set(cx - r * 1.12f, cy - r * 1.22f, cx + r * 1.12f, cy + r * 0.9f); c.drawArc(rr, 195f, 150f, false, p)
        p.style = Paint.Style.FILL
        for (side in listOf(-1f, 1f)) { rr.set(cx + side * r * 1.08f - d(2.6f), cy - r * 0.42f, cx + side * r * 1.08f + d(2.6f), cy + r * 0.2f); c.drawRoundRect(rr, d(2f), d(2f), p) }
        if (napping) {                                                                      // headset slid down over his eyes like a sleep mask
            p.color = alpha(hs, 0.9f); rr.set(fx - r * 0.75f, cy - r * 0.2f, fx + r * 0.75f, cy + r * 0.14f); c.drawRoundRect(rr, d(3f), d(3f), p)
            return
        }
        val sx = cx + face * r * 1.08f; val sy = cy + r * 0.1f
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.3f)
        path.reset(); path.moveTo(sx, sy); path.quadTo(sx, cy + r * 0.62f, fx + face * r * 0.32f, cy + r * 0.52f); c.drawPath(path, p)
        p.style = Paint.Style.FILL; c.drawCircle(fx + face * r * 0.3f, cy + r * 0.52f, d(1.6f), p)
    }

    /** a chat bubble in [color], centred on (bx, by) */
    private fun bubble(c: Canvas, bx: Float, by: Float, s: Float, color: Int, dots: Boolean = false) {
        p.style = Paint.Style.FILL; p.color = color
        rr.set(bx - s, by - s * 0.72f, bx + s, by + s * 0.72f); c.drawRoundRect(rr, s * 0.7f, s * 0.7f, p)
        path.reset(); path.moveTo(bx - s * 0.5f, by + s * 0.5f); path.lineTo(bx - s * 0.85f, by + s * 1.1f); path.lineTo(bx - s * 0.05f, by + s * 0.6f); path.close(); c.drawPath(path, p)
        if (dots) { p.color = Pal.WHITE; for (k in -1..1) c.drawCircle(bx + k * s * 0.5f, by, s * 0.16f, p) }
    }

    /** three tiny chat bubbles in the app colours going round over his hands */
    private fun drawJuggle(c: Canvas, cx: Float, cy: Float, r: Float) {
        val sp = if (busy) 7f else 4.6f
        for (i in 0 until 3) {
            val t = actT * sp + i * (2f * PIf / 3f)
            val bx = cx + cos(t) * r * 1.05f
            val by = cy - r * 1.6f - abs(sin(t)) * r * 1.0f
            bubble(c, bx, by, d(3.6f), APPS[i])
        }
        val lift = sin(actT * sp * 1.5f) * 0.25f
        arm(c, cx, cy, r, -1f, 1.15f + lift); arm(c, cx, cy, r, 1f, 1.15f - lift)
    }

    /** "..." bubble over his head while his foot taps, then he flicks it away: sent */
    private fun drawTyping(c: Canvas, cx: Float, cy: Float, r: Float) {
        if (actT < 3.2f) {
            val dots = ((actT * 3f).toInt() % 3) + 1
            val bx = cx + face * r * 0.4f; val by = cy - r * 2.05f
            p.style = Paint.Style.FILL; p.color = Pal.white
            rr.set(bx - d(10f), by - d(6f), bx + d(10f), by + d(6f)); c.drawRoundRect(rr, d(6f), d(6f), p)
            p.style = Paint.Style.STROKE; p.strokeWidth = d(1f); p.color = alpha(Pal.navy, 0.25f); c.drawRoundRect(rr, d(6f), d(6f), p)
            p.style = Paint.Style.FILL; p.color = Pal.rust
            for (k in 0 until dots) c.drawCircle(bx - d(5f) + k * d(5f), by, d(1.6f), p)
            val tapA = 0.6f + (if (((actT * 6).toInt()) % 2 == 0) 0.12f else 0f)                // thumbs going on a tiny phone
            hand(c, cx - r * 0.9f, cy + r * 0.35f, cx - r * 0.25f, cy + r * 0.62f - tapA)
            hand(c, cx + r * 0.9f, cy + r * 0.35f, cx + r * 0.25f, cy + r * 0.62f)
            p.style = Paint.Style.FILL; p.color = 0xFF2A2E3A.toInt()
            rr.set(cx - r * 0.32f, cy + r * 0.35f, cx + r * 0.32f, cy + r * 0.95f); c.drawRoundRect(rr, d(1.6f), d(1.6f), p)
        } else {
            val f = ((actT - 3.2f) / 0.9f).coerceIn(0f, 1f)                                    // the sent bubble flies off
            bubble(c, cx + face * (r * 0.6f + f * d(60f)), cy - r * 2f - f * d(20f), d(5f) * (1f - f * 0.4f), Pal.MINT)
            arm(c, cx, cy, r, face, 1.4f - f * 0.8f)
        }
    }

    /** two cables, one per hand, in two app colours; he plugs them together and a spark jumps */
    private fun drawSwitch(c: Canvas, cx: Float, cy: Float, r: Float) {
        val meet = ((actT - 0.6f) / 1.6f).coerceIn(0f, 1f)
        val gap = r * 0.55f * (1f - meet)
        val jx = cx + face * r * 0.6f; val jy = cy + r * 0.55f
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(1.6f)
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            p.color = APPS[i]
            val ex = jx + side * (gap + d(1.5f))
            path.reset(); path.moveTo(cx + side * r * 1.6f, cy + r * 1.25f); path.quadTo(cx + side * r * 1.1f, cy + r * 1.3f, ex, jy); c.drawPath(path, p)
            p.style = Paint.Style.FILL; rr.set(ex - d(2f), jy - d(1.6f), ex + d(2f), jy + d(1.6f)); c.drawRoundRect(rr, d(1f), d(1f), p)
            p.style = Paint.Style.STROKE
        }
        if (count == 1 && actT < 3f) {
            p.color = alpha(Pal.MINT, if (((actT * 14).toInt()) % 2 == 0) 1f else 0.4f); p.strokeWidth = d(1.2f)
            for (a in 0 until 6) { val an = a * PIf / 3f + actT * 3f
                c.drawLine(jx + cos(an) * d(3f), jy + sin(an) * d(3f), jx + cos(an) * d(6f), jy + sin(an) * d(6f), p) }
        }
    }

    /** he holds up a mini phone at arm's length and poses; the flash goes off */
    private fun drawSelfie(c: Canvas, cx: Float, cy: Float, r: Float) {
        val px = cx + face * r * 1.9f; val py = cy - r * 0.9f
        hand(c, cx + face * r * 0.9f, cy + r * 0.3f, px, py + d(2f))
        arm(c, cx, cy, r, -face, 0.35f + (if (actT > 1.0f) 0.5f else 0f))                   // the other hand: a peace sign pose
        p.style = Paint.Style.FILL; p.color = 0xFF2A2E3A.toInt()
        rr.set(px - d(3.2f), py - d(5.6f), px + d(3.2f), py + d(5.6f)); c.drawRoundRect(rr, d(1.4f), d(1.4f), p)
        if (actT in 1.6f..2.0f) {
            val f = 1f - (actT - 1.6f) / 0.4f
            p.shader = RadialGradient(px, py, d(22f), alpha(Pal.WHITE, 0.85f * f), 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawCircle(px, py, d(22f), p); p.shader = null
        }
    }

    /** a message drops from above and he catches it */
    private fun drawCatch(c: Canvas, cx: Float, cy: Float, r: Float) {
        val f = (actT / 0.55f).coerceIn(0f, 1f)
        val bx = cx; val by = cy - r * 3.2f + f * r * 1.9f
        bubble(c, bx, by, d(4.6f), Pal.PINK, dots = true)
        val a = 1.3f + (if (count == 1) -0.1f else 0f)
        arm(c, cx, cy, r, -1f, a); arm(c, cx, cy, r, 1f, a)
    }

    private fun drawSpeech(c: Canvas, cx: Float, cy: Float, r: Float) {
        tp.typeface = MED; tp.textSize = d(13.5f); tp.color = Pal.navy
        val maxW = (width * 0.55f).toInt().coerceAtLeast(d(120f).toInt())
        val lay = speechLayout ?: android.text.StaticLayout.Builder.obtain(speech, 0, speech.length, tp, maxW)
            .setLineSpacing(0f, 1.0f).setIncludePad(false).build().also { speechLayout = it }
        var tw = 0f; for (i in 0 until lay.lineCount) tw = maxOf(tw, lay.getLineWidth(i))
        val padX = d(12f); val padY = d(7f); val tail = d(7f)
        val bw = tw + padX * 2; val bh = lay.height + padY * 2
        val headY = cy - r * 0.4f
        val cands = listOf(
            RectF(cx - r * 1.5f - tail - bw, headY - bh / 2, cx - r * 1.5f - tail, headY + bh / 2),
            RectF(cx - bw / 2, cy - r * 1.35f - tail - bh, cx + bw / 2, cy - r * 1.35f - tail),
            RectF(cx + r * 1.5f + tail, headY - bh / 2, cx + r * 1.5f + tail + bw, headY + bh / 2),
            RectF(cx - bw + r, cy + r + tail + d(4f), cx + r, cy + r + tail + d(4f) + bh),
            RectF(cx + r * 0.6f - bw, cy - r * 1.35f - tail - bh, cx + r * 0.6f, cy - r * 1.35f - tail))
        val avoid = avoidOf?.invoke().orEmpty() + listOfNotNull(hideOf?.invoke())
        fun cost(b: RectF): Float {
            var k = 0f
            if (b.left < 0) k += -b.left * 40; if (b.right > width) k += (b.right - width) * 40
            if (b.top < -d(2f)) k += (-d(2f) - b.top) * 60; if (b.bottom > height + d(4f)) k += (b.bottom - height - d(4f)) * 40
            for (a in avoid) { val o = RectF(); if (o.setIntersect(a, b)) k += o.width() * o.height() / d(1f) }
            return k
        }
        val (bi, best) = cands.withIndex().minBy { cost(it.value) }
        val b = RectF(best); if (b.left < d(2f)) b.offset(d(2f) - b.left, 0f); if (b.right > width - d(2f)) b.offset(width - d(2f) - b.right, 0f)
        val a = (minOf(speechT / 0.18f, (speechDur - speechT) / 0.3f)).coerceIn(0f, 1f)
        val pop = 0.85f + 0.15f * (speechT / 0.18f).coerceAtMost(1f)
        c.save(); c.scale(pop, pop, b.centerX(), b.centerY())
        path.reset()
        val tx: Float; val ty: Float
        when (bi) {
            0 -> { tx = b.right; ty = headY.coerceIn(b.top + d(8f), b.bottom - d(8f)); path.moveTo(tx - d(1f), ty - d(5f)); path.lineTo(tx + tail, ty + d(1f)); path.lineTo(tx - d(1f), ty + d(5f)) }
            1 -> { tx = cx.coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.bottom; path.moveTo(tx - d(5f), ty - d(1f)); path.lineTo(tx, ty + tail); path.lineTo(tx + d(5f), ty - d(1f)) }
            2 -> { tx = b.left; ty = headY.coerceIn(b.top + d(8f), b.bottom - d(8f)); path.moveTo(tx + d(1f), ty - d(5f)); path.lineTo(tx - tail, ty + d(1f)); path.lineTo(tx + d(1f), ty + d(5f)) }
            4 -> { tx = (cx - r * 0.2f).coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.bottom; path.moveTo(tx - d(5f), ty - d(1f)); path.lineTo(tx + d(2f), ty + tail); path.lineTo(tx + d(5f), ty - d(1f)) }
            else -> { tx = (cx - r * 0.3f).coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.top; path.moveTo(tx - d(5f), ty + d(1f)); path.lineTo(tx + d(2f), ty - tail); path.lineTo(tx + d(5f), ty + d(1f)) }
        }
        path.close()
        val bub = Path().apply { addRoundRect(b, d(14f), d(14f), Path.Direction.CW) }
        bub.op(path, Path.Op.UNION); path.set(bub)
        p.style = Paint.Style.FILL; p.color = alpha(Pal.white, a)
        p.setShadowLayer(d(8f), 0f, d(2f), alpha(0xFF000000.toInt(), 0.35f * a)); c.drawPath(path, p); p.clearShadowLayer()
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.1f); p.color = alpha(Pal.rust, 0.6f * a); c.drawPath(path, p)
        tp.alpha = (255 * a).toInt()
        for (i in 0 until lay.lineCount)
            c.drawText(speech, lay.getLineStart(i), lay.getLineEnd(i), b.left + padX + lay.getLineLeft(i), b.top + padY + lay.getLineBaseline(i), tp)
        c.restore()
    }

    private fun arm(c: Canvas, cx: Float, cy: Float, r: Float, side: Float, a: Float) {
        val len = r * 0.85f
        val sx = cx + side * r * 0.92f; val sy = cy + r * 0.38f
        val ex = sx + side * cos(a) * len; val ey = sy - sin(a) * len
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(3.4f); p.color = BODY
        c.drawLine(sx, sy, ex, ey, p)
        p.style = Paint.Style.FILL; c.drawCircle(ex, ey, d(2.8f), p)
    }
    private fun hand(c: Canvas, sx: Float, sy: Float, ex: Float, ey: Float) {
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(3.2f); p.color = BODY
        c.drawLine(sx, sy, ex, ey, p); p.style = Paint.Style.FILL; c.drawCircle(ex, ey, d(2.6f), p)
    }
}

/** The signature opening: a mint "ping" dot runs along under OWO CONNECT and lands with a ring. Plays once per launch. */
class Ping(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = -1f
    private var line: (() -> RectF)? = null
    init { isClickable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun play(under: () -> RectF) {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        line = under
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1250; interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            addListener(object : android.animation.AnimatorListenerAdapter() { override fun onAnimationEnd(a: android.animation.Animator) { t = -1f; invalidate() } })
            start()
        }
    }
    override fun onDraw(cv: Canvas) {
        if (t < 0) return
        val r = line?.invoke() ?: return
        val run = (t / 0.8f).coerceAtMost(1f)
        val x = r.left + r.width() * run; val y = r.bottom + context.dp(3f)
        p.style = Paint.Style.FILL
        p.shader = android.graphics.LinearGradient(r.left, y, x, y, 0x002BD9A4, alpha(Pal.MINT, 0.7f), Shader.TileMode.CLAMP)
        cv.drawRoundRect(r.left, y - context.dp(1f), x, y + context.dp(1f), context.dp(1f), context.dp(1f), p); p.shader = null
        val fade = if (t < 0.8f) 1f else 1f - (t - 0.8f) / 0.2f
        p.color = alpha(Pal.MINT, fade); cv.drawCircle(x, y, context.dp(3.5f), p)
        if (t > 0.8f) { val f = (t - 0.8f) / 0.2f
            p.style = Paint.Style.STROKE; p.strokeWidth = context.dp(1.5f); p.color = alpha(Pal.MINT, 1f - f)
            cv.drawCircle(x, y, context.dp(4f + 12f * f), p) }
    }
}
