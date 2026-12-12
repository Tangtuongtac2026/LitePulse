package com.tanhoistore.fixlag

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

const val ZALO_PHONE = "0335032083"
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/** Bảng màu Cyberpunk. */
object C {
    val BG = 0xFF070B12.toInt()
    val CARD = 0xFF141A24.toInt()
    val DARK = 0xFF0D121B.toInt()
    val CYAN = 0xFF00E5FF.toInt()
    val GOLD = 0xFFFFD700.toInt()
    val AMBER = 0xFFFFA000.toInt()
    val PURPLE = 0xFFB44CFF.toInt()
    val BLUE = 0xFF2979FF.toInt()
    val ORANGE = 0xFFFF9100.toInt()
    val GREEN = 0xFF39FF14.toInt()
    val RED = 0xFFFF1744.toInt()
    val TEXT = 0xFFFFFFFF.toInt()
    val DIM = 0xFF8A96A8.toInt()
    val ZALO = 0xFF0068FF.toInt()
    val FB = 0xFF1877F2.toInt()
}

// ---------- Helpers ----------

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density + 0.5f).toInt()

fun Context.rect(fill: Int, r: Number, stroke: Int = 0, sw: Number = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(r).toFloat()
        if (sw.toFloat() > 0f) setStroke(dp(sw).coerceAtLeast(1), stroke)
    }

/** Thẻ bo góc có viền LED phát sáng (viền chính + quầng sáng mờ). */
fun Context.neon(color: Int, r: Number = 16, fill: Int = C.CARD): LayerDrawable {
    val halo = rect(Color.TRANSPARENT, r, (color and 0x00FFFFFF) or 0x55000000, 4)
    val body = rect(fill, r, color, 1.5)
    return LayerDrawable(arrayOf(halo, body)).apply { setLayerInset(1, dp(2), dp(2), dp(2), dp(2)) }
}

/** Khung có viền Gradient (mặc định Vàng → Xanh Cyan) bao quanh một view nền tối. */
fun Context.gradientBorder(
    inner: View, r: Number, border: Int = 2,
    colors: IntArray = intArrayOf(C.GOLD, C.CYAN), innerFill: Int = C.CARD
): android.widget.FrameLayout {
    inner.background = rect(innerFill, r.toFloat() - border)
    return android.widget.FrameLayout(this).apply {
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors).apply {
            cornerRadius = dp(r).toFloat()
        }
        setPadding(dp(border), dp(border), dp(border), dp(border))
        addView(inner)
    }
}

fun Context.lp(
    w: Int = MATCH, h: Int = WRAP, wt: Float = 0f,
    l: Number = 0, t: Number = 0, r: Number = 0, b: Number = 0
): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(w, h, wt).apply { setMargins(dp(l), dp(t), dp(r), dp(b)) }

fun Context.vbox(pad: Number = 0): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
}

fun Context.hbox(pad: Number = 0): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
}

fun Context.tv(
    t: String, sp: Float = 13f, color: Int = C.TEXT, bold: Boolean = false, mono: Boolean = false
): TextView = TextView(this).apply {
    text = t
    textSize = sp
    setTextColor(color)
    val style = if (bold) Typeface.BOLD else Typeface.NORMAL
    typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.DEFAULT, style)
}

fun Context.img(res: Int): ImageView = ImageView(this).apply { setImageResource(res) }

fun Context.pill(t: String, bg: Int, fg: Int, sp: Float = 9f): TextView =
    tv(t, sp, fg, true).apply {
        setPadding(dp(8), dp(2), dp(8), dp(2))
        background = rect(bg, 8)
        gravity = Gravity.CENTER
    }

fun Context.iconButton(
    icon: Int, text: String, fill: Int, fg: Int, r: Number,
    sp: Float = 14f, stroke: Int = 0, onClick: () -> Unit
): LinearLayout = hbox().apply {
    gravity = Gravity.CENTER
    background = rect(fill, r, stroke, if (stroke != 0) 1.5 else 0)
    addView(img(icon), lp(dp(22), dp(22)))
    addView(tv(text, sp, fg, true), lp(WRAP, WRAP, l = 10))
    setOnClickListener { onClick() }
}

fun Context.toast(s: String) = Toast.makeText(applicationContext, s, Toast.LENGTH_SHORT).show()

/** Mở trang Zalo Admin; nếu chưa có app/trình duyệt thì sao chép số vào clipboard (không hiện số ra màn hình). */
fun openZalo(c: Context) {
    try {
        c.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://zalo.me/$ZALO_PHONE"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Throwable) {
        try {
            (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("zalo", ZALO_PHONE))
            c.toast(tr("Chưa cài Zalo — đã sao chép liên hệ Admin", "Zalo not installed — Admin contact copied"))
        } catch (_: Throwable) {}
    }
}

fun View.applySystemBarsPadding() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        v.setPadding(b.left, b.top, b.right, b.bottom)
        insets
    }
}

// ---------- Custom views ----------

/** Nền tối + lưới mờ Cyber Grid + quầng sáng cyan phía trên. */
class CyberGridView(c: Context) : View(c) {
    private val line = Paint().apply { color = 0x2200E5FF; strokeWidth = 1f }
    private val glow = Paint()

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        glow.shader = RadialGradient(w / 2f, 0f, h * 0.8f, 0x3300E5FF, 0x00000000, Shader.TileMode.CLAMP)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        cv.drawColor(C.BG)
        cv.drawRect(0f, 0f, w, h, glow)
        val step = resources.displayMetrics.density * 28f
        var x = 0f
        while (x < w) { cv.drawLine(x, 0f, x, h, line); x += step }
        var y = 0f
        while (y < h) { cv.drawLine(0f, y, w, y, line); y += step }
    }
}

/** Vòng tròn tiến độ (% RAM trống). */
class RingView(c: Context) : View(c) {
    var percent = 0
        set(v) { field = v.coerceIn(0, 100); invalidate() }
    var sub = "RAM"
        set(v) { field = v; invalidate() }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFF1E2938.toInt() }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C.DIM; textAlign = Paint.Align.CENTER
    }

    override fun onDraw(cv: Canvas) {
        val s = minOf(width, height).toFloat()
        val sw = s * 0.11f
        track.strokeWidth = sw
        arc.strokeWidth = sw
        val r = RectF(sw / 2, sw / 2, s - sw / 2, s - sw / 2)
        cv.drawOval(r, track)
        arc.color = when { percent > 40 -> C.GREEN; percent > 20 -> C.GOLD; else -> C.RED }
        cv.drawArc(r, -90f, 360f * percent / 100f, false, arc)
        big.textSize = s * 0.26f
        cv.drawText("$percent%", s / 2, s / 2 + big.textSize * 0.15f, big)
        small.textSize = s * 0.12f
        cv.drawText(sub, s / 2, s / 2 + s * 0.28f, small)
    }
}

/** Đường sóng nhịp tim màu xanh lá chạy liên tục. */
class PulseView(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = C.GREEN
        strokeWidth = 2f * c.resources.displayMetrics.density
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private var phase = 0f

    private fun shape(u: Float): Float = when {
        u < 0.40f -> 0f
        u < 0.45f -> (u - 0.40f) / 0.05f
        u < 0.50f -> 1f - 1.5f * (u - 0.45f) / 0.05f
        u < 0.55f -> -0.5f + 0.5f * (u - 0.50f) / 0.05f
        else -> 0f
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f) return
        val period = w * 0.6f
        path.reset()
        var x = 0f
        while (x <= w) {
            val u = ((x + phase) % period) / period
            val y = h / 2f - shape(u) * h * 0.42f
            if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
            x += 3f
        }
        cv.drawPath(path, p)
        phase += w * 0.012f
        postInvalidateOnAnimation()
    }
}

/** Chữ gradient vàng ánh kim. */
class GoldText(c: Context) : TextView(c) {
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        paint.shader = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            intArrayOf(C.GOLD, 0xFFFFE27A.toInt(), C.AMBER), null, Shader.TileMode.CLAMP
        )
    }
}
