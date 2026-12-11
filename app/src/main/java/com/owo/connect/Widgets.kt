package com.owo.connect

// "Unread" widget: how many messages wait, and from which apps, with a soft glow in those apps' colours.
import android.content.Context
import android.graphics.Canvas

class UnreadWidget : OwoWidget() {
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.card(w, h, Pal.white, 22f, Pal.edge)
        val apps = Socials.followed(c).map { it to Inbox.unread(c, it.pkg) }.filter { it.second > 0 }
        val total = apps.sumOf { it.second }
        if (apps.isNotEmpty()) cv.glow(w, h, h, h * 0.35f, (if (Perk.on) intArrayOf(0xFFB8860B.toInt(), 0xFFFFE08A.toInt(), 0xFFB8860B.toInt()) else apps.take(4).map { it.first.color }.let { if (it.size == 1) it + it else it }.toIntArray()), 22f, 0x55)
        cv.text("CONNECT", 16f, 26f, 11.5f, Pal.rust, HEAD, spacing = 0.12f)
        if (total == 0) {
            cv.text("All caught up", 16f, h / 2 + 12f, 19f, Pal.navy, DISPLAY, max = w - 32f)
            if (h > 100) cv.text("OWO is on the line ✨", 16f, h / 2 + 32f, 12.5f, Pal.ink2, MED, max = w - 32f)
            return
        }
        val big = if (h < 100) 26f else 38f
        val tw = cv.text("$total", 16f, 26f + big + 4f, big, Pal.navy, DISPLAY)
        cv.text(if (total == 1) "unread" else "unread", 22f + tw, 26f + big + 2f, 13f, Pal.ink2, MED)
        if (h >= 100) {
            var x = 16f; val y = h - 22f
            for ((s, n) in apps.take(((w - 32f) / 58f).toInt().coerceAtLeast(1))) {
                Socials.icon(c, s.pkg)?.let { d -> d.setBounds(x.toInt(), (y - 12f).toInt(), (x + 22f).toInt(), (y + 10f).toInt()); d.draw(cv) }
                cv.text("$n", x + 27f, y + 5f, 13f, Pal.navy, HEAD); x += 58f
            }
        }
    }
}
