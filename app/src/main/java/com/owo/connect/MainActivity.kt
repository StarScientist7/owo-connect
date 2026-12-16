package com.owo.connect

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var root: Aurora
    private var screen = "home"                 // home or chat
    private var chatKey: String? = null
    private var filter: String? = null          // one app's chats only, or all
    private var scroll: ScrollView? = null
    private var dyn: LinearLayout? = null       // the part of Home that refreshes
    private var msgsBox: LinearLayout? = null
    private var msgScroll: ScrollView? = null
    private var replyBar: View? = null
    private var updSlot: FrameLayout? = null
    private var setupV: View? = null; private var appsV: View? = null; private var listV: View? = null; private var toolsV: View? = null; private var edgeV: View? = null
    private var subline: TextView? = null
    private var owo: Owo? = null; private var ping: Ping? = null; private var markV: TextView? = null; private var aboutV: View? = null
    private var lastTotal = -1
    private var wasWelcomed = false
    private var shownDark = false
    private val listener = { refresh() }
    companion object { private var firstRun: Boolean? = null }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Pal.sync(this); shownDark = Pal.dark
        window.statusBarColor = Color.TRANSPARENT; window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = if (Pal.dark) 0 else (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
        root = Aurora(this); setContentView(root)
        if (BuildConfig.DEBUG && intent.getBooleanExtra("demo", false)) Demo.seed(this)
        if (BuildConfig.DEBUG && intent.hasExtra("real")) getSharedPreferences("prefs", MODE_PRIVATE).edit().putBoolean("realApps", intent.getBooleanExtra("real", false)).apply()
        if (firstRun == null) firstRun = !Tour.welcomed(this)
        wasWelcomed = firstRun == false
        handle(intent)
        if (screen == "home") show()
        owoTest(intent)
        root.postDelayed({ if (screen == "home" && !isFinishing) welcomeOrTip() }, 900)
    }
    override fun onConfigurationChanged(c: android.content.res.Configuration) {
        super.onConfigurationChanged(c)
        Pal.set((c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES)
        if (Pal.dark != shownDark) recreate()
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); handle(i); owoTest(i) }

    // ------------------------------------------------------------------ OWO
    private var entered = false
    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (!f || entered) return
        entered = true
        markRect?.let { r -> ping?.play(r) }
        owo?.postDelayed({ owo?.enter() }, if (android.animation.ValueAnimator.areAnimatorsEnabled()) 1400 else 0)
        owo?.postDelayed({ if (Tour.welcomed(this)) greetLine() }, 3200)
    }
    private var lastSay = 0L; private var lastTouch = 0L; private var lastFact = 0L; private var factsThisVisit = 0
    private fun owoSay(text: String, force: Boolean = false) {
        val o = owo ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastSay < 20_000) return
        lastSay = now; o.say(text)
    }
    /** a hello on opening, at most every 30 min */
    private fun greetLine() {
        val pr = getSharedPreferences("owo", MODE_PRIVATE)
        if (System.currentTimeMillis() - pr.getLong("greeted", 0) < 30 * 60_000) return
        val total = Inbox.unread(this); val h = java.time.LocalTime.now().hour
        val line = when {
            !Inbox.allowed(this) -> return
            total >= 10 -> OwoLines.busy(total)
            !pr.getBoolean("firstChats", false) && Inbox.list(this).size >= 3 -> { pr.edit().putBoolean("firstChats", true).apply(); OwoLines.firstChats() }
            total == 0 && Inbox.list(this).isNotEmpty() -> OwoLines.calm()
            h >= 22 || h < 5 -> OwoLines.late()
            h in 5..10 -> OwoLines.morning()
            else -> return
        }
        pr.edit().putLong("greeted", System.currentTimeMillis()).apply()
        owoSay(line, force = true)
    }
    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean { lastTouch = System.currentTimeMillis(); return super.dispatchTouchEvent(e) }
    /** OWO apps this phone doesn't have yet: OWO mentions one now and then */
    private val SIBLINGS = listOf(
        Triple("com.owo.tik", "OWO TIK", "saves TikToks and videos with no watermark"),
        Triple("com.owo.drop", "OWO DROP", "sends files phone to phone with zero data"),
        Triple("com.owo.volt", "OWO VOLT", "warns you before your battery dies"),
        Triple("com.owo.planner", "OWO Planner", "turns big goals into small steps"),
        Triple("com.owo.buzz", "OWO BUZZ", "wakes you with a silent buzz"))
    /** idle for 45 s: a fact or a cousin app (at most every 3 minutes, 3 per visit) */
    private val idle = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            if (screen == "home" && now - lastTouch > 45_000 && now - lastFact > 180_000 && factsThisVisit < 3 && hasWindowFocus()) {
                lastFact = now; factsThisVisit++
                val missing = SIBLINGS.filter { packageManager.getLaunchIntentForPackage(it.first) == null }
                owoSay(when {
                    factsThisVisit == 2 && missing.isNotEmpty() -> missing.random().let { OwoLines.promo(it.second, it.third) }
                    factsThisVisit == 3 -> OwoLines.share()
                    else -> OwoLines.fact()
                })
            }
            root.postDelayed(this, 5_000)
        }
    }
    /** test copies only: adb shell am start -n com.owo.connect.test/com.owo.connect.MainActivity --es owo_act juggle */
    private fun owoTest(i: Intent?) {
        if (!BuildConfig.DEBUG) return
        val a = i?.getStringExtra("owo_act") ?: return
        i.removeExtra("owo_act")
        val o = owo ?: return
        when (a) {
            "msg", "sent", "happy" -> { o.react(a); if (a == "msg") owoSay(OwoLines.msg("WhatsApp"), true) else if (a == "sent") owoSay(OwoLines.sent(), true) }
            "calm" -> { o.calm = true; owoSay(OwoLines.calm(), true) }
            "busy" -> { o.busy = true; owoSay(OwoLines.busy(12), true) }
            "fact" -> owoSay(OwoLines.fact(), true)
            "say" -> owoSay(i.getStringExtra("text") ?: OwoLines.tap(), true)
            else -> o.doAct(a)
        }
    }
    private fun handle(i: Intent?) {
        val k = i?.getStringExtra("chat") ?: return
        if (Inbox.get(this, k) != null) openChat(k)
    }
    override fun onResume() {
        super.onResume(); Inbox.listen(listener); Socials.forget(); refresh()
        Edge.poke()
        Updater.resume(this); Love.onReply = { Kit.reply(this, it) }; Love.resume(this)
        lastTouch = System.currentTimeMillis(); factsThisVisit = 0; root.removeCallbacks(idle); root.postDelayed(idle, 5_000)
        if (screen == "home") nudges()
        Updater.check(this, Kit.REPO, false) { r -> updStrip(); if (screen == "home") r?.let { offerUpdate(it) } }
    }
    override fun onPause() { root.removeCallbacks(idle); Inbox.unlisten(listener); Love.onReply = null; Love.pause(this); super.onPause() }
    @Deprecated("old but fine") override fun onBackPressed() {
        if (screen == "chat") { screen = "home"; chatKey = null; show(); return }
        if (filter != null) { filter = null; refresh(); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    // ------------------------------------------------------------------ the OWO kit
    private fun nudges() { var ks = 0
        if (Crash.unseen(this)) root.post { if (!isFinishing) Kit.crash(this) }
        else if (wasWelcomed && Love.newKeepsake(this).also { ks = it } > 0) root.post { if (!isFinishing) Kit.keepsake(this, ks) }
        else if (Love.newFriends(this) > 0) root.post { if (!isFinishing) Kit.cheer(this) }
        else if (wasWelcomed && Love.shouldAskInvite(this)) root.post { if (!isFinishing && screen == "home") Kit.inviteAsk(this) }
        else if (wasWelcomed && !WhatsNew.shownNow && TipJar.due(this)) root.post { if (!isFinishing && screen == "home") Kit.tip(this) }
        else if (wasWelcomed && !WhatsNew.shownNow) Love.shareNudge(this)?.let { line -> root.postDelayed({ if (!isFinishing) owo?.say(line) }, 1800) }
    }
    private fun offerUpdate(r: Updater.Release) = Kit.offerUpdate(this, r) { updStrip() }
    private fun updStrip() {
        val slot = updSlot ?: return
        slot.removeAllViews()
        val r = Updater.available(this) ?: return
        slot.addView(Kit.updateStrip(this, r) { offerUpdate(r) }, FrameLayout.LayoutParams(-1, -2).apply { topMargin = dpi(12) })
    }
    private fun about() = Kit.about(this, onTour = { tour() }, onUpdate = { Kit.checkNow(this) { offerUpdate(it) } }, onShare = { Kit.share(this) })
    private fun welcomeOrTip() {
        if (!Tour.welcomed(this)) { WhatsNew.mark(this); Tour.welcome(this, "OWO CONNECT") { tour() }; return }
        if (WhatsNew.due(this)) Kit.whatsNew(this)
    }
    private fun tour() {
        if (screen != "home") { screen = "home"; show() }
        val sc = scroll ?: return
        sc.post { sc.smoothScrollTo(0, 0); Tour.run(this, sc, listOfNotNull(
            setupV?.let { Stop("let your chats in", "OWO reads your message notifications (with your OK) and keeps them as chats here. Nothing leaves your phone, ever.", { listOf(it) }) },
            Stop("your apps", "Every chat app on your phone, with its unread count. Tap one to see only its chats. Tap All to see everyone.", { listOfNotNull(appsV) }),
            Stop("one inbox", "Everyone who wrote to you, newest first. Tap a chat to read it and reply right here. Your reply goes out through the real app.", { listOfNotNull(listV) }),
            Stop("the swipe bar", "A slim bar on the edge of your screen, on top of every app. Swipe it up or down to jump between your apps. Tap it to see them all.", { listOfNotNull(edgeV ?: toolsV) }),
            Stop("keepsakes", "Friends who type your invite code earn you keepsakes: 5 friends get you the Silver Pin, 20 get you the Gold Crown plus OWO's gold headset. Your code and how close you are live under the dots.", { listOfNotNull(toolsV) }),
            Stop("share and  i ", "The dots share OWO CONNECT with a friend. The squares choose your apps and their order. The  i  holds updates, back up and this tour.", { listOfNotNull(toolsV) }))) }
    }

    // ------------------------------------------------------------------ Home
    private var sentPending = false
    private fun show() {
        root.removeAllViews(); msgsBox = null; msgScroll = null; replyBar = null; owo = null; ping = null
        if (screen == "chat") { chatScreen(); return }
        val sc = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false }
        scroll = sc
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(18), dpi(46), dpi(18), dpi(40)) }
        sc.addView(col)

        // header: wordmark + tools
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val mark = TextView(this).apply {
            text = android.text.SpannableString("OWO CONNECT").apply { setSpan(android.text.style.ForegroundColorSpan(Pal.rust), 4, 11, 0) }
            textSize = 24f; typeface = DISPLAY; setTextColor(Pal.navy); maxLines = 1
        }
        head.addView(mark, lin(0, WRAP, 1f)); markV = mark
        val tools = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun tool(kind: String, what: String, go: () -> Unit) = FrameLayout(this).apply {
            background = ripple(shape(Pal.glass, dp(99f), dpi(1), Pal.edge), dp(99f)); isClickable = true; contentDescription = what
            addView(Icon(this@MainActivity, kind, Pal.navy, 20), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
            setOnClickListener { go() }
        }.also { tools.addView(it, lin(dpi(38), dpi(38)).apply { leftMargin = dpi(6) }) }
        tool("share", "Share OWO CONNECT") { Kit.share(this) }
        tool("grid", "Your apps") { appsSheet() }
        aboutV = tool("info", "About") { about() }
        toolsV = tools
        head.addView(tools)
        // the stage: header + the unread line, with OWO on a see-through layer over them
        val stage = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        val hc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hc.addView(head, lin(MATCH, WRAP))
        val sub = label("", 14.5f, Pal.ink2, MED).apply { maxLines = 1 }
        subline = sub
        hc.addView(sub, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        stage.addView(hc, FrameLayout.LayoutParams(MATCH, WRAP))
        val o = Owo(this); owo = o
        stage.addView(o, FrameLayout.LayoutParams(MATCH, MATCH))
        val pg = Ping(this); ping = pg
        stage.addView(pg, FrameLayout.LayoutParams(MATCH, MATCH))
        col.clipChildren = false; col.clipToPadding = false
        col.addView(stage, lin(MATCH, WRAP))
        fun inStage(v: View) = android.graphics.Rect(0, 0, v.width, v.height).also { stage.offsetDescendantRectToMyCoords(v, it) }
        fun textBox(v: TextView): android.graphics.RectF { val r = inStage(v); val l = v.layout
            var w = 0f; if (l != null) for (i in 0 until l.lineCount) w = maxOf(w, l.getLineRight(i))
            return android.graphics.RectF(r.left.toFloat(), r.top.toFloat(), r.left + v.paddingLeft + (if (l != null) w else r.width().toFloat()), r.bottom.toFloat()) }
        o.scene(
            floors = {
                val m = textBox(mark); val t = inStage(tools); val sb = textBox(sub)
                listOf(android.graphics.RectF(m.right + dp(12f), 0f, t.left - dp(4f), m.top + mark.baseline + dp(3f)),     // beside the wordmark, when it fits
                    android.graphics.RectF(sb.right + dp(16f), 0f, stage.width.toFloat() - dp(2f), sb.bottom - dp(1f)))     // right of the unread line
            },
            hide = { aboutV?.let { android.graphics.RectF(inStage(it)) } },
            avoid = { listOf(textBox(mark), textBox(sub), android.graphics.RectF(inStage(tools))) })
        o.talk = { if (it.isNotEmpty()) owoSay(it) }
        markRect = { textBox(mark).let { android.graphics.RectF(it.left, it.top, it.right, it.top + mark.baseline.toFloat()) } }
        updSlot = FrameLayout(this); col.addView(updSlot, lin(MATCH, WRAP))

        dyn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(dyn, lin(MATCH, WRAP))
        root.addView(sc, FrameLayout.LayoutParams(MATCH, MATCH))
        refresh(); updStrip()
        if (entered) o.postDelayed({ o.enter(); if (sentPending) { sentPending = false; o.postDelayed({ o.react("sent"); owoSay(OwoLines.sent(), true) }, 700) } }, 250)
    }

    private var markRect: (() -> android.graphics.RectF)? = null
    private fun refresh() {
        if (screen == "chat") { fillChat(); return }
        val box = dyn ?: return
        box.removeAllViews(); setupV = null; edgeV = null
        val allowed = Inbox.allowed(this)
        val apps = Socials.followed(this)
        if (filter != null && apps.none { it.pkg == filter }) filter = null
        val total = Inbox.unread(this)
        subline?.text = when {
            !allowed -> "Every chat, one inbox."
            total == 0 -> "All caught up ✨"
            else -> "$total unread from ${Inbox.list(this).count { it.unread > 0 }} chat${if (Inbox.list(this).count { it.unread > 0 } == 1) "" else "s"}"
        }

        owo?.let { o ->
            o.calm = allowed && total == 0 && Inbox.list(this).isNotEmpty()
            o.busy = total >= 10
            if (lastTotal >= 0 && total > lastTotal && hasWindowFocus()) {
                o.react("msg")
                Inbox.list(this).firstOrNull { it.unread > 0 }?.let { owoSay(OwoLines.msg(Socials.known(it.pkg)?.name ?: "a friend"), true) }
            }
        }
        lastTotal = total
        if (!allowed) box.addView(setupCard().also { setupV = it }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        else if (Edge.wanted(this) && !Edge.allowed(this)) box.addView(edgeCard().also { edgeV = it }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })

        // the apps row
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; clipToPadding = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(4), 0, dpi(4)) }
        row.addView(appChip(null, "All", total), lin(WRAP, WRAP))
        for (s in apps) row.addView(appChip(s, s.name, Inbox.unread(this, s.pkg)), lin(WRAP, WRAP).apply { leftMargin = dpi(8) })
        if (apps.isEmpty()) row.addView(label("  No chat apps found on this phone yet", 13.5f, Pal.ink2, MED))
        hs.addView(row); appsV = hs
        box.addView(hs, lin(MATCH, WRAP).apply { topMargin = dpi(18) })

        // one app picked: jump into it
        filter?.let { pkg ->
            val s = Socials.known(pkg)!!
            val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            bar.addView(pill("Open ${s.name}", "open", true) { Socials.launch(this, pkg) }, lin(WRAP, WRAP))
            bar.addView(View(this), lin(0, 1, 1f))
            if (Inbox.unread(this, pkg) > 0) bar.addView(textBtn("Mark all read") { Inbox.allSeen(this, pkg) })
            box.addView(bar, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        }

        // the inbox
        val chats = Inbox.list(this, filter)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (chats.isEmpty()) list.addView(empty(allowed))
        for (cv in chats) list.addView(chatRow(cv), lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        listV = list
        box.addView(list, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        if (chats.size >= 3) box.addView(label("Chats stay on this phone for 30 days. Only you can see them.", 12.5f, Pal.ink2, MED).apply { gravity = Gravity.CENTER },
            lin(MATCH, WRAP).apply { topMargin = dpi(18) })
    }

    private fun card(pad: Int = 18) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dpi(pad), dpi(pad), dpi(pad), dpi(pad))
        background = shape(Pal.glass, dp(24f), dpi(1), Pal.edge)
    }
    private fun pill(t: String, icon: String?, main: Boolean, go: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER; setPadding(dpi(16), dpi(11), dpi(18), dpi(11)); isClickable = true
        background = ripple(shape(if (main) Pal.rust else Pal.paleBlue, dp(99f)), dp(99f))
        if (icon != null) addView(Icon(this@MainActivity, icon, if (main) Pal.onRust else Pal.navy, 18), lin(WRAP, WRAP).apply { rightMargin = dpi(8) })
        addView(label(t, 14.5f, if (main) Pal.onRust else Pal.navy, HEAD))
        setOnClickListener { go() }
    }

    private fun setupCard(): View {
        val c = card()
        c.addView(OwoFace(this), lin(dpi(64), dpi(64)))
        c.addView(label("Let your chats in", 19f, Pal.navy, DISPLAY), lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        c.addView(label("Turn on notification access for OWO CONNECT. Then every message that lands on your phone lands here too, ready to answer. Your chats never leave this phone.",
            14.5f, Pal.ink2, MED).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        c.addView(pill("Turn on access", "bell", true) {
            Tour.used(this, "access")
            val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            try { startActivity(i) } catch (_: Exception) { toast("Open Settings › Notifications › Notification access") }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            c.addView(label("Switch greyed out? Android is being careful with apps not from Play. Tap below, then ⋮ (top right) › Allow restricted settings, and come back.",
                12.5f, Pal.ink2, MED).apply { setLineSpacing(0f, 1.2f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
            c.addView(textBtn("Open App info") {
                try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
            }.apply { setTextColor(Pal.rust); gravity = Gravity.START; setPadding(0, dpi(8), 0, 0) }, lin(WRAP, WRAP))
        }
        return c
    }
    private fun edgeCard(): View {
        val c = card()
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(Icon(this, "edge", Pal.rust, 26), lin(WRAP, WRAP).apply { rightMargin = dpi(10) })
        top.addView(label("Switch apps with one swipe", 17f, Pal.navy, DISPLAY), lin(0, WRAP, 1f))
        c.addView(top)
        c.addView(label("Allow OWO CONNECT to show a slim bar on the edge of your screen. Swipe it to jump between WhatsApp, Instagram, TikTok and the rest.",
            14f, Pal.ink2, MED).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        val acts = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        acts.addView(pill("Allow", null, true) {
            try { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } catch (_: Exception) { toast("Open Settings › Apps › OWO CONNECT › Display over other apps") }
        })
        acts.addView(View(this), lin(0, 1, 1f))
        acts.addView(textBtn("No thanks") { Edge.setWanted(this, false); refresh() })
        c.addView(acts, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        return c
    }
    private fun empty(allowed: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dpi(20), dpi(36), dpi(20), dpi(20))
        if (allowed) {
            addView(OwoFace(this@MainActivity), lin(dpi(84), dpi(84)))
            addView(label(if (filter == null) "Quiet in here" else "Nothing from ${Socials.known(filter!!)?.name} yet", 18f, Pal.navy, DISPLAY).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
            addView(label("The next message that lands on your phone lands here too. OWO is on the line.", 14f, Pal.ink2, MED).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) },
                lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        }
    }

    private fun appChip(s: Social?, name: String, n: Int): View {
        val on = filter == s?.pkg
        val chip = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(if (s == null) 16 else 8), dpi(7), dpi(14), dpi(7)); isClickable = true
            background = ripple(shape(if (on) Pal.navy else Pal.glass, dp(99f), dpi(1), if (on) Pal.navy else Pal.edge), dp(99f))
            contentDescription = if (n > 0) "$name, $n unread" else name
            setOnClickListener { filter = s?.pkg; Tour.used(this@MainActivity, "filter"); refresh() }
            setOnLongClickListener { if (s != null) Socials.launch(this@MainActivity, s.pkg); true }
        }
        if (s != null) chip.addView(ImageView(this).apply { setImageDrawable(Socials.icon(this@MainActivity, s.pkg)) }, lin(dpi(26), dpi(26)).apply { rightMargin = dpi(8) })
        chip.addView(label(name, 14f, if (on) Pal.white else Pal.navy, HEAD))
        if (n > 0) chip.addView(badge(n), lin(WRAP, dpi(20)).apply { leftMargin = dpi(8) })
        return chip
    }
    private fun badge(n: Int) = label(if (n > 99) "99+" else "$n", 11.5f, Color.WHITE, HEAD).apply {
        gravity = Gravity.CENTER; minWidth = dpi(20); setPadding(dpi(6), 0, dpi(6), 0); background = shape(Pal.PINK, dp(99f))
    }

    private fun chatRow(cv: Convo): View {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(12), dpi(12), dpi(14), dpi(12)); isClickable = true
            background = ripple(shape(Pal.glass, dp(22f), dpi(1), Pal.edge), dp(22f))
            setOnClickListener { openChat(cv.key) }
            setOnLongClickListener { chatMenu(cv); true }
        }
        row.addView(Avatar(this, cv, 50), lin(dpi(54), dpi(54)))
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(label(cv.title, 16f, Pal.navy, HEAD).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lin(0, WRAP, 1f))
        top.addView(label(whenText(cv.last), 12f, if (cv.unread > 0) Pal.rust else Pal.ink2, if (cv.unread > 0) HEAD else MED), lin(WRAP, WRAP).apply { leftMargin = dpi(8) })
        mid.addView(top)
        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val m = cv.lastMsg
        val preview = when { m == null -> ""; m.mine -> "You: ${m.text}"; cv.group && m.who != cv.title -> "${m.who}: ${m.text}"; else -> m.text }
        bottom.addView(label(preview.replace('\n', ' '), 14f, if (cv.unread > 0) Pal.navy else Pal.ink2, MED).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lin(0, WRAP, 1f))
        if (cv.unread > 0) bottom.addView(badge(cv.unread), lin(WRAP, dpi(20)).apply { leftMargin = dpi(8) })
        mid.addView(bottom, lin(MATCH, WRAP).apply { topMargin = dpi(3) })
        row.addView(mid, lin(0, WRAP, 1f).apply { leftMargin = dpi(12) })
        return row
    }
    private fun chatMenu(cv: Convo) {
        val (dlg, box) = openSheet()
        box.addView(label(cv.title, 19f, Pal.navy, DISPLAY).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP))
        box.addView(label("from ${Socials.known(cv.pkg)?.name}", 13f, Pal.ink2, MED).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP))
        box.addView(sheetBtn("Open in ${Socials.known(cv.pkg)?.name}", true) { dlg.dismiss(); Inbox.open(this, cv.key) }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        if (cv.unread > 0) box.addView(sheetBtn("Mark as read") { dlg.dismiss(); Inbox.seen(this, cv.key) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(sheetBtn("Remove from CONNECT") { dlg.dismiss(); Inbox.forget(this, cv.key) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(label("Removing only clears it here. The chat stays safe in the app itself.", 12.5f, Pal.ink2, MED).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    // ------------------------------------------------------------------ your apps
    /** pick any app to put on the swipe bar (bar only: its notifications never come into CONNECT) */
    private fun addAppSheet(done: () -> Unit) {
        val (dlg, box) = openSheet()
        box.addView(label("Add to the swipe bar", 21f, Pal.navy, DISPLAY).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP))
        box.addView(label("Any app, one swipe away. It only joins the bar: its messages stay out of your inbox.", 13.5f, Pal.ink2, MED).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) }, lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val apps = Socials.addable(this)
        if (apps.isEmpty()) list.addView(label("Every app is already on your bar. Impressive.", 14f, Pal.navy, MED).apply { gravity = Gravity.CENTER })
        apps.forEach { s ->
            list.addView(LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(7), 0, dpi(7)); background = ripple(null, dp(14f)); isClickable = true
                addView(ImageView(this@MainActivity).apply { setImageDrawable(Socials.icon(this@MainActivity, s.pkg)) }, lin(dpi(34), dpi(34)))
                addView(label(s.name, 15.5f, Pal.navy, HEAD), lin(0, WRAP, 1f).apply { leftMargin = dpi(12) })
                addView(label("Add", 14f, Pal.rust, HEAD))
                setOnClickListener { Socials.addCustom(this@MainActivity, s.pkg); dlg.dismiss(); owoSay("${s.name} is on the bar now. one swipe away 👆", true); done() } }, lin(MATCH, WRAP))
        }
        box.addView(list, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        dlg.show()
    }
    private fun appsSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Your apps", 21f, Pal.navy, DISPLAY).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP))
        box.addView(label("Switch off the ones you don't want in CONNECT. The arrows set the order of the swipe bar.", 13.5f, Pal.ink2, MED).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun fill() {
            list.removeAllViews()
            val all = Socials.installed(this, true)
            if (all.isEmpty()) list.addView(label("No chat apps on this phone yet. Install WhatsApp, Instagram or friends and they show up here.", 14f, Pal.navy, MED).apply { gravity = Gravity.CENTER })
            all.forEachIndexed { i, s ->
                val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(6), 0, dpi(6)) }
                r.addView(ImageView(this).apply { setImageDrawable(Socials.icon(this@MainActivity, s.pkg)) }, lin(dpi(34), dpi(34)))
                r.addView(label(s.name, 15.5f, Pal.navy, HEAD), lin(0, WRAP, 1f).apply { leftMargin = dpi(12) })
                fun arrow(kind: String, by: Int, enabled: Boolean) = FrameLayout(this).apply {
                    alpha = if (enabled) 1f else 0.25f; isClickable = enabled; contentDescription = if (by < 0) "Move ${s.name} up" else "Move ${s.name} down"
                    background = ripple(null, dp(99f))
                    addView(Icon(this@MainActivity, kind, Pal.ink2, 20), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
                    setOnClickListener { Socials.move(this@MainActivity, s.pkg, by); fill(); Edge.poke() }
                }
                r.addView(arrow("up", -1, i > 0), lin(dpi(34), dpi(34)))
                r.addView(arrow("down", 1, i < all.size - 1), lin(dpi(34), dpi(34)))
                r.addView(Switch(this).apply {
                    isChecked = Socials.on(this@MainActivity, s.pkg); contentDescription = "Show ${s.name}"
                    setOnCheckedChangeListener { _, on -> if (s.custom && !on) { Socials.removeCustom(this@MainActivity, s.pkg); fill() } else Socials.set(this@MainActivity, s.pkg, on); refresh(); Edge.poke() }
                }, lin(WRAP, WRAP).apply { leftMargin = dpi(6) })
                list.addView(r, lin(MATCH, WRAP))
            }
            list.addView(label("+ Add any app to the swipe bar", 15f, Pal.rust, HEAD).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(4)); isClickable = true
                setOnClickListener { addAppSheet { fill(); refresh(); Edge.poke() } } }, lin(MATCH, WRAP))
        }
        fill()
        box.addView(list, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(View(this).apply { setBackgroundColor(Pal.track) }, lin(MATCH, dpi(1)).apply { topMargin = dpi(12); bottomMargin = dpi(6) })
        val er = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(8), 0, dpi(8)) }
        er.addView(Icon(this, "edge", Pal.rust, 26), lin(dpi(34), dpi(34)))
        er.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Swipe bar", 15.5f, Pal.navy, HEAD))
            addView(label("Swipe up or down to switch apps, tap for all of them, hold to move it", 12.5f, Pal.ink2, MED))
        }, lin(0, WRAP, 1f).apply { leftMargin = dpi(12) })
        er.addView(Switch(this).apply {
            isChecked = Edge.wanted(this@MainActivity) && Edge.allowed(this@MainActivity); contentDescription = "Swipe bar"
            setOnCheckedChangeListener { _, on ->
                Edge.setWanted(this@MainActivity, on)
                if (on && !Edge.allowed(this@MainActivity)) try { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
                refresh()
            }
        })
        box.addView(er, lin(MATCH, WRAP))
        box.addView(quiet("Clear the whole inbox") { dlg.dismiss(); Inbox.forgetAll(this); toast("Cleared. Your chats are still safe in their apps.") }, lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        dlg.show()
    }

    // ------------------------------------------------------------------ one chat
    private fun openChat(key: String) {
        chatKey = key; screen = "chat"; Inbox.seen(this, key); show()
        Tour.used(this, "chat")
    }
    private fun chatScreen() {
        val key = chatKey ?: run { screen = "home"; show(); return }
        val cv = Inbox.get(this, key) ?: run { screen = "home"; show(); return }
        val s = Socials.known(cv.pkg)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        // top bar
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(8), dpi(40), dpi(14), dpi(10)); background = shape(Pal.glass, 0f) }
        bar.addView(FrameLayout(this).apply {
            isClickable = true; contentDescription = "Back"; background = ripple(null, dp(99f))
            addView(Icon(this@MainActivity, "back", Pal.navy, 26), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
            setOnClickListener { onBackPressed() }
        }, lin(dpi(44), dpi(44)))
        bar.addView(Avatar(this, cv, 40), lin(dpi(42), dpi(42)).apply { leftMargin = dpi(2) })
        bar.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label(cv.title, 17f, Pal.navy, HEAD).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            addView(label("on ${s?.name}", 12.5f, Pal.ink2, MED))
        }, lin(0, WRAP, 1f).apply { leftMargin = dpi(10) })
        bar.addView(FrameLayout(this).apply {
            isClickable = true; contentDescription = "Open in ${s?.name}"; background = ripple(shape(Pal.paleBlue, dp(99f)), dp(99f))
            addView(Icon(this@MainActivity, "open", Pal.navy, 20), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
            setOnClickListener { Inbox.open(this@MainActivity, key) }
        }, lin(dpi(40), dpi(40)))
        page.addView(bar, lin(MATCH, WRAP))
        // messages
        val ms = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false }
        val mb = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(12), dpi(14), dpi(12)) }
        ms.addView(mb); msgsBox = mb; msgScroll = ms
        page.addView(ms, lin(MATCH, 0, 1f))
        // reply
        val rb = FrameLayout(this); replyBar = rb
        page.addView(rb, lin(MATCH, WRAP))
        root.addView(page, FrameLayout.LayoutParams(MATCH, MATCH))
        fillChat()
    }
    private var shownReply: Boolean? = null
    private fun fillChat() {
        val key = chatKey ?: return
        val cv = Inbox.get(this, key) ?: return
        val mb = msgsBox ?: return
        if (cv.unread > 0) Inbox.seen(this, key)
        mb.removeAllViews()
        var lastDay = ""
        var lastWho = ""
        for (m in cv.msgs) {
            val day = dayText(m.t)
            if (day != lastDay) { lastDay = day; lastWho = ""
                mb.addView(label(day, 12f, Pal.ink2, HEAD).apply { gravity = Gravity.CENTER; setPadding(0, dpi(10), 0, dpi(6)) }, lin(MATCH, WRAP)) }
            val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = if (m.mine) Gravity.END else Gravity.START }
            if (cv.group && !m.mine && m.who != lastWho) wrap.addView(label(m.who, 12.5f, Pal.rust, HEAD).apply { setPadding(dpi(12), dpi(6), 0, dpi(2)) })
            val bub = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dpi(14), dpi(9), dpi(14), dpi(8))
                val r = dp(20f); val small = dp(6f)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(if (m.mine) Pal.mine else Pal.white)
                    cornerRadii = if (m.mine) floatArrayOf(r, r, r, r, small, small, r, r) else floatArrayOf(r, r, r, r, r, r, small, small)
                    if (!m.mine) setStroke(dpi(1), Pal.edge)
                }
            }
            bub.addView(label(m.text, 15.5f, if (m.mine) Color.WHITE else Pal.navy, MED).apply { setLineSpacing(0f, 1.2f); setTextIsSelectable(true) })
            bub.addView(label(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.t)), 10.5f, if (m.mine) 0xCCFFFFFF.toInt() else Pal.ink2, MED).apply { gravity = Gravity.END },
                lin(MATCH, WRAP).apply { topMargin = dpi(2) })
            wrap.addView(bub, LinearLayout.LayoutParams(WRAP, WRAP).apply { if (m.mine) leftMargin = dpi(48) else rightMargin = dpi(48) })
            mb.addView(wrap, lin(MATCH, WRAP).apply { topMargin = dpi(if (m.who == lastWho) 3 else 8) })
            lastWho = m.who
        }
        msgScroll?.post { msgScroll?.fullScroll(View.FOCUS_DOWN) }
        val can = Inbox.canReply(key)
        if (shownReply != can || replyBar?.let { (it as FrameLayout).childCount == 0 } == true) { shownReply = can; fillReply(cv, can) }
    }
    private fun fillReply(cv: Convo, can: Boolean) {
        val rb = replyBar as? FrameLayout ?: return
        rb.removeAllViews()
        val name = Socials.known(cv.pkg)?.name ?: "the app"
        if (can) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(12), dpi(8), dpi(12), dpi(24)) }
            val et = EditText(this).apply {
                hint = "Reply on $name"; setTextColor(Pal.navy); setHintTextColor(Pal.ink2); textSize = 16f; typeface = MED
                background = shape(Pal.white, dp(24f), dpi(1), Pal.edge); setPadding(dpi(18), dpi(12), dpi(18), dpi(12))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE; maxLines = 5
            }
            val send = FrameLayout(this).apply {
                isClickable = true; contentDescription = "Send"; background = ripple(shape(Pal.rust, dp(99f)), dp(99f))
                addView(Icon(this@MainActivity, "send", Pal.onRust, 22), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
            }
            send.setOnClickListener {
                val t = et.text.toString().trim()
                if (t.isEmpty()) return@setOnClickListener
                if (Inbox.reply(this, cv.key, t)) { et.setText(""); Love.saved(this); TipJar.happy(this); Tour.used(this, "reply"); sentPending = true }
                else toast("That reply button just went away. Open the chat in $name to answer.")
            }
            row.addView(et, lin(0, WRAP, 1f))
            row.addView(send, lin(dpi(48), dpi(48)).apply { leftMargin = dpi(8) })
            rb.addView(row)
        } else {
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dpi(18), dpi(10), dpi(18), dpi(26)) }
            col.addView(label("Quick reply comes back with $name's next message here. For now, answer in $name.", 13f, Pal.ink2, MED).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) })
            col.addView(pill("Open in $name", "open", true) { Inbox.open(this, cv.key) }, lin(WRAP, WRAP).apply { topMargin = dpi(10) })
            rb.addView(col)
        }
    }

    // ------------------------------------------------------------------ little helpers
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun whenText(t: Long): String {
        val now = Calendar.getInstance(); val c = Calendar.getInstance().apply { timeInMillis = t }
        return when {
            now.get(Calendar.YEAR) == c.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR) -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
            System.currentTimeMillis() - t < 6L * 86_400_000 -> if (dayText(t) == "Yesterday") "Yesterday" else SimpleDateFormat("EEE", Locale.getDefault()).format(Date(t))
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(t))
        }
    }
    private fun dayText(t: Long): String {
        val a = Calendar.getInstance(); val b = Calendar.getInstance().apply { timeInMillis = t }
        val same = { x: Calendar -> x.get(Calendar.YEAR) == b.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR) }
        if (same(a)) return "Today"
        a.add(Calendar.DAY_OF_YEAR, -1); if (same(a)) return "Yesterday"
        return SimpleDateFormat("EEEE d MMM", Locale.getDefault()).format(Date(t))
    }
}

/** a chat's picture: the app's own avatar when it gave one, else the first letter on the app's colour; the app's icon sits on the corner */
class Avatar(c: android.content.Context, private val cv: Convo, private val sizeDp: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(cv0: Canvas) {
        val s = context.dp(sizeDp.toFloat()); val r = s / 2
        val bmp: Bitmap? = Inbox.avatarOf(context, cv.key)
        if (bmp != null) {
            p.shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(android.graphics.Matrix().apply { setScale(s / bmp.width, s / bmp.height) })
            }
            cv0.drawCircle(r, r, r, p); p.shader = null
        } else {
            p.color = Socials.known(cv.pkg)?.color ?: Pal.rust; cv0.drawCircle(r, r, r, p)
            p.color = Color.WHITE; p.textSize = s * 0.42f; p.typeface = DISPLAY; p.textAlign = Paint.Align.CENTER
            val ch = cv.title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•"
            cv0.drawText(ch, r, r - (p.descent() + p.ascent()) / 2, p)
        }
        Socials.icon(context, cv.pkg)?.let { d ->
            val b = s * 0.42f; val x = s - b + context.dp(3f); val y = s - b + context.dp(3f)
            p.color = Pal.bg; cv0.drawCircle(x + b / 2, y + b / 2, b / 2 + context.dp(1.5f), p)
            d.setBounds(x.toInt(), y.toInt(), (x + b).toInt(), (y + b).toInt()); d.draw(cv0)
        }
    }
}
