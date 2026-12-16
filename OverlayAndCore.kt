package com.fixlag.shizuku

import android.accounts.AccountManager
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONObject
import rikka.shizuku.Shizuku


internal fun cPrefs(c: Context) = c.getSharedPreferences("crosshair", Context.MODE_PRIVATE)

internal fun shizukuProcess(cmd: String): Process {
    val method = Shizuku::class.java.getDeclaredMethod(
        "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
    )
    method.isAccessible = true
    return method.invoke(null, arrayOf("sh", "-c", "exec 2>&1; $cmd"), null, null) as Process
}



internal class LedBg(private val fill: Int, private val cut: Float, private val strokeW: Float) : android.graphics.drawable.Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = android.graphics.Path()
    private val matrix = android.graphics.Matrix()
    private var shader: android.graphics.SweepGradient? = null
    private var lastW = 0f
    private var lastH = 0f

    init {
        Led.register(this)
    }

    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val half = strokeW / 2
        path.reset()
        path.moveTo(cut, half)
        path.lineTo(w - half, half)
        path.lineTo(w - half, h - cut)
        path.lineTo(w - cut, h - half)
        path.lineTo(half, h - half)
        path.lineTo(half, cut)
        path.close()
        c.save()
        c.translate(bounds.left.toFloat(), bounds.top.toFloat())
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = fill
        c.drawPath(path, p)
        if (shader == null || w != lastW || h != lastH) {
            shader = android.graphics.SweepGradient(
                w / 2, h / 2,
                intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED),
                null
            )
            lastW = w
            lastH = h
        }
        matrix.setRotate(Led.angle, w / 2, h / 2)
        shader?.setLocalMatrix(matrix)
        p.shader = shader
        p.style = Paint.Style.STROKE
        p.strokeWidth = strokeW
        c.drawPath(path, p)
        p.shader = null
        c.restore()
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: android.graphics.ColorFilter?) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

internal object Led {
    @Volatile var angle = 0f
    var progress = 60
    private val list = ArrayList<java.lang.ref.WeakReference<LedBg>>()
    private var running = false
    private var last = 0L

    // Dùng Choreographer thay cho ValueAnimator để LED vẫn chạy khi hiệu ứng hệ thống bị tắt về 0
    private val frame = object : android.view.Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (progress <= 0) {
                running = false
                last = 0L
                return
            }
            if (last != 0L) {
                val dtMs = (frameTimeNanos - last) / 1_000_000.0
                angle = ((angle + 360.0 * dtMs / durationMs()) % 360.0).toFloat()
            }
            last = frameTimeNanos
            list.removeAll { it.get() == null }
            list.forEach { it.get()?.invalidateSelf() }
            if (list.isEmpty()) {
                running = false
                last = 0L
            } else {
                android.view.Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    fun durationMs(): Long = (4000L - progress * 34L).coerceAtLeast(600L)

    fun label(p: Int) = when {
        p <= 0 -> "Tắt"
        p <= 33 -> "Chậm"
        p <= 66 -> "Vừa"
        else -> "Cực nhanh"
    }

    fun load(c: Context) {
        progress = c.getSharedPreferences("fixlag", Context.MODE_PRIVATE).getInt("led_speed", 60)
        ensure()
    }

    fun set(c: Context, v: Int) {
        progress = v.coerceIn(0, 100)
        c.getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putInt("led_speed", progress).apply()
        ensure()
    }

    fun register(d: LedBg) {
        list.add(java.lang.ref.WeakReference(d))
        ensure()
    }

    fun ensure() {
        if (progress > 0 && !running && list.isNotEmpty()) {
            running = true
            last = 0L
            android.view.Choreographer.getInstance().postFrameCallback(frame)
        }
    }
}

internal class FpsLogo : android.graphics.drawable.Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        c.save()
        c.translate(bounds.left.toFloat(), bounds.top.toFloat())
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = 0xFF140A10.toInt()
        c.drawRoundRect(0f, 0f, w, h, w * 0.22f, w * 0.22f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = w * 0.04f
        p.color = 0xFFFF2A55.toInt()
        c.drawRoundRect(w * 0.02f, h * 0.02f, w * 0.98f, h * 0.98f, w * 0.2f, w * 0.2f, p)
        p.strokeWidth = w * 0.09f
        p.strokeCap = Paint.Cap.ROUND
        p.shader = android.graphics.SweepGradient(
            w / 2, h * 0.47f,
            intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED),
            null
        )
        c.drawArc(android.graphics.RectF(w * 0.17f, h * 0.13f, w * 0.83f, h * 0.79f), 140f, 260f, false, p)
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = 0xFFFFE04A.toInt()
        val bolt = android.graphics.Path()
        bolt.moveTo(w * 0.55f, h * 0.2f)
        bolt.lineTo(w * 0.37f, h * 0.5f)
        bolt.lineTo(w * 0.49f, h * 0.5f)
        bolt.lineTo(w * 0.43f, h * 0.74f)
        bolt.lineTo(w * 0.65f, h * 0.42f)
        bolt.lineTo(w * 0.52f, h * 0.42f)
        bolt.lineTo(w * 0.6f, h * 0.2f)
        bolt.close()
        c.drawPath(bolt, p)
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = h * 0.11f
        c.drawText("FPS PULSE", w / 2, h * 0.93f, p)
        c.restore()
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: android.graphics.ColorFilter?) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

// 100 mẫu tâm: 10 họ hình x 10 biến thể (khoảng hở, chấm giữa, vòng ngoài, nét đứt, xoay 45 độ)
internal class CrosshairView(context: Context) : View(context) {
    var type = 1
    var color = 0xFF22FF44.toInt()
    var alphaPct = 100
    var bright = 100
    var sizePct = 24
    var thickPct = 30
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun load(prefs: android.content.SharedPreferences) {
        type = prefs.getInt("type", 1)
        color = prefs.getInt("color", 0xFF22FF44.toInt())
        alphaPct = prefs.getInt("alpha", 100)
        bright = prefs.getInt("bright", 100)
        sizePct = prefs.getInt("size", 24)
        thickPct = prefs.getInt("thick", 30)
        invalidate()
    }

    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) = c.drawLine(x1, y1, x2, y2, p)

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f * (0.1f + 0.9f * sizePct / 100f)
        val base = type % 10
        val v = (type / 10) % 10
        val th = (2f + r * 0.2f * thickPct / 100f) * (1f + (v % 3) * 0.2f)
        val f = bright / 100f
        p.color = Color.argb(alphaPct * 255 / 100, (Color.red(color) * f).toInt(), (Color.green(color) * f).toInt(), (Color.blue(color) * f).toInt())
        p.strokeWidth = th
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.pathEffect = if (v == 4 || v == 8) android.graphics.DashPathEffect(floatArrayOf(r * 0.2f, r * 0.12f), 0f) else null
        val gap = r * (0.15f + 0.06f * v)
        val dot = v % 3 == 1
        val ring = v % 4 == 2 || v == 9
        c.save()
        if (v >= 5) c.rotate(45f, cx, cy)
        when (base) {
            0 -> {
                line(c, cx - r, cy, cx - gap, cy)
                line(c, cx + gap, cy, cx + r, cy)
                line(c, cx, cy - r, cx, cy - gap)
                line(c, cx, cy + gap, cx, cy + r)
            }
            1 -> {
                p.pathEffect = null
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, th * (0.8f + 0.15f * v) + r * 0.06f, p)
            }
            2 -> c.drawCircle(cx, cy, r * (0.5f + 0.04f * v), p)
            3 -> {
                for (a in listOf(270.0, 30.0, 150.0)) {
                    val x = Math.cos(Math.toRadians(a)).toFloat()
                    val y = Math.sin(Math.toRadians(a)).toFloat()
                    line(c, cx + gap * x, cy + gap * y, cx + r * x, cy + r * y)
                }
            }
            4 -> {
                c.drawCircle(cx, cy, r * 0.6f, p)
                line(c, cx - r, cy, cx - gap, cy)
                line(c, cx + gap, cy, cx + r, cy)
                line(c, cx, cy - r, cx, cy - gap)
                line(c, cx, cy + gap, cx, cy + r)
            }
            5 -> {
                val d = r * 0.75f
                line(c, cx - gap, cy - gap, cx - d, cy - d)
                line(c, cx + gap, cy - gap, cx + d, cy - d)
                line(c, cx - gap, cy + gap, cx - d, cy + d)
                line(c, cx + gap, cy + gap, cx + d, cy + d)
            }
            6 -> {
                val path = android.graphics.Path()
                path.moveTo(cx - r * 0.6f, cy + r * 0.1f)
                path.lineTo(cx, cy - r * 0.5f)
                path.lineTo(cx + r * 0.6f, cy + r * 0.1f)
                path.moveTo(cx - r * 0.6f, cy + r * 0.55f)
                path.lineTo(cx, cy)
                path.lineTo(cx + r * 0.6f, cy + r * 0.55f)
                c.drawPath(path, p)
            }
            7 -> {
                p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(r * 0.25f, r * 0.15f), 0f)
                c.drawCircle(cx, cy, r * (0.6f + 0.03f * v), p)
                p.pathEffect = null
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, th * 0.8f, p)
            }
            8 -> {
                val a = th * (1.0f + 0.1f * v)
                val path = android.graphics.Path()
                path.moveTo(cx - a, cy - r)
                path.lineTo(cx + a, cy - r)
                path.lineTo(cx + a, cy - a)
                path.lineTo(cx + r, cy - a)
                path.lineTo(cx + r, cy + a)
                path.lineTo(cx + a, cy + a)
                path.lineTo(cx + a, cy + r)
                path.lineTo(cx - a, cy + r)
                path.lineTo(cx - a, cy + a)
                path.lineTo(cx - r, cy + a)
                path.lineTo(cx - r, cy - a)
                path.lineTo(cx - a, cy - a)
                path.close()
                c.drawPath(path, p)
            }
            else -> {
                p.pathEffect = null
                p.style = Paint.Style.FILL
                val petals = 4 + v / 2 * 2
                for (i in 0 until petals) {
                    val ang = Math.toRadians(i * 360.0 / petals)
                    c.drawCircle(cx + r * 0.7f * Math.cos(ang).toFloat(), cy + r * 0.7f * Math.sin(ang).toFloat(), th * 1.1f, p)
                }
                c.drawCircle(cx, cy, th, p)
            }
        }
        if (ring && base != 2 && base != 4 && base != 7) {
            p.style = Paint.Style.STROKE
            c.drawCircle(cx, cy, r * 0.9f, p)
        }
        if (dot && base != 1) {
            p.pathEffect = null
            p.style = Paint.Style.FILL
            c.drawCircle(cx, cy, th * 0.7f, p)
        }
        c.restore()
    }
}

class CrosshairService : Service() {
    companion object {
        const val ACTION_MENU = "com.fixlag.shizuku.MENU"
        const val ACTION_STOP = "com.fixlag.shizuku.STOP"
        const val ACTION_PANEL = "com.fixlag.shizuku.PANEL"
        const val ACTION_CROSS_OFF = "com.fixlag.shizuku.CROSS_OFF"
    }

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var cross: CrosshairView? = null
    private var crossParams: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var handle: View? = null
    private var reader: Process? = null
    @Volatile private var stopping = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        Led.load(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        runCatching { goForeground() }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val p = cPrefs(this)
        if (intent?.action == ACTION_CROSS_OFF) {
            p.edit().putBoolean("c_on", false).apply()
            removeCross()
        }
        if (p.getBoolean("c_on", false) && cross == null && !showCross()) {
            p.edit().putBoolean("c_on", false).apply()
            say("Không bật được tâm súng ảo")
        }
        if (p.getBoolean("handle", true)) showHandle()
        if (reader == null) watchTouches()
        if (intent?.action == ACTION_MENU || intent?.action == ACTION_PANEL) showPanel()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopping = true
        hideHandle()
        hidePanel()
        removeCross()
        runCatching { reader?.destroy() }
        reader = null
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun goForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("cross", "FPS Pulse", NotificationManager.IMPORTANCE_LOW))
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getService(this, 1, Intent(this, CrosshairService::class.java).setAction(ACTION_PANEL), flags)
        val stop = PendingIntent.getService(this, 2, Intent(this, CrosshairService::class.java).setAction(ACTION_STOP), flags)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "cross") else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("FPS Pulse đang chạy")
            .setContentText("Chạm 3 ngón 3 lần hoặc bấm nút ⚙ để mở bảng điều khiển")
            .addAction(android.R.drawable.ic_menu_edit, "Mở bảng", open)
            .addAction(android.R.drawable.ic_delete, "Dừng", stop)
        val notification = builder.build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    private fun overlayParams(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val touchFlag = if (touchable) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or touchFlag
        return WindowManager.LayoutParams(w, h, type, flags, android.graphics.PixelFormat.TRANSLUCENT)
    }

    private fun showCross(): Boolean {
        val prefs = cPrefs(this)
        val v = CrosshairView(this)
        v.load(prefs)
        val params = overlayParams(dp(200), dp(200), false)
        params.gravity = Gravity.CENTER
        params.x = prefs.getInt("dx", 0)
        params.y = prefs.getInt("dy", 0)
        return try {
            wm.addView(v, params)
            cross = v
            crossParams = params
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun removeCross() {
        cross?.let { runCatching { wm.removeView(it) } }
        cross = null
        crossParams = null
    }

    private fun setCross(on: Boolean) {
        cPrefs(this).edit().putBoolean("c_on", on).apply()
        if (on) {
            if (cross == null && !showCross()) {
                cPrefs(this).edit().putBoolean("c_on", false).apply()
                say("Không bật được tâm súng ảo")
            }
        } else {
            removeCross()
        }
    }

    private fun say(message: String) {
        handler.post { Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show() }
    }

    private fun tripleTap(downs: ArrayList<Long>): Boolean {
        var groups = 0
        var size = 1
        for (i in 1..downs.size) {
            if (i < downs.size && downs[i] - downs[i - 1] <= 250) {
                size++
            } else {
                if (size >= 3) groups++
                size = 1
            }
        }
        return groups >= 3
    }

    private fun watchTouches() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            say("Chưa có Shizuku: mở bảng bằng nút ⚙ hoặc thông báo")
            return
        }
        Thread {
            var sample: String? = null
            try {
                val proc = shizukuProcess("getevent -lqt")
                reader = proc
                val downs = ArrayList<Long>()
                say("Đã bật nhận diện chạm 3 ngón")
                proc.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (sample == null) sample = line
                        if (!line.contains("ABS_MT_TRACKING_ID")) continue
                        val value = line.trim().substringAfterLast(' ')
                        if (value == "ffffffff") continue
                        val ts = line.substringAfter('[', "").substringBefore(']', "").trim().toDoubleOrNull()
                        val now = if (ts != null) (ts * 1000).toLong() else System.currentTimeMillis()
                        downs.add(now)
                        downs.removeAll { now - it > 1200 }
                        if (tripleTap(downs)) {
                            downs.clear()
                            handler.post { if (panel == null) showPanel() }
                        }
                    }
                }
            } catch (e: Exception) {
            }
            reader = null
            if (!stopping) say("Nhận diện 3 ngón dừng: " + (sample ?: "không có dữ liệu"))
        }.start()
    }

    private fun showHandle() {
        if (handle != null || !Settings.canDrawOverlays(this)) return
        val v = TextView(this)
        v.text = "⚙"
        v.textSize = 16f
        v.gravity = Gravity.CENTER
        v.setTextColor(Color.WHITE)
        v.background = GradientDrawable().apply {
            setColor(0x99FF2A55.toInt())
            cornerRadius = dp(17).toFloat()
        }
        v.alpha = 0.55f
        v.setOnClickListener { showPanel() }
        val params = overlayParams(dp(34), dp(34), true)
        params.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        try {
            wm.addView(v, params)
            handle = v
        } catch (e: Exception) {
        }
    }

    private fun hideHandle() {
        handle?.let { runCatching { wm.removeView(it) } }
        handle = null
    }

    private fun text(s: String, size: Float, color: Int, bold: Boolean) = TextView(this).also {
        it.text = s
        it.textSize = size
        it.setTextColor(color)
        if (bold) it.typeface = Typeface.DEFAULT_BOLD
        it.setPadding(0, dp(4), 0, dp(2))
    }

    private fun tileBg(active: Boolean) = GradientDrawable().apply {
        setColor(if (active) 0x55FF2A55 else 0xFF2A1019.toInt())
        cornerRadius = dp(8).toFloat()
        setStroke(dp(if (active) 2 else 1), if (active) 0xFFFF2A55.toInt() else 0xFF662A3A.toInt())
    }

    private fun menuButton(label: String, action: () -> Unit) = Button(this).also {
        it.text = label
        it.isAllCaps = false
        it.textSize = 12f
        it.setTextColor(Color.WHITE)
        it.background = tileBg(false)
        it.minWidth = 0
        it.minimumWidth = 0
        it.setOnClickListener { action() }
    }

    private fun onSeek(action: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) action(progress)
        }

        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }

    private fun slider(parent: LinearLayout, title: String, key: String, def: Int, steps: Boolean, update: () -> Unit) {
        val p = cPrefs(this)
        val label = text("$title: ${p.getInt(key, def)}%", 12f, Color.LTGRAY, false)
        parent.addView(label)
        val bar = SeekBar(this)
        bar.max = 100
        bar.progress = p.getInt(key, def)
        fun put(v: Int) {
            val x = v.coerceIn(0, 100)
            p.edit().putInt(key, x).apply()
            label.text = "$title: $x%"
            bar.progress = x
            update()
        }
        bar.setOnSeekBarChangeListener(onSeek { v -> put(v) })
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        if (steps) row.addView(menuButton("−") { put(p.getInt(key, def) - 5) })
        row.addView(bar, LinearLayout.LayoutParams(0, -2, 1f))
        if (steps) row.addView(menuButton("+") { put(p.getInt(key, def) + 5) })
        parent.addView(row)
    }

    @Suppress("DEPRECATION")
    private fun maxHz() = runCatching { (wm.defaultDisplay.supportedModes.maxOf { it.refreshRate } + 0.5f).toInt() }.getOrDefault(60)

    private fun runFx(work: () -> String?) {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            say("Chưa có quyền Shizuku")
            return
        }
        Fx.io.execute {
            val message = try {
                work()
            } catch (e: Exception) {
                "Lỗi: " + (e.message ?: "").take(80)
            }
            if (message != null) say(message)
        }
    }

    private fun sysInfo(): String {
        val mi = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        val bat = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val temp = if (t == Int.MIN_VALUE) "?" else "${t / 10f}°C"
        return "RAM trống: ${mi.availMem / 1048576} / ${mi.totalMem / 1048576} MB\nPin: $level% • $temp\nChip: ${Build.HARDWARE}"
    }

    private fun quitAll() {
        val allowed = Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit()
            .putString("buffLevel", "NONE").putBoolean("combo", false).putBoolean("lock90", false).putBoolean("dns", false).apply()
        if (allowed) {
            Fx.io.execute {
                runCatching { Fx.resetAll() }
                handler.post { stopSelf() }
            }
        } else {
            stopSelf()
        }
    }

    @Suppress("DEPRECATION")
    private fun showPanel() {
        if (panel != null) return
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        val wide = dm.widthPixels >= dp(520)
        val view = buildPanel(wide)
        val params = overlayParams(
            minOf((dm.widthPixels * 0.94f).toInt(), dp(600)),
            minOf((dm.heightPixels * 0.9f).toInt(), dp(460)),
            true
        )
        params.gravity = Gravity.CENTER
        params.x = cPrefs(this).getInt("px", 0)
        params.y = cPrefs(this).getInt("py", 0)
        try {
            wm.addView(view, params)
            panel = view
            panelParams = params
        } catch (e: Exception) {
        }
    }

    private fun hidePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
        panelParams = null
    }

    private fun fillEditor(page: LinearLayout, wide: Boolean) {
        val p = cPrefs(this)
        val title = 0xFFFFB3C6.toInt()
        val accent = 0xFFFF2A55.toInt()
        val preview = CrosshairView(this)
        preview.load(p)
        preview.setBackgroundColor(0xFF0B070B.toInt())
        fun update() {
            cross?.load(p)
            preview.load(p)
        }

        val crossSwitch = Switch(this)
        crossSwitch.text = "TÂM SÚNG ẢO (bật / tắt)"
        crossSwitch.setTextColor(Color.WHITE)
        crossSwitch.isChecked = p.getBoolean("c_on", false) && cross != null
        crossSwitch.setOnCheckedChangeListener { _, on ->
            setCross(on)
            update()
        }
        page.addView(crossSwitch)

        page.addView(text("100 MẪU TÂM SÚNG", 13f, title, true))
        val columns = if (wide) 10 else 8
        val tiles = ArrayList<CrosshairView>()
        fun mark() {
            tiles.forEachIndexed { i, t -> t.background = tileBg(p.getInt("type", 1) == i) }
        }
        var row: LinearLayout? = null
        for (i in 0 until 100) {
            if (i % columns == 0) {
                row = LinearLayout(this)
                page.addView(row)
            }
            val mini = CrosshairView(this)
            mini.type = i
            mini.color = accent
            mini.sizePct = 70
            mini.thickPct = 30
            mini.setOnClickListener {
                p.edit().putInt("type", i).apply()
                mark()
                update()
            }
            tiles.add(mini)
            val lp = LinearLayout.LayoutParams(0, dp(34), 1f)
            lp.setMargins(dp(2), dp(2), dp(2), dp(2))
            row?.addView(mini, lp)
        }
        if (100 % columns != 0) {
            repeat(columns - 100 % columns) {
                val filler = LinearLayout.LayoutParams(0, dp(34), 1f)
                filler.setMargins(dp(2), dp(2), dp(2), dp(2))
                row?.addView(View(this), filler)
            }
        }
        mark()

        page.addView(text("MÀU SẮC TÂM SÚNG", 13f, title, true))
        val palette = intArrayOf(
            0xFF22FF44.toInt(), 0xFF18C8FF.toInt(), 0xFFFF2020.toInt(), 0xFFFFF020.toInt(),
            0xFFFF4DA6.toInt(), Color.WHITE, 0xFFFF7A18.toInt(), 0xFF9B30FF.toInt()
        )
        val swatches = LinearLayout(this)
        for (colorInt in palette) {
            val b = View(this)
            b.background = GradientDrawable().apply {
                setColor(colorInt)
                cornerRadius = dp(8).toFloat()
            }
            b.setOnClickListener {
                p.edit().putInt("color", colorInt).apply()
                update()
            }
            val lp = LinearLayout.LayoutParams(0, dp(28), 1f)
            lp.setMargins(dp(2), dp(4), dp(2), dp(4))
            swatches.addView(b, lp)
        }
        page.addView(swatches)
        val hue = SeekBar(this)
        hue.max = 360
        val rainbow = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED)
        )
        rainbow.setSize(1, dp(10))
        hue.progressDrawable = rainbow
        hue.setOnSeekBarChangeListener(onSeek { v ->
            p.edit().putInt("color", Color.HSVToColor(floatArrayOf(v.toFloat(), 1f, 1f))).apply()
            update()
        })
        page.addView(hue)
        slider(page, "ĐỘ MỜ", "alpha", 100, false) { update() }
        slider(page, "ĐỘ SÁNG", "bright", 100, false) { update() }
        slider(page, "KÍCH THƯỚC TÂM", "size", 24, true) { update() }
        slider(page, "ĐỘ DÀY VIỀN", "thick", 30, true) { update() }

        page.addView(text("DI CHUYỂN TÂM", 13f, title, true))
        fun move(dx: Int, dy: Int) {
            if (p.getBoolean("lock", false)) return
            val nx = if (dx == 0 && dy == 0) 0 else p.getInt("dx", 0) + dx
            val ny = if (dx == 0 && dy == 0) 0 else p.getInt("dy", 0) + dy
            p.edit().putInt("dx", nx).putInt("dy", ny).apply()
            val params = crossParams
            val v = cross
            if (params != null && v != null) {
                params.x = nx
                params.y = ny
                runCatching { wm.updateViewLayout(v, params) }
            }
        }
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        fun padRow(vararg items: Pair<String, Pair<Int, Int>>) {
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER }
            for ((label, d) in items) r.addView(menuButton(label) { move(dp(d.first), dp(d.second)) })
            pad.addView(r)
        }
        padRow("▲" to Pair(0, -4))
        padRow("◀" to Pair(-4, 0), "●" to Pair(0, 0), "▶" to Pair(4, 0))
        padRow("▼" to Pair(0, 4))
        val lock = Switch(this)
        lock.text = "🔒 KHÓA TÂM"
        lock.setTextColor(Color.WHITE)
        lock.isChecked = p.getBoolean("lock", false)
        lock.setOnCheckedChangeListener { _, on -> p.edit().putBoolean("lock", on).apply() }
        val moveRow = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        moveRow.addView(pad)
        val previewBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        previewBox.addView(text("XEM TRƯỚC", 11f, title, true))
        previewBox.addView(preview, LinearLayout.LayoutParams(dp(100), dp(100)))
        val boxParams = LinearLayout.LayoutParams(-2, -2)
        boxParams.setMargins(dp(8), dp(4), dp(8), dp(4))
        moveRow.addView(previewBox, boxParams)
        moveRow.addView(lock)
        page.addView(moveRow)

        val handleSwitch = Switch(this)
        handleSwitch.text = "⚙ NÚT MENU NHỎ (cạnh trái)"
        handleSwitch.setTextColor(Color.WHITE)
        handleSwitch.isChecked = p.getBoolean("handle", true)
        handleSwitch.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean("handle", on).apply()
            if (on) showHandle() else hideHandle()
        }
        page.addView(handleSwitch)

        val ledLabel = text("TỐC ĐỘ CHẠY LED RGB: " + Led.label(Led.progress), 12f, Color.LTGRAY, false)
        page.addView(ledLabel)
        val ledBar = SeekBar(this)
        ledBar.max = 100
        ledBar.progress = Led.progress
        ledBar.setOnSeekBarChangeListener(onSeek { v ->
            Led.set(this, v)
            ledLabel.text = "TỐC ĐỘ CHẠY LED RGB: " + Led.label(v)
        })
        page.addView(ledBar)
    }

    private fun buildPanel(wide: Boolean): View {
        val f = getSharedPreferences("fixlag", Context.MODE_PRIVATE)
        val hud = 0xFFFF2A55.toInt()
        val dim = 0xFF4A2A36.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = LedBg(0xFF12080E.toInt(), dp(12).toFloat(), dp(3).toFloat())
            setPadding(dp(10), dp(8), dp(10), dp(10))
        }

        // Thanh tiêu đề: kéo thả để di chuyển menu
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val logo = ImageView(this)
        logo.setImageDrawable(FpsLogo())
        head.addView(logo, LinearLayout.LayoutParams(dp(30), dp(30)))
        head.addView(text("  FPS PULSE • ĐIỀU KHIỂN", 14f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(menuButton("—") { hidePanel() })
        head.addView(menuButton("✕") { quitAll() })
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        head.setOnTouchListener { _, e ->
            val params = panelParams
            if (params != null) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = e.rawX
                        downY = e.rawY
                        startX = params.x
                        startY = params.y
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (e.rawX - downX).toInt()
                        params.y = startY + (e.rawY - downY).toInt()
                        panel?.let { runCatching { wm.updateViewLayout(it, params) } }
                    }
                    MotionEvent.ACTION_UP -> cPrefs(this).edit().putInt("px", params.x).putInt("py", params.y).apply()
                }
            }
            true
        }
        root.addView(head)

        val names = listOf("BUFF MÀN", "CẢM ỨNG", "TÂM ẢO")
        val tabRow = LinearLayout(this)
        val pages = ArrayList<LinearLayout>()
        val tabButtons = ArrayList<Button>()
        fun select(i: Int) {
            pages.forEachIndexed { k, pg -> pg.visibility = if (k == i) View.VISIBLE else View.GONE }
            tabButtons.forEachIndexed { k, b ->
                b.background = tileBg(k == i)
                b.setTextColor(if (k == i) Color.WHITE else Color.LTGRAY)
            }
        }
        val scroll = ScrollView(this)
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        scroll.addView(body)
        names.forEachIndexed { i, name ->
            val b = menuButton(name) { select(i) }
            tabButtons.add(b)
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            lp.setMargins(dp(2), dp(6), dp(2), dp(6))
            tabRow.addView(b, lp)
            val page = LinearLayout(this)
            page.orientation = LinearLayout.VERTICAL
            pages.add(page)
            body.addView(page)
        }
        root.addView(tabRow)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // ----- Tab 1: BUFF MÀN -----
        val buff = pages[0]
        var syncing = false
        val master = Switch(this)
        master.text = "BUFF MÀN"
        master.setTextColor(Color.WHITE)
        master.isChecked = (f.getString("buffLevel", "NONE") ?: "NONE") != "NONE"
        buff.addView(master)
        val levelRow = LinearLayout(this)
        val levelButtons = ArrayList<Button>()
        fun markLevels() {
            val cur = f.getString("buffLevel", "NONE")
            levelButtons.forEachIndexed { i, b ->
                val lv = BUFF_LEVELS[i]
                val active = lv.key == cur
                b.background = tileBg(active)
                b.setTextColor(if (active) Color.WHITE else Color.LTGRAY)
            }
        }
        fun applyLevel(key: String) {
            f.edit().putString("buffSel", key).apply()
            runFx {
                val message = Fx.buff(key)
                val applied = message.startsWith("Đã")
                f.edit().putString("buffLevel", if (applied) key else "NONE").apply()
                handler.post {
                    syncing = true
                    master.isChecked = applied
                    syncing = false
                    markLevels()
                }
                message
            }
        }
        BUFF_LEVELS.forEach { lv ->
            val b = menuButton(lv.label + "\n" + lv.hint) { applyLevel(lv.key) }
            levelButtons.add(b)
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            lp.setMargins(dp(2), dp(6), dp(2), dp(6))
            levelRow.addView(b, lp)
        }
        buff.addView(levelRow)
        markLevels()
        master.setOnCheckedChangeListener { _, on ->
            if (!syncing) {
                if (on) {
                    applyLevel(f.getString("buffSel", "TRUNG") ?: "TRUNG")
                } else {
                    runFx {
                        Fx.canvasOff()
                        f.edit().putString("buffLevel", "NONE").apply()
                        handler.post { markLevels() }
                        "Đã tắt Buff Màn (Khôi phục mặc định)"
                    }
                }
            }
        }
        val lock90 = Switch(this)
        lock90.text = "KHÓA 90HZ & TẮT HIỆU ỨNG"
        lock90.setTextColor(Color.WHITE)
        lock90.isChecked = f.getBoolean("lock90", false)
        lock90.setOnCheckedChangeListener { _, on ->
            f.edit().putBoolean("lock90", on).apply()
            runFx {
                Fx.lock90(on, maxHz())
                if (on) "Đã khóa ${maxHz()}Hz & tắt hiệu ứng" else "Đã khôi phục hiệu ứng"
            }
        }
        buff.addView(lock90)

        // ----- Tab 2: CẢM ỨNG -----
        val touch = pages[1]
        val combo = Switch(this)
        combo.text = "TỐI ƯU CẢM ỨNG • ALL-IN-ONE"
        combo.setTextColor(Color.WHITE)
        combo.isChecked = f.getBoolean("combo", false)
        combo.setOnCheckedChangeListener { _, on ->
            f.edit().putBoolean("combo", on).apply()
            runFx {
                Fx.combo(on)
                if (on) "Đã bật Tối ưu cảm ứng" else "Đã tắt (Khôi phục mặc định)"
            }
        }
        touch.addView(combo)
        touch.addView(text("Cảm ứng nhanh • Dọn RAM • Hiệu suất cố định", 11f, Color.LTGRAY, false))
        val dnsSwitch = Switch(this)
        dnsSwitch.text = "GIẢM PING / DNS 1.1.1.1"
        dnsSwitch.setTextColor(Color.WHITE)
        dnsSwitch.isChecked = f.getBoolean("dns", false)
        dnsSwitch.setOnCheckedChangeListener { _, on ->
            f.edit().putBoolean("dns", on).apply()
            runFx {
                Fx.dns(on)
                if (on) "Đã bật DNS Cloudflare" else "Đã tắt DNS (về Tự động)"
            }
        }
        touch.addView(dnsSwitch)
        touch.addView(text(sysInfo(), 12f, Color.LTGRAY, false))

        // ----- Tab 3: TÂM ẢO -----
        fillEditor(pages[2], wide)

        val footer = menuButton("TẮT HẾT") {
            runFx {
                Fx.resetAll()
                f.edit().putString("buffLevel", "NONE").putBoolean("combo", false)
                    .putBoolean("lock90", false).putBoolean("dns", false).apply()
                handler.post { hidePanel() }
                "Đã tắt hết, khôi phục mặc định"
            }
        }
        root.addView(footer)
        select(0)
        return root
    }
}


internal const val ADMIN_KEY = "TanToi-ADMIN01-VIP9999"
internal const val DAY_MS = 86400000L
internal val KEY_PLANS = listOf(
    Triple(Regex("^TanToi-07D1(00[1-9]|0[1-9][0-9]|1[0-1][0-9]|12[0-5])-[A-Z0-9]{7}$"), "7 NGÀY", 7),
    Triple(Regex("^TanToi-01M2(00[1-9]|0[1-9][0-9]|1[0-1][0-9]|12[0-5])-[A-Z0-9]{7}$"), "1 THÁNG", 30),
    Triple(Regex("^TanToi-03M3(00[1-9]|0[1-9][0-9]|1[0-1][0-9]|12[0-5])-[A-Z0-9]{7}$"), "3 THÁNG", 90),
    Triple(Regex("^TanToi-01Y4(00[1-9]|0[1-9][0-9]|1[0-1][0-9]|12[0-5])-[A-Z0-9]{7}$"), "1 NĂM", 365)
)

internal fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

internal fun androidId(c: Context): String =
    Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID) ?: Build.MODEL

internal fun deviceId(c: Context) = "ID-KV5-" + androidId(c).take(8).uppercase()

internal fun todayStr(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

internal fun freeKey(c: Context): String =
    "FREE-" + sha256(androidId(c) + todayStr() + "TANTOI_SECRET").take(6).uppercase()

internal fun endOfToday(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 23)
    cal.set(Calendar.MINUTE, 59)
    cal.set(Calendar.SECOND, 59)
    cal.set(Calendar.MILLISECOND, 999)
    return cal.timeInMillis
}

internal fun activateKey(c: Context, raw: String): String? {
    val key = raw.trim()
    val prefs = c.getSharedPreferences("fixlag", Context.MODE_PRIVATE)
    var plan: String? = null
    var expire = 0L
    if (key == ADMIN_KEY) {
        plan = "ADMIN"
        expire = Long.MAX_VALUE
    } else if (key == freeKey(c)) {
        plan = "FREE"
        expire = endOfToday()
    } else {
        for ((rx, name, days) in KEY_PLANS) {
            if (rx.matches(key)) {
                val stored = prefs.getLong("used_$key", 0L)
                val first = if (stored == 0L) System.currentTimeMillis() else stored
                if (first + days * DAY_MS < System.currentTimeMillis()) return "Key đã hết hạn"
                prefs.edit().putLong("used_$key", first).apply()
                plan = name
                expire = first + days * DAY_MS
                break
            }
        }
    }
    if (plan == null) return "Key không hợp lệ"
    prefs.edit().putString("saved_key", key).putString("plan_type", plan).putLong("expire_timestamp", expire).apply()
    return null
}

internal fun clearKey(c: Context) {
    c.getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit()
        .remove("saved_key").remove("plan_type").remove("expire_timestamp").apply()
}

internal fun keyStatus(c: Context): Triple<String, String, Long>? {
    val prefs = c.getSharedPreferences("fixlag", Context.MODE_PRIVATE)
    val key = prefs.getString("saved_key", null) ?: return null
    val plan = prefs.getString("plan_type", null) ?: return null
    val expire = prefs.getLong("expire_timestamp", 0L)
    if (expire < System.currentTimeMillis()) {
        clearKey(c)
        return null
    }
    return Triple(key, plan, expire)
}

internal fun remaining(expire: Long): String {
    if (expire == Long.MAX_VALUE) return "VĨNH VIỄN"
    val ms = (expire - System.currentTimeMillis()).coerceAtLeast(0L)
    return "${ms / DAY_MS}d ${ms % DAY_MS / 3600000}h ${ms % 3600000 / 60000}m"
}

internal fun maskKey(k: String) = k.substringBefore('-') + "-••••" + k.takeLast(3)

internal object Fx {
    val io = Executors.newSingleThreadExecutor()

    fun sh(cmd: String): String {
        val p = shizukuProcess(cmd)
        val out = p.inputStream.bufferedReader().use { it.readText() }.trim()
        val code = p.waitFor()
        p.destroy()
        if (code != 0) throw IllegalStateException("$cmd (mã $code): ${out.take(120)}")
        return out
    }

    fun ok(cmd: String): Boolean = runCatching { sh(cmd) }.isSuccess

    fun display(physical: Boolean): Triple<Int, Int, Int>? {
        val size = runCatching { sh("wm size") }.getOrNull() ?: return null
        val density = runCatching { sh("wm density") }.getOrNull() ?: return null
        val s = (if (physical) null else Regex("Override size:\\s*(\\d+)x(\\d+)").find(size))
            ?: Regex("Physical size:\\s*(\\d+)x(\\d+)").find(size) ?: return null
        val d = (if (physical) null else Regex("Override density:\\s*(\\d+)").find(density))
            ?: Regex("Physical density:\\s*(\\d+)").find(density) ?: return null
        return Triple(s.groupValues[1].toInt(), s.groupValues[2].toInt(), d.groupValues[1].toInt())
    }

    fun buff(key: String): String {
        val level = BUFF_LEVELS.firstOrNull { it.key == key } ?: return "?"
        val phys = display(true) ?: return "Không đọc được thông số màn hình"
        val w = (phys.first * level.scale).toInt() / 2 * 2
        val h = (phys.second * level.scale).toInt() / 2 * 2
        val dpi = (phys.third * level.scale).toInt()
        sh("wm size ${w}x$h")
        var applied = false
        repeat(6) {
            if (!applied) {
                Thread.sleep(300)
                val now = display(false)
                applied = now != null && now.first == w && now.second == h
            }
        }
        if (!applied) {
            ok("wm size reset")
            return "Thiết bị không hỗ trợ độ phân giải này"
        }
        sh("wm density $dpi")
        return "Đã bật Buff Màn (${level.label} • ${w}x$h)"
    }

    fun canvasOff() {
        ok("wm size reset")
        ok("wm density reset")
    }

    fun lock90(on: Boolean, maxHz: Int) {
        if (on) {
            SCALES.forEach { ok("settings put global $it 0") }
            if (maxHz > 60) {
                ok("settings put system min_refresh_rate $maxHz.0")
                ok("settings put system peak_refresh_rate $maxHz.0")
            }
        } else {
            SCALES.forEach { ok("settings put global $it 1") }
            ok("settings delete system min_refresh_rate")
            ok("settings delete system peak_refresh_rate")
        }
    }

    fun combo(on: Boolean) {
        if (on) {
            ok("settings put system pointer_speed 0")
            if (runCatching { sh("settings get secure touch_exploration_enabled") }.getOrDefault("") != "1") {
                ok("settings put secure touch_exploration_enabled 0")
            }
            ok("settings put secure long_press_timeout 90")
            ok("settings put secure multi_press_timeout 100")
            ok("am kill-all")
            ok("pm trim-caches 999G")
            ok("settings put global cached_apps_freezer enabled")
            ok("cmd power set-fixed-performance-mode-enabled true")
            Thread {
                listOf("com.dts.freefireth", "com.dts.freefiremax").forEach { ok("cmd package compile -m speed -f $it") }
            }.start()
        } else {
            ok("settings put system pointer_speed 0")
            ok("settings put secure long_press_timeout 400")
            ok("settings put secure multi_press_timeout 300")
            ok("cmd power set-fixed-performance-mode-enabled false")
            ok("settings delete global cached_apps_freezer")
        }
    }

    fun dns(on: Boolean) {
        ok(
            if (on) "settings put global private_dns_specifier one.one.one.one && settings put global private_dns_mode hostname"
            else "settings put global private_dns_mode opportunistic"
        )
    }

    fun resetAll() {
        canvasOff()
        combo(false)
        lock90(false, 0)
        dns(false)
    }
}
