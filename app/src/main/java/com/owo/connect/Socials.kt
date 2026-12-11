package com.owo.connect

// The apps CONNECT knows. Each one shows up only when it's installed on this phone, with its real icon
// (taken from the phone, never redrawn). People can switch any of them off in "Apps in CONNECT".
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

class Social(val pkg: String, val name: String, val color: Int, val custom: Boolean = false)   // custom = added by the person, swipe bar only (never read into the inbox)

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

    /** apps the person added to the swipe bar themselves (any app with an icon) */
    fun customs(c: Context): Set<String> = prefs(c).getStringSet("custom", emptySet())!!
    fun addCustom(c: Context, pkg: String) { prefs(c).edit().putStringSet("custom", customs(c) + pkg).apply(); set(c, pkg, true); forget() }
    fun removeCustom(c: Context, pkg: String) { prefs(c).edit().putStringSet("custom", customs(c) - pkg).apply(); forget() }
    /** every app with a home-screen icon that could go on the bar (not CONNECT itself, not ones already there) */
    fun addable(c: Context): List<Social> {
        val pm = c.packageManager; val taken = byPkg.keys + customs(c) + c.packageName
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }
            .filter { it.first !in taken }.sortedBy { it.second.lowercase() }.map { Social(it.first, it.second, Pal.RUST, true) }
    }
    private fun customSocial(c: Context, pkg: String): Social? = try {
        val pm = c.packageManager; val ai = pm.getApplicationInfo(pkg, 0)
        if (!ai.enabled || pm.getLaunchIntentForPackage(pkg) == null) null else Social(pkg, pm.getApplicationLabel(ai).toString(), Pal.RUST, true)
    } catch (_: Exception) { null }

    /** the swipe bar: followed chat apps plus the person's own additions, in their order */
    fun bar(c: Context) = installed(c, true).filter { on(c, it.pkg) }

    /** every known app installed on this phone, in CONNECT order (cached for a few seconds); [withCustom] adds the person's own bar apps */
    fun installed(c: Context, withCustom: Boolean = false): List<Social> {
        val all = installedAll(c)
        return if (withCustom) all else all.filter { !it.custom }
    }
    private fun installedAll(c: Context): List<Social> {
        val now = System.currentTimeMillis()
        cache?.let { if (now - cacheAt < 5_000) return it }
        val pm = c.packageManager
        val have = byPkg.values.filter { s -> try { pm.getApplicationInfo(s.pkg, 0).enabled } catch (_: Exception) { false } } +
            customs(c).filter { it !in byPkg }.mapNotNull { customSocial(c, it) }
        val order = prefs(c).getString("order", "")!!.split(",").filter { it.isNotBlank() }
        val sorted = have.sortedBy { s -> order.indexOf(s.pkg).let { if (it < 0) (if (s.custom) 2000 else 1000 + KNOWN.indexOf(s)) else it } }
        cache = sorted; cacheAt = now
        return sorted
    }
    fun forget() { cache = null }
    /** the apps the person follows (all installed ones unless switched off) */
    fun followed(c: Context) = installed(c).filter { on(c, it.pkg) }
    fun on(c: Context, pkg: String) = (byPkg.containsKey(pkg) || pkg in customs(c)) && pkg !in prefs(c).getStringSet("off", emptySet())!!
    fun set(c: Context, pkg: String, on: Boolean) {
        val off = prefs(c).getStringSet("off", emptySet())!!.toMutableSet()
        if (on) off -= pkg else off += pkg
        prefs(c).edit().putStringSet("off", off).apply()
    }
    fun move(c: Context, pkg: String, by: Int) {
        val l = installed(c, true).map { it.pkg }.toMutableList()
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
