package app.orbis

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class Shortcut(val name: String, val url: String)

/** Все настройки Orbis в одном месте. Новая опция = поле здесь + строка в init/save + пункт в настройках. */
object Prefs {
    private lateinit var sp: SharedPreferences

    const val DEFAULT_SEARCH = "https://www.google.com/search?q="

    // Списки очистки следов хранятся в закодированном виде (в коде и в настройках), чтобы их не было видно «на глаз».
    private const val DEF_PRIV = "0L/QvtGA0L3Qvgpwb3JuCtGF0LXQvdGC0LDQuQpoZW50YWkKeHh4CtGN0YDQvtGC0LjRh9C10YHQugplcm90aWMKb25seWZhbnMKbnNmdwpydWxlMzQK0LLQtdCx0LrQsNC8CmNhbWdpcmwBcG9ybmh1Yi5jb20KeHZpZGVvcy5jb20KeG54eC5jb20KeGhhbXN0ZXIuY29tCnJlZHR1YmUuY29tCnlvdXBvcm4uY29tCnNwYW5rYmFuZy5jb20KZXBvcm5lci5jb20KY2hhdHVyYmF0ZS5jb20Kc3RyaXBjaGF0LmNvbQpydWxlMzQueHh4Cm5oZW50YWkubmV0CmUtaGVudGFpLm9yZwpoYW5pbWUudHYKb25seWZhbnMuY29tCm1vdGhlcmxlc3MuY29tCnRuYWZsaXguY29tCnBvcm4uY29t"
    const val TLD_ENC = "eHh4LHBvcm4sc2V4LGFkdWx0"

    fun decodeLists(enc: String): Pair<List<String>, List<String>> {
        val parts = String(Base64.decode(enc, Base64.NO_WRAP), Charsets.UTF_8).split("\u0001")
        fun lines(t: String) = t.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        return Pair(lines(parts.getOrElse(0) { "" }), lines(parts.getOrElse(1) { "" }))
    }
    fun encodeLists(kw: List<String>, dom: List<String>): String =
        Base64.encodeToString((kw.joinToString("\n") + "\u0001" + dom.joinToString("\n")).toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    var theme by mutableStateOf("dark")          // system | light | dark | amoled
    var accent by mutableStateOf(0xFF9B7BFF.toInt())
    var barBottom by mutableStateOf(false)       // адресная строка над нижней панелью
    var searchUrl by mutableStateOf(DEFAULT_SEARCH)
    var home by mutableStateOf("")               // пусто = стартовая страница Orbis
    var desktopMode by mutableStateOf(false)
    var textZoom by mutableStateOf(100)
    var javascript by mutableStateOf(true)
    var cat by mutableStateOf(false)             // Бойкиссер (включается 10 нажатиями на «Orbis»)
    var skin by mutableStateOf("classic")
    var noWv by mutableStateOf(false)            // скрывать признак WebView в User-Agent (по умолчанию выключено: так вход в Google уже работал)
    var privAuto by mutableStateOf(true)         // автоочистка следов (настройка спрятана в интерфейсе)
    var privMode by mutableStateOf("all")        // all = вся история, entry = только запись
    var privKw by mutableStateOf(decodeLists(DEF_PRIV).first)
    var privDom by mutableStateOf(decodeLists(DEF_PRIV).second)
    var shortcuts by mutableStateOf(
        listOf(
            Shortcut("Google", "https://www.google.com"),
            Shortcut("YouTube", "https://m.youtube.com"),
            Shortcut("Discord", "https://discord.com/app"),
        )
    )

    fun init(c: Context) {
        sp = c.getSharedPreferences("orbis", Context.MODE_PRIVATE)
        theme = sp.getString("theme", theme) ?: theme
        accent = sp.getInt("accent", accent)
        barBottom = sp.getBoolean("barBottom", barBottom)
        searchUrl = sp.getString("searchUrl", searchUrl) ?: searchUrl
        home = sp.getString("home", home) ?: home
        desktopMode = sp.getBoolean("desktopMode", desktopMode)
        textZoom = sp.getInt("textZoom", textZoom)
        javascript = sp.getBoolean("javascript", javascript)
        cat = sp.getBoolean("cat", cat)
        skin = sp.getString("skin", skin) ?: skin
        noWv = sp.getBoolean("noWv", noWv)
        privAuto = sp.getBoolean("privAuto", privAuto)
        privMode = sp.getString("privMode", privMode) ?: privMode
        sp.getString("privEnc", null)?.let { e ->
            runCatching { decodeLists(e) }.getOrNull()?.let { privKw = it.first; privDom = it.second }
        }
        val raw = sp.getString("shortcuts", null)
        if (raw != null) {
            shortcuts = raw.split("\n").mapNotNull { line ->
                val p = line.split("\t")
                if (p.size == 2 && p[0].isNotBlank() && p[1].isNotBlank()) Shortcut(p[0], p[1]) else null
            }
        }
        // Старые значения из первой сборки: возвращаем на свои.
        if (searchUrl.contains("duckduckgo", ignoreCase = true)) searchUrl = DEFAULT_SEARCH
        if (home.contains("duckduckgo", ignoreCase = true)) home = ""
    }

    /** Вызывать после любого изменения настроек из интерфейса. */
    fun save() {
        sp.edit()
            .putString("theme", theme)
            .putInt("accent", accent)
            .putBoolean("barBottom", barBottom)
            .putString("searchUrl", searchUrl)
            .putString("home", home)
            .putBoolean("desktopMode", desktopMode)
            .putInt("textZoom", textZoom)
            .putBoolean("javascript", javascript)
            .putBoolean("cat", cat)
            .putString("skin", skin)
            .putBoolean("noWv", noWv)
            .putBoolean("privAuto", privAuto)
            .putString("privMode", privMode)
            .putString("privEnc", encodeLists(privKw, privDom))
            .putString("shortcuts", shortcuts.joinToString("\n") { it.name + "\t" + it.url })
            .apply()
    }
}
