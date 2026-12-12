package com.fixlag.shizuku

import android.accounts.AccountManager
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
private val BG = Color.rgb(14, 14, 18)
private val CARD = Color.rgb(28, 24, 30)
private val RED = Color.rgb(235, 55, 50)
private val GREEN = Color.rgb(50, 200, 100)
private val ORANGE = Color.rgb(255, 120, 50)
private val GOLD = Color.rgb(255, 205, 60)
private val CYAN = Color.rgb(0, 229, 255)
private val PURPLE = Color.rgb(176, 75, 255)
private val BLUE = Color.rgb(61, 139, 255)
private val FIXED_APPS = listOf(
    Triple("TikTok", listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically"), false),
    Triple("Free Fire", listOf("com.dts.freefireth"), true),
    Triple("FREE FIRE VN", listOf("com.dts.freefirevn", "com.dts.freefireth"), true),
    Triple("FREE FIRE MAX", listOf("com.dts.freefiremax"), true)
)

private class GridBg : android.graphics.drawable.Drawable() {
    private val p = Paint().apply {
        color = 0x2200E5FF
        strokeWidth = 2f
    }

    override fun draw(c: Canvas) {
        c.drawColor(0xFF0A0A12.toInt())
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

    private fun buildHeader() {
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(6))
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        label(left, "🛡 TANHOISTORE VIP v2.0", 16f, GOLD, true)
        tvAdmin = label(left, "Admin: KuroVex", 14f, Color.WHITE, true)
        header.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tvShz = chip(right, "", GREEN, CARD) { connect() }
        chip(right, "💬 Zalo Admin", BLUE, Color.rgb(0, 104, 255)) { openZalo() }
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

    private fun cell(parent: LinearLayout, color: Int, title: String, desc: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(color, CARD)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        label(c, title, 14f, color, true)
        label(c, desc, 12f, Color.LTGRAY)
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

        val row1 = LinearLayout(this)
        val row2 = LinearLayout(this)
        tab.addView(row1)
        tab.addView(row2)
        val on = tr("Bật", "On")
        val c1 = cell(row1, CYAN, "BUFF MÀN", tr("Độ phân giải & DPI", "Resolution & DPI"))
        swBuff = toggle(c1, on) { v -> buff(v) }
        val c2 = cell(row1, PURPLE, tr("CHẾ ĐỘ CHƠI GAME", "GAME MODE"), tr("Khởi chạy game mượt mà", "Launch games smoothly"))
        button(c2, tr("CHƠI NGAY", "PLAY NOW")) { showTab(1) }
        val c3 = cell(row2, BLUE, tr("TỐI ƯU HỆ THỐNG", "OPTIMIZE SYSTEM"), tr("Dọn RAM & giảm giật lag", "Free RAM, less lag"))
        swBoost = toggle(c3, on) { v -> optimize(v) }
        val c4 = cell(row2, ORANGE, tr("GIẢM PING / DNS", "LOWER PING / DNS"), tr("Ổn định mạng khi chơi", "Steadier network"))
        swDnsCell = toggle(c4, on) { v -> runExtra(1, v) }

        button(tab, tr("⚡ KÍCH HOẠT FIX LAG • KẾT NỐI SHIZUKU", "⚡ ACTIVATE FIX LAG • CONNECT SHIZUKU")) { connect() }.also {
            it.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, CYAN))
                .apply { cornerRadius = dp(16).toFloat() }
            it.setTextColor(Color.BLACK)
        }
        label(tab, "VIP v2.0 ACTIVE", 12f, GOLD, true).gravity = Gravity.CENTER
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
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF8E1B4C.toInt(), 0xFFE5432F.toInt()))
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
        label(terminal, "▌TERMINAL // SHIZUKU SHELL v2.0", 13f, GREEN, true)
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

    private fun buildLogin(): LinearLayout {
        val v = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        label(v, "🛡", 56f, GOLD, true).gravity = Gravity.CENTER
        label(v, "TANHOISTORE VIP  v2.0", 22f, GOLD, true).gravity = Gravity.CENTER
        label(v, "✦ Admin: KuroVex • v2.0 ✦", 13f, Color.LTGRAY).gravity = Gravity.CENTER
        val panel = card(v, CYAN)
        val google = Button(this)
        val g = SpannableString("G  " + tr("Tiếp tục với Google", "Continue with Google"))
        g.setSpan(ForegroundColorSpan(Color.rgb(66, 133, 244)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        google.text = g
        google.isAllCaps = false
        google.setTextColor(Color.BLACK)
        google.background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(14).toFloat()
        }
        google.setOnClickListener {
            runCatching {
                startActivityForResult(AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null), 77)
            }.onFailure { toast(tr("Máy không mở được trình chọn tài khoản", "Cannot open the account chooser")) }
        }
        panel.addView(google, LinearLayout.LayoutParams(-1, -2))
        val id = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: Build.MODEL
        label(panel, "HWID: KV2-" + id.take(8).uppercase(), 12f, Color.LTGRAY).gravity = Gravity.CENTER
        button(v, "💬 " + tr("Liên hệ Zalo Admin • Hỗ trợ 24/7", "Contact Zalo Admin • Support 24/7")) { openZalo() }.also {
            it.background = GradientDrawable().apply {
                setColor(Color.rgb(0, 104, 255))
                cornerRadius = dp(24).toFloat()
            }
        }
        label(v, "TanHoiStore VIP v2.0", 12f, Color.GRAY).gravity = Gravity.CENTER
        label(v, tr("Bỏ qua →", "Skip →"), 13f, Color.LTGRAY).apply {
            gravity = Gravity.CENTER
            setOnClickListener {
                prefs().edit().putString("account", "guest").apply()
                showMain()
            }
        }
        return v
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 77 && resultCode == RESULT_OK) {
            val name = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (name != null) {
                prefs().edit().putString("account", name).apply()
                showMain()
            }
        }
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

    private fun buff(on: Boolean) = task {
        plan(2)
        if (!on) {
            sh("wm size reset")
            sh("wm density reset")
            saveFlag("buff", false)
            toast(tr("Đã tắt Buff Màn (Khôi phục mặc định)", "Buff Screen off (defaults restored)"))
            return@task
        }
        sh("wm size 1440x3200")
        var applied = false
        repeat(6) {
            if (!applied) {
                Thread.sleep(300)
                val found = Regex("Override size:\\s*(\\d+)x(\\d+)").find(sh("wm size", true))
                applied = found != null && found.groupValues[1] == "1440" && found.groupValues[2] == "3200"
            }
        }
        if (!applied) {
            sh("wm size reset")
            saveFlag("buff", false)
            toast(tr("Thiết bị không hỗ trợ độ phân giải này", "This device does not support this resolution"))
            return@task
        }
        sh("wm density 548")
        saveFlag("buff", true)
        toast(tr("Đã bật Buff Màn", "Buff Screen on"))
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
        it.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF8E1B4C.toInt(), 0xFFE5432F.toInt())).apply { cornerRadius = dp(14).toFloat() }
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
            val aimOn = ok && runCatching {
                sh("settings get secure long_press_timeout", true) == "200" && sh("settings get system pointer_speed", true) == "7"
            }.getOrDefault(false)
            val buffOn = ok && runCatching { sh("wm size", true).contains("Override size") }.getOrDefault(false)
            val fast = ok && maxHz > 60 && runCatching {
                (sh("settings get system min_refresh_rate", true).toFloatOrNull() ?: 0f) > 60f
            }.getOrDefault(false)
            val states = EXTRAS.map { ok && runCatching { sh(it.check, true).contains(it.value) }.getOrDefault(false) }
            ui.post {
                if (!busy) {
                    syncing = true
                    swBoost.isChecked = boosted
                    swFast.isChecked = quick
                    swBuff.isChecked = if (ok) buffOn else getSharedPreferences("fixlag", Context.MODE_PRIVATE).getBoolean("buff", false)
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
        (listOfNotNull(swGame, swFast, swBuff, swAim, swDnsCell, swBoost, swRestore, swHz) + extraSwitches).forEach { it.isEnabled = on }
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
