package moe.shizuku.manager.module

import android.content.Context
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream

enum class ModuleType {
    SHIZUKU,
    KSU_COMPAT
}

data class ShizukuModule(
    val id: String,
    val name: String,
    val version: String,
    val versionCode: String,
    val author: String,
    val description: String,
    val enabled: Boolean,
    val hasAction: Boolean,
    val hasService: Boolean,
    val hasWebUi: Boolean,
    val moduleType: ModuleType,
    val hasKsuOverlay: Boolean,
    val dirPath: String
)

data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
)

object ModuleManager {

    private val servicesTriggered = AtomicBoolean(false)

    fun modulesRoot(context: Context): File {
        val root = File(context.filesDir, "modules")
        if (!root.exists()) {
            root.mkdirs()
        }
        // Ensure UID 2000 (shell) can traverse filesDir/modules
        runCatching {
            context.filesDir.setExecutable(true, false)
            root.setReadable(true, false)
            root.setExecutable(true, false)
        }
        return root
    }

    fun listModules(context: Context): List<ShizukuModule> {
        val root = modulesRoot(context)
        val dirs = root.listFiles { f -> f.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val propFile = File(dir, "module.prop")
            if (!propFile.exists()) return@mapNotNull null
            val props = Properties()
            runCatching {
                propFile.bufferedReader(Charsets.UTF_8).use { props.load(it) }
            }
            val id = props.getProperty("id")?.trim()?.takeIf { it.isNotEmpty() } ?: dir.name
            val name = props.getProperty("name")?.trim()?.takeIf { it.isNotEmpty() } ?: id
            val version = props.getProperty("version")?.trim() ?: "v1.0"
            val versionCode = props.getProperty("versionCode")?.trim() ?: "1"
            val author = props.getProperty("author")?.trim() ?: "Unknown"
            val description = props.getProperty("description")?.trim() ?: ""
            val disabled = File(dir, "disable").exists()
            val explicitType = props.getProperty("type")?.trim()?.lowercase()
            val hasKsuOverlay = listOf(
                "system", "vendor", "product", "zygisk",
                "post-fs-data.sh", "boot-completed.sh", "sepolicy.rule", "customize.sh"
            ).any { File(dir, it).exists() }
            val moduleType = if (explicitType == "shizuku" || !hasKsuOverlay) {
                ModuleType.SHIZUKU
            } else {
                ModuleType.KSU_COMPAT
            }
            ShizukuModule(
                id = id,
                name = name,
                version = version,
                versionCode = versionCode,
                author = author,
                description = description,
                enabled = !disabled,
                hasAction = File(dir, "action.sh").exists(),
                hasService = File(dir, "service.sh").exists(),
                hasWebUi = File(dir, "webroot/index.html").exists(),
                moduleType = moduleType,
                hasKsuOverlay = hasKsuOverlay,
                dirPath = dir.absolutePath
            )
        }.sortedBy { it.name.lowercase() }
    }

    fun setModuleEnabled(module: ShizukuModule, enabled: Boolean) {
        val disableFile = File(module.dirPath, "disable")
        if (enabled) {
            if (disableFile.exists()) disableFile.delete()
        } else {
            if (!disableFile.exists()) disableFile.createNewFile()
        }
    }

    fun removeModule(module: ShizukuModule) {
        File(module.dirPath).deleteRecursively()
    }

    fun installFromZip(context: Context, inputStream: InputStream): Result<ShizukuModule> {
        return runCatching {
            val tempDir = File(context.cacheDir, "mod_tmp_${System.currentTimeMillis()}")
            tempDir.mkdirs()
            try {
                ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val safeName = entry.name.replace("\\", "/")
                        if (safeName.contains("..")) continue
                        val outFile = File(tempDir, safeName)
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().use { fos ->
                                while (true) {
                                    val count = zis.read(buffer)
                                    if (count <= 0) break
                                    fos.write(buffer, 0, count)
                                }
                            }
                        }
                        zis.closeEntry()
                    }
                }

                // Support zip with a single top-level folder or direct module.prop
                val moduleRoot = if (File(tempDir, "module.prop").exists()) {
                    tempDir
                } else {
                    tempDir.listFiles()?.firstOrNull { it.isDirectory && File(it, "module.prop").exists() }
                        ?: error("无效模块：压缩包内未找到 module.prop")
                }

                val props = Properties().apply {
                    File(moduleRoot, "module.prop").bufferedReader(Charsets.UTF_8).use { load(it) }
                }
                val id = props.getProperty("id")?.trim()?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    ?.takeIf { it.isNotEmpty() }
                    ?: error("无效模块：module.prop 缺少 id")

                val explicitShizuku = props.getProperty("type")?.trim()?.equals("shizuku", ignoreCase = true) == true
                val hasRunnable = File(moduleRoot, "action.sh").exists() ||
                    File(moduleRoot, "service.sh").exists() ||
                    File(moduleRoot, "webroot/index.html").exists()
                val isKsuSystemOnly = !explicitShizuku && !hasRunnable && listOf(
                    "system", "vendor", "product", "zygisk", "post-fs-data.sh", "sepolicy.rule"
                ).any { File(moduleRoot, it).exists() }
                if (isKsuSystemOnly) {
                    error("这是 KernelSU/Magisk 系统挂载模块，Shizuku 无法挂载系统分区")
                }

                val targetDir = File(modulesRoot(context), id)
                if (targetDir.exists()) targetDir.deleteRecursively()
                moduleRoot.copyRecursively(targetDir, overwrite = true)
                makeWorldReadableExecutable(targetDir)

                listModules(context).firstOrNull { it.id == id }
                    ?: error("安装后未能读取模块信息")
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    suspend fun installFromUrl(context: Context, urlString: String): Result<ShizukuModule> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                }
                conn.inputStream.use { stream ->
                    installFromZip(context, stream).getOrThrow()
                }
            }
        }
    }

    fun installDemoModule(context: Context): ShizukuModule {
        val id = "uid2000_toolbox"
        val dir = File(modulesRoot(context), id)
        if (dir.exists()) dir.deleteRecursively()
        dir.mkdirs()

        File(dir, "module.prop").writeText(
            """
            id=$id
            name=Shizuku 工具箱
            version=v1.0.0
            versionCode=1
            type=shizuku
            author=Shizuku Miuix
            description=演示模块：支持 action.sh 脚本运行与 KSU 标准 WebUI（直接调用 UID 2000 Shell）
            """.trimIndent()
        )

        File(dir, "action.sh").writeText(
            """
            #!/system/bin/sh
            echo "=== Shizuku 模块执行环境 ==="
            echo "当前用户: $(id)"
            echo "设备型号: $(getprop ro.product.model)"
            echo "Android 版本: $(getprop ro.build.version.release)"
            echo "已安装应用数: $(pm list packages | wc -l)"
            echo "执行完成!"
            """.trimIndent()
        )

        val webroot = File(dir, "webroot")
        webroot.mkdirs()
        File(webroot, "index.html").writeText(
            """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>UID 2000 工具箱</title>
              <style>
                body { font-family: system-ui, sans-serif; margin: 0; padding: 18px; background: #101216; color: #f1f5f9; }
                .card { background: #1c2028; border-radius: 16px; padding: 16px; margin-bottom: 14px; }
                h2 { margin: 0 0 8px 0; font-size: 18px; }
                p { margin: 0 0 12px 0; font-size: 13px; color: #94a3b8; }
                button { background: #3b82f6; color: #fff; border: 0; border-radius: 12px; padding: 10px 16px; font-size: 14px; font-weight: 600; margin-right: 8px; margin-bottom: 8px; }
                pre { background: #0b0d10; border-radius: 12px; padding: 12px; font-size: 12px; white-space: pre-wrap; word-break: break-all; color: #86efac; }
              </style>
            </head>
            <body>
              <div class="card">
                <h2>UID 2000 WebUI 示例</h2>
                <p>通过 KSU 兼容的 ksu.exec() 接口直接在网页中调用 Shizuku Shell</p>
                <button onclick="runCmd('id')">查看当前 UID</button>
                <button onclick="runCmd('pm list packages -3 | head -n 15')">前15个第三方应用</button>
                <button onclick="runCmd('dumpsys battery')">查看电池状态</button>
              </div>
              <pre id="out">点击上方按钮以 UID 2000 执行命令...</pre>
              <script>
                function runCmd(cmd) {
                  document.getElementById('out').textContent = '执行中: ' + cmd + ' ...';
                  var cb = '__cb_' + Date.now();
                  window[cb] = function(code, stdout, stderr) {
                    delete window[cb];
                    document.getElementById('out').textContent =
                      '[exit=' + code + ']\n' + (stdout || '') + (stderr ? '\n[stderr]\n' + stderr : '');
                  };
                  ksu.exec(cmd, '{}', cb);
                }
              </script>
            </body>
            </html>
            """.trimIndent()
        )

        makeWorldReadableExecutable(dir)
        return listModules(context).first { it.id == id }
    }

    private fun makeWorldReadableExecutable(dir: File) {
        dir.walkTopDown().forEach { f ->
            f.setReadable(true, false)
            f.setExecutable(true, false)
        }
    }

    suspend fun runUid2000Command(command: String, workingDir: String? = null): CommandResult {
        return withContext(Dispatchers.IO) {
            if (!Shizuku.pingBinder()) {
                return@withContext CommandResult(-1, "", "Shizuku 服务未运行，请先启动服务")
            }
            try {
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                val process = method.invoke(
                    null,
                    arrayOf("sh", "-c", command),
                    null,
                    workingDir
                ) as java.lang.Process

                val outBytes = ByteArrayOutputStream()
                val errBytes = ByteArrayOutputStream()
                val t1 = Thread { process.inputStream.copyTo(outBytes) }
                val t2 = Thread { process.errorStream.copyTo(errBytes) }
                t1.start()
                t2.start()
                val code = process.waitFor()
                t1.join(3000)
                t2.join(3000)
                CommandResult(
                    exitCode = code,
                    stdout = outBytes.toString("UTF-8").trimEnd(),
                    stderr = errBytes.toString("UTF-8").trimEnd()
                )
            } catch (tr: Throwable) {
                CommandResult(-1, "", tr.message ?: tr.toString())
            }
        }
    }

    suspend fun runModuleAction(module: ShizukuModule): CommandResult {
        val actionFile = File(module.dirPath, "action.sh")
        if (!actionFile.exists()) {
            return CommandResult(-1, "", "该模块没有 action.sh")
        }
        return runUid2000Command("sh \"${actionFile.absolutePath}\"", module.dirPath)
    }

    fun triggerEnabledServicesAsync(context: Context) {
        if (!Shizuku.pingBinder()) return
        if (!servicesTriggered.compareAndSet(false, true)) return
        Thread {
            listModules(context).filter { it.enabled && it.hasService }.forEach { mod ->
                val svc = File(mod.dirPath, "service.sh")
                runCatching {
                    val method = Shizuku::class.java.getDeclaredMethod(
                        "newProcess",
                        Array<String>::class.java,
                        Array<String>::class.java,
                        String::class.java
                    )
                    method.isAccessible = true
                    method.invoke(null, arrayOf("sh", svc.absolutePath), null, mod.dirPath)
                }
            }
        }.start()
    }
}
