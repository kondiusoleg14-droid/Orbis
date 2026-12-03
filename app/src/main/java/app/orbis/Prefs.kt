package app.orbis

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Все настройки Orbis в одном месте. Чтобы добавить новую опцию: поле здесь + строка в init/save + пункт в Settings. */
object Prefs {
    private lateinit var sp: SharedPreferences

    var theme by mutableStateOf("dark")        // system | light | dark | amoled
    var accent by mutableStateOf(0xFF7C5CFF.toInt())
    var barBottom by mutableStateOf(true)      // адресная строка снизу
    var searchUrl by mutableStateOf("https://duckduckgo.com/?q=")
    var home by mutableStateOf("https://duckduckgo.com")
    var desktopMode by mutableStateOf(false)
    var textZoom by mutableStateOf(100)
    var javascript by mutableStateOf(true)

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
            .apply()
    }
}
