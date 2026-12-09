package com.github.tvbox.osc.mobile.ext.music

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.github.tvbox.osc.mobile.extension.LocalExtensionNavigator
import java.io.ByteArrayInputStream

/**
 * YOYO 音乐插件主页面 — Compose 包裹 WebView。
 * WebView 加载 classpath resources 中的明文前端资源。
 */
@Composable
fun MusicScreen(bottomPadding: androidx.compose.ui.unit.Dp, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val navigator = LocalExtensionNavigator.current

    var webView by remember { mutableStateOf<WebView?>(null) }
    var musicService by remember { mutableStateOf<MusicService?>(null) }

    val isDark = isDarkTheme(context)
    val bgArgb = if (isDark) 0xFF0e0f0cL else 0xFFf3f5eeL

    DisposableEffect(context) {
        if (musicService == null) {
            musicService = MusicService(context).also { it.init() }
        }
        onDispose {
            val svc = musicService
            if (svc != null) {
                svc.release()
                musicService = null
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                // 背景色（用 Android Color 给 WebView）
                setBackgroundColor(bgArgb.toInt())
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    allowFileAccess = true
                    allowContentAccess = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(false)
                    builtInZoomControls = false
                }

                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = android.view.View.OVER_SCROLL_NEVER

                // Bridge
                addJavascriptInterface(MusicBridge(ctx, this), "KpMusic")

                // WebViewClient — 拦截资源
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        return MusicWebView.interceptRequest(request)
                    }
                }

                webChromeClient = WebChromeClient()
                MusicService.registerSink(this)

                loadUrl("file:///android_asset/music/index.html")
            }.also { wv -> webView = wv }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor(bgArgb)),
        update = { wv ->
            wv.setPadding(0, 0, 0, bottomPadding.value.toInt())
        }
    )

    // 返回键处理
    val wv = webView
    BackHandler {
        if (wv != null && wv.canGoBack()) {
            wv.evaluateJavascript(
                "(function(){try{return !!(window.__musicBack&&window.__musicBack());}catch(e){return false}})()",
                android.webkit.ValueCallback { handled ->
                    if (handled != "true") {
                        wv.goBack()
                    }
                }
            )
        } else {
            if (onBack != null) onBack() else navigator.back()
        }
    }

    DisposableEffect(webView) {
        onDispose {
            val current = webView
            if (current != null) {
                MusicService.unregisterSink(current)
                try {
                    current.stopLoading()
                    current.clearHistory()
                    current.destroy()
                } catch (_: Exception) {}
                webView = null
            }
        }
    }
}

private fun isDarkTheme(context: Context): Boolean {
    val cfg = context.resources.configuration
    return (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}

/**
 * WebView 请求拦截器 — 用 classpath resources 替换 android_asset 虚拟路径。
 * 这样插件不需要在 AndroidManifest 里声明 asset 目录。
 */
private object MusicWebView {
    fun interceptRequest(request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url.toString()
        val assetPrefix = "file:///android_asset/music/"
        if (uri.startsWith(assetPrefix)) {
            val fileName = uri.substring(assetPrefix.length).split('?')[0]
            return loadResource(fileName, guessMime(fileName))
        }
        return null
    }

    private fun loadResource(name: String, mime: String): WebResourceResponse? {
        return try {
            val bytes = ResourceLoader.read(name)
            WebResourceResponse(mime, "UTF-8", ByteArrayInputStream(bytes))
        } catch (_: Exception) { null }
    }

    private fun guessMime(name: String): String = when {
        name.endsWith(".js") -> "application/javascript"
        name.endsWith(".html") -> "text/html"
        name.endsWith(".css") -> "text/css"
        name.endsWith(".json") -> "application/json"
        name.endsWith(".png") -> "image/png"
        name.endsWith(".jpg") || name.endsWith(".jpeg") -> "image/jpeg"
        else -> "application/octet-stream"
    }
}
