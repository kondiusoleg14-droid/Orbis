package app.orbis

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.webkit.WebSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Что сейчас играет на странице (YouTube, YouTube Music и др. сообщают это через Media Session). */
private const val MEDIA_JS = "(function(){try{var m=navigator.mediaSession&&navigator.mediaSession.metadata;if(!m)return '';return JSON.stringify({t:m.title||'',a:m.artist||''});}catch(e){return ''}})()"

/** Возвращает пару (исполнитель или канал, название). */
private fun parseMedia(raw: String?): Pair<String, String> {
    if (raw.isNullOrEmpty() || raw == "null") return Pair("", "")
    return runCatching {
        val inner = org.json.JSONTokener(raw).nextValue() as? String ?: return Pair("", "")
        if (inner.isEmpty()) return Pair("", "")
        val o = org.json.JSONObject(inner)
        Pair(o.optString("a"), o.optString("t"))
    }.getOrDefault(Pair("", ""))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        History.init(this)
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
    val scheme = if (!dark) {
        lightColorScheme(
            primary = accent, background = Color(0xFFF6F5FB), surface = Color.White,
            onBackground = Color(0xFF15141C), onSurface = Color(0xFF15141C),
        )
    } else {
        val amoled = Prefs.theme == "amoled"
        darkColorScheme(
            primary = accent,
            background = if (amoled) Color.Black else Color(0xFF0E0E14),
            surface = if (amoled) Color(0xFF121216) else Color(0xFF1A1A24),
            onBackground = Color(0xFFEDEBFA), onSurface = Color(0xFFEDEBFA),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun OrbisApp(startUrl: String?) {
    OrbisTheme {
        val ctx = LocalContext.current
        val defaultUa = remember { chromeLikeUa(WebSettings.getDefaultUserAgent(ctx)) }
        val tabs = remember { mutableStateListOf(Tab(1, startUrl)) }
        var nextId by remember { mutableIntStateOf(2) }
        var cur by remember { mutableIntStateOf(0) }
        var screen by remember { mutableStateOf("web") } // web | tabs | settings | history
        var menuOpen by remember { mutableStateOf(false) }
        var addDialog by remember { mutableStateOf(false) }
        var curtain by remember { mutableStateOf(false) }

        fun openTab(url: String?, incognito: Boolean = false) {
            tabs.add(Tab(nextId++, url, incognito))
            cur = tabs.lastIndex
            screen = "web"
        }

        fun closeTab(i: Int) {
            val closing = tabs[i]
            closing.webView?.destroy()
            closing.webView = null
            tabs.removeAt(i)
            if (closing.incognito && tabs.none { it.incognito }) Incog.clear()
            if (tabs.isEmpty()) tabs.add(Tab(nextId++, null))
            if (i < cur) cur -= 1
            cur = cur.coerceIn(0, tabs.lastIndex)
        }

        val tab = tabs[cur.coerceIn(0, tabs.lastIndex)]

        // включён ли VPN на телефоне (для значка щита и реакции Бойкиссера)
        LaunchedEffect(Unit) {
            while (true) {
                val v = HubLink.vpnActive(ctx)
                if (v != VpnUi.on) { VpnUi.on = v; VpnUi.pending = false }
                delay(1500)
            }
        }
        LaunchedEffect(VpnUi.pending) {
            if (VpnUi.pending) { delay(7000); VpnUi.pending = false }
        }

        // что сейчас играет — для реплик Бойкиссера
        var media by remember { mutableStateOf(Pair("", "")) }
        LaunchedEffect(Prefs.cat, tab.id, tab.isHome, tab.incognito) {
            media = Pair("", "")
            while (Prefs.cat && !tab.isHome && !tab.incognito) {
                tab.webView?.evaluateJavascript(MEDIA_JS) { raw -> media = parseMedia(raw) }
                delay(4000)
            }
        }

        BackHandler {
            when {
                Fs.view != null -> Fs.exit()
                curtain -> curtain = false
                menuOpen -> menuOpen = false
                screen != "web" -> screen = "web"
                !tab.isHome -> {
                    if (tab.webView?.canGoBack() == true) tab.webView?.goBack() else tab.isHome = true
                }
                tabs.size > 1 -> closeTab(cur)
                else -> (ctx as? ComponentActivity)?.finish()
            }
        }

        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                when (screen) {
                    "tabs" -> TabsScreen(
                        tabs = tabs, cur = cur,
                        onPick = { cur = it; screen = "web" },
                        onClose = { closeTab(it) },
                        onNew = { openTab(null) },
                        onDone = { screen = "web" },
                    )
                    "settings" -> SettingsScreen(
                        onDone = { screen = "web" },
                        onAddShortcut = { addDialog = true },
                        onHistory = { screen = "history" },
                    )
                    "history" -> HistoryScreen(
                        onDone = { screen = "web" },
                        onOpen = { url -> navigate(tab, url); screen = "web" },
                    )
                    else -> BrowserScreen(
                        tab = tab, tabCount = tabs.size, defaultUa = defaultUa,
                        onTabs = { screen = "tabs" },
                        onMenu = { menuOpen = true },
                        onSettings = { screen = "settings" },
                        onAdd = { addDialog = true },
                        curtain = curtain,
                        onCurtain = { curtain = it },
                        onTitleTap = {
                            Prefs.cat = !Prefs.cat
                            Prefs.save()
                            Toast.makeText(ctx, if (Prefs.cat) "Бойкиссер включён" else "Бойкиссер спрятан", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
                if (Prefs.cat && screen == "web" && Fs.view == null) {
                    val host = if (tab.isHome) "" else hostOf(tab.url).lowercase()
                    val buddyMode = when {
                        host.contains("music.youtube") || host.contains("spotify") || host.contains("music.yandex") -> "music"
                        host.contains("youtube.") || host.contains("youtu.be") || host.contains("twitch") ||
                            host.contains("vimeo") || host.contains("rutube") -> "video"
                        else -> "idle"
                    }
                    val tasteOk = !tab.isHome && !tab.incognito && Privacy.check(tab.url, tab.title) == null
                    val mTitle = if (media.second.isBlank()) tab.title else media.second
                    val taste = if (tasteOk) BuddyTaste.linesFor(media.first, mTitle) else null
                    val tasteKey = if (taste != null) media.first + "|" + mTitle else ""
                    CatOverlay(
                        mode = buddyMode,
                        error = tab.error && !tab.isHome,
                        compact = !tab.isHome,
                        bottomPad = 24,
                        taste = taste,
                        tasteKey = tasteKey,
                        vpnOn = VpnUi.on,
                    )
                }
                if (menuOpen) {
                    MenuSheet(
                        tab = tab, canClose = tabs.size > 1,
                        onClose = { menuOpen = false },
                        onNewTab = { openTab(null) },
                        onIncognito = { openTab(null, true) },
                        onHistory = { screen = "history" },
                        onCloseTab = { closeTab(cur) },
                        onSettings = { screen = "settings" },
                    )
                }
                if (addDialog) AddShortcutDialog(onDismiss = { addDialog = false })
                val fv = Fs.view
                if (fv != null) {
                    FullscreenHost(fv)
                    if (Prefs.cat) {
                        val host = if (tab.isHome) "" else hostOf(tab.url).lowercase()
                        val buddyMode = when {
                            host.contains("music.youtube") || host.contains("spotify") || host.contains("music.yandex") -> "music"
                            host.contains("youtube.") || host.contains("youtu.be") || host.contains("twitch") ||
                                host.contains("vimeo") || host.contains("rutube") -> "video"
                            else -> "idle"
                        }
                        val tasteOk = !tab.isHome && !tab.incognito && Privacy.check(tab.url, tab.title) == null
                        val mTitle = if (media.second.isBlank()) tab.title else media.second
                        val taste = if (tasteOk) BuddyTaste.linesFor(media.first, mTitle) else null
                        val tasteKey = if (taste != null) media.first + "|" + mTitle else ""
                        CatOverlay(
                            mode = buddyMode,
                            error = tab.error && !tab.isHome,
                            compact = true,
                            bottomPad = 28,
                            taste = taste,
                            tasteKey = tasteKey,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BrowserScreen(
    tab: Tab, tabCount: Int, defaultUa: String,
    onTabs: () -> Unit, onMenu: () -> Unit, onSettings: () -> Unit, onAdd: () -> Unit,
    onTitleTap: () -> Unit,
    curtain: Boolean, onCurtain: (Boolean) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        if (tab.isHome) {
            StartPage(
                onSearch = { navigate(tab, it) },
                onOpen = { navigate(tab, it) },
                onSettings = onSettings,
                onAdd = onAdd,
                incognito = tab.incognito,
                onTitleTap = onTitleTap,
            )
        } else {
            key(tab.id) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { c ->
                        val old = tab.webView
                        (old?.parent as? ViewGroup)?.removeView(old)
                        tab.webView ?: createWebView(c, tab, defaultUa)
                    },
                    update = { applyPrefs(it, defaultUa) },
                )
            }
            if (tab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { tab.progress / 100f },
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp),
                )
            }
        }

        // Тонкая полоса у верхнего края: потяни вниз, чтобы достать шторку с адресом и кнопками.
        if (!curtain) {
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(22.dp)
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { total = 0f },
                            onDragCancel = { total = 0f },
                        ) { change, dy ->
                            total += dy
                            change.consume()
                            if (total > 24f) { total = 0f; onCurtain(true) }
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    Modifier.padding(top = 5.dp).size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f)),
                )
            }
        }

        if (curtain) {
            // Нажатие вне шторки закрывает её.
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onCurtain(false) },
            )
        }
        AnimatedVisibility(
            visible = curtain,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            Curtain(
                tab, tabCount,
                onTabs = { onCurtain(false); onTabs() },
                onMenu = { onCurtain(false); onMenu() },
                onClose = { onCurtain(false) },
            )
        }
    }
}

/** Шторка сверху: адрес и кнопки (назад, вперёд, домой, вкладки, меню). Закрывается свайпом вверх. */
@Composable
fun Curtain(tab: Tab, tabCount: Int, onTabs: () -> Unit, onMenu: () -> Unit, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(c.surface)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { total = 0f },
                    onDragCancel = { total = 0f },
                ) { change, dy ->
                    total += dy
                    change.consume()
                    if (total < -30f) { total = 0f; onClose() }
                }
            }
            .padding(top = 8.dp),
    ) {
        if (!tab.isHome) AddressPill(tab, onClose)
        NavBar(tab, tabCount, onTabs, onMenu, onClose)
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 8.dp)
                .size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp))
                .background(c.onSurface.copy(alpha = 0.28f)),
        )
    }
}

@Composable
fun AddressPill(tab: Tab, onGo: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var text by remember(tab.id, tab.url) { mutableStateOf(tab.url) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(26.dp)).background(c.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrbisIcon("search", c.onSurface.copy(alpha = 0.6f), Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TextStyle(color = c.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(c.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { navigate(tab, text); onGo() }),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun NavBar(tab: Tab, tabCount: Int, onTabs: () -> Unit, onMenu: () -> Unit, onAction: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val canBack = !tab.isHome
    val canForward = if (tab.isHome) tab.webView != null else tab.canForward
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavButton(canBack, {
            if (tab.webView?.canGoBack() == true) tab.webView?.goBack() else tab.isHome = true
            onAction()
        }) { OrbisIcon("back", if (canBack) c.onSurface else c.onSurface.copy(alpha = 0.3f), Modifier.size(26.dp)) }

        NavButton(canForward, {
            if (tab.isHome) tab.isHome = false else tab.webView?.goForward()
            onAction()
        }) { OrbisIcon("forward", if (canForward) c.onSurface else c.onSurface.copy(alpha = 0.3f), Modifier.size(26.dp)) }

        NavButton(true, { goHome(tab); onAction() }) { OrbisIcon("home", c.onSurface, Modifier.size(26.dp)) }

        NavButton(true, { VpnUi.tap(ctx); onAction() }) {
            OrbisIcon(
                if (VpnUi.on) "shield_on" else "shield",
                when {
                    VpnUi.pending -> Color(0xFFFFC107)
                    VpnUi.on -> Color(0xFF2EE59D)
                    else -> c.onSurface
                },
                Modifier.size(26.dp),
            )
        }

        NavButton(true, onTabs) {
            Box(
                Modifier.size(26.dp).border(2.dp, c.onSurface, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(tabCount.toString(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface) }
        }

        NavButton(true, onMenu) { OrbisIcon("menu", c.onSurface, Modifier.size(26.dp)) }
    }
}

@Composable
private fun NavButton(enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun MenuSheet(
    tab: Tab, canClose: Boolean,
    onClose: () -> Unit, onNewTab: () -> Unit, onIncognito: () -> Unit, onHistory: () -> Unit,
    onCloseTab: () -> Unit, onSettings: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scrimSource = remember { MutableInteractionSource() }
    val panelSource = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = scrimSource, indication = null) { onClose() },
    ) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(c.surface)
                .clickable(interactionSource = panelSource, indication = null) { }
                .padding(vertical = 12.dp),
        ) {
            MenuItem("Новая вкладка") { onClose(); onNewTab() }
            MenuItem("Новая приватная вкладка") { onClose(); onIncognito() }
            MenuItem("История") { onClose(); onHistory() }
            MenuItem("Открыть VPN Hub") { onClose(); HubLink.open(ctx) }
            if (!tab.isHome) MenuItem("Обновить страницу") { onClose(); tab.webView?.reload() }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Версия для ПК", fontSize = 16.sp, color = c.onSurface)
                Switch(checked = Prefs.desktopMode, onCheckedChange = { Prefs.desktopMode = it; Prefs.save() })
            }
            MenuItem("Настройки") { onClose(); onSettings() }
            if (canClose) MenuItem("Закрыть вкладку") { onClose(); onCloseTab() }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 24.dp, vertical = 16.dp),
    ) { Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface) }
}

@Composable
fun Pill(label: String, filled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (filled) c.primary else c.onSurface.copy(alpha = 0.08f))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text(label, fontSize = 14.sp, color = if (filled) Color.White else c.onBackground) }
}

@Composable
fun TabsScreen(
    tabs: List<Tab>, cur: Int,
    onPick: (Int) -> Unit, onClose: (Int) -> Unit, onNew: () -> Unit, onDone: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Вкладки · ${tabs.size}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.onBackground)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill("+ Новая", true) { onNew() }
                Spacer(Modifier.width(8.dp))
                Pill("Готово", false) { onDone() }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            tabs.forEachIndexed { i, t ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (i == cur) c.primary.copy(alpha = 0.22f) else c.surface)
                        .clickable { onPick(i) }
                        .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (t.isHome) (if (t.incognito) "Приватная вкладка" else "Новая вкладка") else (if (t.incognito) "🕶 " else "") + t.title, maxLines = 1, color = c.onSurface, fontSize = 15.sp)
                        Text(
                            if (t.isHome) "Стартовая страница" else hostOf(t.url),
                            maxLines = 1, fontSize = 12.sp, color = c.onSurface.copy(alpha = 0.55f),
                        )
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable { onClose(i) },
                        contentAlignment = Alignment.Center,
                    ) { OrbisIcon("close", c.onSurface.copy(alpha = 0.7f), Modifier.size(18.dp)) }
                }
            }
        }
    }
}

private val ACCENTS = listOf(0xFF9B7BFF, 0xFFFF6B9A, 0xFF2ED1A3, 0xFFFFB02E, 0xFF3D9BFF, 0xFFFF6B3D)
private val ENGINES = listOf(
    "Google" to "https://www.google.com/search?q=",
    "Яндекс" to "https://yandex.ru/search/?text=",
    "Bing" to "https://www.bing.com/search?q=",
    "Brave" to "https://search.brave.com/search?q=",
)
private val THEMES = listOf("system" to "Системная", "light" to "Светлая", "dark" to "Тёмная", "amoled" to "AMOLED")

@Composable
fun SettingsScreen(onDone: () -> Unit, onAddShortcut: () -> Unit, onHistory: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var showExtra by remember { mutableStateOf(false) }
    val taps = remember { mutableListOf<Long>() }
    val tapSource = remember { MutableInteractionSource() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onDone() },
                contentAlignment = Alignment.Center,
            ) { OrbisIcon("back", c.onBackground, Modifier.size(24.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(
                "Настройки", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.onBackground,
                modifier = Modifier.clickable(interactionSource = tapSource, indication = null) {
                    val t = System.currentTimeMillis()
                    taps.removeAll { t - it > 1500L }
                    taps.add(t)
                    if (taps.size >= 7) { taps.clear(); showExtra = !showExtra }
                },
            )
        }

        SettingsCard("Оформление") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                THEMES.forEach { (k, label) ->
                    OChip(label, Prefs.theme == k) { Prefs.theme = k; Prefs.save() }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Акцентный цвет", fontSize = 13.sp, color = c.onSurface.copy(alpha = 0.6f))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ACCENTS.forEach { col ->
                    val selected = Prefs.accent == col.toInt()
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(Color(col))
                            .border(3.dp, if (selected) c.onSurface else Color.Transparent, CircleShape)
                            .clickable { Prefs.accent = col.toInt(); Prefs.save() },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        SettingsCard("Поиск") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ENGINES.forEach { (name, url) ->
                    OChip(name, Prefs.searchUrl == url) { Prefs.searchUrl = url; Prefs.save() }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = Prefs.searchUrl,
                onValueChange = { Prefs.searchUrl = it; Prefs.save() },
                label = { Text("Свой поисковик (адрес с запросом в конце)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SettingsCard("Главная") {
            OutlinedTextField(
                value = Prefs.home,
                onValueChange = { Prefs.home = it; Prefs.save() },
                placeholder = { Text("Пусто: стартовая страница Orbis") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text("Ярлыки", fontSize = 13.sp, color = c.onSurface.copy(alpha = 0.6f))
            Prefs.shortcuts.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, color = c.onSurface, fontSize = 15.sp)
                        Text(hostOf(s.url), color = c.onSurface.copy(alpha = 0.5f), fontSize = 12.sp, maxLines = 1)
                    }
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable {
                            Prefs.shortcuts = Prefs.shortcuts.filter { it != s }
                            Prefs.save()
                        },
                        contentAlignment = Alignment.Center,
                    ) { OrbisIcon("close", c.onSurface.copy(alpha = 0.7f), Modifier.size(16.dp)) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Pill("+ Добавить ярлык", false) { onAddShortcut() }
        }

        SettingsCard("Сайты") {
            ToggleRow("Версия для ПК", Prefs.desktopMode) { Prefs.desktopMode = it; Prefs.save() }
            ToggleRow("JavaScript", Prefs.javascript) { Prefs.javascript = it; Prefs.save() }
            Spacer(Modifier.height(6.dp))
            Text("Размер текста: ${Prefs.textZoom}%", color = c.onSurface, fontSize = 15.sp)
            Slider(
                value = Prefs.textZoom.toFloat(),
                onValueChange = { Prefs.textZoom = (it / 10).toInt() * 10 },
                onValueChangeFinished = { Prefs.save() },
                valueRange = 50f..200f,
            )
        }

        SettingsCard("Совместимость") {
            ToggleRow("Скрывать признак WebView (для входа в Google, применится после перезапуска)", Prefs.noWv) { Prefs.noWv = it; Prefs.save() }
        }

        if (showExtra) {
            SettingsCard("Дополнительно") {
                ToggleRow("Автоочистка истории при запретных сайтах и запросах", Prefs.privAuto) { Prefs.privAuto = it; Prefs.save() }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OChip("Всю историю", Prefs.privMode == "all") { Prefs.privMode = "all"; Prefs.save() }
                    OChip("Только запись об этом", Prefs.privMode == "entry") { Prefs.privMode = "entry"; Prefs.save() }
                }
                Spacer(Modifier.height(10.dp))
                var kw by remember { mutableStateOf(Prefs.privKw.joinToString(", ")) }
                OutlinedTextField(
                    value = kw,
                    onValueChange = { kw = it; Prefs.privKw = Privacy.parseList(it); Prefs.save() },
                    label = { Text("Слова в запросах") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                var dom by remember { mutableStateOf(Prefs.privDom.joinToString(", ")) }
                OutlinedTextField(
                    value = dom,
                    onValueChange = { dom = it; Prefs.privDom = Privacy.parseList(it); Prefs.save() },
                    label = { Text("Сайты (домены)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                ToggleRow("Бойкиссер", Prefs.cat) { Prefs.cat = it; Prefs.save() }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Открыть историю", false) { onHistory() }
                    Pill("Очистить сейчас", false) { History.clear() }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(onDone: () -> Unit, onOpen: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    var q by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(History.all()) }
    val needle = q.trim().lowercase()
    val shown = items.filter { needle.isEmpty() || it.title.lowercase().contains(needle) || it.url.lowercase().contains(needle) }.take(300)
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onDone() },
                contentAlignment = Alignment.Center,
            ) { OrbisIcon("back", c.onBackground, Modifier.size(24.dp)) }
            Spacer(Modifier.width(8.dp))
            Text("История", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = c.onBackground, modifier = Modifier.weight(1f))
            Pill("Очистить", false) { History.clear(); items = emptyList() }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = q, onValueChange = { q = it },
            label = { Text("Поиск по истории") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (shown.isEmpty()) Text("История пуста", color = c.onBackground.copy(alpha = 0.55f), modifier = Modifier.padding(16.dp))
            shown.forEach { e ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable { onOpen(e.url) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(if (e.title.isBlank()) hostOf(e.url) else e.title, maxLines = 1, fontSize = 15.sp, color = c.onBackground)
                    Text(hostOf(e.url), maxLines = 1, fontSize = 12.sp, color = c.onBackground.copy(alpha = 0.55f))
                }
            }
        }
    }
}

/** Полноэкранное видео: прячем системные панели, разворачиваем в альбомную ориентацию. */
@Composable
fun FullscreenHost(v: View) {
    val ctx = LocalContext.current
    DisposableEffect(v) {
        val act = ctx as? Activity
        val win = act?.window
        val ctrl = if (win != null) WindowCompat.getInsetsController(win, win.decorView) else null
        ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl?.hide(WindowInsetsCompat.Type.systemBars())
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            ctrl?.show(WindowInsetsCompat.Type.systemBars())
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                (v.parent as? ViewGroup)?.removeView(v)
                v
            },
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp)
            .clip(RoundedCornerShape(24.dp)).background(c.surface).padding(16.dp),
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.primary)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun OChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.clip(shape)
            .background(if (selected) c.primary.copy(alpha = 0.25f) else c.onSurface.copy(alpha = 0.07f))
            .border(1.dp, if (selected) c.primary else Color.Transparent, shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) { Text(label, fontSize = 13.sp, color = c.onSurface) }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
fun AddShortcutDialog(onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый ярлык") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Адрес сайта") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (url.isNotBlank()) {
                    val u = toUrl(url)
                    val n = if (name.isBlank()) hostOf(u) else name.trim()
                    Prefs.shortcuts = Prefs.shortcuts + Shortcut(n, u)
                    Prefs.save()
                }
                onDismiss()
            }) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
