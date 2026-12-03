package app.orbis

import android.os.Bundle
import android.webkit.WebSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        val start = intent?.data?.toString()
        setContent { OrbisApp(start) }
    }
}

@Composable
fun OrbisTheme(content: @Composable () -> Unit) {
    val dark = when (Prefs.theme) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val accent = Color(Prefs.accent)
    val scheme = if (!dark) lightColorScheme(primary = accent)
    else darkColorScheme(
        primary = accent,
        background = if (Prefs.theme == "amoled") Color.Black else Color(0xFF0E0E14),
        surface = if (Prefs.theme == "amoled") Color.Black else Color(0xFF181822),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun OrbisApp(startUrl: String?) {
    OrbisTheme {
        val ctx = LocalContext.current
        val defaultUa = remember { WebSettings.getDefaultUserAgent(ctx) }
        val tabs = remember { mutableStateListOf<Tab>() }
        var nextId by remember { mutableIntStateOf(1) }
        var cur by remember { mutableIntStateOf(0) }
        var screen by remember { mutableStateOf("web") } // web | tabs | settings

        fun openTab(url: String) {
            tabs.add(Tab(nextId++, url))
            cur = tabs.lastIndex
            screen = "web"
        }
        if (tabs.isEmpty()) openTab(startUrl ?: Prefs.home)

        fun closeTab(i: Int) {
            tabs[i].webView?.destroy()
            tabs.removeAt(i)
            if (tabs.isEmpty()) openTab(Prefs.home)
            cur = cur.coerceIn(0, tabs.lastIndex)
        }

        val tab = tabs[cur.coerceIn(0, tabs.lastIndex)]

        BackHandler {
            when {
                screen != "web" -> screen = "web"
                tab.webView?.canGoBack() == true -> tab.webView?.goBack()
                tabs.size > 1 -> closeTab(cur)
                else -> (ctx as? ComponentActivity)?.finish()
            }
        }

        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (screen) {
                "tabs" -> TabsScreen(
                    tabs, cur,
                    onPick = { cur = it; screen = "web" },
                    onClose = { closeTab(it) },
                    onNew = { openTab(Prefs.home) },
                    onDone = { screen = "web" },
                )
                "settings" -> SettingsScreen(onDone = { screen = "web" })
                else -> Column(Modifier.fillMaxSize()) {
                    if (!Prefs.barBottom) TopBar(tab, tabs.size, { screen = "tabs" }, { screen = "settings" })
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        androidx.compose.runtime.key(tab.id) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { c -> tab.webView ?: createWebView(c, tab, defaultUa) },
                                update = { applyPrefs(it, defaultUa) },
                            )
                        }
                        if (tab.progress in 1..99) {
                            LinearProgressIndicator(
                                progress = { tab.progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                            )
                        }
                    }
                    if (Prefs.barBottom) TopBar(tab, tabs.size, { screen = "tabs" }, { screen = "settings" })
                }
            }
        }
    }
}

@Composable
fun TopBar(tab: Tab, tabCount: Int, onTabs: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        var text by remember(tab.id, tab.url) { mutableStateOf(tab.url) }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { tab.webView?.loadUrl(toUrl(text)) }),
            )
            TextButton(onClick = onTabs) { Text("▢ $tabCount") }
            TextButton(onClick = onSettings) { Text("⋮", fontSize = 20.sp) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            TextButton(onClick = { tab.webView?.goBack() }, enabled = tab.canBack) { Text("‹", fontSize = 22.sp) }
            TextButton(onClick = { tab.webView?.goForward() }, enabled = tab.canForward) { Text("›", fontSize = 22.sp) }
            TextButton(onClick = { tab.webView?.reload() }) { Text("⟳", fontSize = 20.sp) }
            TextButton(onClick = { tab.webView?.loadUrl(Prefs.home) }) { Text("⌂", fontSize = 20.sp) }
        }
    }
}

@Composable
fun TabsScreen(
    tabs: SnapshotStateList<Tab>, cur: Int,
    onPick: (Int) -> Unit, onClose: (Int) -> Unit, onNew: () -> Unit, onDone: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Вкладки (${tabs.size})", fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground)
            Row {
                Button(onClick = onNew) { Text("+ Новая") }
                TextButton(onClick = onDone) { Text("Готово") }
            }
        }
        LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
            items(tabs.size) { i ->
                val t = tabs[i]
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (i == cur) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface)
                        .clickable { onPick(i) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
                        Text(t.url, maxLines = 1, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                    TextButton(onClick = { onClose(i) }) { Text("✕") }
                }
            }
        }
    }
}

private val ACCENTS = listOf(0xFF7C5CFF, 0xFFFF5C8A, 0xFF2ED1A3, 0xFFFFB02E, 0xFF3D9BFF, 0xFFFF6B3D)
private val ENGINES = listOf(
    "DuckDuckGo" to "https://duckduckgo.com/?q=",
    "Google" to "https://www.google.com/search?q=",
    "Яндекс" to "https://yandex.ru/search/?text=",
    "Bing" to "https://www.bing.com/search?q=",
)
private val THEMES = listOf("system" to "Системная", "light" to "Светлая", "dark" to "Тёмная", "amoled" to "AMOLED")

@Composable
fun SettingsScreen(onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Настройки", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground)
            TextButton(onClick = onDone) { Text("Готово") }
        }
        Section("Тема")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            THEMES.forEach { (k, label) ->
                FilterChip(selected = Prefs.theme == k, onClick = { Prefs.theme = k; Prefs.save() }, label = { Text(label, fontSize = 12.sp) })
            }
        }
        Section("Акцентный цвет")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ACCENTS.forEach { c ->
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                        .clickable { Prefs.accent = c.toInt(); Prefs.save() },
                )
            }
        }
        Section("Панель")
        Toggle("Адресная строка снизу", Prefs.barBottom) { Prefs.barBottom = it; Prefs.save() }
        Section("Поисковик")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ENGINES.forEach { (name, url) ->
                FilterChip(selected = Prefs.searchUrl == url, onClick = { Prefs.searchUrl = url; Prefs.save() }, label = { Text(name, fontSize = 12.sp) })
            }
        }
        Section("Домашняя страница")
        OutlinedTextField(
            value = Prefs.home,
            onValueChange = { Prefs.home = it; Prefs.save() },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Section("Сайты")
        Toggle("Версия для ПК", Prefs.desktopMode) { Prefs.desktopMode = it; Prefs.save() }
        Toggle("JavaScript", Prefs.javascript) { Prefs.javascript = it; Prefs.save() }
        Text("Размер текста: ${Prefs.textZoom}%", color = MaterialTheme.colorScheme.onBackground)
        Slider(
            value = Prefs.textZoom.toFloat(),
            onValueChange = { Prefs.textZoom = (it / 10).toInt() * 10 },
            onValueChangeFinished = { Prefs.save() },
            valueRange = 50f..200f,
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onBackground)
        Switch(checked = value, onCheckedChange = onChange)
    }
}
