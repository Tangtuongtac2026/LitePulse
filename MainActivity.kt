package com.fixlag.shizuku

import android.app.Activity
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
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

private const val SHIZUKU = "moe.shizuku.privileged.api"
private val BG = Color.rgb(14, 14, 18)
private val CARD = Color.rgb(28, 24, 30)
private val RED = Color.rgb(235, 55, 50)
private val GREEN = Color.rgb(50, 200, 100)
private val ORANGE = Color.rgb(255, 120, 50)
private val SCALES = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
private val GAMES = setOf(
    "com.dts.freefireth", "com.dts.freefiremax",
    "com.garena.game.kgvn", "com.garena.game.kgtw", "com.garena.game.kgth", "com.ngame.allstar.eu",
    "com.roblox.client", "com.roblox.client.vnggames",
    "com.tencent.ig", "com.vng.pubgmobile", "com.pubg.krmobile", "com.pubg.imobile", "com.rekoo.pubgm"
)

private class Extra(val title: String, val on: String, val off: String, val check: String, val value: String)

private val EXTRAS = listOf(
    Extra("Chặn app nền dùng 4G", "cmd netpolicy set restrict-background true",
        "cmd netpolicy set restrict-background false", "cmd netpolicy get restrict-background", "enabled"),
    Extra("DNS Cloudflare",
        "settings put global private_dns_specifier one.one.one.one && settings put global private_dns_mode hostname",
        "settings put global private_dns_mode opportunistic",
        "settings get global private_dns_specifier; settings get global private_dns_mode", "one.one.one.one\nhostname"),
    Extra("Nhấn giữ nhanh hơn", "settings put secure long_press_timeout 250",
        "settings delete secure long_press_timeout", "settings get secure long_press_timeout", "250")
)

class MainActivity : Activity() {
    // Giữ nhật ký khi màn hình được tạo lại do đổi độ phân giải
    companion object { @Volatile private var logText = "" }

    private val io = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private var busy = false
    private var syncing = false

    private lateinit var ring: Ring
    private lateinit var tvRam: TextView
    private lateinit var tvTemp: TextView
    private lateinit var rowBinder: TextView
    private lateinit var rowApp: TextView
    private lateinit var rowPerm: TextView
    private lateinit var tvLog: TextView
    private lateinit var swBoost: Switch
    private lateinit var swRes: Switch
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
        log(if (result == PackageManager.PERMISSION_GRANTED) "Đã được cấp quyền." else "Bạn đã từ chối quyền.")
        refresh()
    }
    private val ticker = object : Runnable {
        override fun run() {
            measure()
            ui.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); addView(root) })

        label(root, "FIXLAG SHIZUKU", 20f, Color.WHITE, true)
        label(root, "// SYSTEM CHECK", 13f, RED)

        val board = card(root, RED)
        label(board, "THIẾT BỊ: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})", 14f, Color.WHITE, true)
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
        tvPing = label(stats, "Ping: chạm để đo", 16f, RED, true)
        tvPing.setOnClickListener { ping() }
        tvInfo = label(board, "", 13f, Color.LTGRAY)

        val perms = card(root, Color.DKGRAY)
        rowBinder = label(perms, "")
        rowApp = label(perms, "")
        rowPerm = label(perms, "")

        root.addView(Button(this).apply {
            text = "⚡ KẾT NỐI & CẤP QUYỀN SHIZUKU"
            setTextColor(Color.WHITE)
            background = box(RED, RED)
            setOnClickListener { connect() }
        })

        val actions = card(root, RED)
        swBoost = toggle(actions, "Tối ưu hệ thống") { on -> if (on) boost() else animationsOn() }
        swRes = toggle(actions, "Hạ độ phân giải 75%") { on -> if (on) lowRes() else resetRes() }
        swRestore = toggle(actions, "Khôi phục mặc định") { on -> if (on) restore() }
        if (maxHz > 60) {
            swHz = toggle(actions, "Ép tần số quét ${maxHz}Hz") { on -> setHz(on) }
        } else {
            label(actions, "Màn máy chỉ ${maxHz}Hz nên không thể mở khoá 90/120FPS.", 12f, ORANGE)
        }

        EXTRAS.forEach { extra ->
            extraSwitches.add(toggle(actions, extra.title) { on ->
                task {
                    sh(if (on) extra.on else extra.off)
                    log("${extra.title}: ${if (on) "đã bật" else "đã tắt"}.")
                }
            })
        }
        button(root, "⏱ Hẹn giờ tắt ứng dụng") { timerDialog() }

        val games = card(root, RED)
        label(games, "GAME LAUNCHER (nhấn giữ để xoá)", 14f, Color.WHITE, true)
        gameBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        games.addView(gameBox)
        button(games, "+ Thêm game") { addGame() }
        button(root, "❄ Đóng băng ứng dụng") { freezeDialog() }
        button(root, "Xem mức dùng pin") { open(Intent.ACTION_POWER_USAGE_SUMMARY) }
        button(root, "Xem dữ liệu di động") { open(Settings.ACTION_DATA_USAGE_SETTINGS) }
        button(root, "Cài đặt VPN") { open(Settings.ACTION_VPN_SETTINGS) }

        tvLog = label(card(root, Color.DKGRAY), logText, 13f, Color.LTGRAY)

        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPerm)
    }

    override fun onResume() {
        super.onResume()
        ticker.run()
        renderGames()
        refresh()
    }

    override fun onPause() {
        ui.removeCallbacks(ticker)
        super.onPause()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder)
        Shizuku.removeBinderDeadListener(onDead)
        Shizuku.removeRequestPermissionResultListener(onPerm)
        io.shutdown()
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
        tvRam.text = "RAM trống: ${mb(m.availMem)} / ${mb(m.totalMem)} MB"
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        tvTemp.text = "Nhiệt độ pin: " + if (t == Int.MIN_VALUE) "không đọc được" else "${t / 10f}°C"
        val health = when (battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "tốt"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "quá nóng"
            BatteryManager.BATTERY_HEALTH_DEAD -> "hỏng"
            else -> "không rõ"
        }
        val free = "%.1f".format(StatFs(Environment.getDataDirectory().path).availableBytes / 1073741824.0)
        tvInfo.text = "Chip: ${Build.HARDWARE} | Màn hình tối đa: ${maxHz}Hz\nBộ nhớ trống: $free GB | Pin: $health"
        tvLog.text = logText
    }

    // ---------- Shizuku ----------
    private fun alive() = Shizuku.pingBinder()

    private fun granted() = alive() && !Shizuku.isPreV11() &&
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

    private fun connect() {
        when {
            !alive() -> {
                log("Shizuku chưa chạy. Mở app Shizuku, bấm Start rồi quay lại.")
                packageManager.getLaunchIntentForPackage(SHIZUKU)?.let { startActivity(it) }
            }
            Shizuku.isPreV11() -> log("Shizuku quá cũ, hãy cập nhật.")
            granted() -> log("Đã có quyền Shizuku.")
            Shizuku.shouldShowRequestPermissionRationale() ->
                log("Quyền đã bị chặn. Mở Shizuku và bật lại cho app này.")
            else -> Shizuku.requestPermission(1)
        }
    }

    // newProcess là hàm private trong API 13.1.5 nên phải gọi bằng reflection
    private fun sh(cmd: String): String {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        method.isAccessible = true
        val process = method.invoke(null, arrayOf("sh", "-c", "exec 2>&1; $cmd"), null, null) as Process
        val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val code = process.waitFor()
        process.destroy()
        if (code != 0) throw IllegalStateException("$cmd (mã $code): ${out.take(200)}")
        return out
    }

    private fun task(work: () -> Unit) {
        if (!granted()) {
            log("Chưa có quyền Shizuku.")
            refresh()
            return
        }
        busy = true
        enable(false)
        log("Đang chạy lệnh…")
        io.execute {
            try {
                work()
            } catch (e: Exception) {
                log("LỖI: ${e.cause?.message ?: e.message}")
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

    private fun boost() = task {
        val before = mb(memory().availMem)
        val userApps = sh("pm list packages -3").lines().map { it.removePrefix("package:").trim() }.toSet()
        val running = sh("ps -A -o NAME").lines().map { it.trim().substringBefore(':') }.toSet()
        val targets = userApps.intersect(running) - protectedApps()
        var stopped = 0
        for (pkg in targets) {
            try {
                sh("am force-stop $pkg")
                stopped++
            } catch (e: Exception) {
                log("Không dừng được $pkg")
            }
        }
        sh("pm trim-caches 512M")
        Thread.sleep(1500)
        val after = mb(memory().availMem)
        val diff = after - before
        log("Đã dừng $stopped/${targets.size} app. RAM trống: $before → $after MB (${if (diff >= 0) "+" else ""}$diff MB)")
        setScales("0")
        log("Đã tắt hiệu ứng hệ thống.")
    }

    private fun setScales(value: String) {
        SCALES.forEach { sh("settings put global $it $value") }
    }

    private fun animationsOn() = task {
        setScales("1.0")
        log("Đã bật lại hiệu ứng.")
    }

    private fun lowRes() = task {
        val size = Regex("Physical size: (\\d+)x(\\d+)").find(sh("wm size"))
            ?: error("Không đọc được kích thước màn hình")
        val density = Regex("Physical density: (\\d+)").find(sh("wm density"))
            ?: error("Không đọc được mật độ điểm ảnh")
        val width = size.groupValues[1].toInt() * 3 / 4 / 2 * 2
        val height = size.groupValues[2].toInt() * 3 / 4 / 2 * 2
        val dpi = density.groupValues[1].toInt() * 3 / 4
        sh("wm size ${width}x$height && wm density $dpi")
        log("Màn hình: ${width}x$height, $dpi dpi.")
    }

    private fun resetRes() = task {
        sh("wm size reset && wm density reset")
        log("Đã trả độ phân giải gốc.")
    }

    private fun restore() = task {
        sh("wm size reset && wm density reset")
        setScales("1.0")
        if (maxHz > 60) sh("settings delete system min_refresh_rate && settings delete system peak_refresh_rate")
        EXTRAS.filter { runCatching { sh(it.check).contains(it.value) }.getOrDefault(false) }.forEach { sh(it.off) }
        save("frozen", saved("frozen").filter { runCatching { sh("pm enable $it") }.isFailure }.toSet())
        log("Đã khôi phục mặc định.")
    }

    private fun setHz(on: Boolean) = task {
        if (on) {
            sh("settings put system min_refresh_rate $maxHz && settings put system peak_refresh_rate $maxHz")
            log("Đã yêu cầu màn hình chạy ${maxHz}Hz.")
        } else {
            sh("settings delete system min_refresh_rate && settings delete system peak_refresh_rate")
            log("Đã trả tần số quét mặc định.")
        }
    }

    private fun ping() {
        tvPing.text = "Ping: đang đo…"
        Thread {
            val ms = runCatching {
                val p = Runtime.getRuntime().exec(arrayOf("ping", "-c", "4", "-W", "2", "8.8.8.8"))
                val out = p.inputStream.bufferedReader().readText()
                Regex("= [\\d.]+/([\\d.]+)/").find(out)?.groupValues?.get(1)
            }.getOrNull()
            ui.post { tvPing.text = if (ms == null) "Ping: không đo được" else "Ping: $ms ms" }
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

    private fun addGame() {
        val apps = launchable()
        AlertDialog.Builder(this).setTitle("Chọn game")
            .setItems(apps.map { appName(it) }.toTypedArray()) { _, i ->
                save("games", saved("games") + apps[i])
                renderGames()
            }.show()
    }

    private fun renderGames() {
        gameBox.removeAllViews()
        for (pkg in saved("games")) {
            val launch = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            val item = button(gameBox, "▶ ${appName(pkg)}") { startActivity(launch) }
            item.setOnLongClickListener {
                save("games", saved("games") - pkg)
                renderGames()
                true
            }
        }
    }

    private fun freezeDialog() {
        if (!granted()) {
            log("Chưa có quyền Shizuku.")
            return
        }
        val frozen = saved("frozen")
        val userApps = launchable().filter {
            (packageManager.getApplicationInfo(it, 0).flags and ApplicationInfo.FLAG_SYSTEM) == 0
        }
        val apps = (userApps + frozen).distinct() - (protectedApps() - GAMES)
        val checked = BooleanArray(apps.size) { apps[it] in frozen }
        AlertDialog.Builder(this).setTitle("Đánh dấu = đóng băng")
            .setMultiChoiceItems(apps.map { appName(it) }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton("Áp dụng") { _, _ ->
                task {
                    apps.forEachIndexed { i, pkg ->
                        if (checked[i] != (pkg in saved("frozen"))) {
                            sh(if (checked[i]) "pm disable-user --user 0 $pkg" else "pm enable $pkg")
                            save("frozen", if (checked[i]) saved("frozen") + pkg else saved("frozen") - pkg)
                        }
                    }
                    log("Đang đóng băng ${saved("frozen").size} app.")
                }
            }
            .setNegativeButton("Huỷ", null).show()
    }

    private fun timerDialog() {
        if (!granted()) {
            log("Chưa có quyền Shizuku.")
            return
        }
        val apps = launchable() - (protectedApps() - GAMES)
        val minutes = intArrayOf(15, 30, 60)
        AlertDialog.Builder(this).setTitle("Chọn ứng dụng")
            .setItems(apps.map { appName(it) }.toTypedArray()) { _, i ->
                AlertDialog.Builder(this).setTitle("Tự tắt sau")
                    .setItems(arrayOf("15 phút", "30 phút", "60 phút")) { _, m ->
                        task {
                            sh("nohup sh -c 'sleep ${minutes[m] * 60}; am force-stop ${apps[i]}' >/dev/null 2>&1 &")
                            log("Sẽ tắt ${appName(apps[i])} sau ${minutes[m]} phút.")
                        }
                    }.show()
            }.show()
    }

    private fun open(action: String) {
        runCatching { startActivity(Intent(action)) }.onFailure { log("Máy không có trang cài đặt này.") }
    }

    private fun button(parent: LinearLayout, title: String, action: () -> Unit) = Button(this).also {
        it.text = title
        it.isAllCaps = false
        it.setTextColor(Color.WHITE)
        it.background = box(RED, CARD)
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
        mark(rowBinder, alive(), "Dịch vụ Shizuku", "ĐANG CHẠY", "CHƯA CHẠY")
        mark(rowApp, installed, "Ứng dụng Shizuku", "ĐÃ CÀI", "CHƯA CÀI")
        mark(rowPerm, ok, "Quyền Shell ADB", "ĐÃ CẤP", "CHƯA CẤP")
        if (busy) return
        val boosted = SCALES.all { Settings.Global.getFloat(contentResolver, it, 1f) == 0f }
        io.execute {
            val lowered = ok && runCatching { sh("wm size").contains("Override") }.getOrDefault(false)
            val fast = ok && maxHz > 60 && runCatching {
                (sh("settings get system min_refresh_rate").toFloatOrNull() ?: 0f) > 60f
            }.getOrDefault(false)
            val states = EXTRAS.map { ok && runCatching { sh(it.check).contains(it.value) }.getOrDefault(false) }
            ui.post {
                if (!busy) {
                    syncing = true
                    swBoost.isChecked = boosted
                    swRes.isChecked = lowered
                    swHz?.isChecked = fast
                    extraSwitches.forEachIndexed { i, sw -> sw.isChecked = states[i] }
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
        (listOfNotNull(swBoost, swRes, swRestore, swHz) + extraSwitches).forEach { it.isEnabled = on }
    }

    private fun log(message: String) {
        ui.post {
            logText = "$message\n$logText".take(1500)
            tvLog.text = logText
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(stroke: Int, fill: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(12).toFloat()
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
