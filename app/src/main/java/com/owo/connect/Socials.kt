package com.owo.connect

// The apps CONNECT knows. Each one shows up only when it's installed on this phone, with its real icon
// (taken from the phone, never redrawn). People can switch any of them off in "Apps in CONNECT".
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

class Social(val pkg: String, val name: String, val color: Int)

object Socials {
    private val KNOWN = listOf(
        Social("com.whatsapp", "WhatsApp", 0xFF25D366.toInt()),
        Social("com.whatsapp.w4b", "WA Business", 0xFF25D366.toInt()),
        Social("com.instagram.android", "Instagram", 0xFFE1306C.toInt()),
        Social("com.instagram.lite", "Instagram Lite", 0xFFE1306C.toInt()),
        Social("com.zhiliaoapp.musically", "TikTok", 0xFFFE2C55.toInt()),
        Social("com.ss.android.ugc.trill", "TikTok", 0xFFFE2C55.toInt()),
        Social("com.zhiliaoapp.musically.go", "TikTok Lite", 0xFFFE2C55.toInt()),
        Social("com.facebook.katana", "Facebook", 0xFF1877F2.toInt()),
        Social("com.facebook.lite", "Facebook Lite", 0xFF1877F2.toInt()),
        Social("com.facebook.orca", "Messenger", 0xFFA033FF.toInt()),
        Social("com.facebook.mlite", "Messenger Lite", 0xFFA033FF.toInt()),
        Social("com.twitter.android", "X", 0xFF8899AA.toInt()),
        Social("com.instagram.barcelona", "Threads", 0xFF8899AA.toInt()),
        Social("org.telegram.messenger", "Telegram", 0xFF2AABEE.toInt()),
        Social("org.telegram.messenger.web", "Telegram", 0xFF2AABEE.toInt()),
        Social("com.snapchat.android", "Snapchat", 0xFFF5D90A.toInt()),
        Social("com.linkedin.android", "LinkedIn", 0xFF0A66C2.toInt()),
        Social("com.discord", "Discord", 0xFF5865F2.toInt()),
        Social("org.thoughtcrime.securesms", "Signal", 0xFF3A76F0.toInt()),
        Social("com.google.android.apps.messaging", "Messages", 0xFF1A73E8.toInt()),
    )
    private val byPkg = (KNOWN + listOfNotNull(if (BuildConfig.DEBUG) Social(BuildConfig.APPLICATION_ID, "Test chat", 0xFF5B46F0.toInt()) else null)).associateBy { it.pkg }
    fun known(pkg: String) = byPkg[pkg]

    private fun prefs(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    private var cache: List<Social>? = null; private var cacheAt = 0L

    /** every known app installed on this phone, in CONNECT order (cached for a few seconds) */
    fun installed(c: Context): List<Social> {
        val now = System.currentTimeMillis()
        cache?.let { if (now - cacheAt < 5_000) return it }
        val pm = c.packageManager
        val have = byPkg.values.filter { s -> try { pm.getApplicationInfo(s.pkg, 0).enabled } catch (_: Exception) { false } }
        val order = prefs(c).getString("order", "")!!.split(",").filter { it.isNotBlank() }
        val sorted = have.sortedBy { s -> order.indexOf(s.pkg).let { if (it < 0) 1000 + KNOWN.indexOf(s) else it } }
        cache = sorted; cacheAt = now
        return sorted
    }
    fun forget() { cache = null }
    /** the apps the person follows (all installed ones unless switched off) */
    fun followed(c: Context) = installed(c).filter { on(c, it.pkg) }
    fun on(c: Context, pkg: String) = byPkg.containsKey(pkg) && pkg !in prefs(c).getStringSet("off", emptySet())!!
    fun set(c: Context, pkg: String, on: Boolean) {
        val off = prefs(c).getStringSet("off", emptySet())!!.toMutableSet()
        if (on) off -= pkg else off += pkg
        prefs(c).edit().putStringSet("off", off).apply()
    }
    fun move(c: Context, pkg: String, by: Int) {
        val l = installed(c).map { it.pkg }.toMutableList()
        val i = l.indexOf(pkg); val j = (i + by).coerceIn(0, l.size - 1)
        if (i < 0 || i == j) return
        l.removeAt(i); l.add(j, pkg)
        prefs(c).edit().putString("order", l.joinToString(",")).apply(); forget()
    }

    private val icons = HashMap<String, Drawable>()
    fun icon(c: Context, pkg: String): Drawable? {
        val d = icons[pkg] ?: try { c.packageManager.getApplicationIcon(pkg).also { icons[pkg] = it } } catch (_: PackageManager.NameNotFoundException) { return null }
        return d.constantState?.newDrawable(c.resources)?.mutate() ?: d      // each view gets its own copy
    }

    /** open the real app, like tapping its icon on the home screen */
    fun launch(c: Context, pkg: String): Boolean {
        return try {
            val i = c.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            c.startActivity(i); Inbox.lastApp = pkg; true
        } catch (_: Exception) { false }
    }
}
