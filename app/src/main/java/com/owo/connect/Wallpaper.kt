package com.owo.connect

// CHAT WALLPAPERS (STAR, 2026-12-23). Drawn in code, follow day/night; or the person's own photo (copied into the app, never uploaded).
// One for every chat, or a different one for a chat.
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.net.Uri
import java.io.File

object Wallpaper {
    /** id to name; "none" = the usual aurora */
    val all = listOf("none" to "Aurora", "dots" to "Dots", "waves" to "Waves", "sunset" to "Sunset", "night" to "Midnight", "doodle" to "Doodles", "photo" to "Your photo")
    private fun p(c: Context) = c.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)
    fun of(c: Context, key: String?) = (key?.let { p(c).getString("c:$it", null) } ?: p(c).getString("all", "none"))!!
    fun ownFor(c: Context, key: String?) = key != null && p(c).contains("c:$key")
    fun set(c: Context, key: String?, id: String) { p(c).edit().apply { if (key == null) putString("all", id) else putString("c:$key", id) }.apply() }
    fun useAll(c: Context, key: String) { p(c).edit().remove("c:$key").apply() }
    private fun photoFile(c: Context, key: String?) = File(c.filesDir, "wp-${key?.hashCode() ?: "all"}.jpg")

    /** keeps a copy of the picked photo, shrunk to the screen (so a 12 MP photo doesn't sit in memory) */
    fun savePhoto(c: Context, key: String?, uri: Uri): Boolean = try {
        val dm = c.resources.displayMetrics
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1; while (o.outWidth / (s * 2) >= dm.widthPixels && o.outHeight / (s * 2) >= dm.heightPixels) s *= 2
        val b = c.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }!!
        photoFile(c, key).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        set(c, key, "photo"); true
    } catch (_: Exception) { false }

    fun drawable(c: Context, key: String?): Drawable? {
        val id = of(c, key)
        if (id == "none") return null
        if (id == "photo") {
            val f = photoFile(c, if (ownFor(c, key)) key else null)
            val b = BitmapFactory.decodeFile(f.path) ?: return null
            return Pattern(id, b)
        }
        return Pattern(id, null)
    }

    /** a small preview tile for the picker */
    fun tile(c: Context, id: String): Drawable? = if (id == "none" || id == "photo") null else Pattern(id, null)

    private class Pattern(val id: String, val photo: Bitmap?) : Drawable() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dim = Paint().apply { color = if (Pal.dark) 0x66000000 else 0x33FFFFFF }
        override fun draw(cv: Canvas) {
            val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat(); val d = Pal.dark
            p.shader = null; p.style = Paint.Style.FILL
            when (id) {
                "photo" -> photo?.let { ph ->                                  // cover the screen, centred, softened so bubbles stay readable
                    val k = maxOf(w / ph.width, h / ph.height); val m = Matrix().apply { setScale(k, k); postTranslate((w - ph.width * k) / 2, (h - ph.height * k) / 2) }
                    p.shader = BitmapShader(ph, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
                    cv.drawRect(b, p); p.shader = null; cv.drawRect(b, dim)
                }
                "dots" -> { cv.drawColor(Pal.bg); p.color = alpha(Pal.rust, if (d) 0.22f else 0.13f)
                    val g = h.coerceAtMost(w) / 14f; var y = g / 2; var row = 0
                    while (y < h) { var x = if (row % 2 == 0) g / 2 else g; while (x < w) { cv.drawCircle(x, y, g / 9f, p); x += g }; y += g * 0.87f; row++ } }
                "waves" -> { cv.drawColor(Pal.bg); p.style = Paint.Style.STROKE; p.strokeWidth = w / 220f; p.color = alpha(Pal.rust, if (d) 0.25f else 0.14f)
                    val step = w / 9f; var y0 = -step; val path = Path()
                    while (y0 < h + step) { path.reset(); path.moveTo(0f, y0); var x = 0f
                        while (x < w) { path.quadTo(x + step / 2, y0 - step / 3, x + step, y0); path.quadTo(x + step * 1.5f, y0 + step / 3, x + step * 2, y0); x += step * 2 }
                        cv.drawPath(path, p); y0 += step * 0.7f } }
                "sunset" -> { p.shader = LinearGradient(0f, 0f, 0f, h, if (d) intArrayOf(0xFF2A1A3D.toInt(), 0xFF4A2340.toInt(), 0xFF5C3324.toInt())
                        else intArrayOf(0xFFFFE9D6.toInt(), 0xFFFFD3C4.toInt(), 0xFFE9D9FF.toInt()), null, Shader.TileMode.CLAMP); cv.drawRect(b, p)
                    p.shader = RadialGradient(w * 0.8f, h * 0.2f, w * 0.5f, if (d) 0x55FF9A5A else 0x88FFB36B.toInt(), 0, Shader.TileMode.CLAMP); cv.drawRect(b, p) }
                "night" -> { p.shader = LinearGradient(0f, 0f, 0f, h, 0xFF0D1330.toInt(), 0xFF1B1446.toInt(), Shader.TileMode.CLAMP); cv.drawRect(b, p); p.shader = null
                    val r = java.util.Random(7); p.color = 0xCCFFFFFF.toInt()
                    repeat(90) { val s = 0.6f + r.nextFloat() * 1.6f; p.alpha = 60 + r.nextInt(150); cv.drawCircle(r.nextFloat() * w, r.nextFloat() * h, s * w / 400f, p) } }
                "doodle" -> { cv.drawColor(Pal.bg); p.style = Paint.Style.STROKE; p.strokeWidth = w / 260f; p.strokeCap = Paint.Cap.ROUND
                    p.color = alpha(Pal.navy, if (d) 0.12f else 0.08f); val g = w / 5f; val r = java.util.Random(3); var y = g / 2
                    while (y < h) { var x = g / 2; while (x < w) { val s = g * 0.22f
                        when (r.nextInt(4)) {                                        // hearts, chat bubbles, stars, smiles
                            0 -> { val pa = Path(); pa.moveTo(x, y + s * 0.8f); pa.cubicTo(x - s * 1.4f, y - s * 0.2f, x - s * 0.5f, y - s * 1.1f, x, y - s * 0.3f); pa.cubicTo(x + s * 0.5f, y - s * 1.1f, x + s * 1.4f, y - s * 0.2f, x, y + s * 0.8f); cv.drawPath(pa, p) }
                            1 -> { cv.drawRoundRect(x - s, y - s * 0.7f, x + s, y + s * 0.5f, s * 0.4f, s * 0.4f, p); cv.drawLine(x - s * 0.4f, y + s * 0.5f, x - s * 0.7f, y + s, p) }
                            2 -> { val pa = Path(); for (k in 0 until 10) { val a = Math.PI * k / 5 - Math.PI / 2; val rr = if (k % 2 == 0) s else s * 0.45f
                                    val px = x + (rr * Math.cos(a)).toFloat(); val py = y + (rr * Math.sin(a)).toFloat(); if (k == 0) pa.moveTo(px, py) else pa.lineTo(px, py) }; pa.close(); cv.drawPath(pa, p) }
                            else -> { cv.drawCircle(x, y, s, p); cv.drawArc(x - s * 0.55f, y - s * 0.4f, x + s * 0.55f, y + s * 0.55f, 20f, 140f, false, p) }
                        }; x += g }; y += g * 0.9f } }
            }
        }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE
    }
}
