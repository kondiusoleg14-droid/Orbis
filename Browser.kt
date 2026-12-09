package app.orbis

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.URLEncoder

const val APP_VERSION = "0.3.3"

private const val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

class Tab(val id: Int, startUrl: String?, val incognito: Boolean = false) {
    var isHome by mutableStateOf(startUrl == null)   // true = показываем стартовую страницу Orbis
    var initialUrl: String = startUrl ?: ""
    var url by mutableStateOf(startUrl ?: "")
    var title by mutableStateOf("Новая вкладка")
    var progress by mutableStateOf(0)
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var error by mutableStateOf(false)               // страница не загрузилась
    var webView: WebView? = null
}

/** Полноэкранное видео (YouTube и др.): страница отдаёт view, приложение показывает его поверх всего. */
object Fs {
    var view by mutableStateOf<View?>(null)
    var cb: WebChromeClient.CustomViewCallback? = null
    fun exit() {
        runCatching { cb?.onCustomViewHidden() }
        view = null
        cb = null
    }
}

/** Просит страницу пересчитать размеры (YouTube иногда считает размер плеера до того, как окно приняло окончательный вид). */
fun nudgeLayout(w: WebView) {
    runCatching { w.evaluateJavascript("window.dispatchEvent(new Event('resize'))", null) }
}

/** User-Agent без признаков WebView: так Google чаще пускает на страницу входа. */
fun chromeLikeUa(ua: String): String =
    if (Prefs.noWv) ua.replace("; wv", "").replace(" Version/4.0", "") else ua

/** Ссылка как есть, "site.com" -> https://site.com, иначе поиск. */
fun toUrl(input: String): String {
    val s = input.trim()
    if (s.isEmpty()) return "https://www.google.com"
    if (s.contains("://")) return s
    if (!s.contains(' ') && s.contains('.')) return "https://$s"
    return Prefs.searchUrl + URLEncoder.encode(s, "UTF-8")
}

fun hostOf(url: String): String =
    try { Uri.parse(url).host?.removePrefix("www.") ?: url } catch (e: Exception) { url }

/** Открывает адрес или поисковый запрос во вкладке. */
fun navigate(tab: Tab, input: String) {
    val url = toUrl(input)
    tab.isHome = false
    tab.url = url
    tab.error = false
    if (!tab.incognito) {
        val hit = Privacy.check(url, "")
        if (hit != null) Privacy.wipe(tab, url, hit)
    }
    val w = tab.webView
    if (w == null) tab.initialUrl = url else w.loadUrl(url)
}

fun goHome(tab: Tab) {
    val h = Prefs.home.trim()
    if (h.isEmpty()) tab.isHome = true else navigate(tab, h)
}

@SuppressLint("SetJavaScriptEnabled")
fun applyPrefs(w: WebView, defaultUa: String) {
    val s = w.settings
    s.javaScriptEnabled = Prefs.javascript
    s.domStorageEnabled = true
    s.textZoom = Prefs.textZoom
    s.useWideViewPort = true
    s.loadWithOverviewMode = false
    s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    val ua = if (Prefs.desktopMode) DESKTOP_UA else defaultUa
    if (s.userAgentString != ua) {
        s.userAgentString = ua
        if (w.url != null) w.reload()
    }
}

fun createWebView(ctx: Context, tab: Tab, defaultUa: String): WebView {
    val w = WebView(ctx)
    if (tab.incognito) Incog.apply(w)
    applyPrefs(w, defaultUa)
    if (tab.incognito) w.settings.cacheMode = WebSettings.LOAD_NO_CACHE
    w.webViewClient = object : WebViewClient() {
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            tab.error = false
            if (url != null) tab.url = url
            if (!tab.incognito && url != null) {
                val hit = Privacy.check(url, "")
                if (hit != null) Privacy.wipe(tab, url, hit)
            }
            tab.canBack = view.canGoBack()
            tab.canForward = view.canGoForward()
        }
        override fun onPageFinished(view: WebView, url: String?) {
            view.postDelayed({ nudgeLayout(view) }, 700)
            view.postDelayed({ nudgeLayout(view) }, 2500)
            if (url != null) tab.url = url
            tab.title = view.title?.takeIf { it.isNotBlank() } ?: (url ?: tab.title)
            tab.canBack = view.canGoBack()
            tab.canForward = view.canGoForward()
            if (!tab.incognito && url != null && !url.startsWith("data:")) {
                val hit = Privacy.check(url, tab.title)
                if (hit != null) Privacy.wipe(tab, url, hit) else History.add(url, tab.title)
            }
        }
        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) tab.error = true
        }
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme ?: return false
            return scheme != "http" && scheme != "https" && scheme != "about" && scheme != "data"
        }
    }
    w.webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            tab.progress = if (newProgress >= 100) 0 else newProgress
        }
        override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
            Fs.view = view
            Fs.cb = callback
        }
        override fun onHideCustomView() {
            Fs.view = null
            Fs.cb = null
            w.postDelayed({ nudgeLayout(w) }, 350)
        }
    }
    tab.webView = w
    w.loadUrl(tab.initialUrl)
    return w
}

fun detachWebView(tab: Tab): WebView? {
    val w = tab.webView
    (w?.parent as? ViewGroup)?.removeView(w)
    return w
}
