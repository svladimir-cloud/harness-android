package ru.harness.dela

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId

// «Сделано» (как столбец «Сделано» в вебе): последние сделанные дела с датой и временем.
// Нажатие раскрывает дело: срок, заметка и «Вернуть — не сделано». Данные снаружи.

// «сегодня, 14:05» / «18 дек, 09:30» — когда сделано, по часам телефона.
fun doneWhen(doneAt: String, today: String, zone: ZoneId = ZoneId.systemDefault()): String = runCatching {
    val t = Instant.parse(doneAt).atZone(zone)
    val ymd = t.toLocalDate().toString()
    "${if (ymd == today) "сегодня" else ruDate(ymd)}, ${"%02d:%02d".format(t.hour, t.minute)}"
}.getOrDefault("")

@Composable
fun DoneSheetContent(items: List<Task>?, error: String?, today: String, initialOpen: Int? = null, onReopen: (Task) -> Unit) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(initialOpen) }
    Column {
        Text("Сделано", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 12.dp))
        when {
            error != null -> StatusBanner(error)
            items == null -> Text("Загружаю…", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            items.isEmpty() -> Text("Пока ничего не сделано", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            else -> LazyColumn(Modifier.heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(items, key = { it.id }) { t ->
                    val on = open == t.id
                    Surface(
                        shape = RoundedCornerShape(if (on) 24.dp else 16.dp),
                        color = if (on) c.surfaceContainerHigh else c.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.clickable { open = if (on) null else t.id }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(24.dp).background(sphereTint(t.sphere, t.sub, 0.9f), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = c.surface)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.bodyLarge, textDecoration = TextDecoration.LineThrough, color = c.onSurfaceVariant,
                                        maxLines = if (on) 6 else 1, overflow = TextOverflow.Ellipsis)
                                    Text("${t.label} · сделано ${doneWhen(t.doneAt ?: "", today)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (on) {
                                t.due?.let { d -> Text("Срок: ${ruDate(d)}${t.time?.let { ", $it" } ?: ""}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp, start = 36.dp)) }
                                if (t.notes.isNotBlank()) Text(t.notes, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 36.dp))
                                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Spacer(Modifier.weight(1f))
                                    FilledTonalButton(onClick = { onReopen(t) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("↩ Вернуть — не сделано") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
