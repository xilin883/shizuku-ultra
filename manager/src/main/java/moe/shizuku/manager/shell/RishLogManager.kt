package moe.shizuku.manager.shell

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object RishLogManager {

    private const val FILE_NAME = "rish.log"
    private const val MAX_BYTES = 128 * 1024L

    private fun logFile(context: Context): File = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun append(context: Context, status: String, detail: String) {
        runCatching {
            val file = logFile(context)
            if (file.exists() && file.length() > MAX_BYTES) {
                val tail = file.readText(Charsets.UTF_8).takeLast((MAX_BYTES / 2).toInt())
                file.writeText(tail, Charsets.UTF_8)
            }
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            file.appendText("[$ts] $status | $detail\n", Charsets.UTF_8)
        }
    }

    @Synchronized
    fun read(context: Context): String {
        val file = logFile(context)
        if (!file.exists()) return ""
        return runCatching { file.readText(Charsets.UTF_8).trim() }.getOrDefault("")
    }

    @Synchronized
    fun clear(context: Context) {
        runCatching {
            val file = logFile(context)
            if (file.exists()) file.writeText("", Charsets.UTF_8)
        }
    }
}
