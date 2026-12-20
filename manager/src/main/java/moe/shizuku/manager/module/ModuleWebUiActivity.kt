package moe.shizuku.manager.module

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.MiuixShizukuTheme
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

class ModuleWebUiActivity : AppActivity() {

    companion object {
        const val EXTRA_MODULE_DIR = "module_dir"
        const val EXTRA_MODULE_NAME = "module_name"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val moduleDir = intent.getStringExtra(EXTRA_MODULE_DIR) ?: run {
            finish()
            return
        }
        val moduleName = intent.getStringExtra(EXTRA_MODULE_NAME) ?: getString(R.string.module_webui_title)
        val webrootDir = File(moduleDir, "webroot")

        setContent {
            MiuixShizukuTheme {
                WebUiScreen(
                    title = moduleName,
                    webrootDir = webrootDir,
                    moduleDir = moduleDir,
                    scope = scope,
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebUiScreen(
    title: String,
    webrootDir: File,
    moduleDir: String,
    scope: CoroutineScope,
    onBack: () -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            modifier = Modifier.graphicsLayer {
                                if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                            },
                            imageVector = MiuixIcons.Back,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onBackground
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            factory = { ctx ->
                WebView.setWebContentsDebuggingEnabled(moe.shizuku.manager.ui.UiSettings.webViewDebug)
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true

                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun exec(cmd: String, optionsJson: String?, callbackName: String) {
                            scope.launch {
                                val res = ModuleManager.runUid2000Command(cmd, moduleDir)
                                val js = "if (typeof window[${JSONObject.quote(callbackName)}] === 'function') { " +
                                    "window[${JSONObject.quote(callbackName)}](${res.exitCode}, ${JSONObject.quote(res.stdout)}, ${JSONObject.quote(res.stderr)}); }"
                                evaluateJavascript(js, null)
                            }
                        }

                        @JavascriptInterface
                        fun toast(msg: String) {
                            scope.launch {
                                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }, "ksu")

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val url = request?.url ?: return null
                            if (url.host == "mui.kernelsu.org" || url.host == "shizuku.local") {
                                val rel = url.path?.trimStart('/')?.ifEmpty { "index.html" } ?: "index.html"
                                val target = File(webrootDir, rel)
                                if (target.exists() && target.isFile) {
                                    val mime = when {
                                        rel.endsWith(".html") -> "text/html"
                                        rel.endsWith(".js") -> "application/javascript"
                                        rel.endsWith(".css") -> "text/css"
                                        rel.endsWith(".json") -> "application/json"
                                        rel.endsWith(".png") -> "image/png"
                                        rel.endsWith(".svg") -> "image/svg+xml"
                                        else -> "application/octet-stream"
                                    }
                                    return WebResourceResponse(mime, "UTF-8", target.inputStream())
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }
                    }

                    loadUrl("https://shizuku.local/index.html")
                }
            }
        )
    }
}
