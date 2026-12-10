package com.owo.connect

// Test copies only (--ez demo true): a few made-up chats so screens can be checked without real messages.
import android.content.Context

object Demo {
    fun seed(c: Context) {
        if (!BuildConfig.DEBUG) return
        Socials.set(c, c.packageName, false)          // screenshots show only the real apps' chips
        val now = System.currentTimeMillis(); val min = 60_000L
        fun chat(pkg: String, title: String, group: Boolean, unread: Int, vararg m: Triple<String, String, Long>) {
            val cv = Convo("$pkg|demo-$title", pkg, title, group)
            m.forEach { (w, t, ago) -> cv.msgs += Msg(w, t, now - ago * min, w == "You") }
            cv.unread = unread; cv.last = cv.msgs.last().t
            Inbox.put(c, cv)
        }
        chat("com.whatsapp", "Mum", false, 2, Triple("You", "I'm home", 95), Triple("Mum", "Did you eat?", 4), Triple("Mum", "There's matooke in the fridge 😊", 3))
        chat("com.whatsapp", "Class of '26", true, 5, Triple("Brian", "Who has the GP notes?", 40), Triple("Aisha", "Check the drive", 38), Triple("Brian", "Link pls 🙏", 12))
        chat("com.instagram.android", "kato.creates", false, 1, Triple("kato.creates", "Yo, that reel was fire 🔥", 22))
        chat("com.zhiliaoapp.musically", "TikTok", false, 0, Triple("TikTok", "nina_k and 4 others liked your video", 180))
        chat("com.facebook.orca", "Uncle Joe", false, 0, Triple("Uncle Joe", "Happy birthday champ!", 1500), Triple("You", "Thank you uncle 🙏", 1490))
    }
}

/** test copies only: `am broadcast -n <pkg>/com.owo.connect.DemoPost --es from Brian --es text hi` posts a chat
 *  notification with a real Reply button, the way WhatsApp does; a reply is logged ("DEMO_REPLY") and shown back. */
class DemoPost : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: android.content.Intent) {
        if (!BuildConfig.DEBUG) return
        val nm = c.getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(android.app.NotificationChannel("demo", "Test chats", android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val from = i.getStringExtra("from") ?: "Brian"
        val p = c.getSharedPreferences("demo", Context.MODE_PRIVATE)
        val log = org.json.JSONArray(p.getString(from, "[]"))
        if (i.action == "REPLY") {
            val t = android.app.RemoteInput.getResultsFromIntent(i)?.getCharSequence("reply")?.toString() ?: return
            android.util.Log.i("OWOCONNECT", "DEMO_REPLY from=$from text=$t")
            log.put(org.json.JSONArray().put("").put(t).put(System.currentTimeMillis()))
        } else log.put(org.json.JSONArray().put(from).put(i.getStringExtra("text") ?: "Hi!").put(System.currentTimeMillis()))
        p.edit().putString(from, log.toString()).apply()
        val me = android.app.Person.Builder().setName("You").build()
        val style = android.app.Notification.MessagingStyle(me).setConversationTitle(if (i.hasExtra("group")) i.getStringExtra("group") else null)
            .setGroupConversation(i.hasExtra("group"))
        for (k in 0 until log.length()) { val m = log.getJSONArray(k)
            style.addMessage(m.getString(1), m.getLong(2), if (m.getString(0).isEmpty()) null else android.app.Person.Builder().setName(m.getString(0)).build()) }
        val replyPi = android.app.PendingIntent.getBroadcast(c, from.hashCode(),
            android.content.Intent(c, DemoPost::class.java).setAction("REPLY").putExtra("from", from).apply { i.getStringExtra("group")?.let { putExtra("group", it) } },
            android.app.PendingIntent.FLAG_MUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val act = android.app.Notification.Action.Builder(null, "Reply", replyPi)
            .addRemoteInput(android.app.RemoteInput.Builder("reply").setLabel("Reply").build()).build()
        val n = android.app.Notification.Builder(c, "demo").setSmallIcon(android.R.drawable.sym_action_chat)
            .setStyle(style).addAction(act).setOnlyAlertOnce(true).build()
        nm.notify(from.hashCode(), n)
    }
}

/** test copies only: `am broadcast -n <pkg>/com.owo.connect.MascotShot` draws OWO's portrait into files/mascot/ (site pictures) */
class MascotShot : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: android.content.Intent) {
        if (!BuildConfig.DEBUG) return
        val dir = java.io.File(c.filesDir, "mascot").apply { mkdirs() }
        Pal.sync(c)
        for ((name, bg) in listOf("connect" to 0xFF161C2C.toInt(), "connect-cut" to 0)) {
            val s = i.getIntExtra("size", 220)
            val v = Owo(c, portrait = true)
            v.measure(android.view.View.MeasureSpec.makeMeasureSpec(s, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(s, android.view.View.MeasureSpec.EXACTLY))
            v.layout(0, 0, s, s)
            val b = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(b); if (bg != 0) cv.drawColor(bg)
            cv.translate(s * 0.09f, s * 0.06f); cv.scale(0.82f, 0.82f)     // portrait fills its box; leave room like the other mascots
            v.draw(cv)
            java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
