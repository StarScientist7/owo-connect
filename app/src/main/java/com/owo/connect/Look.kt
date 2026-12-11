package com.owo.connect

// The CONNECT look: modern glass. Deep ink at night, soft cloud-white by day, one calm iris accent,
// and a slow aurora behind everything. Names (navy, white, rust...) match the shared OWO kit files.
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.widget.FrameLayout
import kotlin.math.cos
import kotlin.math.sin

/** CONNECT's perk for the Gold Crown (20 friends): OWO's gold headset and a gold widget glow */
object Perk { var on = false }

object Pal {
    // Fixed colours (OWO himself, things drawn on a fixed colour)
    const val NAVY = 0xFF151A28.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val INK2 = 0xFF5D667A.toInt()
    const val RUST = 0xFF5B46F0.toInt()      // iris
    const val MINT = 0xFF2BD9A4.toInt()
    const val PINK = 0xFFFF5C8A.toInt()

    var dark = false; private set
    // "navy" = ink, "white" = cards and sheets, "rust" = the accent (they swap at night)
    var bg = 0; var bg2 = 0
    var navy = 0; var ink2 = 0; var white = 0; var rust = 0; var onRust = 0
    var track = 0; var paleBlue = 0; var palePeach = 0; var glass = 0; var edge = 0; var mine = 0
    init { set(false) }

    fun sync(c: Context): Boolean { Perk.on = Love.friends(c) >= 20; return set((c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES) }

    fun set(night: Boolean): Boolean {
        val changed = night != dark || navy == 0
        dark = night
        if (!night) {
            bg = 0xFFF3F5FA.toInt(); bg2 = 0xFFE9ECF6.toInt()
            navy = NAVY; ink2 = INK2; white = WHITE; rust = RUST; onRust = WHITE
            track = 0xFFE4E8F1.toInt(); paleBlue = 0xFFEEF0F8.toInt(); palePeach = 0xFFF1EEFF.toInt()
            glass = 0xE6FFFFFF.toInt(); edge = 0x14151A28; mine = RUST
        } else {
            bg = 0xFF0B0E17.toInt(); bg2 = 0xFF121726.toInt()
            navy = 0xFFEEF1F8.toInt(); ink2 = 0xFF98A2B8.toInt(); white = 0xFF161C2C.toInt(); rust = 0xFF8B7BFF.toInt(); onRust = 0xFF0B0E17.toInt()
            track = 0xFF252D42.toInt(); paleBlue = 0xFF1D2436.toInt(); palePeach = 0xFF2A2440.toInt()
            glass = 0xD9161C2C.toInt(); edge = 0x1FFFFFFF; mine = 0xFF6F5CFF.toInt()
        }
        return changed
    }
}

fun Context.dp(v: Float) = v * resources.displayMetrics.density
fun Context.dpi(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
val HEAD: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
/** Outfit (bundled, OFL) for the wordmark and big titles; system black weight until it loads */
var DISPLAY: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
val MED: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

fun Context.round(color: Int, radiusDp: Float, strokeColor: Int = 0, strokeDp: Float = 0f) =
    GradientDrawable().apply { setColor(color); cornerRadius = dp(radiusDp); if (strokeDp > 0) setStroke(dp(strokeDp).toInt(), strokeColor) }

/** The page behind everything: plain ink/cloud with two soft colour glows drifting very slowly.
 *  Holds still when the phone has animations off. */
class Aurora(c: Context) : FrameLayout(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t0 = SystemClock.uptimeMillis()
    private val moving = android.animation.ValueAnimator.areAnimatorsEnabled()
    init { setWillNotDraw(false) }
    override fun onDraw(cv: Canvas) {
        cv.drawColor(Pal.bg)
        val w = width.toFloat(); val h = height.toFloat()
        val t = if (moving) (SystemClock.uptimeMillis() - t0) / 1000f else 0f
        fun blob(cx: Float, cy: Float, r: Float, col: Int) {
            p.shader = RadialGradient(cx, cy, r, intArrayOf(col, col and 0x00FFFFFF), null, Shader.TileMode.CLAMP)
            cv.drawCircle(cx, cy, r, p)
        }
        val a = if (Pal.dark) 0x38 else 0x30
        blob(w * (0.85f + 0.08f * sin(t * 0.11f)), h * (0.08f + 0.04f * cos(t * 0.09f)), w * 0.75f, (a shl 24) or (Pal.rust and 0xFFFFFF))
        blob(w * (0.1f + 0.08f * cos(t * 0.07f)), h * (0.42f + 0.05f * sin(t * 0.08f)), w * 0.65f, ((a - 8) shl 24) or (Pal.MINT and 0xFFFFFF))
        p.shader = null
        if (moving) postInvalidateDelayed(66)
    }
}
