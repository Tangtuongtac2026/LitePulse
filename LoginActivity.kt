package com.tanhoistore.fixlag

import android.accounts.AccountManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * PHẦN A — Đăng nhập bằng cách chọn tài khoản có sẵn trên máy (không cần Google Cloud API Key).
 * Lần sau mở app: đã lưu trạng thái -> vào thẳng MainActivity.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var overlay: View

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) proceed("google")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        if (Prefs.loggedIn) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        window.statusBarColor = C.BG
        window.navigationBarColor = C.BG

        val form = buildForm()
        form.applySystemBarsPadding()
        overlay = buildOverlay()

        val root = FrameLayout(this)
        root.addView(CyberGridView(this), FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(form, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
    }

    private fun buildForm(): ScrollView {
        val col = vbox(20).apply { gravity = Gravity.CENTER }

        // Logo + tiêu đề + huy hiệu v2.0
        col.addView(img(R.drawable.ic_crown_shield), lp(dp(84), dp(84)))

        val titleRow = hbox().apply { gravity = Gravity.CENTER }
        titleRow.addView(GoldText(this).apply {
            text = "TANHOISTORE VIP"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.04f
        })
        titleRow.addView(pill("v2.0", C.CYAN, Color.BLACK, 10f), lp(WRAP, WRAP, l = 8))
        col.addView(titleRow, lp(WRAP, WRAP, t = 12))

        // Admin: KuroVex + tích xanh 16dp
        val admin = hbox().apply {
            addView(tv("Admin: KuroVex", 14f, C.TEXT, true))
            addView(img(R.drawable.ic_verified_badge), lp(dp(16), dp(16), l = 4))
        }
        col.addView(admin, lp(WRAP, WRAP, t = 6, b = 24))

        // Khung đăng nhập (bo 20dp, nền kính tối, viền Gradient Vàng - Cyan)
        val inner = vbox(16)
        inner.addView(
            iconButton(R.drawable.ic_google_g, tr("Tiếp tục với Google", "Continue with Google"),
                Color.WHITE, Color.BLACK, 12) { googleFlow() },
            lp(MATCH, dp(48))
        )
        inner.addView(
            iconButton(R.drawable.ic_facebook_f, tr("Tiếp tục với Facebook", "Continue with Facebook"),
                C.FB, Color.WHITE, 12) { facebookFlow() },
            lp(MATCH, dp(48), t = 12)
        )
        val hwid = tv("HWID: KV2-${hwid()}", 12f, C.CYAN, false, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rect(C.DARK, 8, 0xFF2A3547.toInt(), 1)
        }
        inner.addView(hwid, lp(MATCH, WRAP, t = 14))
        col.addView(gradientBorder(inner, 20), lp(MATCH, WRAP))

        // Nút Zalo dạng viên thuốc (cao 40dp, nền tối, viền xanh Zalo)
        col.addView(
            iconButton(R.drawable.ic_zalo, tr("Liên hệ Zalo Admin • Hỗ trợ 24/7", "Contact Zalo Admin • 24/7 support"),
                C.DARK, C.TEXT, 20, 12f, C.ZALO) { openZalo(this) },
            lp(MATCH, dp(40), t = 18)
        )

        col.addView(
            tv("Bảo mật VIP v2.0 • An toàn 100%", 11f, C.DIM).apply { alpha = 0.6f; gravity = Gravity.CENTER },
            lp(MATCH, WRAP, t = 16)
        )

        return ScrollView(this).apply {
            isFillViewport = true
            addView(col, FrameLayout.LayoutParams(MATCH, WRAP))
        }
    }

    private fun buildOverlay(): View {
        val box = vbox(24).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(0xDD000000.toInt())
            isClickable = true // chặn chạm xuyên qua khi đang loading
            visibility = View.GONE
        }
        box.addView(ProgressBar(this).apply { indeterminateTintList = ColorStateList.valueOf(C.CYAN) }, lp(dp(48), dp(48)))
        box.addView(
            tv(tr("Đang đồng bộ tài khoản v2.0...", "Syncing account v2.0..."), 14f, C.TEXT, true),
            lp(WRAP, WRAP, t = 14)
        )
        return box
    }

    private fun hwid(): String =
        (Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN")
            .take(12).uppercase()

    /** Mở trình chọn tài khoản Google có sẵn trên máy. */
    @Suppress("DEPRECATION")
    private fun googleFlow() {
        try {
            picker.launch(
                AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)
            )
        } catch (_: Throwable) {
            Toast.makeText(this, tr("Máy không mở được trình chọn tài khoản Google", "Cannot open the Google account chooser"), Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Kiểm tra tài khoản Facebook qua AccountManager; từ Android 8+ app thường không thấy
     * tài khoản của app khác nên luôn có hộp thoại xác nhận dự phòng.
     */
    private fun facebookFlow() {
        val acc = try {
            AccountManager.get(this).getAccountsByType("com.facebook.auth.login").firstOrNull()
        } catch (_: Throwable) { null }
        val msg = if (acc != null)
            tr("Tìm thấy tài khoản Facebook: ${acc.name}\nTiếp tục với tài khoản này?", "Found Facebook account: ${acc.name}\nContinue with it?")
        else
            tr("Xác nhận bạn đang dùng tài khoản Facebook trên máy này?", "Confirm you are using a Facebook account on this device?")
        AlertDialog.Builder(this)
            .setTitle("Facebook")
            .setMessage(msg)
            .setPositiveButton(tr("Xác nhận", "Confirm")) { _, _ -> proceed("facebook") }
            .setNegativeButton(tr("Hủy", "Cancel"), null)
            .show()
    }

    /** Loading 1.5 giây -> lưu trạng thái -> sang Màn hình Chính. */
    private fun proceed(provider: String) {
        overlay.visibility = View.VISIBLE
        Handler(Looper.getMainLooper()).postDelayed({
            if (isFinishing) return@postDelayed
            Prefs.loggedIn = true
            Prefs.provider = provider
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, 1500)
    }
}
