package ru.harness.dela

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Метки — «#слово» в тексте или заметке дела, у идеи ещё поле tag. Без сервера: показ и фильтр
// (как в вебе, шаг 3 плана, п. 6).
private val TAG_RE = Regex("""(^|[\s(,;«"'\[])#([\p{L}\p{N}_-]{2,30})(?![\p{L}\p{N}_-])""")

fun tagsIn(vararg texts: String?): List<String> =
    texts.flatMap { t -> TAG_RE.findAll(t.orEmpty()).map { it.groupValues[2].lowercase() }.toList() }.distinct()

fun taskTags(t: Task): List<String> = tagsIn(t.title, t.notes)

fun ideaTags(i: Idea): List<String> = (listOfNotNull(i.tag?.removePrefix("#")?.lowercase()?.takeIf { it.isNotBlank() }) + tagsIn(i.text)).distinct()

/** Метки с числом, чаще встречающиеся — первыми. */
fun <T> tagCounts(items: List<T>, tags: (T) -> List<String>): List<Pair<String, Int>> =
    items.flatMap(tags).groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { it.key to it.value }

/** Полоса меток: нажатие — только с этой меткой, повторное — снять. */
@Composable
fun TagBar(counts: List<Pair<String, Int>>, selected: String?, onSelect: (String?) -> Unit) {
    if (counts.isEmpty()) return
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((tag, n) in counts) FilterChip(
            selected = tag == selected, onClick = { onSelect(if (tag == selected) null else tag) },
            label = { Text("#$tag  $n") }
        )
    }
}
