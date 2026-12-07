package app.orbis

import android.net.Uri
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.WebStorage

/**
 * Автоочистка следов: если открывается сайт из списка, в адресе поискового запроса есть слово из списка
 * или такое слово в заголовке страницы — стирается история (вся или только запись) и данные сайта.
 * Сами списки закодированы и показываются только в спрятанной панели настроек.
 */
object Privacy {
    private val badTlds: List<String> =
        String(Base64.decode(Prefs.TLD_ENC, Base64.NO_WRAP), Charsets.UTF_8).split(",")

    private var kwRe: Regex? = null
    private var kwKey = ""

    fun parseList(text: String): List<String> =
        text.split(",", "\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    private fun regex(): Regex? {
        val key = Prefs.privKw.joinToString("\u0001")
        if (key != kwKey) {
            kwKey = key
            val kws = Prefs.privKw.filter { it.isNotBlank() }
            kwRe = if (kws.isEmpty()) null else Regex(
                "(^|[^\\p{L}\\p{N}])(?:" + kws.joinToString("|") { Regex.escape(it) } + ")",
                RegexOption.IGNORE_CASE,
            )
        }
        return kwRe
    }

    /** Возвращает null или причину: "domain" | "query" | "title". */
    fun check(rawUrl: String, title: String): String? {
        if (!Prefs.privAuto) return null
        val re = regex()
        if (title.isNotEmpty() && re != null && re.containsMatchIn(title)) return "title"
        val u = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
        val scheme = u.scheme ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = (u.host ?: return null).lowercase().removePrefix("www.")
        if (Prefs.privDom.any { it.isNotBlank() && (host == it || host.endsWith(".$it")) }) return "domain"
        if (badTlds.any { host.endsWith(".$it") }) return "domain"
        val hostOnly = Regex("^[a-z0-9-]+$")
        val hostKw = Prefs.privKw.filter { it.length >= 4 && hostOnly.matches(it) }
        if (hostKw.any { host.contains(it) }) return "domain"
        if (re != null) {
            for (key in listOf("q", "query", "text", "search_query", "p", "wd", "k", "keyword", "s")) {
                val v = runCatching { u.getQueryParameter(key) }.getOrNull()
                if (v != null && re.containsMatchIn(v)) return "query"
            }
        }
        return null
    }

    fun wipe(tab: Tab, url: String, kind: String) {
        if (Prefs.privMode == "all") History.clear()
        else History.removeWhere { check(it.url, it.title) != null }
        runCatching {
            if (kind == "domain") {
                val u = Uri.parse(url)
                val host = u.host ?: ""
                val cm = CookieManager.getInstance()
                cm.getCookie(url)?.split(";")?.forEach { c ->
                    val name = c.substringBefore("=").trim()
                    if (name.isNotEmpty()) {
                        cm.setCookie(url, "$name=; Max-Age=0; Path=/")
                        if (host.isNotEmpty()) cm.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=$host")
                    }
                }
                cm.flush()
                if (host.isNotEmpty()) WebStorage.getInstance().deleteOrigin((u.scheme ?: "https") + "://" + host)
            }
        }
        runCatching { tab.webView?.clearCache(true) }
        runCatching { tab.webView?.clearHistory() }
    }
}

/** Приватные вкладки: отдельный профиль WebView (если поддерживается), иначе — без истории и кеша. */
object Incog {
    private const val NAME = "orbis_incognito"

    fun apply(w: android.webkit.WebView) {
        runCatching {
            val feat = Class.forName("androidx.webkit.WebViewFeature")
            val ok = feat.getMethod("isFeatureSupported", String::class.java).invoke(null, "MULTI_PROFILE") as Boolean
            if (!ok) return
            val store = Class.forName("androidx.webkit.ProfileStore")
            val inst = store.getMethod("getInstance").invoke(null)
            store.getMethod("getOrCreateProfile", String::class.java).invoke(inst, NAME)
            Class.forName("androidx.webkit.WebViewCompat")
                .getMethod("setProfile", android.webkit.WebView::class.java, String::class.java)
                .invoke(null, w, NAME)
        }
    }

    /** Вызывать, когда закрыта последняя приватная вкладка (её WebView уже уничтожен). */
    fun clear() {
        runCatching {
            val store = Class.forName("androidx.webkit.ProfileStore")
            val inst = store.getMethod("getInstance").invoke(null)
            store.getMethod("deleteProfile", String::class.java).invoke(inst, NAME)
        }
    }
}
