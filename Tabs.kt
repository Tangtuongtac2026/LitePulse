package com.tanhoistore.fixlag

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat

// =====================================================================
// Tiện ích dùng chung
// =====================================================================

fun MainActivity.pillButton(text: String, bg: Int, fg: Int, sp: Float = 10.5f): TextView =
    tv(text, sp, fg, true).apply {
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = rect(bg, 10)
        gravity = Gravity.CENTER
    }

/** Công tắc phong cách neon. onChange trả về false = từ chối, công tắc tự gạt lại. */
fun MainActivity.neonSwitch(initial: Boolean, color: Int, onChange: (Boolean) -> Boolean): Switch {
    val s = Switch(this)
    s.isChecked = initial
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    s.thumbTintList = ColorStateList(states, intArrayOf(color, C.DIM))
    s.trackTintList = ColorStateList(states, intArrayOf((color and 0x00FFFFFF) or 0x66000000, 0x33FFFFFF))
    var guard = false
    s.setOnCheckedChangeListener { b, on ->
        if (!guard && !onChange(on)) {
            guard = true
            b.isChecked = !on
            guard = false
        }
    }
    return s
}

fun MainActivity.installed(p: String): Boolean =
    try { packageManager.getApplicationInfo(p, 0); true } catch (_: Throwable) { false }

fun MainActivity.appLabel(p: String): String =
    try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString() } catch (_: Throwable) { p }

fun MainActivity.openSettings(action: String) {
    try { startActivity(Intent(action)) } catch (_: Throwable) {
        try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Throwable) {}
    }
}

/** Hộp thoại chọn app có launcher trên máy (có icon thật). userOnly = ẩn app hệ thống. */
fun MainActivity.pickApp(userOnly: Boolean, onPick: (String) -> Unit) {
    val pm = packageManager
    val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .filter {
            it.activityInfo.packageName != packageName &&
                (!userOnly || (it.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0)
        }
        .distinctBy { it.activityInfo.packageName }
        .sortedBy { it.loadLabel(pm).toString().lowercase() }
    if (apps.isEmpty()) { toast(tr("Không có ứng dụng phù hợp", "No suitable apps")); return }

    val adapter = object : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(position: Int) = apps[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val ri = apps[position]
            val row = hbox(10)
            row.addView(ImageView(this@pickApp).apply { setImageDrawable(ri.loadIcon(pm)) }, lp(dp(36), dp(36)))
            row.addView(tv(ri.loadLabel(pm).toString(), 14f, C.TEXT), lp(WRAP, WRAP, l = 12))
            return row
        }
    }
    AlertDialog.Builder(this)
        .setTitle(tr("Chọn ứng dụng", "Choose an app"))
        .setAdapter(adapter) { _, i -> onPick(apps[i].activityInfo.packageName) }
        .setNegativeButton(tr("Hủy", "Cancel"), null)
        .show()
}

// =====================================================================
// TAB 1 — TRANG CHỦ
// =====================================================================

fun MainActivity.buildHome(): View {
    val sv = ScrollView(this)
    val col = vbox(12)
    sv.addView(col)

    // ---- Khung 1: Bảng thông số thiết bị thật ----
    val ring = RingView(this)
    val ramTxt = tv("", 10f, C.DIM)
    val batt = pill("", 0xFF0B2A33.toInt(), C.CYAN, 9f)
    val hz = tv("-- Hz", 24f, C.GREEN, true)

    val left = vbox().apply {
        gravity = Gravity.CENTER_HORIZONTAL
        addView(ring, lp(dp(84), dp(84)))
        addView(ramTxt, lp(WRAP, WRAP, t = 4))
        addView(batt, lp(WRAP, WRAP, t = 4))
    }
    val right = vbox().apply {
        addView(tv("FPS / Hz", 9f, C.DIM))
        addView(hz)
        addView(PulseView(this@buildHome), lp(MATCH, dp(32), t = 2, b = 4))
        addView(tv("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", 11f, C.TEXT, true))
        addView(tv(tr("Hệ thống v2.0 • Máy đang ổn định", "System v2.0 • Device stable"), 9.5f, C.GREEN), lp(WRAP, WRAP, t = 2))
    }
    val frame1 = hbox(12).apply {
        background = neon(C.CYAN)
        addView(left, lp(WRAP, WRAP))
        addView(right, lp(0, WRAP, 1f, l = 12))
    }
    col.addView(frame1, lp(MATCH, WRAP))

    refreshers += {
        val mi = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        ring.percent = (mi.availMem * 100 / mi.totalMem).toInt()
        ring.sub = tr("RAM trống", "RAM free")
        ramTxt.text = "${mi.availMem / 1048576} MB " + tr("trống", "free")

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val st = when (b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> tr("Đang sạc", "Charging")
            BatteryManager.BATTERY_STATUS_FULL -> tr("Đầy pin", "Full")
            else -> tr("Đang xả", "On battery")
        }
        batt.text = "🔋 ${"%.1f".format(temp)}°C • $st"
        hz.text = "${windowManager.defaultDisplay.refreshRate.toInt()} Hz"
    }

    // ---- Khung 2: BUFF MÀN (3 cột YẾU • TRUNG • MẠNH) ----
    val levels = listOf(
        Triple(Buff.YEU, C.GREEN, tr("YẾU", "LOW")),
        Triple(Buff.TRUNG, C.GOLD, tr("TRUNG", "MID")),
        Triple(Buff.MANH, 0xFFFF3D00.toInt(), tr("MẠNH", "HIGH"))
    )
    val subs = mapOf(
        Buff.YEU to "1.5x • " + tr("Nhẹ GPU", "Light GPU"),
        Buff.TRUNG to "1.75x • " + tr("Cân bằng", "Balanced"),
        Buff.MANH to "2.0x • 1440×3200"
    )
    val colorOf = levels.associate { it.first to it.second }
    val cells = LinkedHashMap<Buff, LinearLayout>()
    val state = tv("", 9.5f, C.DIM)

    val cols = hbox()
    levels.forEach { (b, color, name) ->
        val cell = vbox(8).apply {
            gravity = Gravity.CENTER
            addView(tv(name, 15f, color, true))
            addView(tv(subs[b] ?: "", 8.5f, C.DIM).apply { gravity = Gravity.CENTER }, lp(WRAP, WRAP, t = 3))
            setOnClickListener { applyBuff(b) }
        }
        cells[b] = cell
        cols.addView(cell, lp(0, WRAP, 1f, l = 3, r = 3))
    }

    val off = pillButton(tr("Tắt", "Off"), 0x22FF1744, C.RED, 10f).apply { setOnClickListener { applyBuff(Buff.NONE) } }
    val head = hbox().apply {
        addView(vbox().apply {
            addView(tv("BUFF MÀN", 15f, C.CYAN, true))
            addView(tv("Virtual Canvas • " + tr("Êm tâm cực đại", "Max smoothness"), 9.5f, C.DIM))
        }, lp(0, WRAP, 1f))
        addView(off, lp(WRAP, WRAP))
    }
    val frame2 = vbox(12).apply {
        background = neon(C.CYAN)
        addView(head, lp(MATCH, WRAP, b = 10))
        addView(cols, lp(MATCH, WRAP))
        addView(state, lp(MATCH, WRAP, t = 8))
    }
    col.addView(frame2, lp(MATCH, WRAP, t = 10))

    fun renderBuff() {
        cells.forEach { (b, v) ->
            val c = colorOf[b] ?: C.CYAN
            v.background = if (Prefs.buff == b.name) neon(c, 12, (c and 0x00FFFFFF) or 0x33000000)
            else rect(C.DARK, 12, 0xFF2A3547.toInt(), 1)
        }
        val cur = Prefs.buffLevel
        state.text = when {
            BuffManager.busy -> "⏳ " + tr("Đang áp dụng...", "Applying...")
            cur == Buff.NONE -> tr("Đang tắt • Màn hình mặc định", "Off • Default display")
            else -> "● ${cur.name} — ${cur.size} • ${cur.dpi}dpi"
        }
    }
    buffRender = { renderBuff() }
    renderBuff()

    // ---- Khung 3: 3 ô chức năng nhanh ----
    fun tile(color: Int, title: String, desc: String, control: View): LinearLayout = vbox(8).apply {
        background = neon(color, 14)
        gravity = Gravity.CENTER_HORIZONTAL
        addView(tv(title, 10f, color, true).apply { gravity = Gravity.CENTER })
        addView(tv(desc, 9f, C.DIM).apply { gravity = Gravity.CENTER }, lp(WRAP, WRAP, t = 3))
        addView(control, lp(WRAP, WRAP, t = 8))
    }

    val play = pillButton(tr("CHƠI NGAY", "PLAY NOW"), C.PURPLE, Color.BLACK, 10f).apply { setOnClickListener { showTab(1) } }

    val optSwitch = neonSwitch(Prefs.optimize, C.BLUE) { on ->
        if (!requireShizuku()) false else {
            Prefs.optimize = on
            if (on) Runner.steps(tr("TỐI ƯU HỆ THỐNG", "SYSTEM OPTIMIZE"), listOf("am kill-all", "pm trim-caches 999G"))
            else TerminalLog.add("■ " + tr("Tối ưu hệ thống: tắt", "System optimize: off"))
            true
        }
    }

    val dnsSwitch = neonSwitch(Prefs.dns, C.ORANGE) { on ->
        if (!requireShizuku()) false else {
            Prefs.dns = on
            val cmds = if (on) listOf(
                "settings put global private_dns_mode hostname",
                "settings put global private_dns_specifier one.one.one.one"
            ) else listOf("settings put global private_dns_mode opportunistic")
            Runner.steps("DNS CLOUDFLARE 1.1.1.1 • " + if (on) "ON" else "OFF", cmds)
            true
        }
    }

    val tiles = hbox().apply {
        addView(tile(C.PURPLE, tr("CHẾ ĐỘ CHƠI GAME", "GAME MODE"), tr("Khởi chạy game mượt mà", "Launch games smoothly"), play), lp(0, MATCH, 1f, r = 4))
        addView(tile(C.BLUE, tr("TỐI ƯU HỆ THỐNG", "SYSTEM BOOST"), tr("Dọn RAM & Giảm giật lag", "Free RAM & cut lag"), optSwitch), lp(0, MATCH, 1f, l = 4, r = 4))
        addView(tile(C.ORANGE, tr("GIẢM PING / DNS", "LOWER PING / DNS"), tr("Ổn định mạng khi chơi", "Stable network in-game"), dnsSwitch), lp(0, MATCH, 1f, l = 4))
    }
    col.addView(tiles, lp(MATCH, WRAP, t = 10))

    // ---- Khung 4: Nút hành động chính ----
    val inner = vbox(14).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        addView(tv("KÍCH HOẠT FIX LAG • KẾT NỐI SHIZUKU", 13f, C.GOLD, true).apply { gravity = Gravity.CENTER })
        addView(pill("VIP v2.0 ACTIVE", 0x2239FF14, C.GREEN, 9f), lp(WRAP, WRAP, t = 6))
    }
    val bigBtn = gradientBorder(inner, 16).apply { setOnClickListener { activateFixLag() } }
    col.addView(bigBtn, lp(MATCH, WRAP, t = 12, b = 8))

    return sv
}

// =====================================================================
// TAB 2 — TRÒ CHƠI
// =====================================================================

class GameDef(
    val name: String, val pkgs: List<String>, val cta: String,
    val color: Int, val game: Boolean, val custom: Boolean = false
)

fun MainActivity.gameDefs(): List<GameDef> {
    val go = tr("VÀO GAME", "PLAY")
    val app = tr("VÀO ỨNG DỤNG", "OPEN APP")
    val base = listOf(
        GameDef("TikTok", listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically"), app, 0xFF25F4EE.toInt(), false),
        GameDef("Free Fire", listOf("com.dts.freefireth"), go, C.ORANGE, true),
        GameDef("FREE FIRE VN", listOf("com.dts.freefirevn", "com.dts.freefireth"), go, C.RED, true),
        GameDef("FREE FIRE MAX", listOf("com.dts.freefiremax"), go, C.PURPLE, true)
    )
    val extra = Prefs.extra.map { p -> GameDef(appLabel(p), listOf(p), app, C.BLUE, false, true) }
    return base + extra
}

fun MainActivity.buildGames(): View {
    val sv = ScrollView(this)
    val col = vbox(12)
    sv.addView(col)
    col.addView(tv(tr("GAME & ỨNG DỤNG TỐI ƯU (Nhấn giữ để chỉnh đồ họa)", "OPTIMIZED GAMES & APPS (Long-press for graphics)"), 12f, C.CYAN, true))

    val list = vbox()
    col.addView(list, lp(MATCH, WRAP, t = 4))

    fun render() {
        list.removeAllViews()
        gameDefs().forEach { g -> list.addView(gameCard(g) { render() }, lp(MATCH, WRAP, t = 10)) }
    }
    render()

    val add = tv("+ " + tr("Thêm game / ứng dụng", "Add game / app"), 13f, C.CYAN, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(14), dp(12), dp(14))
        background = rect(0x1100E5FF, 14, C.CYAN, 1)
        setOnClickListener {
            pickApp(false) { pkg ->
                val used = gameDefs().flatMap { it.pkgs }
                if (pkg in used) toast(tr("Đã có trong danh sách", "Already in the list"))
                else { Prefs.extra = Prefs.extra + pkg; render() }
            }
        }
    }
    col.addView(add, lp(MATCH, WRAP, t = 14, b = 8))
    return sv
}

fun MainActivity.gameCard(g: GameDef, onChanged: () -> Unit): View {
    val pkg = g.pkgs.firstOrNull { installed(it) }
    val fallback = ContextCompat.getDrawable(this, android.R.drawable.sym_def_app_icon)
    val realIcon = try { pkg?.let { packageManager.getApplicationIcon(it) } } catch (_: Throwable) { null }
    val icon = ImageView(this).apply { setImageDrawable(realIcon ?: fallback) }

    val info = vbox().apply {
        addView(tv(g.name, 14f, C.TEXT, true))
        addView(
            tv(
                if (pkg != null) "● " + tr("Đã cài", "Installed") else "○ " + tr("Chưa cài", "Not installed"),
                10f, if (pkg != null) C.GREEN else C.DIM
            ), lp(WRAP, WRAP, t = 2)
        )
    }
    val longPress = View.OnLongClickListener { graphicsDialog(g, onChanged); true }
    val go = pillButton(g.cta, g.color, Color.BLACK).apply {
        setOnClickListener { launchWithClean(pkg, g.game) }
        setOnLongClickListener(longPress)
    }
    return hbox(12).apply {
        background = neon(g.color, 16)
        addView(icon, lp(dp(50), dp(50)))
        addView(info, lp(0, WRAP, 1f, l = 12))
        addView(go, lp(WRAP, WRAP))
        setOnLongClickListener(longPress)
    }
}

/** Dọn RAM (nếu có Shizuku) rồi mở thẳng app/game. */
fun MainActivity.launchWithClean(pkg: String?, game: Boolean) {
    if (pkg == null) { toast(tr("Chưa cài ứng dụng này", "App not installed")); return }
    val intent = packageManager.getLaunchIntentForPackage(pkg)
    if (intent == null) { toast(tr("Không mở được ứng dụng", "Cannot open app")); return }
    if (ShizukuShell.isReady()) {
        val cmds = if (game) listOf("am kill-all", "pm trim-caches 999G") else listOf("am kill-all")
        Runner.steps(tr("DỌN RAM & MỞ ", "CLEAN RAM & OPEN ") + pkg, cmds) { startActivity(intent) }
    } else {
        toast(tr("Chưa kết nối Shizuku — mở thẳng ứng dụng", "Shizuku not connected — opening app directly"))
        startActivity(intent)
    }
}

/**
 * Nhấn giữ thẻ: chỉnh đồ họa = chọn mức Buff Màn. Nếu app của bạn đã có hộp thoại chỉnh đồ họa riêng
 * cho từng game, gọi nó thay cho hàm này.
 */
fun MainActivity.graphicsDialog(g: GameDef, onChanged: () -> Unit) {
    val items = mutableListOf(
        tr("Tắt Buff màn (mặc định)", "Buff off (default)"),
        "YẾU — 1.5x",
        "TRUNG — 1.75x",
        "MẠNH — 2.0x"
    )
    if (g.custom) items += tr("Xóa khỏi danh sách", "Remove from list")
    AlertDialog.Builder(this)
        .setTitle("${g.name} • " + tr("Chỉnh đồ họa", "Graphics"))
        .setItems(items.toTypedArray()) { _, i ->
            when (i) {
                0 -> applyBuff(Buff.NONE)
                1 -> applyBuff(Buff.YEU)
                2 -> applyBuff(Buff.TRUNG)
                3 -> applyBuff(Buff.MANH)
                else -> { Prefs.extra = Prefs.extra - g.pkgs[0]; onChanged() }
            }
        }
        .show()
}

// =====================================================================
// TAB 3 — CÔNG CỤ
// =====================================================================

class Sw(
    val id: String, val title: String,
    val on: List<String>, val off: () -> List<String>,
    val pre: (() -> Unit)? = null
)

fun MainActivity.toggleTool(s: Sw, on: Boolean): Boolean {
    if (!requireShizuku()) return false
    Prefs.setFlag("sw_${s.id}", on)
    Runner.job(s.title + if (on) " • ON" else " • OFF") {
        if (on) s.pre?.invoke()
        var ok = true
        (if (on) s.on else s.off()).forEach { if (Runner.sh(it).code != 0) ok = false }
        ok
    }
    return true
}

fun MainActivity.buildTools(): View {
    val sv = ScrollView(this)
    val col = vbox(12)
    sv.addView(col)

    val switches = listOf(
        Sw("hz90", tr("Ép tần số quét 90Hz", "Force 90Hz refresh rate"),
            listOf("settings put system min_refresh_rate 90.0", "settings put system peak_refresh_rate 90.0"),
            { listOf("settings delete system min_refresh_rate", "settings delete system peak_refresh_rate") }),
        Sw("bg4g", tr("Chặn app nền dùng 4G", "Block background data"),
            listOf("cmd netpolicy set restrict-background true"),
            { listOf("cmd netpolicy set restrict-background false") }),
        Sw("longpress", tr("Nhấn giữ nhanh hơn", "Faster long-press"),
            listOf("settings put secure long_press_timeout 250"),
            { listOf("settings put secure long_press_timeout 400") }),
        Sw("dnd", tr("Không làm phiền khi chơi", "Do Not Disturb while gaming"),
            listOf("settings put global zen_mode 1"),
            { listOf("settings put global zen_mode 0") }),
        Sw("scan", tr("Tắt quét WiFi/Bluetooth nền", "Disable background WiFi/BT scan"),
            listOf("settings put global wifi_scan_always_enabled 0", "settings put global ble_scan_always_enabled 0"),
            { listOf("settings put global wifi_scan_always_enabled 1", "settings put global ble_scan_always_enabled 1") }),
        Sw("awake", tr("Giữ màn hình sáng 30 phút", "Keep screen on for 30 min"),
            listOf("settings put system screen_off_timeout 1800000"),
            { listOf("settings put system screen_off_timeout ${Prefs.str("awake_orig", "60000")}") },
            pre = {
                // Lưu thời gian tắt màn hình gốc để khôi phục khi tắt công tắc.
                val cur = Runner.sh("settings get system screen_off_timeout", true).out.trim()
                if (cur.toIntOrNull() != null && cur != "1800000") Prefs.setStr("awake_orig", cur)
            })
    )
    fun sw(id: String) = switches.first { it.id == id }

    fun row(title: String, right: View, onTap: (() -> Unit)? = null): View = hbox(12).apply {
        addView(tv(title, 13f, C.TEXT), lp(0, WRAP, 1f))
        addView(right)
        if (onTap != null) setOnClickListener { onTap() }
    }
    fun swRow(id: String): View {
        val s = sw(id)
        return row(s.title, neonSwitch(Prefs.flag("sw_${s.id}"), C.CYAN) { on -> toggleTool(s, on) })
    }
    fun btnRow(title: String, label: String, action: () -> Unit): View =
        row(title, pillButton(label, 0x2200E5FF, C.CYAN, 10f).apply { setOnClickListener { action() } }) { action() }

    fun group(title: String, rows: List<View>) {
        col.addView(tv(title, 11f, C.CYAN, true), lp(WRAP, WRAP, t = 10, b = 6, l = 4))
        val card = vbox(4).apply { background = neon(C.CYAN, 14) }
        rows.forEachIndexed { i, r ->
            if (i > 0) card.addView(View(this@buildTools).apply { setBackgroundColor(0x22FFFFFF) }, lp(MATCH, 1))
            card.addView(r, lp(MATCH, WRAP))
        }
        col.addView(card, lp(MATCH, WRAP))
    }

    val open = tr("MỞ", "OPEN")
    val run = tr("CHẠY", "RUN")

    group(tr("HIỆU NĂNG", "PERFORMANCE"), listOf(
        swRow("hz90"),
        swRow("longpress"),
        swRow("awake"),
        btnRow(tr("Tăng tốc game (biên dịch)", "Boost games (compile)"), run) { boostGames() }
    ))
    group(tr("MẠNG & TIẾN TRÌNH NỀN", "NETWORK & BACKGROUND"), listOf(
        swRow("bg4g"),
        swRow("scan"),
        swRow("dnd"),
        btnRow(tr("Hẹn giờ tắt ứng dụng", "App close timer"), open) { timerFlow() },
        btnRow(tr("Đóng băng ứng dụng", "Freeze apps"), open) { freezeFlow() }
    ))
    group(tr("HỆ THỐNG", "SYSTEM"), listOf(
        btnRow(tr("Xem mức dùng pin", "Battery usage"), open) { openSettings(Intent.ACTION_POWER_USAGE_SUMMARY) },
        btnRow(tr("Xem dữ liệu di động", "Mobile data usage"), open) { openSettings(Settings.ACTION_DATA_USAGE_SETTINGS) },
        btnRow(tr("Cài đặt VPN", "VPN settings"), open) { openSettings(Settings.ACTION_VPN_SETTINGS) },
        btnRow(tr("An toàn điện thoại", "Phone security"), open) { openSettings(Settings.ACTION_SECURITY_SETTINGS) }
    ))
    group(tr("TÀI KHOẢN", "ACCOUNT"), listOf(
        btnRow(tr("Ngôn ngữ", "Language"), "English / Tiếng Việt") {
            Prefs.lang = if (Prefs.lang == "en") "vi" else "en"
            recreate()
        },
        btnRow(tr("Đăng xuất tài khoản", "Log out"), tr("ĐĂNG XUẤT", "LOG OUT")) { logout() }
    ))
    col.addView(View(this), lp(MATCH, dp(8)))
    return sv
}

/** Tăng tốc game: biên dịch speed-profile cho mọi game đã cài trong danh sách. */
fun MainActivity.boostGames() {
    if (!requireShizuku()) return
    val pkgs = gameDefs().flatMap { it.pkgs }.distinct().filter { installed(it) }
    if (pkgs.isEmpty()) { toast(tr("Chưa có game nào được cài", "No games installed")); return }
    Runner.steps(
        tr("TĂNG TỐC GAME (BIÊN DỊCH)", "BOOST GAMES (COMPILE)"),
        pkgs.map { "cmd package compile -m speed-profile -f $it" }
    ) { ok -> toast(if (ok) tr("✔ Đã biên dịch xong", "✔ Compiled") else tr("⚠ Xem Terminal", "⚠ See Terminal")) }
}

/** Hẹn giờ tắt ứng dụng: chạy nền bằng shell, vẫn đếm khi app này bị đóng (mất nếu khởi động lại máy). */
fun MainActivity.timerFlow() {
    if (!requireShizuku()) return
    pickApp(false) { pkg ->
        val mins = intArrayOf(15, 30, 60, 120)
        AlertDialog.Builder(this)
            .setTitle(tr("Tắt ứng dụng sau...", "Close app after..."))
            .setItems(mins.map { "$it " + tr("phút", "min") }.toTypedArray()) { _, i ->
                val cmd = "nohup sh -c 'sleep ${mins[i] * 60}; am force-stop $pkg' >/dev/null 2>&1 &"
                Runner.steps(tr("HẸN GIỜ TẮT ", "CLOSE TIMER ") + pkg, listOf(cmd)) { ok ->
                    toast(if (ok) tr("✔ Đã hẹn ${mins[i]} phút", "✔ Set for ${mins[i]} min") else tr("⚠ Xem Terminal", "⚠ See Terminal"))
                }
            }
            .show()
    }
}

/** Đóng băng / rã đông. Chỉ cho đóng băng app người dùng cài (không đụng app hệ thống). */
fun MainActivity.freezeFlow() {
    if (!requireShizuku()) return
    val frozen = Prefs.frozen
    val items = arrayOf(
        tr("Đóng băng ứng dụng mới...", "Freeze a new app..."),
        tr("Rã đông (${frozen.size})", "Unfreeze (${frozen.size})")
    )
    AlertDialog.Builder(this)
        .setTitle(tr("Đóng băng ứng dụng", "Freeze apps"))
        .setItems(items) { _, i ->
            if (i == 0) {
                pickApp(true) { pkg ->
                    Runner.steps("FREEZE $pkg", listOf("pm disable-user --user 0 $pkg")) { ok ->
                        if (ok) Prefs.frozen = Prefs.frozen + pkg
                        toast(if (ok) tr("✔ Đã đóng băng", "✔ Frozen") else tr("⚠ Xem Terminal", "⚠ See Terminal"))
                    }
                }
            } else if (frozen.isEmpty()) {
                toast(tr("Chưa có ứng dụng nào bị đóng băng", "No frozen apps"))
            } else {
                AlertDialog.Builder(this)
                    .setTitle(tr("Chọn ứng dụng để rã đông", "Choose an app to unfreeze"))
                    .setItems(frozen.toTypedArray()) { _, j ->
                        val pkg = frozen[j]
                        Runner.steps("UNFREEZE $pkg", listOf("pm enable $pkg")) { ok ->
                            if (ok) Prefs.frozen = Prefs.frozen - pkg
                            toast(if (ok) tr("✔ Đã rã đông", "✔ Unfrozen") else tr("⚠ Xem Terminal", "⚠ See Terminal"))
                        }
                    }
                    .show()
            }
        }
        .show()
}

// =====================================================================
// TAB 4 — TERMINAL
// =====================================================================

fun MainActivity.buildTerminal(): View {
    val box = vbox(12).apply { background = neon(C.GREEN, 14, 0xFF050A08.toInt()) }
    box.addView(tv("TERMINAL // SHIZUKU SHELL v2.0", 12f, C.GREEN, true, true))

    val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100
        progressTintList = ColorStateList.valueOf(C.GREEN)
    }
    val pct = tv("0%", 11f, C.GREEN, true, true)
    val barRow = hbox().apply {
        addView(bar, lp(0, WRAP, 1f))
        addView(pct, lp(WRAP, WRAP, l = 8))
    }
    box.addView(barRow, lp(MATCH, WRAP, t = 8))

    val log = tv("", 11f, C.GREEN, false, true).apply { setTextIsSelectable(true) }
    val scroll = ScrollView(this).apply { addView(log) }
    box.addView(scroll, lp(MATCH, 0, 1f, t = 8))

    terminalRender = {
        log.text = TerminalLog.snapshot()
        bar.progress = TerminalLog.percent
        pct.text = "${TerminalLog.percent}%"
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    return FrameLayout(this).apply {
        setPadding(dp(12), dp(12), dp(12), dp(12))
        addView(box, FrameLayout.LayoutParams(MATCH, MATCH))
    }
}
