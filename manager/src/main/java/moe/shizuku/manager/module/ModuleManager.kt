package moe.shizuku.manager.module

import android.content.Context
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.application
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
                        ?: error(string(R.string.module_error_invalid_no_prop))
                }

                val props = Properties().apply {
                    File(moduleRoot, "module.prop").bufferedReader(Charsets.UTF_8).use { load(it) }
                }
                val id = props.getProperty("id")?.trim()?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    ?.takeIf { it.isNotEmpty() }
                    ?: error(string(R.string.module_error_invalid_no_id))

                val explicitShizuku = props.getProperty("type")?.trim()?.equals("shizuku", ignoreCase = true) == true
                val hasRunnable = File(moduleRoot, "action.sh").exists() ||
                    File(moduleRoot, "service.sh").exists() ||
                    File(moduleRoot, "webroot/index.html").exists()
                val isKsuSystemOnly = !explicitShizuku && !hasRunnable && listOf(
                    "system", "vendor", "product", "zygisk", "post-fs-data.sh", "sepolicy.rule"
                ).any { File(moduleRoot, it).exists() }
                if (isKsuSystemOnly) {
                    error(string(R.string.module_error_ksu_system))
                }

                val targetDir = File(modulesRoot(context), id)
                if (targetDir.exists()) targetDir.deleteRecursively()
                moduleRoot.copyRecursively(targetDir, overwrite = true)
                makeWorldReadableExecutable(targetDir)

                listModules(context).firstOrNull { it.id == id }
                    ?: error(string(R.string.module_error_read_after_install))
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
            name=${context.getString(R.string.demo_module_name)}
            version=v1.0.0
            versionCode=1
            type=shizuku
            author=Shizuku Miuix
            description=${context.getString(R.string.demo_module_description)}
            """.trimIndent()
        )

        val actionUser = context.getString(R.string.demo_module_action_user, "___VALUE___").replace("___VALUE___", "\$(id)")
        val actionModel = context.getString(R.string.demo_module_action_model, "___VALUE___").replace("___VALUE___", "\$(getprop ro.product.model)")
        val actionAndroid = context.getString(R.string.demo_module_action_android, "___VALUE___").replace("___VALUE___", "\$(getprop ro.build.version.release)")
        val actionPackages = context.getString(R.string.demo_module_action_packages, "___VALUE___").replace("___VALUE___", "\$(pm list packages | wc -l)")
        File(dir, "action.sh").writeText(
            """
            #!/system/bin/sh
            echo "${escapeShell(context.getString(R.string.demo_module_action_header))}"
            echo "${escapeShell(actionUser)}"
            echo "${escapeShell(actionModel)}"
            echo "${escapeShell(actionAndroid)}"
            echo "${escapeShell(actionPackages)}"
            echo "${escapeShell(context.getString(R.string.demo_module_action_done))}"
            """.trimIndent()
        )

        val webroot = File(dir, "webroot")
        webroot.mkdirs()
        File(webroot, "index.html").writeText(
            """
            <!DOCTYPE html>
            <html lang="${escapeHtml(context.resources.configuration.locales[0].toLanguageTag())}">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>${escapeHtml(context.getString(R.string.demo_module_webui_title))}</title>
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
                <h2>${escapeHtml(context.getString(R.string.demo_module_webui_heading))}</h2>
                <p>${escapeHtml(context.getString(R.string.demo_module_webui_summary))}</p>
                <button onclick="runCmd('id')">${escapeHtml(context.getString(R.string.demo_module_webui_uid))}</button>
                <button onclick="runCmd('pm list packages -3 | head -n 15')">${escapeHtml(context.getString(R.string.demo_module_webui_packages))}</button>
                <button onclick="runCmd('dumpsys battery')">${escapeHtml(context.getString(R.string.demo_module_webui_battery))}</button>
              </div>
              <pre id="out">${escapeHtml(context.getString(R.string.demo_module_webui_placeholder))}</pre>
              <script>
                function runCmd(cmd) {
                  document.getElementById('out').textContent = ${jsString(context.getString(R.string.demo_module_webui_running, "___CMD___"))}.replace('___CMD___', cmd);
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

    private fun startPrivilegedProcess(cmd: Array<String>, workingDir: String?): java.lang.Process {
        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
        val effectiveDir = if (
            uid != 0 &&
            workingDir != null &&
            (workingDir.startsWith("/data/user/") || workingDir.startsWith("/data/data/"))
        ) {
            "/data/local/tmp"
        } else {
            workingDir
        }
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(null, cmd, null, effectiveDir) as java.lang.Process
    }

    private fun collectProcessResult(process: java.lang.Process): CommandResult {
        val outBytes = ByteArrayOutputStream()
        val errBytes = ByteArrayOutputStream()
        val t1 = Thread { process.inputStream.copyTo(outBytes) }
        val t2 = Thread { process.errorStream.copyTo(errBytes) }
        t1.start()
        t2.start()
        val code = process.waitFor()
        t1.join(3000)
        t2.join(3000)
        return CommandResult(
            exitCode = code,
            stdout = outBytes.toString("UTF-8").trimEnd(),
            stderr = errBytes.toString("UTF-8").trimEnd()
        )
    }

    suspend fun runUid2000Command(command: String, workingDir: String? = null): CommandResult {
        return withContext(Dispatchers.IO) {
            if (!Shizuku.pingBinder()) {
                return@withContext CommandResult(-1, "", string(R.string.module_error_service_not_running))
            }
            try {
                val process = startPrivilegedProcess(arrayOf("sh", "-c", command), workingDir)
                collectProcessResult(process)
            } catch (tr: Throwable) {
                CommandResult(-1, "", tr.message ?: tr.toString())
            }
        }
    }

    suspend fun runModuleAction(module: ShizukuModule): CommandResult {
        val actionFile = File(module.dirPath, "action.sh")
        if (!actionFile.exists()) {
            return CommandResult(-1, "", string(R.string.module_error_no_action))
        }
        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
        if (uid == 0) {
            return runUid2000Command("sh \"${actionFile.absolutePath}\"", module.dirPath)
        }
        return withContext(Dispatchers.IO) {
            if (!Shizuku.pingBinder()) {
                return@withContext CommandResult(-1, "", string(R.string.module_error_service_not_running))
            }
            try {
                val script = actionFile.readText(Charsets.UTF_8).replace("\r\n", "\n")
                val process = startPrivilegedProcess(arrayOf("sh", "-s"), "/data/local/tmp")
                process.outputStream.use { os ->
                    os.write(script.toByteArray(Charsets.UTF_8))
                    os.flush()
                }
                collectProcessResult(process)
            } catch (tr: Throwable) {
                CommandResult(-1, "", tr.message ?: tr.toString())
            }
        }
    }

    private fun string(id: Int, vararg args: Any): String {
        return if (args.isEmpty()) application.getString(id) else application.getString(id, *args)
    }

    private fun escapeShell(value: String): String {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
    }

    private fun escapeHtml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun jsString(value: String): String {
        return "\"" + value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r") + "\""
    }

    fun triggerEnabledServicesAsync(context: Context) {
        if (!Shizuku.pingBinder()) return
        if (!servicesTriggered.compareAndSet(false, true)) return
        Thread {
            val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
            listModules(context).filter { it.enabled && it.hasService }.forEach { mod ->
                val svc = File(mod.dirPath, "service.sh")
                runCatching {
                    if (uid == 0) {
                        startPrivilegedProcess(arrayOf("sh", svc.absolutePath), mod.dirPath)
                    } else {
                        val script = svc.readText(Charsets.UTF_8).replace("\r\n", "\n")
                        val process = startPrivilegedProcess(arrayOf("sh", "-s"), "/data/local/tmp")
                        process.outputStream.use { os ->
                            os.write(script.toByteArray(Charsets.UTF_8))
                            os.flush()
                        }
                    }
                }
            }
        }.start()
    }
}
