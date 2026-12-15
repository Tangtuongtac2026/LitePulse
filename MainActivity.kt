package com.fixlag.shizuku

import android.accounts.AccountManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.SeekBar
import android.app.Activity
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.FrameLayout
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.pm.ApplicationInfo
import android.os.Environment
import android.os.StatFs
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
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
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.File
import java.util.concurrent.Executors

private const val SHIZUKU = "moe.shizuku.privileged.api"
private val BG = Color.rgb(12, 6, 10)
private val CARD = Color.rgb(30, 14, 24)
private val RED = Color.rgb(220, 20, 60)
private val GREEN = Color.rgb(50, 200, 100)
private val ORANGE = Color.rgb(255, 60, 100)
private val GOLD = Color.rgb(255, 205, 60)
private val CYAN = Color.rgb(176, 38, 255)
private val PURPLE = Color.rgb(138, 43, 226)
private val BLUE = Color.rgb(160, 100, 255)
private val FIXED_APPS = listOf(
    Triple("TikTok", listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically"), false),
    Triple("Free Fire", listOf("com.dts.freefireth"), true),
    Triple("FREE FIRE VN", listOf("com.dts.freefirevn", "com.dts.freefireth"), true),
    Triple("FREE FIRE MAX", listOf("com.dts.freefiremax"), true)
)

private class BuffLevel(val key: String, val label: String, val hint: String, val hintEn: String, val color: Int, val scale: Float)

private val BUFF_LEVELS = listOf(
    BuffLevel("YEU", "YẾU", "1.5x • Nhẹ GPU", "1.5x • Light", GREEN, 1.5f),
    BuffLevel("TRUNG", "TRUNG", "1.75x • Cân bằng", "1.75x • Balanced", GOLD, 1.75f),
    BuffLevel("MANH", "MẠNH", "2.0x • Cao nhất", "2.0x • Max", Color.rgb(255, 80, 40), 2.0f)
)

private class Logo(private val kind: Int) : android.graphics.drawable.Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        c.save()
        c.translate(bounds.left.toFloat(), bounds.top.toFloat())
        when (kind) {
            0 -> {
                val shield = android.graphics.Path()
                shield.moveTo(w * 0.5f, h * 0.04f)
                shield.lineTo(w * 0.92f, h * 0.18f)
                shield.lineTo(w * 0.92f, h * 0.5f)
                shield.quadTo(w * 0.92f, h * 0.82f, w * 0.5f, h * 0.97f)
                shield.quadTo(w * 0.08f, h * 0.82f, w * 0.08f, h * 0.5f)
                shield.lineTo(w * 0.08f, h * 0.18f)
                shield.close()
                p.style = Paint.Style.FILL
                p.color = 0xFF141A24.toInt()
                c.drawPath(shield, p)
                p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h, 0xFFFFD700.toInt(), 0xFFFFA000.toInt(), android.graphics.Shader.TileMode.CLAMP)
                p.style = Paint.Style.STROKE
                p.strokeWidth = w * 0.06f
                c.drawPath(shield, p)
                p.style = Paint.Style.FILL
                val crown = android.graphics.Path()
                crown.moveTo(w * 0.28f, h * 0.62f)
                crown.lineTo(w * 0.24f, h * 0.34f)
                crown.lineTo(w * 0.38f, h * 0.48f)
                crown.lineTo(w * 0.5f, h * 0.28f)
                crown.lineTo(w * 0.62f, h * 0.48f)
                crown.lineTo(w * 0.76f, h * 0.34f)
                crown.lineTo(w * 0.72f, h * 0.62f)
                crown.close()
                c.drawPath(crown, p)
                c.drawRect(w * 0.28f, h * 0.66f, w * 0.72f, h * 0.72f, p)
                p.shader = null
            }
            1 -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = w * 0.2f
                val r = android.graphics.RectF(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f)
                p.color = 0xFFEA4335.toInt()
                c.drawArc(r, 225f, 90f, false, p)
                p.color = 0xFFFBBC05.toInt()
                c.drawArc(r, 135f, 90f, false, p)
                p.color = 0xFF34A853.toInt()
                c.drawArc(r, 45f, 90f, false, p)
                p.color = 0xFF4285F4.toInt()
                c.drawArc(r, 0f, 45f, false, p)
                p.style = Paint.Style.FILL
                c.drawRect(w * 0.5f, h * 0.42f, w * 0.82f, h * 0.58f, p)
            }
            2 -> {
                p.style = Paint.Style.FILL
                p.color = Color.WHITE
                c.drawCircle(w / 2, h / 2, w / 2, p)
                p.color = 0xFF1877F2.toInt()
                p.textSize = h * 0.85f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("f", w / 2, h * 0.82f, p)
            }
            else -> {
                p.style = Paint.Style.FILL
                p.color = 0xFF0068FF.toInt()
                c.drawRoundRect(0f, 0f, w, h, w * 0.25f, w * 0.25f, p)
                p.color = Color.WHITE
                p.textSize = h * 0.7f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("Z", w / 2, h * 0.72f, p)
            }
        }
        c.restore()
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: android.graphics.ColorFilter?) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

private class GridBg : android.graphics.drawable.Drawable() {
    private val p = Paint().apply {
        color = 0x22B026FF
        strokeWidth = 2f
    }

    override fun draw(c: Canvas) {
        c.drawColor(0xFF0A0509.toInt())
        var x = 0f
        while (x < bounds.width()) {
            c.drawLine(x, 0f, x, bounds.height().toFloat(), p)
            x += 64f
        }
        var y = 0f
        while (y < bounds.height()) {
            c.drawLine(0f, y, bounds.width().toFloat(), y, p)
            y += 64f
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: android.graphics.ColorFilter?) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
}
private val SCALES = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
private val GAMES = setOf(
    "com.dts.freefireth", "com.dts.freefiremax",
    "com.garena.game.kgvn", "com.garena.game.kgtw", "com.garena.game.kgth", "com.ngame.allstar.eu",
    "com.roblox.client", "com.roblox.client.vnggames",
    "com.tencent.ig", "com.vng.pubgmobile", "com.pubg.krmobile", "com.pubg.imobile", "com.rekoo.pubgm"
)

private var english = false
private fun tr(vi: String, en: String) = if (english) en else vi
private val LED = intArrayOf(-65536, -32768, -256, -16711936, -16711681, -11834369, -5223425)

private class Extra(val title: String, val en: String, val on: String, val off: String, val check: String, val value: String)

private val EXTRAS = listOf(
    Extra("Chặn app nền dùng 4G", "Block background mobile data", "cmd netpolicy set restrict-background true",
        "cmd netpolicy set restrict-background false", "cmd netpolicy get restrict-background", "enabled"),
    Extra("DNS Cloudflare", "Cloudflare DNS",
        "settings put global private_dns_specifier one.one.one.one && settings put global private_dns_mode hostname",
        "settings put global private_dns_mode opportunistic",
        "settings get global private_dns_specifier; settings get global private_dns_mode", "one.one.one.one\nhostname"),
    Extra("Nhấn giữ nhanh hơn", "Faster long press", "settings put secure long_press_timeout 250",
        "settings delete secure long_press_timeout", "settings get secure long_press_timeout", "250"),
    Extra("Không làm phiền khi chơi", "Do not disturb", "cmd notification set_dnd priority",
        "cmd notification set_dnd off", "settings get global zen_mode", "1"),
    Extra("Tắt quét WiFi/Bluetooth nền", "Stop background scanning",
        "settings put global wifi_scan_always_enabled 0 && settings put global ble_scan_always_enabled 0",
        "settings put global wifi_scan_always_enabled 1 && settings put global ble_scan_always_enabled 1",
        "settings get global wifi_scan_always_enabled; settings get global ble_scan_always_enabled", "0\n0"),
    Extra("Giữ màn hình sáng 30 phút", "Screen on for 30 minutes", "settings put system screen_off_timeout 1800000",
        "settings put system screen_off_timeout 60000", "settings get system screen_off_timeout", "1800000")
)

private val GAME_MODE = listOf(0, 3, 4, 5)

class MainActivity : Activity() {
    // Giữ nhật ký khi màn hình được tạo lại do đổi độ phân giải
    companion object { @Volatile private var logText = "" }

    private val io = Executors.newSingleThreadExecutor()
    private val urgentIo = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private var busy = false
    private var syncing = false
    private lateinit var tvAdmin: TextView
    private lateinit var tvTip: TextView
    private var ledIndex = 0
    private val led = object : Runnable {
        override fun run() {
            ledIndex = (ledIndex + 1) % LED.size
            tvAdmin.setTextColor(LED[ledIndex])
            tvAdmin.setShadowLayer(18f, 0f, 0f, LED[ledIndex])
            ui.postDelayed(this, 300)
        }
    }

    private lateinit var ring: Ring
    private lateinit var tvRam: TextView
    private lateinit var tvTemp: TextView
    private lateinit var rowBinder: TextView
    private lateinit var rowApp: TextView
    private lateinit var rowPerm: TextView
    private lateinit var tvLog: TextView
    private lateinit var swBoost: Switch
    private lateinit var swGame: Switch
    private lateinit var swFast: Switch
    private lateinit var swBuff: Switch
    private lateinit var swAim: Switch
    private lateinit var swCross: Switch
    private lateinit var swCombo: Switch
    private val buffBtns = ArrayList<Button>()
    private lateinit var swDnsCell: Switch
    private lateinit var mainView: LinearLayout
    private lateinit var loginView: LinearLayout
    private lateinit var tvShz: TextView
    private lateinit var appBox: LinearLayout
    private val tabs = ArrayList<LinearLayout>()
    private val navButtons = ArrayList<Button>()
    private lateinit var bar: ProgressBar
    private lateinit var tvPct: TextView
    @Volatile private var planned = 1
    @Volatile private var doneSteps = 0
    private lateinit var swRestore: Switch
    private var swHz: Switch? = null
    private lateinit var tvPing: TextView
    private lateinit var tvInfo: TextView
    private lateinit var gameBox: LinearLayout
    private val extraSwitches = mutableListOf<Switch>()
    private val maxHz by lazy { (windowManager.defaultDisplay.supportedModes.maxOf { it.refreshRate } + 0.5f).toInt() }

    private val onBinder = Shizuku.OnBinderReceivedListener { refresh() }
    private val onDead = Shizuku.OnBinderDeadListener { refresh() }
    private val onPerm = Shizuku.OnRequestPermissionResultListener { _, result ->
        log(if (result == PackageManager.PERMISSION_GRANTED) tr("Đã được cấp quyền.", "Permission granted.") else tr("Bạn đã từ chối quyền.", "Permission denied."))
        refresh()
    }
    private val ticker = object : Runnable {
        override fun run() {
            measure()
            ui.postDelayed(this, 2000)
        }
    }

    private fun prefs() = getSharedPreferences("fixlag", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        english = prefs().getBoolean("en", false)
        window.statusBarColor = BG
        val frame = FrameLayout(this)
        frame.background = GridBg()
        setContentView(frame)

        mainView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        frame.addView(mainView, FrameLayout.LayoutParams(-1, -1))
        buildHeader()
        val holder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(12))
        }
        mainView.addView(ScrollView(this).apply { addView(holder) }, LinearLayout.LayoutParams(-1, 0, 1f))
        repeat(4) {
            val tab = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            tabs.add(tab)
            holder.addView(tab)
        }
        buildNav()
        buildHome(tabs[0])
        buildGames(tabs[1])
        buildTools(tabs[2])
        buildTerminal(tabs[3])
        loginView = buildLogin()
        frame.addView(loginView, FrameLayout.LayoutParams(-1, -1))
        showTab(0)
        if (prefs().getString("account", null) == null) showLogin() else showMain()

        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPerm)
    }

    private fun showLogin() {
        loginView.visibility = View.VISIBLE
        mainView.visibility = View.GONE
    }

    private fun showMain() {
        loginView.visibility = View.GONE
        mainView.visibility = View.VISIBLE
    }

    private fun showTab(index: Int) {
        tabs.forEachIndexed { k, t -> t.visibility = if (k == index) View.VISIBLE else View.GONE }
        navButtons.forEachIndexed { k, b -> b.setTextColor(if (k == index) GOLD else Color.LTGRAY) }
    }

    private fun openZalo() {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://zalo.me/0335032083"))) }
            .onFailure {
                (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                    .setPrimaryClip(android.content.ClipData.newPlainText("Zalo", "0335032083"))
                toast(tr("Đã sao chép số Zalo Admin", "Admin Zalo number copied"))
            }
    }

    private fun chip(parent: LinearLayout, text: String, border: Int, fill: Int, action: () -> Unit) = TextView(this).also {
        it.text = text
        it.textSize = 12f
        it.setTextColor(Color.WHITE)
        it.typeface = Typeface.DEFAULT_BOLD
        it.background = box(border, fill)
        it.setPadding(dp(10), dp(5), dp(10), dp(5))
        it.gravity = Gravity.CENTER
        it.setOnClickListener { action() }
        val params = LinearLayout.LayoutParams(-2, -2)
        params.setMargins(0, dp(2), 0, dp(2))
        parent.addView(it, params)
    }

    private fun adminPill() = TextView(this).apply {
        text = "ADMIN"
        textSize = 10f
        setTextColor(Color.BLACK)
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            setColor(GOLD)
            cornerRadius = dp(8).toFloat()
        }
        setPadding(dp(8), dp(1), dp(8), dp(1))
        layoutParams = LinearLayout.LayoutParams(-2, -2).also { it.setMargins(dp(6), 0, 0, 0) }
    }

    private fun buildHeader() {
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(6))
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val brand = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val logo = ImageView(this)
        logo.setImageDrawable(Logo(0))
        brand.addView(logo, LinearLayout.LayoutParams(dp(30), dp(30)))
        label(brand, " TANHOISTORE VIP v4.2", 16f, GOLD, true)
        left.addView(brand)
        val adminRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        tvAdmin = label(adminRow, "Admin: KuroVex", 14f, Color.WHITE, true)
        adminRow.addView(adminPill())
        left.addView(adminRow)
        header.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tvShz = chip(right, "", GREEN, CARD) { connect() }
        val zaloIcon = Logo(3)
        zaloIcon.setBounds(0, 0, dp(18), dp(18))
        chip(right, "Zalo Admin", BLUE, Color.rgb(0, 104, 255)) { openZalo() }.also {
            it.setCompoundDrawables(zaloIcon, null, null, null)
            it.compoundDrawablePadding = dp(6)
        }
        header.addView(right)
        mainView.addView(header)
    }

    private fun buildNav() {
        val nav = LinearLayout(this).apply { setBackgroundColor(Color.rgb(12, 10, 18)) }
        val names = listOf(tr("🏠 Trang chủ", "🏠 Home"), tr("🎮 Trò chơi", "🎮 Games"), tr("🛠 Công cụ", "🛠 Tools"), "⌨ Terminal")
        names.forEachIndexed { i, name ->
            val b = Button(this).apply {
                text = name
                isAllCaps = false
                textSize = 12f
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { showTab(i) }
            }
            navButtons.add(b)
            nav.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        mainView.addView(nav)
    }

    private fun cell(parent: LinearLayout, color: Int, title: String, desc: String, size: Float = 14f): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(color, CARD)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        label(c, title, size, color, true)
        label(c, desc, size - 2f, Color.LTGRAY)
        val params = LinearLayout.LayoutParams(0, -2, 1f)
        params.setMargins(dp(4), dp(4), dp(4), dp(4))
        parent.addView(c, params)
        return c
    }

    private fun buildHome(tab: LinearLayout) {
        val board = card(tab, CYAN)
        label(board, tr("THIẾT BỊ: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})", "DEVICE: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"), 14f, Color.WHITE, true)
        val line = LinearLayout(this).apply { setPadding(0, dp(10), 0, 0) }
        board.addView(line)
        ring = Ring(this)
        line.addView(ring, dp(70), dp(70))
        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        line.addView(stats)
        tvRam = label(stats, "", 16f, RED, true)
        tvTemp = label(stats, "", 16f, RED, true)
        tvPing = label(stats, tr("Ping: chạm để đo", "Ping: tap to test"), 16f, RED, true)
        tvPing.setOnClickListener { ping() }
        tvInfo = label(board, "", 13f, Color.LTGRAY)
        tvTip = label(board, "", 13f, GREEN, true)

        val buffCard = card(tab, CYAN)
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        label(titles, "BUFF MÀN", 16f, CYAN, true)
        label(titles, tr("All-in-One • Cảm ứng & hiệu năng", "All-in-One • Touch & performance"), 12f, Color.LTGRAY)
        top.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        chip(top, tr("Tắt", "Off"), RED, CARD) { setBuff("NONE") }
        buffCard.addView(top)
        val cols = LinearLayout(this)
        buffCard.addView(cols)
        BUFF_LEVELS.forEach { lv ->
            val b = Button(this).apply {
                text = lv.label + "\n" + tr(lv.hint, lv.hintEn)
                isAllCaps = false
                textSize = 13f
                setTextColor(Color.LTGRAY)
                background = box(Color.DKGRAY, CARD)
                setOnClickListener { setBuff(lv.key) }
            }
            buffBtns.add(b)
            val params = LinearLayout.LayoutParams(0, -2, 1f)
            params.setMargins(dp(3), dp(8), dp(3), 0)
            cols.addView(b, params)
        }

        val on = tr("Bật", "On")
        val comboCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(RED, CARD)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        label(comboCard, tr("CẢM ỨNG & MƯỢT • ALL-IN-ONE", "TOUCH & SMOOTH • ALL-IN-ONE"), 15f, GOLD, true)
        label(comboCard, tr("Cảm ứng nhanh • Hiệu ứng mượt", "Fast touch • Smooth animations"), 12f, Color.LTGRAY)
        swCombo = toggle(comboCard, on) { v -> combo(v) }
        val comboParams = LinearLayout.LayoutParams(-1, -2)
        comboParams.setMargins(0, dp(8), 0, dp(8))
        tab.addView(comboCard, comboParams)

        val row = LinearLayout(this)
        tab.addView(row)
        val c1 = cell(row, PURPLE, tr("TÂM SÚNG ẢO", "VIRTUAL CROSSHAIR"), tr("Chạm 3 ngón 3 lần mở menu", "3-finger triple tap opens menu"), 12f)
        swCross = toggle(c1, on) { v -> crossToggle(v) }
        val c2 = cell(row, ORANGE, tr("GIẢM PING / DNS", "LOWER PING / DNS"), tr("Ổn định mạng khi chơi", "Steadier network"), 12f)
        swDnsCell = toggle(c2, on) { v -> runExtra(1, v) }
        button(tab, tr("⚙ Mở menu tâm súng", "⚙ Open crosshair menu")) { openCrossMenu() }

        button(tab, tr("⚡ KÍCH HOẠT FIX LAG • KẾT NỐI SHIZUKU", "⚡ ACTIVATE FIX LAG • CONNECT SHIZUKU")) { connect() }.also {
            it.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, CYAN))
                .apply { cornerRadius = dp(16).toFloat() }
            it.setTextColor(Color.BLACK)
        }
        label(tab, "VIP v4.2 ACTIVE", 12f, GOLD, true).gravity = Gravity.CENTER
    }

    private fun buildGames(tab: LinearLayout) {
        label(tab, tr("GAME & ỨNG DỤNG TỐI ƯU (Nhấn giữ để chỉnh đồ họa)", "OPTIMIZED GAMES & APPS (hold for graphics)"), 14f, GOLD, true)
        appBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tab.addView(appBox)
        val games = card(tab, CYAN)
        label(games, tr("GAME LAUNCHER (nhấn giữ để chỉnh đồ họa)", "GAME LAUNCHER (hold for graphics)"), 14f, Color.WHITE, true)
        gameBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        games.addView(gameBox)
        button(games, tr("+ Thêm game / ứng dụng", "+ Add game / app")) { addGame() }
    }

    private fun renderApps() {
        appBox.removeAllViews()
        for ((title, pkgs, isGame) in FIXED_APPS) {
            val pkg = pkgs.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = box(CYAN, CARD)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val img = ImageView(this)
            img.setImageDrawable(runCatching { packageManager.getApplicationIcon(pkg ?: pkgs[0]) }
                .getOrElse { getDrawable(android.R.drawable.sym_def_app_icon) })
            row.addView(img, LinearLayout.LayoutParams(dp(48), dp(48)))
            val name = TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(12), 0, dp(8), 0)
            }
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            val go = Button(this).apply {
                text = if (isGame) tr("VÀO GAME", "PLAY") else tr("VÀO ỨNG DỤNG", "OPEN")
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFFC2123A.toInt(), 0xFF7A1FFF.toInt()))
                    .apply { cornerRadius = dp(14).toFloat() }
                setOnClickListener {
                    val launch = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
                    if (pkg == null || launch == null) toast(tr("Chưa cài đặt", "Not installed"))
                    else if (isGame) playGame(pkg, launch) else startActivity(launch)
                }
            }
            row.addView(go)
            row.setOnLongClickListener {
                if (pkg != null) gameMenu(pkg)
                true
            }
            val params = LinearLayout.LayoutParams(-1, -2)
            params.setMargins(0, dp(6), 0, dp(6))
            appBox.addView(row, params)
        }
    }

    private fun buildTools(tab: LinearLayout) {
        val perms = card(tab, Color.DKGRAY)
        rowBinder = label(perms, "")
        rowApp = label(perms, "")
        rowPerm = label(perms, "")

        val actions = card(tab, CYAN)
        swGame = toggle(actions, tr("🎮 CHẾ ĐỘ CHƠI GAME", "🎮 GAME MODE")) { on -> gameMode(on) }
        swBoost = toggle(actions, tr("🧹 TỐI ƯU HỆ THỐNG (dọn RAM)", "🧹 OPTIMIZE SYSTEM (free RAM)")) { on -> optimize(on) }
        swFast = toggle(actions, tr("⚡ Lướt nhanh (hiệu ứng 0.5x)", "⚡ Fast UI (0.5x animations)")) { on ->
            task {
                plan(3)
                setScales(if (on) "0.5" else "1.0")
                log(tr("Lướt nhanh: ", "Fast UI: ") + if (on) tr("đã bật", "on") else tr("đã tắt", "off"))
            }
        }
        swRestore = toggle(actions, tr("Khôi phục mặc định", "Restore defaults")) { on -> if (on) restore() }
        if (maxHz > 60) {
            swHz = toggle(actions, tr("Ép tần số quét ${maxHz}Hz", "Force ${maxHz}Hz")) { on -> setHz(on) }
        } else {
            label(actions, tr("Màn máy chỉ ${maxHz}Hz nên không thể mở khoá 90/120FPS.", "Screen is ${maxHz}Hz only, 90/120FPS impossible."), 12f, ORANGE)
        }
        EXTRAS.forEachIndexed { i, extra ->
            val sw = toggle(actions, tr(extra.title, extra.en)) { on -> runExtra(i, on) }
            extraSwitches.add(sw)
            if (i == 1) sw.visibility = View.GONE
        }
        swAim = switchCard(tab, "🎯  NHẸ TÂM • CẢM ỨNG") { on -> aim(on) }

        button(tab, tr("⏱ Hẹn giờ tắt ứng dụng", "⏱ App close timer")) { timerDialog() }
        button(tab, tr("🎯 Tăng tốc game (biên dịch)", "🎯 Speed up a game (compile)")) { compileDialog() }
        button(tab, tr("❄ Đóng băng ứng dụng", "❄ Freeze apps")) { freezeDialog() }
        button(tab, tr("🧹 Dọn app nền (ép dừng)", "🧹 Stop background apps")) { boost() }
        button(tab, tr("Xem mức dùng pin", "Battery usage")) { open(Intent.ACTION_POWER_USAGE_SUMMARY) }
        button(tab, tr("Xem dữ liệu di động", "Data usage")) { open(Settings.ACTION_DATA_USAGE_SETTINGS) }
        button(tab, tr("Cài đặt VPN", "VPN settings")) { open(Settings.ACTION_VPN_SETTINGS) }
        button(tab, tr("🛡 AN TOÀN ĐIỆN THOẠI", "🛡 PHONE SAFE")) { safeMode() }.also {
            it.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF0E7A3D.toInt(), 0xFF2ECC71.toInt()))
                .apply { cornerRadius = dp(14).toFloat() }
        }
        button(tab, if (english) "🌐 Tiếng Việt" else "🌐 English") {
            prefs().edit().putBoolean("en", !english).apply()
            recreate()
        }
        button(tab, tr("Đăng xuất tài khoản", "Sign out")) {
            prefs().edit().remove("account").apply()
            showLogin()
        }
    }

    private fun buildTerminal(tab: LinearLayout) {
        val terminal = card(tab, GREEN)
        terminal.background = box(GREEN, Color.BLACK)
        label(terminal, "▌TERMINAL // SHIZUKU SHELL v4.2", 13f, GREEN, true)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(GREEN)
            progressBackgroundTintList = ColorStateList.valueOf(Color.DKGRAY)
        }
        terminal.addView(bar, LinearLayout.LayoutParams(-1, dp(10)))
        tvPct = label(terminal, "0%", 13f, GREEN, true)
        tvLog = label(terminal, logText, 12f, GREEN)
        tvLog.typeface = Typeface.MONOSPACE
    }

    private fun loginButton(icon: Logo, text: String, fill: Int, textColor: Int, action: () -> Unit) = Button(this).also {
        icon.setBounds(0, 0, dp(24), dp(24))
        it.text = text
        it.isAllCaps = false
        it.typeface = Typeface.DEFAULT_BOLD
        it.setTextColor(textColor)
        it.setCompoundDrawables(icon, null, null, null)
        it.compoundDrawablePadding = dp(10)
        it.background = GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(12).toFloat()
        }
        it.setOnClickListener { action() }
    }

    private fun pickAccount(type: String, code: Int) {
        runCatching {
            startActivityForResult(AccountManager.newChooseAccountIntent(null, null, arrayOf(type), null, null, null, null), code)
        }.onFailure {
            prefs().edit().putString("account", "guest").apply()
            toast(tr("Máy không mở được trình chọn tài khoản, đã vào chế độ không tài khoản.", "Account chooser unavailable, continuing without an account."))
            showMain()
        }
    }

    private fun buildLogin(): LinearLayout {
        val v = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        val logo = ImageView(this)
        logo.setImageDrawable(Logo(0))
        v.addView(logo, LinearLayout.LayoutParams(dp(84), dp(84)))
        val titleRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        label(titleRow, "TANHOISTORE VIP", 24f, GOLD, true)
        val badge = TextView(this).apply {
            text = "v4.2"
            textSize = 11f
            setTextColor(Color.BLACK)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(CYAN)
                cornerRadius = dp(8).toFloat()
            }
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }
        val badgeParams = LinearLayout.LayoutParams(-2, -2)
        badgeParams.setMargins(dp(8), 0, 0, 0)
        titleRow.addView(badge, badgeParams)
        v.addView(titleRow)
        val adminRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        label(adminRow, "Admin: KuroVex", 14f, Color.WHITE, true)
        adminRow.addView(adminPill())
        v.addView(adminRow)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(0xFF141A24.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(2), CYAN)
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val panelParams = LinearLayout.LayoutParams(-1, -2)
        panelParams.setMargins(0, dp(20), 0, dp(14))
        v.addView(panel, panelParams)
        val buttonParams = LinearLayout.LayoutParams(-1, dp(48))
        buttonParams.setMargins(0, 0, 0, dp(10))
        panel.addView(loginButton(Logo(1), tr("Tiếp tục với Google", "Continue with Google"), Color.WHITE, Color.BLACK) { pickAccount("com.google", 77) }, buttonParams)
        panel.addView(loginButton(Logo(2), tr("Tiếp tục với Facebook", "Continue with Facebook"), 0xFF1877F2.toInt(), Color.WHITE) { pickAccount("com.facebook.auth.login", 78) }, buttonParams)
        val id = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: Build.MODEL
        val hwid = TextView(this).apply {
            text = "HWID: KV4-" + id.take(8).uppercase()
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            background = box(Color.DKGRAY, 0xFF0F131C.toInt())
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        panel.addView(hwid, LinearLayout.LayoutParams(-1, -2))
        val zalo = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xFF0F131C.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(0, 104, 255))
            }
            setPadding(dp(14), 0, dp(14), 0)
            setOnClickListener { openZalo() }
        }
        val zaloImage = ImageView(this)
        zaloImage.setImageDrawable(Logo(3))
        zalo.addView(zaloImage, LinearLayout.LayoutParams(dp(24), dp(24)))
        val zaloText = TextView(this).apply {
            text = "  " + tr("Liên hệ Zalo Admin • Hỗ trợ 24/7", "Contact Zalo Admin • Support 24/7")
            textSize = 13f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        zalo.addView(zaloText)
        v.addView(zalo, LinearLayout.LayoutParams(-2, dp(40)))
        val footer = label(v, tr("Bảo mật VIP v4.2", "VIP security v4.2"), 12f, Color.GRAY)
        footer.gravity = Gravity.CENTER
        footer.setPadding(0, dp(14), 0, 0)
        return v
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 77 || requestCode == 78) {
            val name = if (resultCode == RESULT_OK) data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) else null
            if (name != null) {
                prefs().edit().putString("account", name).apply()
                showMain()
            } else if (requestCode == 78) {
                toast(tr("Không tìm thấy tài khoản Facebook trên máy.", "No Facebook account found on this device."))
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun crossRunning() = (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
        .getRunningServices(100).any { it.service.className == CrosshairService::class.java.name }

    private fun startCross(action: String? = null) {
        val i = Intent(this, CrosshairService::class.java)
        if (action != null) i.action = action
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    private fun openOverlaySettings() {
        toast(tr("Hãy bật \"Hiển thị trên ứng dụng khác\" cho FPS Pulse", "Allow \"Display over other apps\" for FPS Pulse"))
        runCatching { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
        ui.postDelayed({ refresh() }, 500)
    }

    private fun crossToggle(on: Boolean) {
        if (!on) {
            startService(Intent(this, CrosshairService::class.java).setAction(CrosshairService.ACTION_STOP))
            return
        }
        if (Settings.canDrawOverlays(this)) {
            startCross()
        } else if (granted()) {
            task {
                sh("appops set $packageName SYSTEM_ALERT_WINDOW allow")
                runCatching { sh("pm grant $packageName android.permission.POST_NOTIFICATIONS") }
                ui.post { if (Settings.canDrawOverlays(this)) startCross() else openOverlaySettings() }
            }
        } else {
            openOverlaySettings()
        }
    }

    private fun openCrossMenu() {
        if (!Settings.canDrawOverlays(this)) {
            crossToggle(true)
            return
        }
        startCross(CrosshairService.ACTION_MENU)
    }

    private fun runExtra(i: Int, on: Boolean) = task {
        val extra = EXTRAS[i]
        sh(if (on) extra.on else extra.off)
        log("${tr(extra.title, extra.en)}: ${if (on) tr("đã bật", "on") else tr("đã tắt", "off")}.")
    }

    private fun optimize(on: Boolean) = task {
        if (on) {
            plan(6)
            SCALES.forEach { sh("settings put global $it 0") }
            runCatching { sh("am kill-all") }
            runCatching { sh("pm trim-caches 999G") }
            runCatching { sh("cmd power set-fixed-performance-mode-enabled true") }
                .onFailure { log(tr("Máy không hỗ trợ chế độ hiệu suất cố định.", "Fixed performance mode not supported.")) }
            log(tr("Đã bật Tối ưu hệ thống.", "System optimization on."))
        } else {
            plan(4)
            SCALES.forEach { sh("settings put global $it 1") }
            runCatching { sh("cmd power set-fixed-performance-mode-enabled false") }
            log(tr("Đã tắt Tối ưu hệ thống.", "System optimization off."))
        }
    }

    override fun onResume() {
        super.onResume()
        ticker.run()
        led.run()
        renderGames()
        renderApps()
        refresh()
        endGame()
    }

    override fun onPause() {
        ui.removeCallbacks(ticker)
        ui.removeCallbacks(led)
        super.onPause()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder)
        Shizuku.removeBinderDeadListener(onDead)
        Shizuku.removeRequestPermissionResultListener(onPerm)
        io.shutdown()
        urgentIo.shutdown()
        super.onDestroy()
    }

    // ---------- Đo thông số thật ----------
    private fun memory() = ActivityManager.MemoryInfo().also {
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it)
    }

    private fun mb(bytes: Long) = bytes / 1048576

    private fun measure() {
        val m = memory()
        ring.percent = (m.availMem * 100 / m.totalMem).toInt()
        tvRam.text = tr("RAM trống: ${mb(m.availMem)} / ${mb(m.totalMem)} MB", "Free RAM: ${mb(m.availMem)} / ${mb(m.totalMem)} MB")
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        tvTemp.text = tr("Nhiệt độ pin: ", "Battery temp: ") + if (t == Int.MIN_VALUE) tr("không đọc được", "unavailable") else "${t / 10f}°C"
        val health = when (battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> tr("tốt", "good")
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> tr("quá nóng", "overheating")
            BatteryManager.BATTERY_HEALTH_DEAD -> tr("hỏng", "dead")
            else -> tr("không rõ", "unknown")
        }
        val free = "%.1f".format(StatFs(Environment.getDataDirectory().path).availableBytes / 1073741824.0)
        tvInfo.text = tr("Chip: ${Build.HARDWARE} | Màn hình tối đa: ${maxHz}Hz\nBộ nhớ trống: $free GB | Pin: $health", "Chip: ${Build.HARDWARE} | Max screen: ${maxHz}Hz\nFree storage: $free GB | Battery: $health")
        val mhz = (0 until Runtime.getRuntime().availableProcessors()).maxOfOrNull {
            runCatching { File("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq").readText().trim().toInt() / 1000 }.getOrDefault(0)
        } ?: 0
        tvInfo.append("\nCPU: " + if (mhz > 0) "$mhz MHz" else tr("không đọc được", "unavailable"))
        tvTip.text = "💡 " + when {
            t >= 420 -> tr("Máy đang nóng: rút sạc, nghỉ vài phút.", "Phone is hot: unplug and rest.")
            m.availMem * 100 / m.totalMem < 25 -> tr("RAM thấp: nên bật Tối ưu.", "Low RAM: turn on Optimize.")
            else -> tr("Máy đang ổn.", "Phone is doing fine.")
        }
        tvLog.text = logText
    }

    // ---------- Shizuku ----------
    private fun alive() = Shizuku.pingBinder()

    private fun granted() = alive() && !Shizuku.isPreV11() &&
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

    private fun connect() {
        when {
            !alive() -> {
                log(tr("Shizuku chưa chạy. Mở app Shizuku, bấm Start rồi quay lại.", "Shizuku is not running. Start it, then return."))
                packageManager.getLaunchIntentForPackage(SHIZUKU)?.let { startActivity(it) }
            }
            Shizuku.isPreV11() -> log(tr("Shizuku quá cũ, hãy cập nhật.", "Please update Shizuku."))
            granted() -> log(tr("Đã có quyền Shizuku.", "Already authorized."))
            Shizuku.shouldShowRequestPermissionRationale() ->
                log(tr("Quyền đã bị chặn. Mở Shizuku và bật lại cho app này.", "Blocked. Allow this app inside Shizuku."))
            else -> Shizuku.requestPermission(1)
        }
    }

    // newProcess là hàm private trong API 13.1.5 nên phải gọi bằng reflection
    private fun sh(cmd: String, quiet: Boolean = false): String {
        val t0 = System.currentTimeMillis()
        if (!quiet) term("$ " + cmd.take(70))
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        method.isAccessible = true
        val process = method.invoke(null, arrayOf("sh", "-c", "exec 2>&1; $cmd"), null, null) as Process
        val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val code = process.waitFor()
        process.destroy()
        if (!quiet) step(code == 0, System.currentTimeMillis() - t0)
        if (code != 0) throw IllegalStateException("$cmd (mã $code): ${out.take(200)}")
        return out
    }

    private fun task(urgent: Boolean = false, work: () -> Unit) {
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            refresh()
            return
        }
        if (busy && !urgent) {
            log(tr("Đang chạy việc trước, đợi xong rồi bấm lại.", "Previous job is running, retry shortly."))
            return
        }
        busy = true
        enable(false)
        log(tr("Đang chạy lệnh…", "Running…"))
        plan(1)
        (if (urgent) urgentIo else io).execute {
            val t0 = System.currentTimeMillis()
            try {
                work()
                pct(100)
                log(tr("✔ HOÀN TẤT 100%", "✔ DONE 100%") + " (" + "%.1f".format((System.currentTimeMillis() - t0) / 1000.0) + "s)")
            } catch (e: Exception) {
                ui.post { tvPct.text = "ERR" }
                log(tr("LỖI: ${e.cause?.message ?: e.message}", "ERROR: ${e.cause?.message ?: e.message}"))
            }
            ui.post {
                busy = false
                enable(true)
                refresh()
            }
        }
    }

    // ---------- Chức năng ----------
    private fun protectedApps(): Set<String> {
        val ime = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val access = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        val home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName
        val services = "${ime.orEmpty()}:${access.orEmpty()}".split(':').map { it.substringBefore('/') }
        return GAMES + services + listOfNotNull(home) + packageName + SHIZUKU
    }

    private fun boost(): Unit = task {
        val before = mb(memory().availMem)
        val userApps = sh("pm list packages -3").lines().map { it.removePrefix("package:").trim() }.toSet()
        val running = sh("ps -A -o NAME").lines().map { it.trim().substringBefore(':') }.toSet()
        val targets = userApps.intersect(running) - protectedApps()
        plan(targets.size + 3)
        var stopped = 0
        for (pkg in targets) {
            try {
                sh("am force-stop $pkg")
                stopped++
            } catch (e: Exception) {
                log(tr("Không dừng được $pkg", "Could not stop $pkg"))
            }
        }
        Thread.sleep(1500)
        val after = mb(memory().availMem)
        val diff = after - before
        log(tr("Đã dừng $stopped/${targets.size} app. RAM trống: $before → $after MB (${if (diff >= 0) "+" else ""}$diff MB)", "Stopped $stopped/${targets.size} apps. Free RAM: $before → $after MB (${if (diff >= 0) "+" else ""}$diff MB)"))
        setScales("0")
        log(tr("Đã tắt hiệu ứng hệ thống.", "Animations off."))
    }

    private fun setScales(value: String) {
        SCALES.forEach { sh("settings put global $it $value") }
    }

    private fun animationsOn() = task {
        plan(3)
        setScales("1.0")
        log(tr("Đã bật lại hiệu ứng.", "Animations on."))
    }

    private fun restore() = task {
        plan(8)
        sh("wm size reset")
        setScales("1.0")
        if (maxHz > 60) sh("settings delete system min_refresh_rate && settings delete system peak_refresh_rate")
        EXTRAS.filter { runCatching { sh(it.check, true).contains(it.value) }.getOrDefault(false) }.forEach { sh(it.off) }
        save("frozen", saved("frozen").filter { runCatching { sh("pm enable $it") }.isFailure }.toSet())
        log(tr("Đã khôi phục mặc định.", "Defaults restored."))
    }

    private fun setHz(on: Boolean) = task {
        if (on) {
            sh("settings put system min_refresh_rate $maxHz.0 && settings put system peak_refresh_rate $maxHz.0")
            log(tr("Đã yêu cầu màn hình chạy ${maxHz}Hz.", "Requested ${maxHz}Hz."))
        } else {
            sh("settings delete system min_refresh_rate && settings delete system peak_refresh_rate")
            log(tr("Đã trả tần số quét mặc định.", "Default refresh rate."))
        }
    }

    private fun ping() {
        tvPing.text = tr("Ping: đang đo…", "Ping: testing…")
        Thread {
            val ms = runCatching {
                val p = Runtime.getRuntime().exec(arrayOf("ping", "-c", "4", "-W", "2", "8.8.8.8"))
                val out = p.inputStream.bufferedReader().readText()
                Regex("= [\\d.]+/([\\d.]+)/").find(out)?.groupValues?.get(1)
            }.getOrNull()
            ui.post { tvPing.text = if (ms == null) tr("Ping: không đo được", "Ping: failed") else "Ping: $ms ms" }
        }.start()
    }

    private fun saved(key: String): Set<String> =
        getSharedPreferences("fixlag", Context.MODE_PRIVATE).getStringSet(key, null)?.toSet() ?: emptySet()

    private fun save(key: String, value: Set<String>) {
        getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putStringSet(key, value).apply()
    }

    private fun appName(pkg: String) = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun launchable() = packageManager
        .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName }
        .distinct()
        .filter { it != packageName }
        .sortedBy { appName(it).lowercase() }

    private fun icon(pkg: String) = runCatching {
        packageManager.getApplicationIcon(pkg).also { it.setBounds(0, 0, dp(36), dp(36)) }
    }.getOrNull()

    private fun pickApp(title: String, apps: List<String>, onPick: (String) -> Unit) {
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, apps.map { appName(it) }) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent) as TextView
                row.setCompoundDrawables(icon(apps[position]), null, null, null)
                row.compoundDrawablePadding = dp(12)
                return row
            }
        }
        AlertDialog.Builder(this).setTitle(title).setAdapter(adapter) { _, i -> onPick(apps[i]) }.show()
    }

    private fun addGame() {
        pickApp(tr("Chọn game", "Choose a game"), launchable()) { pkg ->
            save("games", saved("games") + pkg)
            renderGames()
        }
    }

    private fun level(pkg: String) = getSharedPreferences("fixlag", Context.MODE_PRIVATE).getInt("gfx:$pkg", 2)

    private fun renderGames() {
        gameBox.removeAllViews()
        for (pkg in saved("games")) {
            val launch = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            val tag = arrayOf(" [70%]", " [50%]", "")[level(pkg)]
            val item = button(gameBox, "${appName(pkg)}$tag") { playGame(pkg, launch) }
            item.setCompoundDrawables(icon(pkg), null, null, null)
            item.compoundDrawablePadding = dp(12)
            item.setOnLongClickListener {
                gameMenu(pkg)
                true
            }
        }
    }

    private fun freezeDialog() {
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            return
        }
        val frozen = saved("frozen")
        val userApps = launchable().filter {
            (packageManager.getApplicationInfo(it, 0).flags and ApplicationInfo.FLAG_SYSTEM) == 0
        }
        val apps = (userApps + frozen).distinct() - (protectedApps() - GAMES)
        val checked = BooleanArray(apps.size) { apps[it] in frozen }
        AlertDialog.Builder(this).setTitle(tr("Đánh dấu = đóng băng", "Checked = frozen"))
            .setMultiChoiceItems(apps.map { appName(it) }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton(tr("Áp dụng", "Apply")) { _, _ ->
                task {
                    apps.forEachIndexed { i, pkg ->
                        if (checked[i] != (pkg in saved("frozen"))) {
                            sh(if (checked[i]) "pm disable-user --user 0 $pkg" else "pm enable $pkg")
                            save("frozen", if (checked[i]) saved("frozen") + pkg else saved("frozen") - pkg)
                        }
                    }
                    log(tr("Đang đóng băng ${saved("frozen").size} app.", "${saved("frozen").size} apps frozen."))
                }
            }
            .setNegativeButton(tr("Huỷ", "Cancel"), null).show()
    }

    private fun safeMode() = task(true) {
        plan(12 + saved("frozen").size + saved("games").size * 2)
        var failed = 0
        fun exec(cmd: String) {
            runCatching { sh(cmd) }.onFailure { failed++ }
        }
        exec("wm size reset")
        SCALES.forEach { exec("settings put global $it 1.0") }
        exec("settings put secure multi_press_timeout 300")
        exec("settings put system pointer_speed 0")
        prefs().edit().putBoolean("combo", false).apply()
        exec("settings delete global cached_apps_freezer")
        prefs().edit().putString("buffLevel", "NONE").apply()
        exec("settings delete system min_refresh_rate")
        exec("settings delete system peak_refresh_rate")
        EXTRAS.forEach { exec(it.off) }
        saved("frozen").forEach { exec("pm enable $it") }
        save("frozen", emptySet())
        val editor = getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit()
        saved("games").forEach {
            if (Build.VERSION.SDK_INT >= 31) {
                exec("cmd game mode standard $it")
                exec("device_config delete game_overlay $it")
            }
            editor.putInt("gfx:$it", 2)
        }
        editor.putBoolean("inGame", false).apply()
        val dpi = runCatching { sh("wm density", true) }.getOrDefault("")
        log(tr("🛡 Đã đưa các thiết lập của app về an toàn.", "🛡 App settings restored to safe.") +
            if (failed > 0) tr(" $failed lệnh không chạy được.", " $failed commands failed.") else "")
        if (dpi.contains("Override")) ui.post { askDpi(dpi) }
    }

    private fun askDpi(info: String) {
        AlertDialog.Builder(this)
            .setTitle(tr("DPI đang khác mặc định", "DPI differs from default"))
            .setMessage(info)
            .setPositiveButton(tr("Đưa về mặc định", "Reset to default")) { _, _ ->
                task {
                    sh("wm density reset")
                    log(tr("Đã trả DPI mặc định.", "DPI reset."))
                }
            }
            .setNegativeButton(tr("Giữ nguyên", "Keep"), null).show()
    }

    private fun toast(message: String) {
        ui.post { Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show() }
    }

    private fun saveBuff(on: Boolean) {
        getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putBoolean("buff", on).apply()
    }

    private fun switchCard(parent: LinearLayout, title: String, action: (Boolean) -> Unit): Switch {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(RED, CARD)
            setPadding(dp(14), dp(6), dp(14), dp(6))
        }
        val name = TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        val sw = Switch(this).also {
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            it.thumbTintList = ColorStateList(states, intArrayOf(RED, Color.LTGRAY))
            it.trackTintList = ColorStateList(states, intArrayOf(RED, Color.GRAY))
            it.setOnCheckedChangeListener { _, on -> if (!syncing) action(on) }
        }
        row.addView(sw)
        val params = LinearLayout.LayoutParams(-1, -2)
        params.setMargins(0, dp(6), 0, dp(6))
        parent.addView(row, params)
        return sw
    }

    private fun saveFlag(key: String, on: Boolean) {
        getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putBoolean(key, on).apply()
    }

    private fun displayNow(): Triple<Int, Int, Int>? {
        val size = sh("wm size", true)
        val density = sh("wm density", true)
        val s = Regex("Override size:\\s*(\\d+)x(\\d+)").find(size)
            ?: Regex("Physical size:\\s*(\\d+)x(\\d+)").find(size) ?: return null
        val d = Regex("Override density:\\s*(\\d+)").find(density)
            ?: Regex("Physical density:\\s*(\\d+)").find(density) ?: return null
        return Triple(s.groupValues[1].toInt(), s.groupValues[2].toInt(), d.groupValues[1].toInt())
    }

    private fun physicalDisplay(): Triple<Int, Int, Int>? {
        val size = sh("wm size", true)
        val density = sh("wm density", true)
        val s = Regex("Physical size:\\s*(\\d+)x(\\d+)").find(size) ?: return null
        val d = Regex("Physical density:\\s*(\\d+)").find(density) ?: return null
        return Triple(s.groupValues[1].toInt(), s.groupValues[2].toInt(), d.groupValues[1].toInt())
    }

    private fun targetOf(level: BuffLevel, phys: Triple<Int, Int, Int>) = Triple(
        (phys.first * level.scale).toInt() / 2 * 2,
        (phys.second * level.scale).toInt() / 2 * 2,
        (phys.third * level.scale).toInt()
    )

    private fun currentLevel(): String {
        val d = runCatching { displayNow() }.getOrNull() ?: return "NONE"
        val phys = runCatching { physicalDisplay() }.getOrNull() ?: return "NONE"
        return BUFF_LEVELS.firstOrNull { targetOf(it, phys) == d }?.key ?: "NONE"
    }

    private fun setBuffUi(level: String) {
        buffBtns.forEachIndexed { i, b ->
            val lv = BUFF_LEVELS[i]
            val active = lv.key == level
            b.background = box(
                if (active) lv.color else Color.DKGRAY,
                if (active) Color.argb(60, Color.red(lv.color), Color.green(lv.color), Color.blue(lv.color)) else CARD
            )
            b.setTextColor(if (active) lv.color else Color.LTGRAY)
        }
    }

    private fun setBuff(key: String) = task {
        val level = BUFF_LEVELS.firstOrNull { it.key == key }
        if (level == null || currentLevel() == key) {
            plan(12)
            sh("wm size reset")
            sh("wm density reset")
            sh("settings put system pointer_speed 0")
            sh("settings put secure long_press_timeout 400")
            sh("settings put secure multi_press_timeout 300")
            SCALES.forEach { sh("settings put global $it 1") }
            runCatching { sh("settings delete system min_refresh_rate") }
            runCatching { sh("settings delete system peak_refresh_rate") }
            runCatching { sh("cmd power set-fixed-performance-mode-enabled false") }
            runCatching { sh("settings delete global cached_apps_freezer") }
            prefs().edit().putString("buffLevel", "NONE").apply()
            toast(tr("Đã tắt Buff Màn (Khôi phục mặc định)", "Buff Screen off (defaults restored)"))
            return@task
        }
        plan(15)
        val phys = physicalDisplay() ?: error("Không đọc được thông số màn hình")
        val target = targetOf(level, phys)
        // Virtual Canvas: đổi kích thước, đợi 300ms và kiểm tra rồi mới đổi DPI
        sh("wm size ${target.first}x${target.second}")
        var applied = false
        repeat(6) {
            if (!applied) {
                Thread.sleep(300)
                val now = displayNow()
                applied = now != null && now.first == target.first && now.second == target.second
            }
        }
        if (!applied) {
            sh("wm size reset")
            prefs().edit().putString("buffLevel", "NONE").apply()
            toast(tr("Thiết bị không hỗ trợ độ phân giải này", "This device does not support this resolution"))
            return@task
        }
        sh("wm density ${target.third}")
        // Gói cảm ứng
        runCatching { sh("settings put system pointer_speed 1") }
        runCatching {
            // không tắt TalkBack nếu người dùng đang dùng
            if (sh("settings get secure touch_exploration_enabled", true) != "1") sh("settings put secure touch_exploration_enabled 0")
        }
        runCatching { sh("settings put secure long_press_timeout 85") }
        runCatching { sh("settings put secure multi_press_timeout 100") }
        // Hiệu ứng và tần số quét
        SCALES.forEach { sh("settings put global $it 0") }
        if (maxHz > 60) {
            runCatching { sh("settings put system min_refresh_rate $maxHz.0") }
            runCatching { sh("settings put system peak_refresh_rate $maxHz.0") }
        }
        // Dọn RAM và biên dịch game
        runCatching { sh("am kill-all") }
        runCatching { sh("pm trim-caches 999G") }
        runCatching { sh("settings put global cached_apps_freezer enabled") }
        runCatching { sh("cmd power set-fixed-performance-mode-enabled true") }
            .onFailure { log(tr("Máy không hỗ trợ chế độ hiệu suất cố định.", "Fixed performance mode not supported.")) }
        term("$ cmd package compile -m speed (Free Fire)")
        Thread {
            listOf("com.dts.freefireth", "com.dts.freefiremax").forEach {
                runCatching { sh("cmd package compile -m speed -f $it", true) }
            }
        }.start()
        prefs().edit().putString("buffLevel", key).apply()
        toast(tr("Đã bật Buff Màn All-in-One (${level.label} • ${target.first}x${target.second})", "Buff Screen All-in-One on (${level.label} • ${target.first}x${target.second})"))
    }

    private fun combo(on: Boolean) = task {
        if (!on) {
            plan(9)
            sh("settings put system pointer_speed 0")
            sh("settings put secure long_press_timeout 400")
            sh("settings put secure multi_press_timeout 300")
            SCALES.forEach { sh("settings put global $it 1") }
            runCatching { sh("settings delete system min_refresh_rate") }
            runCatching { sh("settings delete system peak_refresh_rate") }
            runCatching { sh("cmd power set-fixed-performance-mode-enabled false") }
            runCatching { sh("settings delete global cached_apps_freezer") }
            prefs().edit().putBoolean("combo", false).apply()
            toast(tr("Đã tắt (Khôi phục mặc định)", "Off (defaults restored)"))
            return@task
        }
        plan(15)
        sh("settings put system pointer_speed 2")
        runCatching {
            // không tắt TalkBack nếu người dùng đang dùng
            if (sh("settings get secure touch_exploration_enabled", true) != "1") sh("settings put secure touch_exploration_enabled 0")
        }
        sh("settings put secure long_press_timeout 100")
        sh("settings put secure multi_press_timeout 120")
        SCALES.forEach { sh("settings put global $it 0.65") }
        if (maxHz > 60) {
            runCatching { sh("settings put system min_refresh_rate $maxHz.0") }
            runCatching { sh("settings put system peak_refresh_rate $maxHz.0") }
        }
        runCatching { sh("am kill-all") }
        runCatching { sh("pm trim-caches 999G") }
        runCatching { sh("settings put global cached_apps_freezer enabled") }
        runCatching { sh("cmd power set-fixed-performance-mode-enabled true") }
            .onFailure { log(tr("Máy không hỗ trợ chế độ hiệu suất cố định.", "Fixed performance mode not supported.")) }
        term("$ cmd package compile -m speed (Free Fire)")
        Thread {
            listOf("com.dts.freefireth", "com.dts.freefiremax").forEach {
                runCatching { sh("cmd package compile -m speed -f $it", true) }
            }
        }.start()
        prefs().edit().putBoolean("combo", true).apply()
        toast(tr("Đã kích hoạt: Cảm ứng nhanh • Mượt (hiệu ứng 0.65x)", "Activated: Fast touch • Smooth (0.65x animations)"))
    }

    private fun aim(on: Boolean) = task {
        val commands = if (on) {
            listOf(
                "settings put system pointer_speed 7",
                "settings put secure long_press_timeout 200",
                "settings put secure multi_press_timeout 200"
            )
        } else {
            listOf(
                "settings put system pointer_speed 0",
                "settings put secure long_press_timeout 400",
                "settings put secure multi_press_timeout 300"
            )
        }
        plan(commands.size)
        var skipped = 0
        commands.forEach { runCatching { sh(it) }.onFailure { skipped++ } }
        if (skipped > 0) log(tr("Bỏ qua $skipped lệnh máy không hỗ trợ.", "Skipped $skipped unsupported commands."))
        saveFlag("aim", on)
        toast(if (on) tr("Đã bật Nhẹ Tâm • Giảm trễ cảm ứng", "Light Aim • Touch delay reduced")
            else tr("Đã tắt Nhẹ Tâm (Khôi phục mặc định)", "Light Aim off (defaults restored)"))
    }

    private fun gameMode(on: Boolean) = task {
        plan(GAME_MODE.size)
        var done = 0
        GAME_MODE.forEach { i ->
            val e = EXTRAS[i]
            runCatching { sh(if (on) e.on else e.off) }
                .onSuccess { done++ }
                .onFailure { log(tr(e.title, e.en) + tr(": máy không cho phép", ": not allowed")) }
        }
        log(tr("Chế độ chơi game", "Game mode") + ": $done/${GAME_MODE.size} " + if (on) tr("đã bật", "on") else tr("đã tắt", "off"))
    }

    private fun applyGfx(pkg: String, l: Int, stop: Boolean) {
        if (l == 2) {
            sh("cmd game mode standard $pkg && device_config delete game_overlay $pkg")
        } else {
            val factor = if (l == 0) "0.7" else "0.5"
            sh("device_config put game_overlay $pkg mode=2,downscaleFactor=$factor && cmd game mode performance $pkg")
        }
        if (stop) sh("am force-stop $pkg")
    }

    private fun playGame(pkg: String, launch: Intent) {
        val l = if (Build.VERSION.SDK_INT >= 31) level(pkg) else 2
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku nên chưa tối ưu.", "No Shizuku permission, not optimized."))
            startActivity(launch)
            return
        }
        if (busy) {
            startActivity(launch)
            return
        }
        getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putBoolean("inGame", true).apply()
        task {
            plan(GAME_MODE.size + (if (maxHz > 60) 1 else 0) + (if (l != 2) 2 else 0))
            GAME_MODE.forEach { runCatching { sh(EXTRAS[it].on) } }
            if (maxHz > 60) {
                runCatching { sh("settings put system min_refresh_rate $maxHz.0 && settings put system peak_refresh_rate $maxHz.0") }
            }
            if (l != 2) {
                runCatching { applyGfx(pkg, l, true) }.onFailure { log(tr("Máy chưa hạ được đồ họa game này.", "Could not lower this game's graphics.")) }
            }
            ui.post { startActivity(launch) }
        }
    }

    private fun endGame() {
        val prefs = getSharedPreferences("fixlag", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("inGame", false) || !granted() || busy) return
        prefs.edit().putBoolean("inGame", false).apply()
        task {
            GAME_MODE.forEach { runCatching { sh(EXTRAS[it].off) } }
            if (maxHz > 60) {
                runCatching { sh("settings delete system min_refresh_rate && settings delete system peak_refresh_rate") }
            }
            log(tr("Đã thoát chế độ chơi game.", "Game mode ended."))
        }
    }

    private fun gameMenu(pkg: String) {
        val items = arrayOf(
            tr("Đồ họa thấp 70%", "Low graphics 70%"),
            tr("Đồ họa rất thấp 50%", "Very low graphics 50%"),
            tr("Đồ họa mặc định", "Default graphics"),
            tr("Xoá khỏi danh sách", "Remove from list")
        )
        AlertDialog.Builder(this).setTitle(appName(pkg)).setItems(items) { _, i ->
            if (i == 3) {
                save("games", saved("games") - pkg)
                renderGames()
            } else if (Build.VERSION.SDK_INT < 31) {
                log(tr("Cần Android 12 trở lên để hạ đồ họa riêng từng game.", "Per-game graphics need Android 12 or newer."))
            } else {
                getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putInt("gfx:$pkg", i).apply()
                renderGames()
                if (i == 2 && granted()) task { applyGfx(pkg, 2, false) }
                log(appName(pkg) + ": " + items[i] + tr(". Áp dụng mỗi lần mở game từ đây.", ". Applied whenever you open it here."))
            }
        }.show()
    }

    private fun compileDialog() {
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            return
        }
        pickApp(tr("Chọn game", "Choose a game"), launchable()) { pkg ->
            log(tr("Đang biên dịch ${appName(pkg)} chạy ngầm (1-5 phút), vẫn dùng app bình thường.", "Compiling ${appName(pkg)} in background (1-5 min), app stays usable."))
            term("$ cmd package compile -m speed -f $pkg")
            Thread {
                val out = runCatching { sh("cmd package compile -m speed -f $pkg", true) }
                    .getOrElse { it.cause?.message ?: it.message ?: "error" }
                log("${appName(pkg)}: $out")
            }.start()
        }
    }

    private fun timerDialog() {
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            return
        }
        val minutes = intArrayOf(15, 30, 60)
        pickApp(tr("Chọn ứng dụng", "Choose an app"), launchable() - (protectedApps() - GAMES)) { pkg ->
            AlertDialog.Builder(this).setTitle(tr("Tự tắt sau", "Close after"))
                .setItems(arrayOf(tr("15 phút", "15 minutes"), tr("30 phút", "30 minutes"), tr("60 phút", "60 minutes"))) { _, m ->
                    task {
                        sh("nohup sh -c 'sleep ${minutes[m] * 60}; am force-stop $pkg' >/dev/null 2>&1 &")
                        log(tr("Sẽ tắt ${appName(pkg)} sau ${minutes[m]} phút.", "${appName(pkg)} closes in ${minutes[m]} minutes."))
                    }
                }.show()
        }
    }

    private fun open(action: String) {
        runCatching { startActivity(Intent(action)) }.onFailure { log(tr("Máy không có trang cài đặt này.", "Settings page not available.")) }
    }

    private fun button(parent: LinearLayout, title: String, action: () -> Unit) = Button(this).also {
        it.text = title
        it.isAllCaps = false
        it.setTextColor(Color.WHITE)
        it.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFFC2123A.toInt(), 0xFF7A1FFF.toInt())).apply { cornerRadius = dp(14).toFloat() }
        it.setOnClickListener { action() }
        val params = LinearLayout.LayoutParams(-1, -2)
        params.setMargins(0, dp(4), 0, dp(4))
        parent.addView(it, params)
    }

    // ---------- Giao diện ----------
    // Công tắc luôn phản ánh trạng thái thật của máy
    private fun refresh() {
        if (isDestroyed) return
        val installed = try {
            packageManager.getPackageInfo(SHIZUKU, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
        val ok = granted()
        mark(rowBinder, alive(), tr("Dịch vụ Shizuku", "Shizuku service"), tr("ĐANG CHẠY", "RUNNING"), tr("CHƯA CHẠY", "STOPPED"))
        mark(rowApp, installed, tr("Ứng dụng Shizuku", "Shizuku app"), tr("ĐÃ CÀI", "INSTALLED"), tr("CHƯA CÀI", "MISSING"))
        tvShz.text = if (ok) "● Shizuku: Connected" else "● " + tr("Chưa chạy", "Not running")
        tvShz.setTextColor(if (ok) GREEN else RED)
        mark(rowPerm, ok, tr("Quyền Shell ADB", "ADB shell permission"), tr("ĐÃ CẤP", "GRANTED"), tr("CHƯA CẤP", "NOT GRANTED"))
        if (busy) return
        val quick = SCALES.all { Settings.Global.getFloat(contentResolver, it, 1f) == 0.5f }
        val boosted = SCALES.all { Settings.Global.getFloat(contentResolver, it, 1f) == 0f }
        io.execute {
            val comboOn = ok && runCatching {
                sh("settings get secure long_press_timeout", true) == "100" && sh("settings get system pointer_speed", true) == "2"
            }.getOrDefault(false)
            val aimOn = ok && runCatching {
                sh("settings get secure long_press_timeout", true) == "200" && sh("settings get system pointer_speed", true) == "7"
            }.getOrDefault(false)
            val buffLevel = if (ok) currentLevel() else (prefs().getString("buffLevel", "NONE") ?: "NONE")
            val fast = ok && maxHz > 60 && runCatching {
                (sh("settings get system min_refresh_rate", true).toFloatOrNull() ?: 0f) > 60f
            }.getOrDefault(false)
            val states = EXTRAS.map { ok && runCatching { sh(it.check, true).contains(it.value) }.getOrDefault(false) }
            ui.post {
                if (!busy) {
                    syncing = true
                    swBoost.isChecked = boosted
                    swFast.isChecked = quick
                    setBuffUi(buffLevel)
                    swCombo.isChecked = if (ok) comboOn else prefs().getBoolean("combo", false)
                    swCross.isChecked = crossRunning()
                    swAim.isChecked = if (ok) aimOn else getSharedPreferences("fixlag", Context.MODE_PRIVATE).getBoolean("aim", false)
                    swHz?.isChecked = fast
                    extraSwitches.forEachIndexed { i, sw -> sw.isChecked = states[i] }
                    swDnsCell.isChecked = states[1]
                    swGame.isChecked = GAME_MODE.count { states[it] } >= 3
                    swRestore.isChecked = false
                    syncing = false
                }
            }
        }
    }

    private fun mark(view: TextView, ok: Boolean, name: String, yes: String, no: String) {
        view.text = "${if (ok) "✔" else "⚠"} $name: ${if (ok) yes else no}"
        view.setTextColor(if (ok) GREEN else ORANGE)
    }

    private fun enable(on: Boolean) {
        buffBtns.forEach { it.isEnabled = on }
        (listOfNotNull(swGame, swFast, swAim, swCombo, swDnsCell, swBoost, swRestore, swHz) + extraSwitches).forEach { it.isEnabled = on }
    }

    private fun log(message: String) {
        term("» $message")
    }

    private fun term(line: String) {
        logText = (logText + line + "\n").lines().takeLast(16).joinToString("\n")
        ui.post { tvLog.text = logText }
    }

    private fun pct(value: Int) {
        ui.post {
            bar.progress = value
            tvPct.text = "$value%"
        }
    }

    private fun plan(total: Int) {
        planned = total
        doneSteps = 0
        pct(0)
    }

    private fun step(ok: Boolean, ms: Long) {
        doneSteps++
        term("  " + (if (ok) "✓ " else "✗ ") + ms + "ms")
        pct(minOf(99, doneSteps * 100 / planned))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(stroke: Int, fill: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(16).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun label(parent: LinearLayout, value: String, size: Float = 14f, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).also {
            it.text = value
            it.textSize = size
            it.setTextColor(color)
            if (bold) it.typeface = Typeface.DEFAULT_BOLD
            it.setPadding(0, dp(3), 0, dp(3))
            parent.addView(it)
        }

    private fun card(parent: LinearLayout, stroke: Int) = LinearLayout(this).also {
        it.orientation = LinearLayout.VERTICAL
        it.background = box(stroke, CARD)
        it.setPadding(dp(12), dp(10), dp(12), dp(10))
        val params = LinearLayout.LayoutParams(-1, -2)
        params.setMargins(0, dp(8), 0, dp(8))
        parent.addView(it, params)
    }

    private fun toggle(parent: LinearLayout, title: String, action: (Boolean) -> Unit) = Switch(this).also {
        it.text = title
        it.textSize = 16f
        it.setTextColor(Color.WHITE)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        it.thumbTintList = ColorStateList(states, intArrayOf(RED, Color.LTGRAY))
        it.trackTintList = ColorStateList(states, intArrayOf(RED, Color.GRAY))
        it.setPadding(0, dp(12), 0, dp(12))
        it.setOnCheckedChangeListener { _, on -> if (!syncing) action(on) }
        parent.addView(it, LinearLayout.LayoutParams(-1, -2))
    }

    private class Ring(context: Context) : View(context) {
        var percent = 0
            set(value) {
                field = value
                invalidate()
            }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val s = width * 0.1f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = s
            paint.color = Color.DKGRAY
            canvas.drawArc(s, s, width - s, height - s, 0f, 360f, false, paint)
            paint.color = RED
            canvas.drawArc(s, s, width - s, height - s, -90f, percent * 3.6f, false, paint)
            paint.style = Paint.Style.FILL
            paint.textSize = width * 0.24f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("$percent%", width / 2f, height / 2f + paint.textSize / 3, paint)
        }
    }
}


private fun cPrefs(c: Context) = c.getSharedPreferences("crosshair", Context.MODE_PRIVATE)

private fun shizukuProcess(cmd: String): Process {
    val method = Shizuku::class.java.getDeclaredMethod(
        "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
    )
    method.isAccessible = true
    return method.invoke(null, arrayOf("sh", "-c", "exec 2>&1; $cmd"), null, null) as Process
}

private class CrosshairView(context: Context) : View(context) {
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
        val th = 2f + r * 0.2f * thickPct / 100f
        val f = bright / 100f
        p.color = Color.argb(alphaPct * 255 / 100, (Color.red(color) * f).toInt(), (Color.green(color) * f).toInt(), (Color.blue(color) * f).toInt())
        p.strokeWidth = th
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.pathEffect = null
        val gap = r * 0.3f
        when (type) {
            0 -> {
                line(c, cx - r, cy, cx - gap, cy)
                line(c, cx + gap, cy, cx + r, cy)
                line(c, cx, cy - r, cx, cy - gap)
                line(c, cx, cy + gap, cx, cy + r)
            }
            1 -> {
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, th + r * 0.08f, p)
            }
            2 -> {
                c.drawCircle(cx, cy, r * 0.8f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, th * 0.8f, p)
            }
            3 -> {
                for (a in listOf(270.0, 30.0, 150.0)) {
                    val x = Math.cos(Math.toRadians(a)).toFloat()
                    val y = Math.sin(Math.toRadians(a)).toFloat()
                    line(c, cx + gap * x, cy + gap * y, cx + r * x, cy + r * y)
                }
            }
            4 -> {
                c.drawCircle(cx, cy, r * 0.6f, p)
                line(c, cx - r, cy, cx - r * 0.3f, cy)
                line(c, cx + r * 0.3f, cy, cx + r, cy)
                line(c, cx, cy - r, cx, cy - r * 0.3f)
                line(c, cx, cy + r * 0.3f, cx, cy + r)
            }
            5 -> {
                val d = r * 0.7f
                val g = gap * 0.7f
                line(c, cx - g, cy - g, cx - d, cy - d)
                line(c, cx + g, cy - g, cx + d, cy - d)
                line(c, cx - g, cy + g, cx - d, cy + d)
                line(c, cx + g, cy + g, cx + d, cy + d)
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
                c.drawCircle(cx, cy, r * 0.8f, p)
                p.pathEffect = null
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, th * 0.8f, p)
            }
            8 -> {
                val a = th * 1.2f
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
                p.style = Paint.Style.FILL
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    c.drawCircle(cx + r * 0.7f * Math.cos(ang).toFloat(), cy + r * 0.7f * Math.sin(ang).toFloat(), th * 1.1f, p)
                }
                c.drawCircle(cx, cy, th, p)
            }
        }
    }
}

class CrosshairService : Service() {
    companion object {
        const val ACTION_MENU = "com.fixlag.shizuku.MENU"
        const val ACTION_STOP = "com.fixlag.shizuku.STOP"
    }

    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var cross: CrosshairView? = null
    private var crossParams: WindowManager.LayoutParams? = null
    private var menu: View? = null
    private var handle: View? = null
    @Volatile private var stopping = false
    private var reader: Process? = null
    @Volatile private var fingers = 0
    private val taps = ArrayList<Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        runCatching { goForeground() }
        if (cross == null && !showCross()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (cPrefs(this).getBoolean("handle", true)) showHandle()
        if (reader == null) watchTouches()
        if (intent?.action == ACTION_MENU) showMenu()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopping = true
        hideHandle()
        hideMenu()
        cross?.let { runCatching { wm.removeView(it) } }
        cross = null
        runCatching { reader?.destroy() }
        reader = null
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun goForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("cross", "Tâm súng ảo", NotificationManager.IMPORTANCE_LOW))
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getService(this, 1, Intent(this, CrosshairService::class.java).setAction(ACTION_MENU), flags)
        val stop = PendingIntent.getService(this, 2, Intent(this, CrosshairService::class.java).setAction(ACTION_STOP), flags)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "cross") else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Tâm súng ảo đang bật")
            .setContentText("Chạm 3 ngón 3 lần hoặc bấm nút ⚙ để mở menu")
            .addAction(android.R.drawable.ic_menu_edit, "Mở menu", open)
            .addAction(android.R.drawable.ic_delete, "Tắt tâm", stop)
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
        if (!Settings.canDrawOverlays(this)) return false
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
            say("Chưa có Shizuku: mở menu bằng nút ⚙ hoặc thông báo")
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
                            handler.post { if (menu == null) showMenu() }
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
            setColor(0x99B026FF.toInt())
            cornerRadius = dp(17).toFloat()
        }
        v.alpha = 0.55f
        v.setOnClickListener { showMenu() }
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

    @Suppress("DEPRECATION")
    private fun showMenu() {
        if (menu != null) return
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        val wide = dm.widthPixels >= dp(520)
        val view = buildMenu(wide)
        val params = overlayParams(minOf((dm.widthPixels * 0.94f).toInt(), dp(780)), (dm.heightPixels * 0.9f).toInt(), true)
        params.gravity = Gravity.CENTER
        try {
            wm.addView(view, params)
            menu = view
        } catch (e: Exception) {
        }
    }

    private fun hideMenu() {
        menu?.let { runCatching { wm.removeView(it) } }
        menu = null
    }

    private fun text(s: String, size: Float, color: Int, bold: Boolean) = TextView(this).also {
        it.text = s
        it.textSize = size
        it.setTextColor(color)
        if (bold) it.typeface = Typeface.DEFAULT_BOLD
        it.setPadding(0, dp(4), 0, dp(2))
    }

    private fun tileBg(active: Boolean) = GradientDrawable().apply {
        setColor(if (active) 0x55B026FF else 0xFF22112E.toInt())
        cornerRadius = dp(10).toFloat()
        setStroke(dp(if (active) 2 else 1), if (active) 0xFFB026FF.toInt() else 0xFF4A2A66.toInt())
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

    private fun buildMenu(wide: Boolean): View {
        val p = cPrefs(this)
        val accent = 0xFFB026FF.toInt()
        val title = 0xFFD9A8FF.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val scroll = ScrollView(this).apply {
            background = GradientDrawable().apply {
                setColor(0xEE140A1C.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(2), accent)
            }
            addView(root)
        }
        val preview = CrosshairView(this)
        preview.load(p)
        preview.setBackgroundColor(0xFF0B0510.toInt())
        fun update() {
            cross?.load(p)
            preview.load(p)
        }

        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(text("⌖ CÀI ĐẶT TÂM SÚNG", 17f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(menuButton("HIDE / THU NHỎ") { hideMenu() })
        root.addView(head)

        val body = LinearLayout(this).apply { orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (column in listOf(left, right)) {
            val lp = if (wide) LinearLayout.LayoutParams(0, -2, 1f) else LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(dp(4), 0, dp(4), 0)
            body.addView(column, lp)
        }
        root.addView(body)

        left.addView(text("KIỂU TÂM SÚNG", 13f, title, true))
        val names = listOf("CƠ BẢN", "TÂM CHẤM", "VÒNG TRÒN", "CHỮ T", "TÁC CHIẾN", "CHỮ X", "QUÂN SỰ", "SHOTGUN", "RỖNG", "ĐẶC BIỆT")
        val tiles = ArrayList<LinearLayout>()
        fun mark() {
            tiles.forEachIndexed { i, t -> t.background = tileBg(p.getInt("type", 1) == i) }
        }
        for (start in 0 until 10 step 5) {
            val row = LinearLayout(this)
            for (i in start until start + 5) {
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(2), dp(6), dp(2), dp(6))
                }
                val mini = CrosshairView(this)
                mini.type = i
                mini.color = accent
                mini.sizePct = 70
                mini.thickPct = 30
                tile.addView(mini, LinearLayout.LayoutParams(dp(38), dp(38)))
                tile.addView(text(names[i], 9f, Color.LTGRAY, false))
                tile.setOnClickListener {
                    p.edit().putInt("type", i).apply()
                    mark()
                    update()
                }
                tiles.add(tile)
                val lp = LinearLayout.LayoutParams(0, -2, 1f)
                lp.setMargins(dp(2), dp(3), dp(2), dp(3))
                row.addView(tile, lp)
            }
            left.addView(row)
        }
        mark()
        left.addView(text("ĐIỀU CHỈNH KÍCH THƯỚC & ĐỘ DÀY", 13f, title, true))
        slider(left, "KÍCH THƯỚC TÂM", "size", 24, true) { update() }
        slider(left, "ĐỘ DÀY VIỀN", "thick", 30, true) { update() }

        right.addView(text("MÀU SẮC TÂM SÚNG", 13f, title, true))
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
        right.addView(swatches)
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
        right.addView(hue)
        slider(right, "ĐỘ MỜ", "alpha", 100, false) { update() }
        slider(right, "ĐỘ SÁNG", "bright", 100, false) { update() }

        right.addView(text("DI CHUYỂN TÂM", 13f, title, true))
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
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(text("XEM TRƯỚC", 11f, title, true))
        box.addView(preview, LinearLayout.LayoutParams(dp(100), dp(100)))
        val boxParams = LinearLayout.LayoutParams(-2, -2)
        boxParams.setMargins(dp(8), dp(4), dp(8), dp(4))
        moveRow.addView(box, boxParams)
        moveRow.addView(lock)
        right.addView(moveRow)
        val handleSwitch = Switch(this)
        handleSwitch.text = "⚙ NÚT MENU NHỎ (cạnh trái)"
        handleSwitch.setTextColor(Color.WHITE)
        handleSwitch.isChecked = p.getBoolean("handle", true)
        handleSwitch.setOnCheckedChangeListener { _, on ->
            p.edit().putBoolean("handle", on).apply()
            if (on) showHandle() else hideHandle()
        }
        right.addView(handleSwitch)

        val close = menuButton("HIDE • Đóng menu (chạm 3 ngón 3 lần để mở lại)") { hideMenu() }
        root.addView(close)
        return scroll
    }
}
