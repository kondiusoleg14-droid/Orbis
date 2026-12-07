package app.orbis

import android.content.Context
import java.io.File

/** История переходов. Хранится в файле внутри приложения; приватные вкладки сюда не пишут. */
object History {
    class Entry(val t: Long, val url: String, var title: String)

    private var file: File? = null
    private val list = ArrayList<Entry>()

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "history.tsv")
        list.clear()
        runCatching {
            file?.readLines()?.forEach { l ->
                val p = l.split("\t")
                if (p.size >= 3) {
                    val t = p[0].toLongOrNull()
                    if (t != null) list.add(Entry(t, p[1], p.drop(2).joinToString(" ")))
                }
            }
        }
    }

    fun add(url: String, title: String) {
        if (!url.startsWith("http")) return
        val last = list.lastOrNull()
        if (last != null && last.url == url) {
            if (title.isNotBlank()) last.title = title
        } else {
            list.add(Entry(System.currentTimeMillis(), url, title))
        }
        while (list.size > 3000) list.removeAt(0)
        save()
    }

    /** Последние записи, новые сверху. */
    fun all(): List<Entry> = list.reversed().take(400)

    fun removeWhere(pred: (Entry) -> Boolean) {
        if (list.removeAll { pred(it) }) save()
    }

    fun clear() {
        list.clear()
        save()
    }

    private fun save() {
        runCatching {
            file?.writeText(list.joinToString("\n") { e ->
                e.t.toString() + "\t" + e.url + "\t" + e.title.replace('\t', ' ').replace('\n', ' ')
            })
        }
    }
}
