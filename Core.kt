package com.tanhoistore.fixlag

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/** SharedPreferences cho v2.0 (đăng nhập, ngôn ngữ, mức Buff Màn, công tắc...). */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(c: Context) {
        if (!::sp.isInitialized) {
            sp = c.applicationContext.getSharedPreferences("fixlag_v2", Context.MODE_PRIVATE)
        }
    }

    fun flag(k: String, d: Boolean = false): Boolean = sp.getBoolean(k, d)
    fun setFlag(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    fun str(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun setStr(k: String, v: String) = sp.edit().putString(k, v).apply()

    var loggedIn: Boolean
        get() = flag("logged_in")
        set(v) = setFlag("logged_in", v)

    var provider: String
        get() = str("provider")
        set(v) = setStr("provider", v)

    var lang: String
        get() = str("lang", "vi")
        set(v) = setStr("lang", v)

    /** NONE / YEU / TRUNG / MANH */
    var buff: String
        get() = str("buff", "NONE")
        set(v) = setStr("buff", v)

    val buffLevel: Buff
        get() = Buff.values().firstOrNull { it.name == buff } ?: Buff.NONE

    var optimize: Boolean
        get() = flag("optimize")
        set(v) = setFlag("optimize", v)

    var dns: Boolean
        get() = flag("dns")
        set(v) = setFlag("dns", v)

    /** Game / app người dùng tự thêm (giữ thứ tự). */
    var extra: List<String>
        get() = str("extra").split(",").filter { it.isNotBlank() }
        set(v) = setStr("extra", v.joinToString(","))

    /** Ứng dụng đã đóng băng. */
    var frozen: List<String>
        get() = str("frozen").split(",").filter { it.isNotBlank() }
        set(v) = setStr("frozen", v.joinToString(","))
}

/** Chọn chuỗi theo ngôn ngữ đang dùng. */
fun tr(vi: String, en: String): String = if (Prefs.lang == "en") en else vi

/** Log hiển thị ở tab Terminal. Singleton nên không mất khi Activity bị tạo lại (đổi DPI). */
object TerminalLog {
    val lines = ArrayList<String>()
    @Volatile var percent = 0
    var listener: (() -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())

    init { lines.add("TERMINAL // SHIZUKU SHELL v2.0 — ready") }

    fun add(s: String) {
        synchronized(lines) {
            lines.add(s)
            while (lines.size > 400) lines.removeAt(0)
        }
        ping()
    }

    fun progress(p: Int) { percent = p.coerceIn(0, 100); ping() }

    fun snapshot(): String = synchronized(lines) { lines.joinToString("\n") }

    private fun ping() { main.post { listener?.invoke() } }
}

/** Chạy lệnh Shizuku trên luồng nền, ghi log, báo kết quả về luồng chính. */
object Runner {
    val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val bg = Executors.newSingleThreadExecutor()

    fun sh(c: String, quiet: Boolean = false): ShResult {
        if (!quiet) TerminalLog.add("$ $c")
        val r = ShizukuShell.exec(c)
        if (!quiet && r.out.isNotBlank()) {
            TerminalLog.add(r.out.lines().take(6).joinToString("\n") { "  $it" })
        }
        if (!quiet && r.code != 0) TerminalLog.add("  ⚠ exit=${r.code}")
        return r
    }

    fun job(title: String, onDone: ((Boolean) -> Unit)? = null, body: () -> Boolean) {
        io.execute {
            if (!ShizukuShell.isReady()) {
                TerminalLog.add("✖ " + tr("Shizuku chưa chạy / chưa cấp quyền", "Shizuku not running / not granted"))
                main.post { onDone?.invoke(false) }
                return@execute
            }
            TerminalLog.add("▶ $title")
            TerminalLog.progress(0)
            val ok = try { body() } catch (t: Throwable) {
                TerminalLog.add("✖ ${t.message}")
                false
            }
            TerminalLog.progress(100)
            TerminalLog.add(if (ok) "✔ " + tr("Hoàn tất", "Done") else "⚠ " + tr("Xong, có lệnh báo lỗi", "Finished with warnings"))
            main.post { onDone?.invoke(ok) }
        }
    }

    fun steps(title: String, cmds: List<String>, onDone: ((Boolean) -> Unit)? = null) {
        job(title, onDone) {
            var ok = true
            cmds.forEachIndexed { i, c ->
                if (sh(c).code != 0) ok = false
                TerminalLog.progress((i + 1) * 100 / cmds.size)
            }
            ok
        }
    }

    /** Lệnh chạy ngầm trên luồng phụ, không log, bỏ qua lỗi (vd. gói chưa cài). */
    fun background(cmds: List<String>) {
        bg.execute {
            if (!ShizukuShell.isReady()) return@execute
            cmds.forEach { c ->
                val r = ShizukuShell.exec(c)
                TerminalLog.add("  ↳ bg: ${c.substringAfterLast(' ')} " + if (r.code == 0) "OK" else tr("bỏ qua", "skipped"))
            }
        }
    }
}

/** 3 mức Virtual Canvas, tính từ gốc 720x1600 @ 360 DPI. */
enum class Buff(val size: String?, val dpi: Int?) {
    NONE(null, null),
    YEU("1080x2400", 540),
    TRUNG("1260x2800", 630),
    MANH("1440x3200", 720)
}

object BuffManager {
    @Volatile var busy = false
    var onChange: (() -> Unit)? = null

    private val FF = listOf("com.dts.freefireth", "com.dts.freefiremax")

    private fun anim(v: Int) =
        listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
            .map { "settings put global $it $v" }

    private fun notifyChange() { Runner.main.post { onChange?.invoke() } }

    private fun detect(): Buff {
        val out = Runner.sh("wm size", true).out
        return Buff.values().firstOrNull { it.size != null && out.contains("Override size: ${it.size}") } ?: Buff.NONE
    }

    fun apply(t: Buff, onDone: (Boolean) -> Unit) {
        if (busy) return
        if (!ShizukuShell.isReady()) { onDone(false); return }
        busy = true
        Prefs.buff = t.name
        notifyChange()

        val title = if (t == Buff.NONE) "BUFF MÀN • " + tr("TẮT", "OFF") else "BUFF MÀN • ${t.name} ${t.size} @${t.dpi}dpi"
        Runner.job(title, { ok -> busy = false; notifyChange(); onDone(ok) }) {
            val cmds: List<String> = if (t == Buff.NONE) {
                listOf("wm size reset", "wm density reset") + anim(1) + "settings put system pointer_speed 0"
            } else {
                listOf(
                    "wm size ${t.size}",
                    "wm density ${t.dpi}",
                    "settings put system pointer_speed 0",
                    "am kill-all",
                    "pm trim-caches 999G"
                ) + anim(0)
            }
            var ok = true
            cmds.forEachIndexed { i, c ->
                if (Runner.sh(c).code != 0) ok = false
                TerminalLog.progress((i + 1) * 90 / cmds.size)
            }
            if (t != Buff.NONE) {
                Runner.background(FF.map { "cmd package compile -m speed-profile -f $it" })
            }
            // Đợi hệ thống áp DPI xong rồi mới đồng bộ trạng thái, tránh báo lỗi nhầm.
            Thread.sleep(300)
            val real = detect()
            Prefs.buff = real.name
            if (real != t) {
                TerminalLog.add("⚠ " + tr(
                    "Máy không giữ mức ${t.name} (đang là ${real.name}).",
                    "Device did not keep ${t.name} (now ${real.name})."
                ))
                ok = false
            }
            ok
        }
    }
}
