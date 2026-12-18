package ru.harness.dela

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** Строка настройки цвета: ключ как в colors.json («Преподавание (ФМШ)»). */
class SphereColorRow(val key: String, val title: String, val sub: Boolean, val argb: Long, val custom: Boolean)

/** Строки по списку сфер с сервера (кэш), подсферы — под своей сферой. */
fun sphereColorRows(spheres: JSONObject?): List<SphereColorRow> {
    val o = spheres ?: return emptyList()
    val list = o.optJSONArray("spheres") ?: return emptyList()
    val subs = o.optJSONObject("subspheres")
    return (0 until list.length()).flatMap { i ->
        val s = list.getString(i)
        val subList = subs?.optJSONArray(s)
        listOf(row(s, null)) + (0 until (subList?.length() ?: 0)).map { j -> row(s, subList!!.getString(j)) }
    }
}

private fun row(sphere: String, sub: String?): SphereColorRow {
    val key = SphereColors.key(sphere, sub)
    return SphereColorRow(key, sub ?: sphere, sub != null, SphereColors.argb(sphere, sub), SphereColors.isCustom(key))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SphereColorsList(rows: List<SphereColorRow>, onPick: (String, Long?) -> Unit, initialOpen: String? = null) {
    var open by remember { mutableStateOf(initialOpen) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.animateContentSize()) {
        rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp))
                    .clickable { open = if (open == r.key) null else r.key }
                    .padding(start = if (r.sub) 28.dp else 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(if (r.sub) 20.dp else 24.dp).background(Color(r.argb), CircleShape))
                Spacer(Modifier.width(14.dp))
                Text(r.title, style = if (r.sub) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(if (open == r.key) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, "Выбрать цвет", tint = c.onSurfaceVariant)
            }
            if (open == r.key) {
                FlowRow(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, bottom = 8.dp)) {
                    SphereColors.palette.forEach { sw ->
                        val selected = sw.argb == r.argb
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).clickable { onPick(r.key, sw.argb) }
                                .semantics { contentDescription = sw.name },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier.size(36.dp).background(Color(sw.argb), CircleShape)
                                    .then(if (selected) Modifier.border(3.dp, c.surface, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = if (Color(sw.argb).luminance() > 0.5f) Color.Black else Color.White)
                            }
                        }
                    }
                }
                if (r.custom) TextButton(onClick = { onPick(r.key, null) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Как в календаре") }
            }
        }
    }
}
