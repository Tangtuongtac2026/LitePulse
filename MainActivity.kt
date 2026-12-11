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
import android.net.Uri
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
import java.io.File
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

class MainActivity : Activity() {
    // Giữ nhật ký khi màn hình được tạo lại do đổi độ phân giải
    companion object { @Volatile private var logText = "" }

    private val io = Executors.newSingleThreadExecutor()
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
        log(if (result == PackageManager.PERMISSION_GRANTED) tr("Đã được cấp quyền.", "Permission granted.") else tr("Bạn đã từ chối quyền.", "Permission denied."))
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
        english = getSharedPreferences("fixlag", Context.MODE_PRIVATE).getBoolean("en", false)
        window.statusBarColor = BG
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        setContentView(ScrollView(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF160A2A.toInt(), BG, 0xFF2A0A10.toInt())); addView(root) })

        label(root, "FPS PULSE", 20f, Color.WHITE, true)
        label(root, "// CONTROL BOARD VIP", 13f, RED)
        tvAdmin = label(root, "✦ Admin: TanHoiStore ✦", 22f, Color.WHITE, true)
        button(root, "💬 Zalo: 0335032083") {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://zalo.me/0335032083"))) }
                .onFailure { log("Zalo: 0335032083") }
        }
        button(root, if (english) "🌐 Tiếng Việt" else "🌐 English") {
            getSharedPreferences("fixlag", Context.MODE_PRIVATE).edit().putBoolean("en", !english).apply()
            recreate()
        }
        button(root, tr("🚀 DỌN SÂU BỘ NHỚ ĐỆM", "🚀 DEEP CACHE CLEAN")) { deepClean() }

        val board = card(root, RED)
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

        val perms = card(root, Color.DKGRAY)
        rowBinder = label(perms, "")
        rowApp = label(perms, "")
        rowPerm = label(perms, "")

        root.addView(Button(this).apply {
            text = tr("⚡ KẾT NỐI & CẤP QUYỀN SHIZUKU", "⚡ CONNECT SHIZUKU")
            setTextColor(Color.WHITE)
            background = box(RED, RED)
            setOnClickListener { connect() }
        })

        val actions = card(root, RED)
        swBoost = toggle(actions, tr("Tối ưu hệ thống", "Optimize system")) { on -> if (on) boost() else animationsOn() }
        swRes = toggle(actions, tr("Hạ độ phân giải 75%", "75% resolution")) { on -> if (on) lowRes() else resetRes() }
        swRestore = toggle(actions, tr("Khôi phục mặc định", "Restore defaults")) { on -> if (on) restore() }
        if (maxHz > 60) {
            swHz = toggle(actions, tr("Ép tần số quét ${maxHz}Hz", "Force ${maxHz}Hz")) { on -> setHz(on) }
        } else {
            label(actions, tr("Màn máy chỉ ${maxHz}Hz nên không thể mở khoá 90/120FPS.", "Screen is ${maxHz}Hz only, 90/120FPS impossible."), 12f, ORANGE)
        }

        EXTRAS.forEach { extra ->
            extraSwitches.add(toggle(actions, tr(extra.title, extra.en)) { on ->
                task {
                    sh(if (on) extra.on else extra.off)
                    log("${tr(extra.title, extra.en)}: ${if (on) tr("đã bật", "on") else tr("đã tắt", "off")}.")
                }
            })
        }
        button(root, tr("⏱ Hẹn giờ tắt ứng dụng", "⏱ App close timer")) { timerDialog() }

        button(root, tr("🎯 Tăng tốc game (biên dịch)", "🎯 Speed up a game (compile)")) { compileDialog() }

        val games = card(root, RED)
        label(games, tr("GAME LAUNCHER (nhấn giữ để xoá)", "GAME LAUNCHER (hold to remove)"), 14f, Color.WHITE, true)
        gameBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        games.addView(gameBox)
        button(games, tr("+ Thêm game", "+ Add game")) { addGame() }
        button(root, tr("❄ Đóng băng ứng dụng", "❄ Freeze apps")) { freezeDialog() }
        button(root, tr("Xem mức dùng pin", "Battery usage")) { open(Intent.ACTION_POWER_USAGE_SUMMARY) }
        button(root, tr("Xem dữ liệu di động", "Data usage")) { open(Settings.ACTION_DATA_USAGE_SETTINGS) }
        button(root, tr("Cài đặt VPN", "VPN settings")) { open(Settings.ACTION_VPN_SETTINGS) }

        tvLog = label(card(root, Color.DKGRAY), logText, 13f, Color.LTGRAY)

        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPerm)
    }

    override fun onResume() {
        super.onResume()
        ticker.run()
        led.run()
        renderGames()
        refresh()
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
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            refresh()
            return
        }
        busy = true
        enable(false)
        log(tr("Đang chạy lệnh…", "Running…"))
        io.execute {
            try {
                work()
            } catch (e: Exception) {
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

    private fun boost(then: Intent? = null): Unit = task {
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
                log(tr("Không dừng được $pkg", "Could not stop $pkg"))
            }
        }
        sh("pm trim-caches 512M")
        Thread.sleep(1500)
        val after = mb(memory().availMem)
        val diff = after - before
        log(tr("Đã dừng $stopped/${targets.size} app. RAM trống: $before → $after MB (${if (diff >= 0) "+" else ""}$diff MB)", "Stopped $stopped/${targets.size} apps. Free RAM: $before → $after MB (${if (diff >= 0) "+" else ""}$diff MB)"))
        then?.let { ui.post { startActivity(it) } }
        setScales("0")
        log(tr("Đã tắt hiệu ứng hệ thống.", "Animations off."))
    }

    private fun setScales(value: String) {
        SCALES.forEach { sh("settings put global $it $value") }
    }

    private fun animationsOn() = task {
        setScales("1.0")
        log(tr("Đã bật lại hiệu ứng.", "Animations on."))
    }

    private fun lowRes() = task {
        val size = Regex("Physical size: (\\d+)x(\\d+)").find(sh("wm size"))
            ?: error("Không đọc được kích thước màn hình")
        val width = size.groupValues[1].toInt() * 3 / 4 / 2 * 2
        val height = size.groupValues[2].toInt() * 3 / 4 / 2 * 2
        sh("wm size ${width}x$height")
        log(tr("Màn hình: ${width}x$height (giữ nguyên DPI).", "Screen: ${width}x$height (DPI unchanged)."))
    }

    private fun resetRes() = task {
        sh("wm size reset")
        log(tr("Đã trả độ phân giải gốc.", "Native resolution restored."))
    }

    private fun restore() = task {
        sh("wm size reset && wm density reset")
        setScales("1.0")
        if (maxHz > 60) sh("settings delete system min_refresh_rate && settings delete system peak_refresh_rate")
        EXTRAS.filter { runCatching { sh(it.check).contains(it.value) }.getOrDefault(false) }.forEach { sh(it.off) }
        save("frozen", saved("frozen").filter { runCatching { sh("pm enable $it") }.isFailure }.toSet())
        log(tr("Đã khôi phục mặc định.", "Defaults restored."))
    }

    private fun setHz(on: Boolean) = task {
        if (on) {
            sh("settings put system min_refresh_rate $maxHz && settings put system peak_refresh_rate $maxHz")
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

    private fun addGame() {
        val apps = launchable()
        AlertDialog.Builder(this).setTitle(tr("Chọn game", "Choose a game"))
            .setItems(apps.map { appName(it) }.toTypedArray()) { _, i ->
                save("games", saved("games") + apps[i])
                renderGames()
            }.show()
    }

    private fun renderGames() {
        gameBox.removeAllViews()
        for (pkg in saved("games")) {
            val launch = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            val item = button(gameBox, "▶ ${appName(pkg)}") { if (granted()) boost(launch) else startActivity(launch) }
            item.setOnLongClickListener {
                save("games", saved("games") - pkg)
                renderGames()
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

    private fun deepClean() = task {
        fun free() = StatFs(Environment.getDataDirectory().path).availableBytes / 1048576
        val before = free()
        sh("pm trim-caches 999G")
        Thread.sleep(1500)
        val after = free()
        log(tr("Đã dọn đệm. Bộ nhớ trống: $before → $after MB", "Cache cleaned. Free storage: $before → $after MB"))
    }

    private fun compileDialog() {
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            return
        }
        val apps = launchable()
        AlertDialog.Builder(this).setTitle(tr("Chọn game", "Choose a game"))
            .setItems(apps.map { appName(it) }.toTypedArray()) { _, i ->
                task {
                    log(tr("Đang biên dịch, có thể mất vài phút…", "Compiling, may take a few minutes…"))
                    val out = sh("cmd package compile -m speed -f ${apps[i]}")
                    log("${appName(apps[i])}: $out")
                }
            }.show()
    }

    private fun timerDialog() {
        if (!granted()) {
            log(tr("Chưa có quyền Shizuku.", "No Shizuku permission."))
            return
        }
        val apps = launchable() - (protectedApps() - GAMES)
        val minutes = intArrayOf(15, 30, 60)
        AlertDialog.Builder(this).setTitle(tr("Chọn ứng dụng", "Choose an app"))
            .setItems(apps.map { appName(it) }.toTypedArray()) { _, i ->
                AlertDialog.Builder(this).setTitle(tr("Tự tắt sau", "Close after"))
                    .setItems(arrayOf(tr("15 phút", "15 minutes"), tr("30 phút", "30 minutes"), tr("60 phút", "60 minutes"))) { _, m ->
                        task {
                            sh("nohup sh -c 'sleep ${minutes[m] * 60}; am force-stop ${apps[i]}' >/dev/null 2>&1 &")
                            log(tr("Sẽ tắt ${appName(apps[i])} sau ${minutes[m]} phút.", "${appName(apps[i])} closes in ${minutes[m]} minutes."))
                        }
                    }.show()
            }.show()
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
        mark(rowPerm, ok, tr("Quyền Shell ADB", "ADB shell permission"), tr("ĐÃ CẤP", "GRANTED"), tr("CHƯA CẤP", "NOT GRANTED"))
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
        cornerRadius = dp(18).toFloat()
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
