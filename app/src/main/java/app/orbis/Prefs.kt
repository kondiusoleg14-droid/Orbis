package app.orbis

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class Shortcut(val name: String, val url: String)

/** Все настройки Orbis в одном месте. Новая опция = поле здесь + строка в init/save + пункт в настройках. */
object Prefs {
    private lateinit var sp: SharedPreferences

    const val DEFAULT_SEARCH = "https://www.google.com/search?q="

    var theme by mutableStateOf("dark")          // system | light | dark | amoled
    var accent by mutableStateOf(0xFF9B7BFF.toInt())
    var barBottom by mutableStateOf(false)       // адресная строка над нижней панелью
    var searchUrl by mutableStateOf(DEFAULT_SEARCH)
    var home by mutableStateOf("")               // пусто = стартовая страница Orbis
    var desktopMode by mutableStateOf(false)
    var textZoom by mutableStateOf(100)
    var javascript by mutableStateOf(true)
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
            .putString("shortcuts", shortcuts.joinToString("\n") { it.name + "\t" + it.url })
            .apply()
    }
}
