package com.owo.connect

// The one inbox. Android hands CONNECT a copy of every notification (only after the person allows it);
// CONNECT keeps the ones from social apps as chats ON THIS PHONE ONLY (files/inbox.json), and holds on to
// each chat's live "Reply" button so a reply typed here goes out through the real app.
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

class Msg(val who: String, val text: String, val t: Long, val mine: Boolean)

class Convo(val key: String, val pkg: String, var title: String, var group: Boolean) {
    val msgs = ArrayList<Msg>()
    var unread = 0
    var last = 0L
    var pinned = false                  // stays on top
    var muted = false                   // not counted in unread totals, the swipe bar or the widget; OWO stays calm
    var archived = false                // out of the inbox, under "Archived" at the bottom
    val lastMsg get() = msgs.lastOrNull()
}

/** what only lives while the app's notification is still up: the real Reply and Open buttons */
/** stale = its notification is gone (swiped, read elsewhere, cleared): the Reply button is KEPT (STAR: replies always reachable)
 *  and tried; only when the app has really switched it off does CONNECT say "open the app". */
class Live(val sbnKey: String, val reply: Notification.Action?, val open: PendingIntent?, val stale: Boolean = false,
           val read: Notification.Action? = null)          // the app's own "Mark as read" button (WhatsApp, Telegram, Messenger...)

object Inbox {
    private const val MAX_CONVOS = 80
    private const val MAX_MSGS = 50
    private const val KEEP_MS = 30L * 86_400_000
    private val main = Handler(Looper.getMainLooper())
    val convos = LinkedHashMap<String, Convo>()
    val live = HashMap<String, Live>()
    @Volatile var lastApp: String? = null
    private var loaded = false
    private val ls = ArrayList<() -> Unit>()
    fun listen(f: () -> Unit) { ls += f }
    fun unlisten(f: () -> Unit) { ls -= f }

    // ------------------------------------------------------------------ reading
    @Synchronized fun list(c: Context, pkg: String? = null, archived: Boolean = false): List<Convo> {
        load(c)
        return convos.values.filter { (pkg == null || it.pkg == pkg) && Socials.on(c, it.pkg) && it.msgs.isNotEmpty() && it.archived == archived }
            .sortedWith(compareByDescending<Convo> { it.pinned }.thenByDescending { it.last })
    }
    /** words in the chat's name or any kept message (archived chats too) */
    @Synchronized fun search(c: Context, q: String): List<Convo> {
        load(c); val w = q.trim().lowercase()
        return convos.values.filter { Socials.on(c, it.pkg) && it.msgs.isNotEmpty() &&
            (it.title.lowercase().contains(w) || it.msgs.any { m -> m.text.lowercase().contains(w) }) }.sortedByDescending { it.last }
    }
    @Synchronized fun pin(c: Context, key: String, on: Boolean) { convos[key]?.let { it.pinned = on; if (on) it.archived = false; changed(c) } }
    @Synchronized fun mute(c: Context, key: String, on: Boolean) { convos[key]?.let { it.muted = on; changed(c) } }
    @Synchronized fun archive(c: Context, key: String, on: Boolean) { convos[key]?.let { it.archived = on; if (on) it.pinned = false; changed(c) } }
    fun canMarkRead(key: String) = live[key]?.read != null
    @Synchronized fun get(c: Context, key: String): Convo? { load(c); return convos[key] }
    /** muted chats don't count (STAR, 2026-12-23) */
    @Synchronized fun unread(c: Context, pkg: String? = null) = list(c, pkg).filter { !it.muted }.sumOf { it.unread }
    fun canReply(key: String) = live[key]?.reply != null
    /** the reply button outlived its notification: it usually still works, but say so once if it was used */
    fun replyIsStale(key: String) = live[key]?.stale == true

    /** is CONNECT allowed to see notifications? */
    fun allowed(c: Context): Boolean {
        val s = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
        return s.split(":").any { ComponentName.unflattenFromString(it)?.packageName == c.packageName }
    }

    // ------------------------------------------------------------------ catching
    private fun cs(b: Bundle, k: String): String? = b.getCharSequence(k)?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    @Synchronized fun posted(c: Context, sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (Socials.known(pkg) == null) return
        if (BuildConfig.DEBUG && pkg != c.packageName && !c.getSharedPreferences("prefs", Context.MODE_PRIVATE).getBoolean("realApps", false)) return   // test copy: fake chats only
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 || n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (n.category == Notification.CATEGORY_PROGRESS || n.category == Notification.CATEGORY_SERVICE || n.category == Notification.CATEGORY_CALL) return
        val x = n.extras ?: return
        load(c)
        val title = cs(x, Notification.EXTRA_CONVERSATION_TITLE) ?: cs(x, Notification.EXTRA_TITLE) ?: Socials.known(pkg)!!.name
        val group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) || x.containsKey(Notification.EXTRA_CONVERSATION_TITLE)
        val id = n.shortcutId ?: title
        val key = "$pkg|$id"

        // the messages: MessagingStyle when the app gives it (WhatsApp, Messenger, Telegram, IG DMs), else plain text
        val got = ArrayList<Msg>()
        val arr = try { x.getParcelableArray(Notification.EXTRA_MESSAGES) } catch (_: Exception) { null }
        if (arr != null) for (p in arr) {
            val b = p as? Bundle ?: continue
            val text = b.getCharSequence("text")?.toString()?.trim() ?: continue
            val person = if (Build.VERSION.SDK_INT >= 28) (b.getParcelable("sender_person") as? android.app.Person)?.name?.toString() else null
            val who = person ?: b.getCharSequence("sender")?.toString()
            val mine = who == null || who == cs(x, Notification.EXTRA_SELF_DISPLAY_NAME)
            got += Msg(if (mine) "You" else who!!, text, b.getLong("time", sbn.postTime), mine)
        }
        if (got.isEmpty()) {
            val text = cs(x, Notification.EXTRA_BIG_TEXT) ?: cs(x, Notification.EXTRA_TEXT) ?: return
            got += Msg(cs(x, Notification.EXTRA_TITLE) ?: title, text, sbn.postTime, false)
        }

        val cv = convos.getOrPut(key) { Convo(key, pkg, title, group) }
        cv.title = title; cv.group = group
        var fresh = 0
        for (m in got) {
            val dup = cv.msgs.any { it.text == m.text && (it.t == m.t || (it.who == m.who && kotlin.math.abs(it.t - m.t) < 120_000)) }
            if (dup) continue
            cv.msgs += m; if (!m.mine) fresh++
        }
        cv.msgs.sortBy { it.t }
        while (cv.msgs.size > MAX_MSGS) cv.msgs.removeAt(0)
        cv.unread += fresh
        cv.last = maxOf(cv.last, cv.msgs.lastOrNull()?.t ?: sbn.postTime)

        // the live buttons
        val reply = n.actions?.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true }
        val read = n.actions?.firstOrNull { a -> (Build.VERSION.SDK_INT >= 28 && a.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ) ||
            (a.remoteInputs.isNullOrEmpty() && a.title?.toString()?.lowercase()?.let { it.contains("mark as read") || it == "read" || it.contains("mark read") } == true) }
        live[key] = Live(sbn.key, reply, n.contentIntent, read = read)
        avatar(c, key, n, x)
        if (fresh > 0 || reply != null) changed(c)
    }

    /** the app took its notification down: if it did so because the chat was read there, the chat is read here too */
    @Synchronized fun removed(c: Context, sbn: StatusBarNotification, reason: Int) {
        val k = live.entries.firstOrNull { it.value.sbnKey == sbn.key }?.key ?: return
        live[k] = live[k]!!.let { Live(it.sbnKey, it.reply, it.open, stale = true) }   // its Mark-as-read button goes with the notification   // keep the Reply button: still works in most apps
        if (reason == NotificationListenerService.REASON_APP_CANCEL || reason == NotificationListenerService.REASON_CLICK ||
            reason == NotificationListenerService.REASON_APP_CANCEL_ALL) convos[k]?.let { it.unread = 0 }
        changed(c)
    }

    // ------------------------------------------------------------------ acting
    /** send [text] through the real app's Reply button; false when that button is gone */
    @Synchronized fun reply(c: Context, key: String, text: String): Boolean {
        val act = live[key]?.reply ?: return false
        val inputs = act.remoteInputs ?: return false
        return try {
            val i = Intent(); val b = Bundle()
            inputs.forEach { b.putCharSequence(it.resultKey, text) }
            RemoteInput.addResultsToIntent(inputs, i, b)
            RemoteInput.setResultsSource(i, RemoteInput.SOURCE_FREE_FORM_INPUT)
            act.actionIntent.send(c, 0, i)
            convos[key]?.let { it.msgs += Msg("You", text, System.currentTimeMillis(), true); it.unread = 0; it.last = System.currentTimeMillis() }
            changed(c); true
        } catch (_: Exception) { live[key] = live[key]!!.let { Live(it.sbnKey, null, it.open, it.stale, it.read) }; false }
    }

    /** jump into the real app: straight into this chat while its notification is up, else the app's home */
    fun open(c: Context, key: String): Boolean {
        val pkg = key.substringBefore('|')
        val pi = live[key]?.open
        if (pi != null) try {
            val o = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 34) o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            pi.send(c, 0, null, null, null, null, o.toBundle()); lastApp = pkg; seen(c, key); return true
        } catch (_: Exception) {}
        return Socials.launch(c, pkg).also { if (it) seen(c, key) }
    }
    @Synchronized fun seen(c: Context, key: String) { convos[key]?.let { if (it.unread > 0) { it.unread = 0; changed(c) } } }
    @Synchronized fun allSeen(c: Context, pkg: String?) { list(c, pkg).forEach { it.unread = 0; markReadThere(c, it.key) }; changed(c) }
    /** "Mark as read" here also presses the app's own Mark-as-read button, so the chat clears in WhatsApp too. true = it did */
    @Synchronized fun markRead(c: Context, key: String): Boolean { val did = markReadThere(c, key); convos[key]?.unread = 0; changed(c); return did }
    private fun markReadThere(c: Context, key: String): Boolean {
        val a = live[key]?.read ?: return false
        return try { a.actionIntent.send(); live[key] = live[key]!!.let { Live(it.sbnKey, it.reply, it.open, it.stale) }; true } catch (_: Exception) { false }
    }
    @Synchronized fun forget(c: Context, key: String) { convos.remove(key); live.remove(key); File(avDir(c), "${key.hashCode()}.png").delete(); changed(c) }
    /** test copies only: put a made-up chat in (screenshots, the tour) */
    @Synchronized fun put(c: Context, cv: Convo) { load(c); convos[cv.key] = cv; changed(c) }
    @Synchronized fun forgetAll(c: Context) { convos.clear(); avDir(c).listFiles()?.forEach { it.delete() }; changed(c) }

    // ------------------------------------------------------------------ pictures (the chat's own avatar)
    private fun avDir(c: Context) = File(c.filesDir, "av").apply { mkdirs() }
    private val avCache = HashMap<String, Bitmap?>()
    fun avatarOf(c: Context, key: String): Bitmap? = avCache.getOrPut(key) {
        File(avDir(c), "${key.hashCode()}.png").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
    }
    private fun avatar(c: Context, key: String, n: Notification, x: Bundle) {
        val ic = n.getLargeIcon() ?: return
        thread {
            try {
                val d = ic.loadDrawable(c) ?: return@thread
                val s = 128
                val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, s, s); d.draw(Canvas(b))
                File(avDir(c), "${key.hashCode()}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }
                synchronized(this) { avCache[key] = b }
                main.post { ls.toList().forEach { it() } }
            } catch (_: Exception) {}
        }
    }

    // ------------------------------------------------------------------ keeping (this phone only)
    private fun file(c: Context) = File(c.filesDir, "inbox.json")
    @Synchronized private fun load(c: Context) {
        if (loaded) return; loaded = true
        try {
            val a = JSONArray(file(c).takeIf { it.exists() }?.readText() ?: return)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val cv = Convo(o.getString("k"), o.getString("p"), o.optString("n"), o.optBoolean("g"))
                cv.unread = o.optInt("u"); cv.last = o.optLong("l")
                cv.pinned = o.optBoolean("pin"); cv.muted = o.optBoolean("mute"); cv.archived = o.optBoolean("arc")
                val m = o.optJSONArray("m") ?: JSONArray()
                for (j in 0 until m.length()) m.getJSONObject(j).let { cv.msgs += Msg(it.optString("w"), it.optString("x"), it.optLong("t"), it.optBoolean("me")) }
                convos[cv.key] = cv
            }
        } catch (_: Exception) {}
    }
    private var saving = false
    private fun changed(c: Context) {
        val app = c.applicationContext
        prune()
        if (!saving) { saving = true; main.postDelayed({ saving = false; save(app) }, 800) }
        main.post { ls.toList().forEach { it() } }
        Widgets.refresh(app)
        Edge.refresh()
    }
    @Synchronized private fun prune() {
        val old = System.currentTimeMillis() - KEEP_MS
        convos.values.removeAll { it.last in 1 until old && !it.pinned }        // pinned chats are kept past 30 days
        if (convos.size > MAX_CONVOS) convos.values.sortedBy { it.last }.take(convos.size - MAX_CONVOS).forEach { convos.remove(it.key) }
    }
    private fun save(c: Context) {
        val text = synchronized(this) {
            val a = JSONArray()
            for (cv in convos.values) {
                val m = JSONArray()
                cv.msgs.forEach { m.put(JSONObject().put("w", it.who).put("x", it.text).put("t", it.t).put("me", it.mine)) }
                a.put(JSONObject().put("k", cv.key).put("p", cv.pkg).put("n", cv.title).put("g", cv.group).put("u", cv.unread).put("l", cv.last).put("m", m)
                    .put("pin", cv.pinned).put("mute", cv.muted).put("arc", cv.archived))
            }
            a.toString()
        }
        thread { try { val t = File(c.filesDir, "inbox.json.part"); t.writeText(text); t.renameTo(file(c)) } catch (_: Exception) {} }
    }
}

/** Android's door into the notifications. It's also where the swipe bar lives, because Android keeps this alive. */
class Catcher : NotificationListenerService() {
    override fun onListenerConnected() {
        try { activeNotifications?.forEach { Inbox.posted(this, it) } } catch (_: Exception) {}
        Edge.attach(this)
    }
    override fun onListenerDisconnected() { Edge.detach() }
    override fun onNotificationPosted(sbn: StatusBarNotification) { try { Inbox.posted(this, sbn) } catch (_: Exception) {} }
    override fun onNotificationRemoved(sbn: StatusBarNotification, r: RankingMap?, reason: Int) { try { Inbox.removed(this, sbn, reason) } catch (_: Exception) {} }
    override fun onDestroy() { Edge.detach(); super.onDestroy() }
}
