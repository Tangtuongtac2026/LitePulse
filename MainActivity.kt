package com.tanhoistore.fixlag

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.TextViewCompat
import rikka.shizuku.Shizuku

/**
 * PHẦN B — Màn hình chính 4 tab. Mọi UI dựng bằng code (Ui.kt) nên không cần layout XML.
 * Activity có thể bị tạo lại khi Buff Màn đổi DPI: toàn bộ trạng thái nằm trong Prefs / TerminalLog / BuffManager.
 */
class MainActivity : AppCompatActivity() {

    private val ui = Handler(Looper.getMainLooper())
    val refreshers = ArrayList<() -> Unit>()
    var buffRender: (() -> Unit)? = null
    var terminalRender: (() -> Unit)? = null

    private lateinit var shizDot: View
    private lateinit var shizTxt: TextView
    private val pages = ArrayList<View>()
    private val navs = ArrayList<TextView>()

    private val onBinder = Shizuku.OnBinderReceivedListener { runOnUiThread { updateShizuku() } }
    private val onDead = Shizuku.OnBinderDeadListener { runOnUiThread { updateShizuku() } }
    private val onPerm = Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { updateShizuku() } }

    private val tick = object : Runnable {
        override fun run() {
            refreshers.forEach { it() }
            updateShizuku()
            ui.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        if (!Prefs.loggedIn) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        window.statusBarColor = C.BG
        window.navigationBarColor = C.BG

        val header = buildHeader()
        val content = FrameLayout(this)
        pages += listOf(buildHome(), buildGames(), buildTools(), buildTerminal())
        pages.forEach { content.addView(it, FrameLayout.LayoutParams(MATCH, MATCH)) }
        val nav = buildNav()

        val body = vbox()
        body.addView(header, lp(MATCH, WRAP))
        body.addView(content, lp(MATCH, 0, 1f))
        body.addView(nav, lp(MATCH, WRAP))
        body.applySystemBarsPadding()

        val root = FrameLayout(this)
        root.addView(CyberGridView(this), FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(body, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
        showTab(0)

        try {
            Shizuku.addBinderReceivedListenerSticky(onBinder)
            Shizuku.addBinderDeadListener(onDead)
            Shizuku.addRequestPermissionResultListener(onPerm)
        } catch (_: Throwable) {}
    }

    override fun onStart() {
        super.onStart()
        if (!::shizDot.isInitialized) return
        TerminalLog.listener = { terminalRender?.invoke() }
        BuffManager.onChange = { buffRender?.invoke() }
        terminalRender?.invoke()
        buffRender?.invoke()
        tick.run()
    }

    override fun onStop() {
        super.onStop()
        TerminalLog.listener = null
        BuffManager.onChange = null
        ui.removeCallbacks(tick)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            Shizuku.removeBinderReceivedListener(onBinder)
            Shizuku.removeBinderDeadListener(onDead)
            Shizuku.removeRequestPermissionResultListener(onPerm)
        } catch (_: Throwable) {}
    }

    // ---------- Header cố định ở mọi tab ----------

    private fun buildHeader(): View {
        val row = hbox().apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(0xCC0B1018.toInt())
        }
        row.addView(img(R.drawable.ic_crown_shield), lp(dp(34), dp(34)))

        val title = GoldText(this).apply {
            text = "TANHOISTORE VIP v2.0"
            typeface = Typeface.DEFAULT_BOLD
            setSingleLine()
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, 9, 14, 1, TypedValue.COMPLEX_UNIT_SP)
        }
        val admin = hbox()
        admin.addView(tv("Admin: KuroVex", 11f, C.TEXT, true))
        admin.addView(img(R.drawable.ic_verified_badge), lp(dp(14), dp(14), l = 3))
        val left = vbox()
        left.addView(title, lp(MATCH, WRAP))
        left.addView(admin, lp(WRAP, WRAP, t = 2))
        row.addView(left, lp(0, WRAP, 1f, l = 8))

        // Thẻ trạng thái Shizuku
        shizDot = View(this)
        shizTxt = tv("", 9.5f, C.TEXT, true)
        val shiz = hbox(6).apply {
            background = neon(C.CYAN, 10)
            addView(shizDot, lp(dp(8), dp(8), r = 5))
            addView(shizTxt)
            setOnClickListener { connectShizuku() }
        }
        // Thẻ Zalo Admin (không hiện số điện thoại)
        val zalo = hbox(6).apply {
            background = neon(C.ZALO, 10)
            addView(img(R.drawable.ic_zalo), lp(dp(16), dp(16), r = 5))
            addView(tv("Zalo Admin", 10f, C.TEXT, true))
            setOnClickListener { openZalo(this@MainActivity) }
        }
        val right = vbox()
        right.addView(shiz, lp(MATCH, WRAP))
        right.addView(zalo, lp(MATCH, WRAP, t = 4))
        row.addView(right, lp(WRAP, WRAP, l = 6))
        return row
    }

    // ---------- Bottom navigation ----------

    private fun buildNav(): View {
        val bar = hbox().apply {
            setBackgroundColor(0xFF0B1018.toInt())
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        val items = listOf(
            "🏠" to tr("Trang chủ", "Home"),
            "🎮" to tr("Trò chơi", "Games"),
            "🛠" to tr("Công cụ", "Tools"),
            "⌨" to "Terminal"
        )
        items.forEachIndexed { i, (icon, name) ->
            val t = TextView(this).apply {
                text = "$icon\n$name"
                gravity = Gravity.CENTER
                textSize = 10.5f
                setPadding(0, dp(5), 0, dp(5))
                setOnClickListener { showTab(i) }
            }
            navs += t
            bar.addView(t, lp(0, WRAP, 1f, l = 3, r = 3))
        }
        return bar
    }

    fun showTab(i: Int) {
        pages.forEachIndexed { k, v -> v.visibility = if (k == i) View.VISIBLE else View.GONE }
        navs.forEachIndexed { k, t ->
            val sel = k == i
            t.setTextColor(if (sel) C.CYAN else C.DIM)
            t.background = if (sel) rect(0x2200E5FF, 12, C.CYAN, 1) else null
        }
    }

    // ---------- Shizuku ----------

    fun updateShizuku() {
        if (!::shizDot.isInitialized) return
        val alive = ShizukuShell.binderAlive()
        val ok = alive && ShizukuShell.granted()
        shizDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (ok) C.GREEN else C.RED)
        }
        shizTxt.text = when {
            ok -> "Shizuku: Connected"
            alive -> tr("Chưa cấp quyền", "No permission")
            else -> tr("Chưa chạy", "Not running")
        }
    }

    /** Bấm thẻ Shizuku: chưa chạy -> mở app Shizuku; chưa cấp quyền -> xin quyền. */
    fun connectShizuku() {
        when {
            !ShizukuShell.binderAlive() -> {
                val i = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                if (i != null) startActivity(i)
                else toast(tr("Chưa cài Shizuku — hãy cài và khởi động Shizuku", "Shizuku not installed — install and start it"))
            }
            !ShizukuShell.granted() -> ShizukuShell.request()
            else -> toast(tr("Shizuku đã kết nối", "Shizuku connected"))
        }
    }

    /** Dùng trước mọi lệnh cần quyền shell. */
    fun requireShizuku(): Boolean {
        if (ShizukuShell.isReady()) return true
        toast(tr("Cần kết nối Shizuku trước", "Connect Shizuku first"))
        if (ShizukuShell.binderAlive() && !ShizukuShell.granted()) ShizukuShell.request()
        return false
    }

    // ---------- Hành động dùng chung giữa các tab ----------

    /** Chọn mức Buff Màn; bấm lại đúng mức đang bật = tắt (khôi phục mặc định). */
    fun applyBuff(b: Buff) {
        if (BuffManager.busy) { toast(tr("Đang áp dụng, đợi một chút...", "Applying, please wait...")); return }
        if (!requireShizuku()) return
        val target = if (Prefs.buff == b.name) Buff.NONE else b
        val app = applicationContext
        BuffManager.apply(target) { ok ->
            val msg = if (ok) tr("✔ Buff màn: ${target.name}", "✔ Screen buff: ${target.name}")
            else tr("⚠ Có lỗi, xem tab Terminal", "⚠ Error, see Terminal tab")
            android.widget.Toast.makeText(app, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Nút lớn "KÍCH HOẠT FIX LAG • KẾT NỐI SHIZUKU". Thay thân hàm bằng logic Fix Lag cũ nếu bạn muốn giữ nguyên. */
    fun activateFixLag() {
        if (!ShizukuShell.isReady()) { connectShizuku(); return }
        showTab(3)
        Runner.steps(
            tr("KÍCH HOẠT FIX LAG", "ACTIVATE FIX LAG"),
            listOf("am kill-all", "pm trim-caches 999G")
        ) { ok -> toast(if (ok) tr("✔ Đã tối ưu xong", "✔ Optimized") else tr("⚠ Xem Terminal", "⚠ See Terminal")) }
    }

    fun logout() {
        Prefs.loggedIn = false
        Prefs.provider = ""
        startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
