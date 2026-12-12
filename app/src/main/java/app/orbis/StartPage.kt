package app.orbis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Собственная стартовая страница Orbis (нарисована в приложении, без сайтов и рекламы). */
@Composable
fun StartPage(
    onSearch: (String) -> Unit,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
    onAdd: () -> Unit,
    incognito: Boolean,
    onTitleTap: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val accent = c.primary
    var query by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val taps = remember { mutableListOf<Long>() }
    val tapSource = remember { MutableInteractionSource() }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(accent.copy(alpha = 0.16f), w * 0.32f, Offset(0f, 0f))
            drawCircle(accent.copy(alpha = 0.30f), w * 0.52f, Offset(-w * 0.04f, -w * 0.04f), style = Stroke(width = 2.dp.toPx()))
            drawCircle(accent.copy(alpha = 0.16f), w * 0.32f, Offset(w, h))
            drawCircle(accent.copy(alpha = 0.30f), w * 0.52f, Offset(w + w * 0.04f, h + w * 0.04f), style = Stroke(width = 2.dp.toPx()))
        }

        Text(
            "Orbis " + APP_VERSION, fontSize = 11.sp, color = c.onBackground.copy(alpha = 0.4f),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 8.dp),
        )

        Box(
            Modifier.align(Alignment.TopEnd).padding(end = 72.dp, top = 16.dp).size(48.dp)
                .clip(RoundedCornerShape(16.dp)).background(c.surface)
                .clickable { VpnUi.tap(ctx) },
            contentAlignment = Alignment.Center,
        ) {
            OrbisIcon(
                if (VpnUi.on) "shield_on" else "shield",
                when {
                    VpnUi.pending -> Color(0xFFFFC107)
                    VpnUi.on -> Color(0xFF2EE59D)
                    else -> c.onSurface
                },
                Modifier.size(24.dp),
            )
        }

        Box(
            Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp)
                .clip(RoundedCornerShape(16.dp)).background(c.surface)
                .clickable { onSettings() },
            contentAlignment = Alignment.Center,
        ) { OrbisIcon("gear", c.onSurface, Modifier.size(24.dp)) }

        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            OrbisLogo(Modifier.size(120.dp), accent)
            Spacer(Modifier.height(6.dp))
            Text(
                "Orbis", fontSize = 44.sp, fontWeight = FontWeight.SemiBold, color = c.onBackground,
                modifier = Modifier.clickable(interactionSource = tapSource, indication = null) {
                    val t = System.currentTimeMillis()
                    taps.removeAll { t - it > 4000L }
                    taps.add(t)
                    if (taps.size >= 10) { taps.clear(); onTitleTap() }
                },
            )
            if (incognito) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(accent.copy(alpha = 0.18f))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) { Text("Приватная вкладка: история и куки не сохраняются", fontSize = 12.sp, color = c.onBackground) }
            }
            Spacer(Modifier.height(28.dp))

            val pill = RoundedCornerShape(30.dp)
            Row(
                Modifier.fillMaxWidth().clip(pill).background(c.surface)
                    .border(1.dp, c.onSurface.copy(alpha = 0.08f), pill)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrbisIcon("search", c.onSurface.copy(alpha = 0.7f), Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Введите запрос или адрес", fontSize = 16.sp, color = c.onSurface.copy(alpha = 0.45f))
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.onSurface, fontSize = 16.sp),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (query.isNotBlank()) onSearch(query) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(Modifier.clickable { if (query.isNotBlank()) onSearch(query) }) {
                    OrbisIcon("arrow", accent, Modifier.size(24.dp))
                }
            }

            Spacer(Modifier.height(32.dp))

            val cells = ArrayList<Shortcut?>(Prefs.shortcuts)
            cells.add(null)
            cells.chunked(4).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    row.forEach { s -> ShortcutTile(s, onOpen, onAdd) }
                    repeat(4 - row.size) { Spacer(Modifier.width(72.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(s: Shortcut?, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.width(72.dp).clickable { if (s == null) onAdd() else onOpen(s.url) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(c.surface),
            contentAlignment = Alignment.Center,
        ) {
            when {
                s == null -> OrbisIcon("plus", c.onSurface, Modifier.size(28.dp))
                s.url.contains("youtube", ignoreCase = true) -> OrbisIcon("play", c.onSurface, Modifier.size(30.dp))
                s.url.contains("google", ignoreCase = true) -> OrbisIcon("globe", c.onSurface, Modifier.size(28.dp))
                else -> Text(s.name.take(1).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = c.primary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(s?.name ?: "Добавить", fontSize = 12.sp, maxLines = 1, color = c.onBackground)
    }
}
