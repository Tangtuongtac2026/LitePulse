package com.tanhoistore.fixlag

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

data class ShResult(val code: Int, val out: String)

/**
 * Chạy lệnh shell qua Shizuku bằng reflection (Shizuku 13.1.5: newProcess() là private).
 * Nếu dự án của bạn đã có hàm reflection riêng, chỉ cần thay thân hàm exec() bằng hàm đó
 * (giữ nguyên chữ ký exec(cmd: String): ShResult) — toàn bộ v2.0 sẽ dùng lại.
 */
object ShizukuShell {

    private val newProcess by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
    }

    fun binderAlive(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }

    fun granted(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun isReady(): Boolean = binderAlive() && granted()

    fun request() {
        try { if (!Shizuku.isPreV11()) Shizuku.requestPermission(1001) } catch (_: Throwable) {}
    }

    fun exec(cmd: String): ShResult = try {
        val p = newProcess.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val err = StringBuilder()
        val t = Thread {
            try { p.errorStream.bufferedReader().forEachLine { err.appendLine(it) } } catch (_: Throwable) {}
        }
        t.start()
        val out = p.inputStream.bufferedReader().readText()
        val code = p.waitFor()
        t.join(500)
        ShResult(code, (out + "\n" + err).trim())
    } catch (t: Throwable) {
        ShResult(-1, (t.cause ?: t).message ?: "error")
    }
}
