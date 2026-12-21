package dev.phoneagent.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import dev.phoneagent.app.site.PrefsSessionStore
import dev.phoneagent.app.site.SiteConfigStore
import dev.phoneagent.app.site.UrlConnectionTransport
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.Session
import dev.phoneagent.core.site.SiteHttp
import dev.phoneagent.core.site.parseWebSession
import dev.phoneagent.core.site.webStorageJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

/**
 * 应用内网站页面：独立 Activity + WebView（不是盖在主界面上的弹窗）。
 * 返回键：网页能后退先后退，否则回到自动化主界面；离开前把网页里刷新过的会话写回。
 */
class SiteWebActivity : Activity() {
    private var web: WebView? = null
    private var site: SiteHttp? = null
    private var session: Session? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var leaving = false
    private val fileChooserRequest = 4301
    private val imagePickerRequest = 4302

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = BuildConfig.SITE_URL
        if (url.isBlank()) {
            finish()
            return
        }

        val config = SiteConfigStore(this).load()
        val stored = PrefsSessionStore(this).load()
        if (config != null && stored != null) {
            val client = Client(config.base, config.domain, UrlConnectionTransport(), config.anonKey)
            site = SiteHttp(client, stored, PrefsSessionStore(this), UrlConnectionTransport())
        }
        session = site?.current() ?: stored

        val dp = { v: Int -> (v * resources.displayMetrics.density).toInt() }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.WHITE)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.angel_status_bg)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val back = TextView(this).apply {
            text = "← 返回"
            textSize = 15f
            setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.angel_purple_deep))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            setOnClickListener { goBackOrFinish() }
        }
        val title = TextView(this).apply {
            text = "妄想天使后援会-应援绳网"
            textSize = 15f
            setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            setTextColor(getColor(R.color.angel_purple_deep))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        bar.addView(back)
        bar.addView(title)
        root.addView(bar)

        val view = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = filePathCallback
                    val imageOnly = fileChooserParams?.acceptTypes.orEmpty()
                        .flatMap { it.split(',') }
                        .all { it.isBlank() || it.contains("image", ignoreCase = true) }
                    if (imageOnly) {
                        try {
                            val picker = Intent(this@SiteWebActivity, ImagePickerActivity::class.java).apply {
                                putExtra(Intent.EXTRA_ALLOW_MULTIPLE,
                                    fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE)
                            }
                            @Suppress("DEPRECATION")
                            startActivityForResult(picker, imagePickerRequest)
                            return true
                        } catch (_: Exception) {
                            // Keep the platform chooser available if the app picker cannot launch.
                        }
                    }
                    return try {
                        val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "image/*"
                        }
                        @Suppress("DEPRECATION")
                        startActivityForResult(intent, fileChooserRequest)
                        true
                    } catch (e: Exception) {
                        fileCallback = null
                        filePathCallback?.onReceiveValue(null)
                        false
                    }
                }
            }
            val appSite = site
            val appSession = session
            var injected = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, pageUrl: String) {
                    if (injected || appSession == null || !sameSiteOrigin(url, pageUrl)) return
                    injected = true
                    // 网页自己刷新过 token 时会话比 App 新，不能拿 App 的旧会话覆盖（会让页面 refresh 失败掉回登录页）。
                    view.evaluateJavascript("localStorage.getItem('app-et5mojq7zncx-auth-token')") { result ->
                        if (isFinishing || isDestroyed) return@evaluateJavascript
                        val storedSession = runCatching {
                            val raw = Json.parseToJsonElement(result).jsonPrimitive.content
                            parseWebSession(raw)
                        }.getOrNull()
                        when {
                            storedSession != null && storedSession.userId == appSession.userId &&
                                storedSession.expiresAtMs > appSession.expiresAtMs -> appSite?.adopt(storedSession)
                            storedSession == null || storedSession.userId != appSession.userId ||
                                storedSession.expiresAtMs < appSession.expiresAtMs -> {
                                val value = kotlinx.serialization.json.JsonPrimitive(appSession.webStorageJson()).toString()
                                view.evaluateJavascript("localStorage.setItem('app-et5mojq7zncx-auth-token', $value);") {
                                    if (!isFinishing && sameSiteOrigin(url, view.url.orEmpty())) view.reload()
                                }
                            }
                        }
                    }
                }
            }
            loadUrl(url)
        }
        web = view
        root.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            val ime = insets.getInsets(WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }
        setContentView(root)
    }

    private fun sameSiteOrigin(expected: String, actual: String): Boolean {
        val a = Uri.parse(expected)
        val b = Uri.parse(actual)
        fun port(uri: Uri) = if (uri.port != -1) uri.port else if (uri.scheme == "https") 443 else 80
        return a.host != null && a.scheme in setOf("http", "https") &&
            a.scheme == b.scheme && a.host.equals(b.host, ignoreCase = true) && port(a) == port(b)
    }

    private fun goBackOrFinish() {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else leave()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        goBackOrFinish()
    }

    /** 离开前把网页里刷新过的会话读回来（同用户才采纳），然后回自动化界面。 */
    private fun leave() {
        if (leaving) return
        leaving = true
        val w = web
        val closing = session
        if (w == null) {
            finish()
            return
        }
        w.evaluateJavascript("localStorage.getItem('app-et5mojq7zncx-auth-token')") { result ->
            runCatching {
                val raw = Json.parseToJsonElement(result).jsonPrimitive.content
                parseWebSession(raw)?.let { updated ->
                    if (closing != null && updated.userId == closing.userId) site?.adopt(updated)
                }
            }
            fileCallback?.onReceiveValue(null)
            fileCallback = null
            w.destroy()
            web = null
            finish()
        }
    }

    /** 内嵌网站的文件选择（<input type=file>）：把系统选择器结果回传给 WebView。 */
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == fileChooserRequest || requestCode == imagePickerRequest) {
            val cb = fileCallback
            fileCallback = null
            if (cb != null) {
                val uris = if (resultCode == RESULT_OK) {
                    val out = mutableListOf<Uri>()
                    val clip = data?.clipData
                    if (clip != null) {
                        for (i in 0 until clip.itemCount) out.add(clip.getItemAt(i).uri)
                    } else {
                        data?.data?.let { out.add(it) }
                    }
                    out.toTypedArray().takeIf { it.isNotEmpty() }
                } else null
                cb.onReceiveValue(uris)
            }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }
}
